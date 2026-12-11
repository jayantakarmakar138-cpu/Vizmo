(() => {
  const VIZMO_CATALOG = [
    {
      id: "vz-1",
      title: "Building Ultra-Fast Multi-Platform Streams in 4K HDR",
      channel: "Vizmo Originals",
      initials: "VO",
      category: "Tech",
      tab: "home",
      views: "128K views",
      ago: "2 hours ago",
      duration: "14:22",
      durationSec: 862,
      live: false,
      subscribers: 48200,
      likes: 6420,
      gradient: "linear-gradient(135deg, #ff6600, #1f1b2e)",
      description: "A deep dive into adaptive bitrate streaming, Smart TV D-Pad navigation, and low-latency playback on Vizmo."
    },
    {
      id: "vz-2",
      title: "Midnight Lo-Fi Synth Session — Live Creator Radio",
      channel: "Pulse FM Studio",
      initials: "PF",
      category: "Music",
      tab: "live",
      views: "8.4K watching",
      ago: "Live now",
      duration: "LIVE",
      durationSec: 3600,
      live: true,
      subscribers: 91500,
      likes: 11200,
      gradient: "linear-gradient(135deg, #6d28d9, #111827)",
      description: "24/7 live analog synth beats and coding focus radio streaming directly from Pulse FM Studio."
    },
    {
      id: "vz-3",
      title: "Next-Gen Handheld Console Benchmark & Thermal Test",
      channel: "PixelForge Labs",
      initials: "PL",
      category: "Gaming",
      tab: "home",
      views: "312K views",
      ago: "1 day ago",
      duration: "18:05",
      durationSec: 1085,
      live: false,
      subscribers: 215000,
      likes: 19400,
      gradient: "linear-gradient(135deg, #0ea5e9, #111827)",
      description: "Full frame-time analysis and 120Hz OLED testing across the newest portable gaming hardware."
    },
    {
      id: "vz-4",
      title: "60-Second Street Food Tour in Kyoto Night Market",
      channel: "Riya Explores",
      initials: "RE",
      category: "Vlogs",
      tab: "shorts",
      views: "540K views",
      ago: "5 hours ago",
      duration: "0:58",
      durationSec: 58,
      live: false,
      subscribers: 164000,
      likes: 42100,
      gradient: "linear-gradient(135deg, #f43f5e, #271525)",
      description: "Quick vertical Short exploring late-night Kyoto flavors, sizzling skewers, and warm matcha."
    },
    {
      id: "vz-5",
      title: "Creator Studio Monetization Guide: 70% Shorts & 65% Long Video",
      channel: "Vizmo Creators",
      initials: "VC",
      category: "Trending",
      tab: "studio",
      views: "94K views",
      ago: "3 days ago",
      duration: "11:40",
      durationSec: 700,
      live: false,
      subscribers: 310000,
      likes: 15800,
      gradient: "linear-gradient(135deg, #ea580c, #18181b)",
      description: "Track your 500 Followers + 100K Shorts views, 1,000 Subscribers + 2,000 Watch Hours, and monthly payout thresholds."
    },
    {
      id: "vz-6",
      title: "Acoustic Sunrise Rooftop Concert — Unplugged Set",
      channel: "Nadia & Band",
      initials: "NB",
      category: "Music",
      tab: "home",
      views: "204K views",
      ago: "4 days ago",
      duration: "24:15",
      durationSec: 1455,
      live: false,
      subscribers: 87900,
      likes: 14300,
      gradient: "linear-gradient(135deg, #f59e0b, #1c1917)",
      description: "Live-recorded rooftop acoustic performance filmed in golden hour with spatial stereo audio."
    },
    {
      id: "vz-7",
      title: "Smart TV & Living Room UI Design Principles (10-Foot Experience)",
      channel: "DesignCraft",
      initials: "DC",
      category: "Tech",
      tab: "home",
      views: "76K views",
      ago: "6 days ago",
      duration: "15:48",
      durationSec: 948,
      live: false,
      subscribers: 63400,
      likes: 5120,
      gradient: "linear-gradient(135deg, #10b981, #0f172a)",
      description: "How to engineer high-contrast cards, clear D-Pad focus rings, and spatial arrow-key navigation for TVs."
    },
    {
      id: "vz-8",
      title: "Championship Esports Finals — Live Watch Party & Commentary",
      channel: "ArenaLive",
      initials: "AL",
      category: "Live",
      tab: "live",
      views: "21.9K watching",
      ago: "Live now",
      duration: "LIVE",
      durationSec: 5400,
      live: true,
      subscribers: 420000,
      likes: 33900,
      gradient: "linear-gradient(135deg, #dc2626, #18181b)",
      description: "Live tactical breakdowns, crowd reactions, and real-time community chat for the grand finals."
    }
  ];

  const state = {
    activeTab: "home",
    activeCategory: "All",
    searchQuery: "",
    sidebarExpanded: false,
    activeVideoId: null,
    isPlaying: true,
    progressSec: 142,
    theaterMode: true,
    subscribedIds: new Set(),
    likedIds: new Set(),
    deferredInstallPrompt: null
  };

  const els = {
    sidebar: document.getElementById("left-sidebar"),
    sidebarToggle: document.getElementById("sidebar-toggle-btn"),
    brandHome: document.getElementById("brand-home-btn"),
    searchForm: document.getElementById("search-form"),
    searchInput: document.getElementById("search-input"),
    searchClear: document.getElementById("search-clear-btn"),
    installBtn: document.getElementById("install-pwa-btn"),
    viewportBadge: document.getElementById("viewport-mode-badge"),
    feedHeading: document.getElementById("feed-heading"),
    videoGrid: document.getElementById("video-grid"),
    emptyState: document.getElementById("empty-state"),
    resetFiltersBtn: document.getElementById("reset-filters-btn"),
    watchModal: document.getElementById("watch-modal"),
    watchCloseBtn: document.getElementById("watch-close-btn"),
    watchTheaterToggle: document.getElementById("watch-theater-toggle"),
    watchFullscreenBtn: document.getElementById("watch-fullscreen-btn"),
    watchStage: document.getElementById("watch-stage"),
    playerPoster: document.getElementById("player-poster"),
    playerBadge: document.getElementById("player-badge"),
    playerRewindBtn: document.getElementById("player-rewind-btn"),
    playerPlayBtn: document.getElementById("player-play-btn"),
    playerForwardBtn: document.getElementById("player-forward-btn"),
    playerTimeLabel: document.getElementById("player-time-label"),
    playerProgressFill: document.getElementById("player-progress-fill"),
    watchTitle: document.getElementById("watch-title"),
    watchChannel: document.getElementById("watch-channel"),
    watchStats: document.getElementById("watch-stats"),
    watchSubscribeBtn: document.getElementById("watch-subscribe-btn"),
    watchLikeBtn: document.getElementById("watch-like-btn"),
    watchDescription: document.getElementById("watch-description"),
    watchUpnextList: document.getElementById("watch-upnext-list"),
    updateToast: document.getElementById("update-toast"),
    updateReloadBtn: document.getElementById("update-reload-btn")
  };

  function formatTime(sec) {
    const clamped = Math.max(0, Math.floor(sec));
    const mins = Math.floor(clamped / 60);
    const rem = clamped % 60;
    return `${String(mins).padStart(2, "0")}:${String(rem).padStart(2, "0")}`;
  }

  function updateViewportBadge() {
    const w = window.innerWidth;
    let label = "Mobile";
    if (w > 1440) {
      label = "Smart TV · 4-Col";
    } else if (w >= 1200) {
      label = "Desktop · 4-Col";
    } else if (w >= 768) {
      label = "Tablet/Laptop · 3-Col";
    }
    if (els.viewportBadge) els.viewportBadge.textContent = label;
  }

  function getFilteredVideos() {
    const q = state.searchQuery.trim().toLowerCase();
    return VIZMO_CATALOG.filter((item) => {
      if (state.activeTab === "shorts" && item.tab !== "shorts") return false;
      if (state.activeTab === "live" && !item.live) return false;
      if (state.activeTab === "subscriptions" && state.subscribedIds.size > 0 && !state.subscribedIds.has(item.id)) return false;
      if (state.activeCategory !== "All" && item.category !== state.activeCategory) {
        if (!(state.activeCategory === "Live" && item.live)) return false;
      }
      if (q) {
        const hay = `${item.title} ${item.channel} ${item.category} ${item.description}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }

  const SAFE_GRADIENT_PATTERN = /^linear-gradient\(\d{1,3}deg,\s*#[0-9a-fA-F]{6},\s*#[0-9a-fA-F]{6}\)$/;
  function safeGradient(value) {
    return typeof value === "string" && SAFE_GRADIENT_PATTERN.test(value.trim())
      ? value.trim()
      : "linear-gradient(135deg, #1e293b, #0f172a)";
  }

  function renderFeed() {
    const list = getFilteredVideos();
    const tabTitleMap = {
      home: state.activeCategory === "All" ? "Recommended for you" : `${state.activeCategory} on Vizmo`,
      shorts: "Vizmo Shorts",
      live: "Live Streams Right Now",
      subscriptions: state.subscribedIds.size > 0 ? `Your Subscriptions (${state.subscribedIds.size})` : "Subscribed Channels & Creators",
      studio: "Creator Studio & Monetization Hub"
    };
    els.feedHeading.textContent = state.searchQuery.trim()
      ? `Results for "${state.searchQuery.trim()}"`
      : tabTitleMap[state.activeTab] || "Recommended for you";

    els.videoGrid.replaceChildren();
    if (!list.length) {
      els.emptyState.classList.remove("hidden");
      return;
    }
    els.emptyState.classList.add("hidden");

    list.forEach((video) => {
      const card = document.createElement("button");
      card.type = "button";
      card.className = "video-card focusable";
      card.dataset.videoId = video.id;
      card.dataset.navGroup = "grid";
      card.setAttribute("aria-label", `${video.title} by ${video.channel}`);

      const thumbWrap = document.createElement("div");
      thumbWrap.className = "thumb-wrap";
      thumbWrap.style.background = safeGradient(video.gradient);

      const artTitle = document.createElement("span");
      artTitle.className = "thumb-art-title";
      artTitle.textContent = video.title;

      const durationBadge = document.createElement("span");
      durationBadge.className = video.live ? "duration-badge live" : "duration-badge";
      durationBadge.textContent = video.duration;

      thumbWrap.append(artTitle, durationBadge);

      const meta = document.createElement("div");
      meta.className = "card-meta";

      const avatar = document.createElement("div");
      avatar.className = "avatar-circle";
      avatar.setAttribute("aria-hidden", "true");
      avatar.textContent = video.initials;

      const textCol = document.createElement("div");
      const titleEl = document.createElement("h2");
      titleEl.className = "card-title";
      titleEl.textContent = video.title;

      const subEl = document.createElement("p");
      subEl.className = "card-sub";
      subEl.textContent = `${video.channel} \u2022 ${video.views} \u2022 ${video.ago}`;

      textCol.append(titleEl, subEl);
      meta.append(avatar, textCol);
      card.append(thumbWrap, meta);

      card.addEventListener("click", () => openWatchModal(video.id));
      els.videoGrid.appendChild(card);
    });
  }

  function renderPlayerProgress(video) {
    const pct = Math.min(100, Math.max(0, (state.progressSec / Math.max(1, video.durationSec)) * 100));
    els.playerTimeLabel.textContent = `${formatTime(state.progressSec)} / ${video.live ? "LIVE" : formatTime(video.durationSec)}`;
    els.playerProgressFill.style.width = `${pct}%`;
    els.playerPlayBtn.textContent = state.isPlaying ? "\u275A\u275A Pause" : "\u25B6 Play";
  }

  function openWatchModal(videoId) {
    const video = VIZMO_CATALOG.find((v) => v.id === videoId);
    if (!video) return;
    state.activeVideoId = video.id;
    state.isPlaying = true;
    state.progressSec = Math.min(45, Math.floor(video.durationSec * 0.15));

    els.playerPoster.style.background = safeGradient(video.gradient);
    els.playerBadge.classList.toggle("hidden", !video.live);
    els.watchTitle.textContent = video.title;
    els.watchChannel.textContent = video.channel;
    const isSub = state.subscribedIds.has(video.id);
    const isLiked = state.likedIds.has(video.id);
    const subCount = video.subscribers + (isSub ? 1 : 0);
    const likeCount = video.likes + (isLiked ? 1 : 0);
    els.watchStats.textContent = `${video.views} • ${subCount.toLocaleString()} subscribers • ${video.ago}`;
    els.watchSubscribeBtn.textContent = isSub ? "Subscribed ✓ (Unsubscribe)" : "Subscribe";
    els.watchLikeBtn.textContent = isLiked ? `👍 Liked (${likeCount.toLocaleString()})` : `👍 ${likeCount.toLocaleString()}`;
    els.watchDescription.textContent = video.description;
    els.watchStage.classList.toggle("compact-width", !state.theaterMode);
    els.watchTheaterToggle.classList.toggle("active", state.theaterMode);
    renderPlayerProgress(video);

    els.watchUpnextList.replaceChildren();
    VIZMO_CATALOG.filter((v) => v.id !== video.id).slice(0, 4).forEach((nextVid) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "upnext-item focusable";
      btn.dataset.navGroup = "player";

      const thumb = document.createElement("div");
      thumb.className = "upnext-thumb";
      thumb.style.background = safeGradient(nextVid.gradient);

      const info = document.createElement("div");
      const nextTitle = document.createElement("p");
      nextTitle.className = "upnext-title";
      nextTitle.textContent = nextVid.title;
      const nextMeta = document.createElement("p");
      nextMeta.className = "upnext-meta";
      nextMeta.textContent = `${nextVid.channel} \u2022 ${nextVid.views}`;

      info.append(nextTitle, nextMeta);
      btn.append(thumb, info);
      btn.addEventListener("click", () => openWatchModal(nextVid.id));
      els.watchUpnextList.appendChild(btn);
    });

    els.watchModal.classList.remove("hidden");
    els.playerPlayBtn.focus();
  }

  function closeWatchModal() {
    state.activeVideoId = null;
    els.watchModal.classList.add("hidden");
    const firstCard = els.videoGrid.querySelector(".video-card");
    if (firstCard) firstCard.focus();
  }

  // Playback ticker while Watch Modal is open
  setInterval(() => {
    if (!state.activeVideoId || !state.isPlaying) return;
    const video = VIZMO_CATALOG.find((v) => v.id === state.activeVideoId);
    if (!video) return;
    state.progressSec = (state.progressSec + 1) % Math.max(1, video.durationSec);
    renderPlayerProgress(video);
  }, 1000);

  // Collapsible Sidebar toggle
  function setSidebarExpanded(expanded) {
    state.sidebarExpanded = expanded;
    els.sidebar.classList.toggle("expanded", expanded);
    els.sidebarToggle.setAttribute("aria-expanded", String(expanded));
  }

  els.sidebarToggle.addEventListener("click", () => setSidebarExpanded(!state.sidebarExpanded));
  els.brandHome.addEventListener("click", () => {
    state.activeTab = "home";
    state.activeCategory = "All";
    state.searchQuery = "";
    els.searchInput.value = "";
    els.searchClear.classList.add("hidden");
    syncActiveTabUI();
    syncActiveChipUI();
    renderFeed();
  });

  function syncActiveTabUI() {
    document.querySelectorAll("[data-tab]").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.tab === state.activeTab);
    });
  }

  function syncActiveChipUI() {
    document.querySelectorAll("[data-category]").forEach((chip) => {
      chip.classList.toggle("active", chip.dataset.category === state.activeCategory);
    });
  }

  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.activeTab = btn.dataset.tab;
      syncActiveTabUI();
      renderFeed();
    });
  });

  document.querySelectorAll("[data-category]").forEach((chip) => {
    chip.addEventListener("click", () => {
      state.activeCategory = chip.dataset.category;
      syncActiveChipUI();
      renderFeed();
    });
  });

  els.searchForm.addEventListener("submit", (e) => {
    e.preventDefault();
    state.searchQuery = els.searchInput.value;
    renderFeed();
  });

  els.searchInput.addEventListener("input", () => {
    state.searchQuery = els.searchInput.value;
    els.searchClear.classList.toggle("hidden", !state.searchQuery);
    renderFeed();
  });

  els.searchClear.addEventListener("click", () => {
    state.searchQuery = "";
    els.searchInput.value = "";
    els.searchClear.classList.add("hidden");
    renderFeed();
    els.searchInput.focus();
  });

  els.resetFiltersBtn.addEventListener("click", () => {
    state.activeTab = "home";
    state.activeCategory = "All";
    state.searchQuery = "";
    els.searchInput.value = "";
    els.searchClear.classList.add("hidden");
    syncActiveTabUI();
    syncActiveChipUI();
    renderFeed();
  });

  // Player controls
  els.watchCloseBtn.addEventListener("click", closeWatchModal);
  els.watchTheaterToggle.addEventListener("click", () => {
    state.theaterMode = !state.theaterMode;
    els.watchStage.classList.toggle("compact-width", !state.theaterMode);
    els.watchTheaterToggle.classList.toggle("active", state.theaterMode);
  });
  els.watchFullscreenBtn.addEventListener("click", () => {
    if (!document.fullscreenElement) {
      els.watchStage.requestFullscreen?.().catch(() => {});
    } else {
      document.exitFullscreen?.().catch(() => {});
    }
  });
  els.playerPlayBtn.addEventListener("click", () => {
    state.isPlaying = !state.isPlaying;
    const vid = VIZMO_CATALOG.find((v) => v.id === state.activeVideoId);
    if (vid) renderPlayerProgress(vid);
  });
  els.playerRewindBtn.addEventListener("click", () => {
    const vid = VIZMO_CATALOG.find((v) => v.id === state.activeVideoId);
    if (!vid) return;
    state.progressSec = Math.max(0, state.progressSec - 10);
    renderPlayerProgress(vid);
  });
  els.playerForwardBtn.addEventListener("click", () => {
    const vid = VIZMO_CATALOG.find((v) => v.id === state.activeVideoId);
    if (!vid) return;
    state.progressSec = Math.min(vid.durationSec, state.progressSec + 10);
    renderPlayerProgress(vid);
  });
  els.watchSubscribeBtn.addEventListener("click", () => {
    if (!state.activeVideoId) return;
    if (state.subscribedIds.has(state.activeVideoId)) {
      state.subscribedIds.delete(state.activeVideoId);
    } else {
      state.subscribedIds.add(state.activeVideoId);
    }
    openWatchModal(state.activeVideoId);
  });
  els.watchLikeBtn.addEventListener("click", () => {
    if (!state.activeVideoId) return;
    if (state.likedIds.has(state.activeVideoId)) {
      state.likedIds.delete(state.activeVideoId);
    } else {
      state.likedIds.add(state.activeVideoId);
    }
    openWatchModal(state.activeVideoId);
  });

  // ============================================================
  // SMART TV REMOTE (D-PAD) & KEYBOARD SPATIAL FOCUS NAVIGATION
  // Supports ArrowUp, ArrowDown, ArrowLeft, ArrowRight, Enter, Escape/Back
  // ============================================================
  function getVisibleFocusables(root) {
    return Array.from(root.querySelectorAll(".focusable")).filter((el) => {
      if (el.classList.contains("hidden")) return false;
      const rect = el.getBoundingClientRect();
      return rect.width > 0 && rect.height > 0 && getComputedStyle(el).visibility !== "hidden";
    });
  }

  function findNextSpatialTarget(current, direction, candidates) {
    const curRect = current.getBoundingClientRect();
    const cx = curRect.left + curRect.width / 2;
    const cy = curRect.top + curRect.height / 2;
    let bestEl = null;
    let bestScore = Infinity;

    for (const el of candidates) {
      if (el === current) continue;
      const r = el.getBoundingClientRect();
      const tx = r.left + r.width / 2;
      const ty = r.top + r.height / 2;
      const dx = tx - cx;
      const dy = ty - cy;

      let valid = false;
      let primary = 0;
      let secondary = 0;
      if (direction === "ArrowRight" && dx > 10) {
        valid = true; primary = dx; secondary = Math.abs(dy);
      } else if (direction === "ArrowLeft" && dx < -10) {
        valid = true; primary = -dx; secondary = Math.abs(dy);
      } else if (direction === "ArrowDown" && dy > 10) {
        valid = true; primary = dy; secondary = Math.abs(dx);
      } else if (direction === "ArrowUp" && dy < -10) {
        valid = true; primary = -dy; secondary = Math.abs(dx);
      }

      if (!valid) continue;
      const score = primary + secondary * 2.2;
      if (score < bestScore) {
        bestScore = score;
        bestEl = el;
      }
    }
    return bestEl;
  }

  function setTvFocus(el) {
    document.querySelectorAll(".tv-focused").forEach((prev) => prev.classList.remove("tv-focused"));
    if (!el) return;
    el.classList.add("tv-focused");
    el.focus({ preventScroll: false });
    el.scrollIntoView({ block: "nearest", inline: "nearest", behavior: "smooth" });
  }

  document.addEventListener("keydown", (event) => {
    const isTyping = document.activeElement === els.searchInput;
    const modalOpen = !els.watchModal.classList.contains("hidden");
    const scopeRoot = modalOpen ? els.watchModal : document.body;

    if (event.key === "Escape" || event.key === "Backspace" || event.key === "BrowserBack") {
      if (isTyping && event.key === "Backspace") return;
      if (document.fullscreenElement) {
        event.preventDefault();
        document.exitFullscreen?.();
        return;
      }
      if (modalOpen) {
        event.preventDefault();
        closeWatchModal();
        return;
      }
      if (state.sidebarExpanded) {
        event.preventDefault();
        setSidebarExpanded(false);
        return;
      }
    }

    if (modalOpen && !isTyping) {
      if (event.key === " " || event.key.toLowerCase() === "k") {
        event.preventDefault();
        els.playerPlayBtn.click();
        return;
      }
      if (event.key.toLowerCase() === "f") {
        event.preventDefault();
        els.watchFullscreenBtn.click();
        return;
      }
      if (event.key.toLowerCase() === "t") {
        event.preventDefault();
        els.watchTheaterToggle.click();
        return;
      }
    }

    if (["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"].includes(event.key)) {
      if (isTyping && (event.key === "ArrowLeft" || event.key === "ArrowRight")) return;
      event.preventDefault();
      const candidates = getVisibleFocusables(scopeRoot);
      if (!candidates.length) return;
      const current = candidates.includes(document.activeElement) ? document.activeElement : null;
      if (!current) {
        setTvFocus(candidates[0]);
        return;
      }
      const next = findNextSpatialTarget(current, event.key, candidates);
      if (next) setTvFocus(next);
    } else if (event.key === "Enter" && !isTyping) {
      if (document.activeElement && document.activeElement.classList.contains("focusable")) {
        event.preventDefault();
        document.activeElement.click();
      }
    }
  });

  document.addEventListener("pointerdown", () => {
    document.querySelectorAll(".tv-focused").forEach((el) => el.classList.remove("tv-focused"));
  });

  // PWA Install Prompt (Android, Windows, Mac Chromium)
  window.addEventListener("beforeinstallprompt", (event) => {
    event.preventDefault();
    state.deferredInstallPrompt = event;
    els.installBtn.classList.remove("hidden");
  });

  els.installBtn.addEventListener("click", async () => {
    if (!state.deferredInstallPrompt) return;
    state.deferredInstallPrompt.prompt();
    await state.deferredInstallPrompt.userChoice;
    state.deferredInstallPrompt = null;
    els.installBtn.classList.add("hidden");
  });

  // Service Worker Registration + Live OTA Auto-Update Sync
  if ("serviceWorker" in navigator) {
    window.addEventListener("load", () => {
      navigator.serviceWorker.register("/sw.js").then((registration) => {
        registration.addEventListener("updatefound", () => {
          const newWorker = registration.installing;
          if (!newWorker) return;
          newWorker.addEventListener("statechange", () => {
            if (newWorker.state === "installed" && navigator.serviceWorker.controller) {
              els.updateToast.classList.remove("hidden");
              els.updateReloadBtn.onclick = () => {
                newWorker.postMessage({ type: "SKIP_WAITING" });
                window.location.reload();
              };
            }
          });
        });
      }).catch(() => {});
    });
  }

  window.addEventListener("resize", updateViewportBadge);
  updateViewportBadge();
  renderFeed();
})();
