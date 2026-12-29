// ==UserScript==
// @name         릴스금지 (iOS Safari) — 쇼츠·릴스 차단
// @namespace    https://reelsban.local/
// @version      1.0.0
// @description  iPhone Safari에서 YouTube 쇼츠와 Instagram 릴스 UI를 숨기고 진입 시 홈/피드로 즉시 되돌립니다. DM·스토리·일반 영상은 그대로 사용 가능합니다.
// @author       ReelsBan
// @match        *://*.youtube.com/*
// @match        *://*.instagram.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==

(() => {
  "use strict";

  if (window.__REELSBAN_IOS_USERSCRIPT_LOADED__) return;
  window.__REELSBAN_IOS_USERSCRIPT_LOADED__ = true;

  const STYLE_ID = "reelsban-ios-style";
  const DAILY_STATS_KEY = "reelsban_ios_daily_stats";
  const LAST_BLOCK_KEY = "__reelsban_ios_last_block__";
  const TOAST_SESSION_KEY = "__reelsban_ios_pending_toast__";
  const DEDUPE_WINDOW_MS = 1500;

  const SHORTS_LABEL_REGEX = /^(shorts|쇼츠|ショート|短视频)$/i;
  const REELS_LABEL_REGEX = /^(reels|릴스|リール|reels tab|릴스 탭)$/i;

  const YOUTUBE_HOSTS = new Set(["youtube.com", "www.youtube.com", "m.youtube.com"]);
  const INSTAGRAM_HOSTS = new Set(["instagram.com", "www.instagram.com", "m.instagram.com"]);

  const INJECTED_CSS = `
/* Mobile & Desktop YouTube Shorts UI hiding */
html[data-reelsban-yt="on"] ytm-reel-shelf-renderer,
html[data-reelsban-yt="on"] ytm-shorts-lockup-view-model,
html[data-reelsban-yt="on"] ytm-shorts-lockup-view-model-v2,
html[data-reelsban-yt="on"] ytm-rich-section-renderer:has(ytm-reel-shelf-renderer),
html[data-reelsban-yt="on"] ytm-rich-section-renderer:has(ytm-shorts-lockup-view-model),
html[data-reelsban-yt="on"] ytm-rich-section-renderer:has(ytm-shorts-lockup-view-model-v2),
html[data-reelsban-yt="on"] ytm-rich-section-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytm-video-with-context-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytm-compact-video-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytm-pivot-bar-item-renderer:has(a[href="/shorts"]),
html[data-reelsban-yt="on"] ytm-pivot-bar-item-renderer:has(a[href^="/shorts?"]),
html[data-reelsban-yt="on"] ytm-pivot-bar-item-renderer .pivot-shorts,
html[data-reelsban-yt="on"] ytd-guide-entry-renderer:has(a[href="/shorts"]),
html[data-reelsban-yt="on"] ytd-guide-entry-renderer:has(a[href^="/shorts?"]),
html[data-reelsban-yt="on"] ytd-guide-entry-renderer:has(a[title="Shorts"]),
html[data-reelsban-yt="on"] ytd-guide-entry-renderer:has(a[title="쇼츠"]),
html[data-reelsban-yt="on"] ytd-mini-guide-entry-renderer:has(a[href="/shorts"]),
html[data-reelsban-yt="on"] ytd-mini-guide-entry-renderer:has(a[title="Shorts"]),
html[data-reelsban-yt="on"] ytd-mini-guide-entry-renderer:has(a[title="쇼츠"]),
html[data-reelsban-yt="on"] ytd-rich-shelf-renderer[is-shorts],
html[data-reelsban-yt="on"] ytd-reel-shelf-renderer,
html[data-reelsban-yt="on"] grid-shelf-view-model:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytd-rich-section-renderer:has(ytd-rich-shelf-renderer[is-shorts]),
html[data-reelsban-yt="on"] ytd-rich-section-renderer:has(ytd-reel-shelf-renderer),
html[data-reelsban-yt="on"] ytd-video-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytd-compact-video-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytd-grid-video-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] ytd-rich-item-renderer:has(a[href*="/shorts/"]),
html[data-reelsban-yt="on"] yt-tab-shape[tab-title="Shorts"],
html[data-reelsban-yt="on"] yt-tab-shape[tab-title="쇼츠"],
html[data-reelsban-yt="on"] [data-reelsban-hidden="true"] {
  display: none !important;
}

/* Instagram Reels nav/cards hiding (never hides /direct/ DMs or /stories/) */
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) a[href="/reels/"],
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) a[href="/reels"],
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) nav a[href^="/reels/"],
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) div:has(> a[href="/reels/"]),
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) div:has(> a[href="/reels"]),
html[data-reelsban-ig="on"]:not([data-reelsban-ig-safe="on"]) [data-reelsban-hidden="true"] {
  display: none !important;
}

.reelsban-ios-toast {
  position: fixed;
  left: 50%;
  bottom: calc(20px + env(safe-area-inset-bottom, 0px));
  transform: translate(-50%, 10px);
  z-index: 2147483647;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: calc(100vw - 32px);
  padding: 11px 16px;
  border-radius: 14px;
  background: rgba(15, 23, 42, 0.94);
  border: 1px solid rgba(16, 185, 129, 0.6);
  color: #f8fafc;
  font-family: -apple-system, BlinkMacSystemFont, "Apple SD Gothic Neo", sans-serif;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  box-shadow: 0 10px 28px rgba(0, 0, 0, 0.35);
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.reelsban-ios-toast.is-visible {
  opacity: 1;
  transform: translate(-50%, 0);
}

.reelsban-ios-toast-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #10b981;
  flex-shrink: 0;
}
`;

  let lastCheckedUrl = "";
  let tagScheduled = false;

  function safeParseUrl(rawUrl) {
    if (typeof rawUrl !== "string") return null;
    try {
      const parsed = new URL(rawUrl.trim());
      if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
      return parsed;
    } catch {
      return null;
    }
  }

  function isInstagramSafeContext(rawUrl) {
    const parsed = safeParseUrl(rawUrl);
    if (!parsed) return false;
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();
    if (!INSTAGRAM_HOSTS.has(host)) return false;
    return (
      path === "/direct" ||
      path.startsWith("/direct/") ||
      path === "/stories" ||
      path.startsWith("/stories/")
    );
  }

  function parseTargetUrl(rawUrl) {
    const parsed = safeParseUrl(rawUrl);
    if (!parsed) return null;
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();

    if (YOUTUBE_HOSTS.has(host)) {
      if (path === "/shorts" || path.startsWith("/shorts/")) {
        return {
          platform: "YOUTUBE_SHORTS",
          featureName: "쇼츠",
          redirectUrl: `${parsed.protocol}//${host}/`,
        };
      }
      return null;
    }

    if (INSTAGRAM_HOSTS.has(host)) {
      if (
        path === "/reels" ||
        path.startsWith("/reels/") ||
        path === "/reel" ||
        path.startsWith("/reel/")
      ) {
        return {
          platform: "INSTAGRAM_REELS",
          featureName: "릴스",
          redirectUrl: `${parsed.protocol}//${host}/`,
        };
      }
      return null;
    }

    return null;
  }

  function todayIso() {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, "0");
    const d = String(now.getDate()).padStart(2, "0");
    return `${y}-${m}-${d}`;
  }

  function recordDailyDefense(platform) {
    const nowMs = Date.now();
    const dateKey = todayIso();
    try {
      const lastRaw = window.sessionStorage?.getItem(LAST_BLOCK_KEY);
      if (lastRaw) {
        const last = JSON.parse(lastRaw);
        if (last.platform === platform && nowMs - (last.ts || 0) < DEDUPE_WINDOW_MS) {
          return last.todayTotalCount || 0;
        }
      }
    } catch {
      // Ignore storage access restrictions
    }

    let todayTotal = 1;
    try {
      const raw = window.localStorage?.getItem(DAILY_STATS_KEY);
      const stats = raw ? JSON.parse(raw) : {};
      const entry =
        stats && typeof stats[dateKey] === "object" && stats[dateKey]
          ? stats[dateKey]
          : { youtube: 0, instagram: 0 };

      if (platform === "YOUTUBE_SHORTS") {
        entry.youtube = (Number(entry.youtube) || 0) + 1;
      } else {
        entry.instagram = (Number(entry.instagram) || 0) + 1;
      }
      stats[dateKey] = entry;

      // Retain latest 30 days
      const keys = Object.keys(stats).sort().reverse().slice(0, 30);
      const trimmed = {};
      for (const key of keys) {
        trimmed[key] = stats[key];
      }
      window.localStorage?.setItem(DAILY_STATS_KEY, JSON.stringify(trimmed));
      todayTotal = (Number(entry.youtube) || 0) + (Number(entry.instagram) || 0);
    } catch {
      // Ignore storage access restrictions
    }

    try {
      window.sessionStorage?.setItem(
        LAST_BLOCK_KEY,
        JSON.stringify({ platform, ts: nowMs, todayTotalCount: todayTotal }),
      );
      window.sessionStorage?.setItem(
        TOAST_SESSION_KEY,
        JSON.stringify({
          platform,
          featureName: platform === "YOUTUBE_SHORTS" ? "쇼츠" : "릴스",
          todayTotalCount: todayTotal,
          ts: nowMs,
        }),
      );
    } catch {
      // Ignore storage access restrictions
    }
    return todayTotal;
  }

  function ensureStyleInjected() {
    if (document.getElementById(STYLE_ID)) return;
    const parent = document.head || document.documentElement;
    if (!parent) return;
    const style = document.createElement("style");
    style.id = STYLE_ID;
    style.textContent = INJECTED_CSS;
    parent.appendChild(style);
  }

  function applyRootAttributes() {
    const root = document.documentElement;
    if (!root) return;
    const host = (window.location.hostname || "").toLowerCase();

    if (YOUTUBE_HOSTS.has(host)) {
      root.setAttribute("data-reelsban-yt", "on");
    } else {
      root.removeAttribute("data-reelsban-yt");
    }

    if (INSTAGRAM_HOSTS.has(host)) {
      root.setAttribute("data-reelsban-ig", "on");
      if (isInstagramSafeContext(window.location.href)) {
        root.setAttribute("data-reelsban-ig-safe", "on");
      } else {
        root.removeAttribute("data-reelsban-ig-safe");
      }
    } else {
      root.removeAttribute("data-reelsban-ig");
      root.removeAttribute("data-reelsban-ig-safe");
    }
  }

  function getElementLabel(el) {
    const aria = el.getAttribute?.("aria-label") || "";
    const text = el.textContent || "";
    return (aria || text).trim().replace(/\s+/g, " ");
  }

  function tagDynamicShortElements() {
    tagScheduled = false;
    const host = (window.location.hostname || "").toLowerCase();

    if (YOUTUBE_HOSTS.has(host)) {
      document
        .querySelectorAll("ytm-pivot-bar-item-renderer, ytm-reel-shelf-renderer, ytd-reel-shelf-renderer, ytd-rich-shelf-renderer")
        .forEach((el) => {
          if (el.getAttribute("data-reelsban-hidden") === "true") return;
          const tag = (el.tagName || "").toLowerCase();

          if (tag === "ytm-pivot-bar-item-renderer") {
            const label = getElementLabel(el);
            const hasShortsHref = Boolean(el.querySelector?.('a[href*="/shorts"]'));
            if (SHORTS_LABEL_REGEX.test(label) || hasShortsHref) {
              el.setAttribute("data-reelsban-hidden", "true");
            }
            return;
          }

          if (tag === "ytm-reel-shelf-renderer" || tag === "ytd-reel-shelf-renderer") {
            el.setAttribute("data-reelsban-hidden", "true");
            return;
          }

          const hasShortsAttr = el.hasAttribute?.("is-shorts");
          const hasShortsLink = Boolean(el.querySelector?.('a[href*="/shorts/"]'));
          const heading = el.querySelector?.("#title")?.textContent?.trim()?.toLowerCase() || "";
          if (hasShortsAttr || hasShortsLink || SHORTS_LABEL_REGEX.test(heading)) {
            el.setAttribute("data-reelsban-hidden", "true");
          }
        });
    }

    if (INSTAGRAM_HOSTS.has(host) && !isInstagramSafeContext(window.location.href)) {
      document
        .querySelectorAll('a[href="/reels/"], a[href="/reels"], a[href^="/reels/"], button[aria-label], a[aria-label]')
        .forEach((el) => {
          if (el.getAttribute("data-reelsban-hidden") === "true") return;
          if (el.closest?.('[role="dialog"]')) return;
          const href = (el.getAttribute?.("href") || "").toLowerCase();
          const aria = (el.getAttribute?.("aria-label") || "").trim();
          const isReelsHref = href === "/reels" || href === "/reels/" || href.startsWith("/reels/");
          const isReelsAria = REELS_LABEL_REGEX.test(aria);
          if (!isReelsHref && !isReelsAria) return;

          const container = el.closest?.("div");
          if (container && container.querySelectorAll?.("a").length === 1 && !container.closest?.('[role="dialog"]')) {
            container.setAttribute("data-reelsban-hidden", "true");
          } else {
            el.setAttribute("data-reelsban-hidden", "true");
          }
        });
    }
  }

  function scheduleTagScan() {
    if (tagScheduled) return;
    tagScheduled = true;
    const raf = typeof window.requestAnimationFrame === "function"
      ? window.requestAnimationFrame.bind(window)
      : (cb) => window.setTimeout(cb, 16);
    raf(tagDynamicShortElements);
  }

  function showToast(message) {
    if (!document.body) return;
    const existing = document.querySelector?.(".reelsban-ios-toast");
    existing?.remove?.();

    const toast = document.createElement("div");
    toast.className = "reelsban-ios-toast";
    const dot = document.createElement("span");
    dot.className = "reelsban-ios-toast-dot";
    const label = document.createElement("span");
    label.textContent = message;
    toast.appendChild(dot);
    toast.appendChild(label);
    document.body.appendChild(toast);

    const raf = typeof window.requestAnimationFrame === "function"
      ? window.requestAnimationFrame.bind(window)
      : (cb) => window.setTimeout(cb, 16);
    raf(() => toast.classList.add("is-visible"));

    window.setTimeout(() => {
      toast.classList.remove("is-visible");
      window.setTimeout(() => toast.remove?.(), 240);
    }, 2600);
  }

  function flushPendingToast() {
    try {
      const raw = window.sessionStorage?.getItem(TOAST_SESSION_KEY);
      if (!raw) return;
      window.sessionStorage.removeItem(TOAST_SESSION_KEY);
      const payload = JSON.parse(raw);
      if (Date.now() - (payload.ts || 0) > 10000) return;
      const msg = payload.todayTotalCount
        ? `${payload.featureName} 차단됨 · 오늘 ${payload.todayTotalCount}번째 방어`
        : `${payload.featureName} 차단됨`;
      if (document.body) {
        showToast(msg);
      } else {
        window.addEventListener("DOMContentLoaded", () => showToast(msg), { once: true });
      }
    } catch {
      // Ignore storage access restrictions
    }
  }

  function checkCurrentUrl(force = false) {
    const href = window.location.href;
    if (!force && href === lastCheckedUrl) return false;
    lastCheckedUrl = href;

    ensureStyleInjected();
    applyRootAttributes();

    const match = parseTargetUrl(href);
    if (!match) {
      flushPendingToast();
      scheduleTagScan();
      return false;
    }

    recordDailyDefense(match.platform);
    window.location.replace(match.redirectUrl);
    return true;
  }

  function hookHistoryNavigation() {
    const hist = window.history;
    if (!hist) return;

    for (const method of ["pushState", "replaceState"]) {
      const original = hist[method];
      if (typeof original !== "function") continue;
      hist[method] = function reelsBanHistoryWrapper(...args) {
        const result = original.apply(this, args);
        checkCurrentUrl(true);
        return result;
      };
    }
  }

  function start() {
    ensureStyleInjected();
    applyRootAttributes();
    const redirected = checkCurrentUrl(true);
    if (redirected) return;

    hookHistoryNavigation();
    const onUrlChange = () => checkCurrentUrl(true);
    window.addEventListener("popstate", onUrlChange);
    window.addEventListener("hashchange", onUrlChange);
    window.addEventListener("yt-navigate-start", onUrlChange);
    window.addEventListener("yt-navigate-finish", () => {
      checkCurrentUrl(true);
      scheduleTagScan();
    });

    if (document.documentElement && typeof MutationObserver !== "undefined") {
      const observer = new MutationObserver(() => {
        if (window.location.href !== lastCheckedUrl) {
          checkCurrentUrl(true);
        } else {
          scheduleTagScan();
        }
      });
      observer.observe(document.documentElement, { childList: true, subtree: true });
    }
  }

  start();
})();
