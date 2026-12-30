/**
 * Pure URL classifier for YouTube Shorts and Instagram Reels.
 * Preserves regular YouTube videos, channels, Instagram DMs, stories, posts, and profiles.
 */

const YOUTUBE_HOSTS = new Set([
  "youtube.com",
  "www.youtube.com",
  "m.youtube.com",
]);

const INSTAGRAM_HOSTS = new Set([
  "instagram.com",
  "www.instagram.com",
  "m.instagram.com",
]);

export const REDIRECT_TARGETS = Object.freeze({
  YOUTUBE_SHORTS: "https://www.youtube.com/",
  INSTAGRAM_REELS: "https://www.instagram.com/",
});

export function parseTargetUrl(rawUrl) {
  if (typeof rawUrl !== "string") return null;
  const trimmed = rawUrl.trim();
  if (!trimmed) return null;

  let parsed;
  try {
    parsed = new URL(trimmed);
  } catch {
    return null;
  }

  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
    return null;
  }

  const host = parsed.hostname.toLowerCase();
  const path = parsed.pathname.toLowerCase();

  if (YOUTUBE_HOSTS.has(host)) {
    if (path === "/shorts" || path.startsWith("/shorts/")) {
      return {
        platform: "YOUTUBE_SHORTS",
        displayName: "YouTube",
        featureName: "쇼츠",
        redirectUrl: REDIRECT_TARGETS.YOUTUBE_SHORTS,
        reason: "YouTube 쇼츠 페이지 감지",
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
        displayName: "Instagram",
        featureName: "릴스",
        redirectUrl: REDIRECT_TARGETS.INSTAGRAM_REELS,
        reason: "Instagram 릴스 페이지 감지",
      };
    }
    return null;
  }

  return null;
}

export function isYouTubeUrl(rawUrl) {
  if (typeof rawUrl !== "string") return false;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return false;
    return YOUTUBE_HOSTS.has(parsed.hostname.toLowerCase());
  } catch {
    return false;
  }
}

export function isInstagramDmUrl(rawUrl) {
  if (typeof rawUrl !== "string") return false;
  try {
    const parsed = new URL(rawUrl.trim());
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname.toLowerCase();
    return INSTAGRAM_HOSTS.has(host) && (path === "/direct" || path.startsWith("/direct/"));
  } catch {
    return false;
  }
}

export function matchBlockedUrl(rawUrl, settings) {
  if (!settings?.isMasterEnabled) return null;
  const match = parseTargetUrl(rawUrl);
  if (!match) return null;

  if (match.platform === "YOUTUBE_SHORTS" && !settings.blockYouTubeShorts) {
    return null;
  }
  if (match.platform === "INSTAGRAM_REELS" && !settings.blockInstagramReels) {
    return null;
  }
  return match;
}
