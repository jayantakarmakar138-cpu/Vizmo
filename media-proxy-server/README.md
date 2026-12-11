# Vizmo Secure Media & Payment Proxy Server

এই সার্ভারটি আপনার **Bunny Stream**, **Bunny Storage**, **Cloudflare Stream Live**, এবং **Razorpay Secret** নিরাপদে সার্ভারে রেখে Vizmo এবং Vizmo Master অ্যাপের সাথে কানেক্ট করে। কোনো প্রাইভেট API Key কখনোই Android APK বা ব্রাউজারে যায় না।

## ৩ ধাপে সহজ সেটআপ (Render.com / Google Cloud Run)

### ধাপ ১: সার্ভার ডিপ্লয় করুন
1. `media-proxy-server` ফোল্ডারটি GitHub-এ পুশ করে **Render.com** (Web Service -> Docker বা Node) অথবা **Google Cloud Run**-এ ডিপ্লয় করুন।

### ধাপ ২: সার্ভারের Environment Variables-এ এই মানগুলো বসান
| Variable Name | Value |
| --- | --- |
| `FIREBASE_PROJECT_ID` | `vizmo-fa12f` |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Firebase Console -> Project Settings -> Service Accounts -> Generate New Private Key (পুরো JSON টেক্সট) |
| `BUNNY_STREAM_LIBRARY_ID` | `838893` |
| `BUNNY_STREAM_CDN_HOSTNAME` | `vz-a3b11e31-464.b-cdn.net` |
| `BUNNY_STREAM_API_KEY` | আপনার Bunny Stream ড্যাশবোর্ডের **API Key** |
| `BUNNY_STORAGE_ZONE` *(ঐচ্ছিক)* | আপনার Bunny Storage Zone নাম |
| `BUNNY_STORAGE_CDN_URL` *(ঐচ্ছিক)* | আপনার Bunny Storage Pull Zone URL |
| `BUNNY_STORAGE_API_KEY` *(ঐচ্ছিক)* | আপনার Bunny Storage API Key |
| `CLOUDFLARE_STREAM_ACCOUNT_ID` *(ঐচ্ছিক)* | আপনার Cloudflare Account ID |
| `CLOUDFLARE_STREAM_API_TOKEN` *(ঐচ্ছিক)* | আপনার Cloudflare Stream API Token |
| `RAZORPAY_KEY_SECRET` *(ঐচ্ছিক)* | আপনার Razorpay Key Secret |

### ধাপ ৩: AI Studio-র Secrets প্যানেলে লিংকটি বসান
সার্ভার লাইভ হলে যে HTTPS লিংক পাবেন (যেমন `https://vizmo-media-proxy.onrender.com`), সেটি AI Studio-র **Settings -> Secrets** প্যানেলে বসান:
- `VIZMO_MEDIA_BACKEND_URL` = `https://your-live-server-url`
- `BUNNY_STREAM_CDN_HOSTNAME` = `vz-a3b11e31-464.b-cdn.net`

এরপর থেকে Vizmo-তে ভিডিও আপলোড করলে সেটি অটোমেটিক আপনার Bunny Stream (`838893`) সার্ভারে চলে যাবে!
