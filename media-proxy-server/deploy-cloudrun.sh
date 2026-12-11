#!/usr/bin/env bash
set -eo pipefail

PROJECT_ID="${FIREBASE_PROJECT_ID:-vizmo-fa12f}"
REGION="${CLOUD_RUN_REGION:-asia-south1}"
SERVICE_NAME="${CLOUD_RUN_SERVICE:-vizmo-media-proxy}"

# Locate media-proxy-server directory whether run from repo root or inside media-proxy-server/
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [ -f "$SCRIPT_DIR/Dockerfile" ] && [ -f "$SCRIPT_DIR/server.js" ]; then
  SERVER_DIR="$SCRIPT_DIR"
elif [ -f "./Dockerfile" ] && [ -f "./server.js" ]; then
  SERVER_DIR="$(pwd)"
elif [ -f "./media-proxy-server/Dockerfile" ] && [ -f "./media-proxy-server/server.js" ]; then
  SERVER_DIR="$(cd ./media-proxy-server && pwd)"
else
  echo "ERROR: Could not find media-proxy-server/Dockerfile and server.js."
  echo "Run this script from your Vizmo repository folder or inside media-proxy-server/."
  exit 1
fi

echo "============================================================"
echo " Vizmo Media Proxy — Google Cloud Run Deployment"
echo " Project : $PROJECT_ID"
echo " Region  : $REGION"
echo " Service : $SERVICE_NAME"
echo " Source  : $SERVER_DIR"
echo "============================================================"
echo ""

# Verify gcloud authentication
ACTIVE_ACCOUNT="$(gcloud auth list --filter=status:ACTIVE --format='value(account)' 2>/dev/null || true)"
if [ -z "$ACTIVE_ACCOUNT" ]; then
  echo "You are not signed in to gcloud. Running gcloud auth login..."
  gcloud auth login
fi

gcloud config set project "$PROJECT_ID"

echo ""
echo "[1/4] Enabling Cloud Run, Cloud Build, and Artifact Registry APIs..."
gcloud services enable \
  run.googleapis.com \
  cloudbuild.googleapis.com \
  artifactregistry.googleapis.com \
  --project="$PROJECT_ID"

echo ""
echo "[2/4] Enter your private server secrets (press Enter to skip optional ones):"
echo "  (Pre-filled: BUNNY_STREAM_LIBRARY_ID=838893, CDN=vz-a3b11e31-464.b-cdn.net)"
echo ""

read -r -s -p "1) BUNNY_STREAM_API_KEY (from Bunny Stream -> API -> API Key): " BUNNY_STREAM_API_KEY
echo ""
read -r -p "2) BUNNY_STORAGE_ZONE (optional, Enter to skip): " BUNNY_STORAGE_ZONE
BUNNY_STORAGE_API_KEY=""
BUNNY_STORAGE_CDN_URL=""
if [ -n "$BUNNY_STORAGE_ZONE" ]; then
  read -r -s -p "   BUNNY_STORAGE_API_KEY (Storage FTP/API password): " BUNNY_STORAGE_API_KEY
  echo ""
  read -r -p "   BUNNY_STORAGE_CDN_URL (e.g. https://your-zone.b-cdn.net): " BUNNY_STORAGE_CDN_URL
fi
read -r -s -p "3) RAZORPAY_KEY_SECRET (optional, Enter to skip): " RAZORPAY_KEY_SECRET
echo ""

ENV_FILE="$(mktemp /tmp/vizmo-cloudrun-env.XXXXXX.yaml)"
chmod 600 "$ENV_FILE"
trap 'rm -f "$ENV_FILE"' EXIT

# Safely serialize YAML string values via python3 (avoids YAML special-char parse errors)
python3 - "$ENV_FILE" \
  "$PROJECT_ID" \
  "${BUNNY_STREAM_API_KEY:-}" \
  "${BUNNY_STORAGE_ZONE:-}" \
  "${BUNNY_STORAGE_API_KEY:-}" \
  "${BUNNY_STORAGE_CDN_URL:-}" \
  "${RAZORPAY_KEY_SECRET:-}" <<'PYEOF'
import json, sys

out_path, project_id, bunny_key, storage_zone, storage_key, storage_cdn, rzp_secret = sys.argv[1:8]
env_vars = {
    "FIREBASE_PROJECT_ID": project_id,
    "MASTER_ADMIN_EMAIL": "karmakarsonali769@gmail.com",
    "BUNNY_STREAM_LIBRARY_ID": "838893",
    "BUNNY_STREAM_CDN_HOSTNAME": "vz-a3b11e31-464.b-cdn.net",
    "BUNNY_STORAGE_HOST": "storage.bunnycdn.com",
}
if bunny_key.strip():
    env_vars["BUNNY_STREAM_API_KEY"] = bunny_key.strip()
if storage_zone.strip():
    env_vars["BUNNY_STORAGE_ZONE"] = storage_zone.strip()
if storage_key.strip():
    env_vars["BUNNY_STORAGE_API_KEY"] = storage_key.strip()
if storage_cdn.strip():
    env_vars["BUNNY_STORAGE_CDN_URL"] = storage_cdn.strip()
if rzp_secret.strip():
    env_vars["RAZORPAY_KEY_SECRET"] = rzp_secret.strip()

with open(out_path, "w", encoding="utf-8") as f:
    for k, v in env_vars.items():
        f.write(f"{k}: {json.dumps(v)}\n")
PYEOF

echo ""
echo "[3/4] Deploying $SERVICE_NAME to Cloud Run ($REGION)..."
gcloud run deploy "$SERVICE_NAME" \
  --source="$SERVER_DIR" \
  --project="$PROJECT_ID" \
  --region="$REGION" \
  --platform=managed \
  --allow-unauthenticated \
  --port=8080 \
  --memory=512Mi \
  --timeout=300 \
  --env-vars-file="$ENV_FILE"

SERVICE_URL="$(gcloud run services describe "$SERVICE_NAME" \
  --project="$PROJECT_ID" \
  --region="$REGION" \
  --format='value(status.url)')"

echo ""
echo "[4/4] Verifying live health endpoint..."
curl -fsS "${SERVICE_URL}/health" || true
echo ""
echo ""
echo "============================================================"
echo " DEPLOYMENT SUCCESSFUL!"
echo " Copy this URL into AI Studio Secrets -> VIZMO_MEDIA_BACKEND_URL:"
echo ""
echo " $SERVICE_URL"
echo "============================================================"
