/**
 * Shared DOM selector documentation/constants for YouTube Shorts and Instagram Reels UI hiding.
 */

export const YOUTUBE_SHORTS_SELECTORS = Object.freeze([
  'ytd-guide-entry-renderer:has(a[href="/shorts"])',
  'ytd-guide-entry-renderer:has(a[title="Shorts"])',
  'ytd-guide-entry-renderer:has(a[title="쇼츠"])',
  'ytd-mini-guide-entry-renderer:has(a[href="/shorts"])',
  'ytd-mini-guide-entry-renderer:has(a[title="Shorts"])',
  'ytd-mini-guide-entry-renderer:has(a[title="쇼츠"])',
  "ytd-rich-shelf-renderer[is-shorts]",
  "ytd-reel-shelf-renderer",
  'grid-shelf-view-model:has(a[href*="/shorts/"])',
  "ytd-rich-section-renderer:has(ytd-rich-shelf-renderer[is-shorts])",
  'ytd-rich-section-renderer:has(a[href*="/shorts/"])',
  'ytd-video-renderer:has(a[href*="/shorts/"])',
  'ytd-compact-video-renderer:has(a[href*="/shorts/"])',
  'ytd-grid-video-renderer:has(a[href*="/shorts/"])',
  'ytd-rich-item-renderer:has(a[href*="/shorts/"])',
  'yt-tab-shape[tab-title="Shorts"]',
  'yt-tab-shape[tab-title="쇼츠"]',
]);

export const INSTAGRAM_REELS_SELECTORS = Object.freeze([
  'a[href="/reels/"]',
  'a[href="/reels"]',
  'a[href^="/reels/"]',
]);
