/**
 * Classic MV3 content script (no ES module imports) loaded at document_start.
 * Applies zero-flicker UI hiding attributes, handles instant SPA/direct redirects,
 * and shows a brief non-intrusive toast after redirecting to Home/Feed.
 */
(() => {
  const SETTINGS_KEY = "reelsban_settings";
  const TOAST_SESSION_KEY = "__reelsban_pending_toast__";

  const DEFAULT_SETTINGS = {
    isMasterEnabled: true,
    blockYouTubeShorts: true,
    blockInstagramReels: true,
    hideFeedUi: true,
    showToastFeedback: true,
    minutesSavedPerBlock: 10,
  };

  let currentSettings = { ...DEFAULT_SETTINGS };
  let lastCheckedUrl = "";
  let observer = null;
  let tagRafPending = false;

  function parseTargetUrl(rawUrl) {
    if (typeof rawUrl !== "string") return null;
    let parsed;
    try {
      parsed = new URL(rawUrl.trim());
    } catch {
      return null;
    }
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
      return null;
    }
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();

    if (host === "youtube.com" || host === "www.youtube.com" || host === "m.youtube.com") {
      if (path === "/shorts" || path.startsWith("/shorts/")) {
        return {
          platform: "YOUTUBE_SHORTS",
          featureName: "쇼츠",
          redirectUrl: "https://www.youtube.com/",
          reason: "YouTube 쇼츠 페이지 감지",
        };
      }
      return null;
    }

    if (host === "instagram.com" || host === "www.instagram.com" || host === "m.instagram.com") {
      if (
        path === "/reels" ||
        path.startsWith("/reels/") ||
        path === "/reel" ||
        path.startsWith("/reel/")
      ) {
        return {
          platform: "INSTAGRAM_REELS",
          featureName: "릴스",
          redirectUrl: "https://www.instagram.com/",
          reason: "Instagram 릴스 페이지 감지",
        };
      }
      return null;
    }
    return null;
  }

  function isInstagramDmPage(rawUrl) {
    try {
      const parsed = new URL(rawUrl);
      const host = parsed.hostname.toLowerCase();
      const path = parsed.pathname.toLowerCase();
      return (
        (host === "instagram.com" || host === "www.instagram.com" || host === "m.instagram.com") &&
        (path === "/direct" || path.startsWith("/direct/"))
      );
    } catch {
      return false;
    }
  }

  function applyDomAttributes() {
    const root = document.documentElement;
    if (!root) return;

    const host = window.location.hostname.toLowerCase();
    const isYouTube =
      host === "youtube.com" || host === "www.youtube.com" || host === "m.youtube.com";
    const isInstagram =
      host === "instagram.com" || host === "www.instagram.com" || host === "m.instagram.com";

    const hideYt =
      isYouTube &&
      currentSettings.isMasterEnabled &&
      currentSettings.blockYouTubeShorts &&
      currentSettings.hideFeedUi;
    const hideIg =
      isInstagram &&
      currentSettings.isMasterEnabled &&
      currentSettings.blockInstagramReels &&
      currentSettings.hideFeedUi;
    const isDm = isInstagram && isInstagramDmPage(window.location.href);

    if (hideYt) {
      root.setAttribute("data-reelsban-yt", "on");
    } else {
      root.removeAttribute("data-reelsban-yt");
    }

    if (hideIg) {
      root.setAttribute("data-reelsban-ig", "on");
    } else {
      root.removeAttribute("data-reelsban-ig");
    }

    if (isDm) {
      root.setAttribute("data-reelsban-ig-dm", "on");
    } else {
      root.removeAttribute("data-reelsban-ig-dm");
    }

    if (!hideYt && !hideIg) {
      clearDynamicTags();
    }
  }

  function clearDynamicTags() {
    document.querySelectorAll('[data-reelsban-hidden="true"]').forEach((el) => {
      el.removeAttribute("data-reelsban-hidden");
    });
  }

  function tagDynamicShortElements() {
    tagRafPending = false;
    if (!currentSettings.isMasterEnabled || !currentSettings.hideFeedUi) return;

    const host = window.location.hostname.toLowerCase();
    const isYouTube =
      host === "youtube.com" || host === "www.youtube.com" || host === "m.youtube.com";
    const isInstagram =
      host === "instagram.com" || host === "www.instagram.com" || host === "m.instagram.com";

    if (isYouTube && currentSettings.blockYouTubeShorts) {
      document.querySelectorAll("ytd-rich-shelf-renderer, ytd-reel-shelf-renderer").forEach((shelf) => {
        if (shelf.getAttribute("data-reelsban-hidden") === "true") return;
        const hasShortsAttr = shelf.hasAttribute("is-shorts");
        const hasShortsLink = Boolean(shelf.querySelector('a[href*="/shorts/"]'));
        const heading = shelf.querySelector("#title")?.textContent?.trim()?.toLowerCase() || "";
        if (hasShortsAttr || hasShortsLink || heading === "shorts" || heading === "쇼츠") {
          shelf.setAttribute("data-reelsban-hidden", "true");
        }
      });
    }

    if (
      isInstagram &&
      currentSettings.blockInstagramReels &&
      !isInstagramDmPage(window.location.href)
    ) {
      document.querySelectorAll('a[href="/reels/"], a[href="/reels"]').forEach((link) => {
        if (link.closest('[role="dialog"]')) return;
        const navContainer = link.closest("div");
        if (navContainer && navContainer.querySelectorAll("a").length === 1) {
          navContainer.setAttribute("data-reelsban-hidden", "true");
        } else {
          link.setAttribute("data-reelsban-hidden", "true");
        }
      });
    }
  }

  function scheduleTagScan() {
    if (tagRafPending) return;
    tagRafPending = true;
    window.requestAnimationFrame(tagDynamicShortElements);
  }

  function showToast(text) {
    if (!currentSettings.showToastFeedback || !document.body) return;
    const existing = document.querySelector(".reelsban-toast");
    if (existing) existing.remove();

    const toast = document.createElement("div");
    toast.className = "reelsban-toast";
    const dot = document.createElement("span");
    dot.className = "reelsban-toast-dot";
    const label = document.createElement("span");
    label.textContent = text;
    toast.appendChild(dot);
    toast.appendChild(label);
    document.body.appendChild(toast);

    window.requestAnimationFrame(() => {
      toast.classList.add("is-visible");
    });

    window.setTimeout(() => {
      toast.classList.remove("is-visible");
      window.setTimeout(() => toast.remove(), 250);
    }, 2600);
  }

  function flushPendingToast() {
    try {
      const raw = window.sessionStorage.getItem(TOAST_SESSION_KEY);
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
      // Ignore storage errors on restricted pages
    }
  }

  function checkCurrentUrlAndRedirect() {
    const href = window.location.href;
    if (href === lastCheckedUrl) return;
    lastCheckedUrl = href;

    applyDomAttributes();
    if (!currentSettings.isMasterEnabled) return;

    const match = parseTargetUrl(href);
    if (!match) return;
    if (match.platform === "YOUTUBE_SHORTS" && !currentSettings.blockYouTubeShorts) return;
    if (match.platform === "INSTAGRAM_REELS" && !currentSettings.blockInstagramReels) return;

    const saveToastFlag = (todayTotalCount) => {
      if (!currentSettings.showToastFeedback) return;
      try {
        window.sessionStorage.setItem(
          TOAST_SESSION_KEY,
          JSON.stringify({
            featureName: match.featureName,
            todayTotalCount: todayTotalCount || null,
            ts: Date.now(),
          }),
        );
      } catch {
        // Ignore sessionStorage errors
      }
    };

    saveToastFlag(null);

    let redirected = false;
    const redirectNow = () => {
      if (redirected) return;
      redirected = true;
      window.location.replace(match.redirectUrl);
    };

    // Notify background worker for deduped stat recording & badge update, then redirect immediately.
    try {
      chrome.runtime.sendMessage(
        {
          type: "RECORD_BLOCK",
          platform: match.platform,
          url: href,
          reason: match.reason,
        },
        (response) => {
          if (response?.todayTotalCount) {
            saveToastFlag(response.todayTotalCount);
          }
          redirectNow();
        },
      );
      window.setTimeout(redirectNow, 80);
    } catch {
      redirectNow();
    }
  }

  function loadSettingsAndStart() {
    // Apply default hiding immediately at document_start to avoid flicker.
    applyDomAttributes();
    checkCurrentUrlAndRedirect();

    try {
      chrome.storage.local.get([SETTINGS_KEY], (result) => {
        if (result && result[SETTINGS_KEY] && typeof result[SETTINGS_KEY] === "object") {
          currentSettings = { ...DEFAULT_SETTINGS, ...result[SETTINGS_KEY] };
        }
        lastCheckedUrl = "";
        applyDomAttributes();
        checkCurrentUrlAndRedirect();
        scheduleTagScan();
        flushPendingToast();
      });

      chrome.storage.onChanged.addListener((changes, areaName) => {
        if (areaName !== "local" || !changes[SETTINGS_KEY]) return;
        const next = changes[SETTINGS_KEY].newValue;
        currentSettings = { ...DEFAULT_SETTINGS, ...(next || {}) };
        lastCheckedUrl = "";
        applyDomAttributes();
        checkCurrentUrlAndRedirect();
        scheduleTagScan();
      });
    } catch {
      // Ignore missing chrome API in isolated checks
    }

    const onUrlEvent = () => checkCurrentUrlAndRedirect();
    window.addEventListener("popstate", onUrlEvent);
    window.addEventListener("yt-navigate-start", onUrlEvent);
    window.addEventListener("yt-navigate-finish", () => {
      onUrlEvent();
      scheduleTagScan();
    });

    if (document.documentElement && typeof MutationObserver !== "undefined") {
      observer = new MutationObserver(() => {
        if (window.location.href !== lastCheckedUrl) {
          checkCurrentUrlAndRedirect();
        }
        scheduleTagScan();
      });
      observer.observe(document.documentElement, {
        childList: true,
        subtree: true,
      });
    }
  }

  loadSettingsAndStart();
})();
