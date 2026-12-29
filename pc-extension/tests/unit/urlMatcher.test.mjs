import assert from "node:assert/strict";
import test from "node:test";
import { DEFAULT_SETTINGS } from "../../src/core/statsLogic.js";
import {
  REDIRECT_TARGETS,
  isInstagramDmUrl,
  matchBlockedUrl,
  parseTargetUrl,
} from "../../src/core/urlMatcher.js";

test("blocks YouTube Shorts URLs across hosts and query parameters", () => {
  const urls = [
    "https://www.youtube.com/shorts",
    "https://www.youtube.com/shorts/abc123",
    "https://m.youtube.com/shorts/XYZ_99?feature=share",
    "https://YOUTUBE.COM/SHORTS/upperCaseId",
  ];
  for (const url of urls) {
    const match = matchBlockedUrl(url, DEFAULT_SETTINGS);
    assert.ok(match, `Expected block for ${url}`);
    assert.equal(match.platform, "YOUTUBE_SHORTS");
    assert.equal(match.redirectUrl, REDIRECT_TARGETS.YOUTUBE_SHORTS);
  }
});

test("blocks Instagram Reels and Reel URLs across hosts", () => {
  const urls = [
    "https://www.instagram.com/reels",
    "https://www.instagram.com/reels/",
    "https://www.instagram.com/reels/C123456/",
    "https://m.instagram.com/reel/abcDEF/?igsh=123",
    "https://instagram.com/REEL/xyz",
  ];
  for (const url of urls) {
    const match = matchBlockedUrl(url, DEFAULT_SETTINGS);
    assert.ok(match, `Expected block for ${url}`);
    assert.equal(match.platform, "INSTAGRAM_REELS");
    assert.equal(match.redirectUrl, REDIRECT_TARGETS.INSTAGRAM_REELS);
  }
});

test("preserves regular YouTube videos, Instagram DMs, stories, posts, and spoofed hosts", () => {
  const allowed = [
    "https://www.youtube.com/",
    "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    "https://www.youtube.com/@SomeChannel/videos",
    "https://www.instagram.com/",
    "https://www.instagram.com/direct/inbox/",
    "https://www.instagram.com/direct/t/123456/",
    "https://www.instagram.com/stories/user/987654/",
    "https://www.instagram.com/p/C12345/",
    "https://evil.com/youtube.com/shorts/123",
    "https://notinstagram.com/reels/",
    "chrome://extensions/",
    "",
  ];
  for (const url of allowed) {
    assert.equal(parseTargetUrl(url), null, `Expected allow for ${url}`);
  }
  assert.equal(isInstagramDmUrl("https://www.instagram.com/direct/t/123/"), true);
  assert.equal(isInstagramDmUrl("https://www.instagram.com/reels/"), false);
});

test("respects master and per-platform toggles", () => {
  const yt = "https://www.youtube.com/shorts/1";
  const ig = "https://www.instagram.com/reel/1";

  assert.equal(matchBlockedUrl(yt, { ...DEFAULT_SETTINGS, isMasterEnabled: false }), null);
  assert.equal(matchBlockedUrl(ig, { ...DEFAULT_SETTINGS, isMasterEnabled: false }), null);

  assert.equal(matchBlockedUrl(yt, { ...DEFAULT_SETTINGS, blockYouTubeShorts: false }), null);
  assert.ok(matchBlockedUrl(ig, { ...DEFAULT_SETTINGS, blockYouTubeShorts: false }));

  assert.equal(matchBlockedUrl(ig, { ...DEFAULT_SETTINGS, blockInstagramReels: false }), null);
  assert.ok(matchBlockedUrl(yt, { ...DEFAULT_SETTINGS, blockInstagramReels: false }));
});
