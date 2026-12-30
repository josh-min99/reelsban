import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";
import { createBackgroundController } from "../../src/background.js";
import { parseTargetUrl } from "../../src/core/urlMatcher.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const EXT_ROOT = path.resolve(__dirname, "../..");

function createMockChrome() {
  const store = {};
  const tabUpdates = [];
  const badge = { text: "", color: "" };

  const makeEvent = () => {
    const listeners = [];
    return {
      listeners,
      addListener(fn) {
        listeners.push(fn);
      },
      async emit(...args) {
        for (const fn of listeners) {
          await fn(...args);
        }
      },
    };
  };

  return {
    store,
    tabUpdates,
    badge,
    storage: {
      local: {
        async get(keys) {
          const out = {};
          for (const k of keys) {
            if (k in store) out[k] = structuredClone(store[k]);
          }
          return out;
        },
        async set(values) {
          for (const [k, v] of Object.entries(values)) {
            store[k] = structuredClone(v);
          }
        },
      },
    },
    tabs: {
      onUpdated: makeEvent(),
      onRemoved: makeEvent(),
      async update(tabId, props) {
        tabUpdates.push({ tabId, ...props });
        return { id: tabId, ...props };
      },
    },
    webNavigation: {
      onBeforeNavigate: makeEvent(),
      onHistoryStateUpdated: makeEvent(),
    },
    action: {
      async setBadgeText({ text }) {
        badge.text = text;
      },
      async setBadgeBackgroundColor({ color }) {
        badge.color = color;
      },
    },
    runtime: {
      id: "test-ext-id",
      onInstalled: makeEvent(),
      onStartup: makeEvent(),
      onMessage: makeEvent(),
    },
  };
}

test("manifest.json is valid MV3 with existing assets, valid PNG icons, and valid JS syntax", () => {
  const manifestPath = path.join(EXT_ROOT, "manifest.json");
  const manifest = JSON.parse(fs.readFileSync(manifestPath, "utf8"));

  assert.equal(manifest.manifest_version, 3);
  assert.ok(manifest.permissions.includes("storage"));
  assert.ok(manifest.permissions.includes("tabs"));
  assert.ok(manifest.permissions.includes("webNavigation"));

  const referencedPaths = [
    manifest.background.service_worker,
    manifest.action.default_popup,
    ...Object.values(manifest.icons),
    ...Object.values(manifest.action.default_icon),
    ...manifest.content_scripts.flatMap((cs) => [...(cs.js || []), ...(cs.css || [])]),
  ];

  for (const relPath of referencedPaths) {
    const absPath = path.join(EXT_ROOT, relPath);
    assert.ok(fs.existsSync(absPath), `Missing manifest asset: ${relPath}`);
  }

  for (const iconPath of Object.values(manifest.icons)) {
    const buf = fs.readFileSync(path.join(EXT_ROOT, iconPath));
    assert.ok(buf.length > 24, `Icon too small: ${iconPath}`);
    assert.deepEqual([...buf.subarray(0, 4)], [0x89, 0x50, 0x4e, 0x47], `Invalid PNG: ${iconPath}`);
  }

  // Ensure content.js has no static ES module import/export (MV3 classic content script)
  const contentJs = fs.readFileSync(path.join(EXT_ROOT, "src/content.js"), "utf8");
  assert.doesNotMatch(contentJs, /^\s*(import|export)\s/m);

  // Syntax-check all JS source files
  const jsFiles = [
    "src/background.js",
    "src/content.js",
    "src/core/urlMatcher.js",
    "src/core/statsLogic.js",
    "src/core/cooldown.js",
    "src/core/domRules.js",
    "src/popup/popup.js",
  ];
  for (const rel of jsFiles) {
    execFileSync(process.execPath, ["--check", path.join(EXT_ROOT, rel)]);
  }
});

test("content.js URL matching stays consistent with core urlMatcher", () => {
  const contentSrc = fs.readFileSync(path.join(EXT_ROOT, "src/content.js"), "utf8");
  const fnMatch = contentSrc.match(/function parseTargetUrl\(rawUrl\) \{[\s\S]*?\n  \}/);
  assert.ok(fnMatch, "Could not extract parseTargetUrl from content.js");
  const contentParse = new Function(`return (${fnMatch[0]});`)();

  const samples = [
    "https://www.youtube.com/shorts/abc123",
    "https://m.youtube.com/shorts?feature=share",
    "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    "https://www.instagram.com/reels/",
    "https://www.instagram.com/reel/xyz/",
    "https://www.instagram.com/direct/inbox/",
    "https://www.instagram.com/stories/user/1/",
    "https://www.instagram.com/p/abc/",
    "https://evil.com/youtube.com/shorts/1",
  ];

  for (const url of samples) {
    const coreRes = parseTargetUrl(url);
    const contentRes = contentParse(url);
    assert.equal(Boolean(contentRes), Boolean(coreRes), `Mismatch on ${url}`);
    if (coreRes) {
      assert.equal(contentRes.platform, coreRes.platform);
      assert.equal(contentRes.redirectUrl, coreRes.redirectUrl);
    }
  }
});

test("background controller end-to-end redirect, dedupe, settings toggle, and reset", async () => {
  let now = new Date(2026, 11, 28, 10, 0, 0).getTime();
  const mockChrome = createMockChrome();
  const controller = createBackgroundController(mockChrome, () => now);
  await controller.initStorageDefaults();

  // 1. Navigate tab 1 to YouTube Shorts -> redirect + count 1 + badge "1"
  const r1 = await controller.handlePotentialNavigation(1, "https://www.youtube.com/shorts/abc123");
  assert.equal(r1.blocked, true);
  assert.equal(r1.redirected, true);
  assert.equal(r1.recorded, true);
  assert.deepEqual(mockChrome.tabUpdates, [{ tabId: 1, url: "https://www.youtube.com/" }]);
  assert.equal(mockChrome.badge.text, "1");

  // 2. Rapid duplicate events within 300ms (history update + content message) -> no double count
  now += 200;
  const rDup = await controller.handlePotentialNavigation(1, "https://www.youtube.com/shorts/abc123");
  assert.equal(rDup.recorded, false);
  const msgDup = await controller.handleMessage(
    { type: "RECORD_BLOCK", platform: "YOUTUBE_SHORTS", reason: "dup" },
    { tab: { id: 1 } },
  );
  assert.equal(msgDup.recorded, false);
  assert.equal(msgDup.stats.totalCount, 1);

  // 3. Regular video & Instagram DM -> 0 redirects, 0 stat increments
  const watchRes = await controller.handlePotentialNavigation(
    1,
    "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
  );
  const dmRes = await controller.handlePotentialNavigation(
    2,
    "https://www.instagram.com/direct/inbox/",
  );
  assert.equal(watchRes.blocked, false);
  assert.equal(dmRes.blocked, false);
  assert.equal(mockChrome.tabUpdates.length, 1);

  // 4. Instagram Reel -> redirect to home + total 2 + badge "2"
  now += 500;
  const igRes = await controller.handlePotentialNavigation(2, "https://www.instagram.com/reel/xyz/");
  assert.equal(igRes.blocked, true);
  assert.equal(igRes.recorded, true);
  assert.equal(mockChrome.tabUpdates.length, 2);
  assert.deepEqual(mockChrome.tabUpdates[1], { tabId: 2, url: "https://www.instagram.com/" });
  assert.equal(mockChrome.badge.text, "2");

  // 5. Disable Instagram blocking -> Reels allowed, YouTube Shorts still blocked
  await controller.handleMessage({
    type: "UPDATE_SETTINGS",
    patch: { blockInstagramReels: false },
  });
  now += 3000;
  const igAllowed = await controller.handlePotentialNavigation(2, "https://www.instagram.com/reel/after/");
  assert.equal(igAllowed.blocked, false);
  const ytStillBlocked = await controller.handlePotentialNavigation(
    1,
    "https://www.youtube.com/shorts/stillBlocked",
  );
  assert.equal(ytStillBlocked.blocked, true);
  assert.equal(mockChrome.badge.text, "3");

  // 6. Reset stats -> clears stats & badge, keeps settings
  const resetRes = await controller.handleMessage({ type: "RESET_STATS" });
  assert.equal(resetRes.stats.totalCount, 0);
  assert.equal(resetRes.settings.blockInstagramReels, false);
  assert.equal(mockChrome.badge.text, "");
});

test("background controller YouTube watch heartbeat dedupes cross-tab and enforces/resets daily limit", async () => {
  let now = new Date(2026, 11, 31, 9, 0, 0).getTime();
  const mockChrome = createMockChrome();
  const controller = createBackgroundController(mockChrome, () => now);
  await controller.initStorageDefaults();

  await controller.handleMessage({
    type: "UPDATE_SETTINGS",
    patch: { youtubeDailyLimitEnabled: true, youtubeDailyLimitMinutes: 5 },
  });

  // First heartbeat adds 5s (clamped if excessive)
  const h1 = await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 5 });
  assert.equal(h1.recorded, true);
  assert.equal(h1.usedSeconds, 5);
  assert.equal(h1.isLimitReached, false);

  // Second tab heartbeat within 4000ms must be deduped
  now += 1500;
  const hDup = await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 5 });
  assert.equal(hDup.recorded, false);
  assert.equal(hDup.usedSeconds, 5);

  // Excessive delta clamps to 15s
  now += 5000;
  const hClamp = await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 999 });
  assert.equal(hClamp.recorded, true);
  assert.equal(hClamp.usedSeconds, 20);

  // Accumulate up to 300s (5 minutes)
  for (let i = 0; i < 19; i += 1) {
    now += 5000;
    await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 15 });
  }
  now += 5000;
  const hFull = await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 0 });
  assert.equal(hFull.usedSeconds, 305);
  assert.equal(hFull.limitEnabled, true);
  assert.equal(hFull.isLimitReached, true);

  // Reset YouTube usage clears today's counter
  const reset = await controller.handleMessage({ type: "RESET_YOUTUBE_USAGE" });
  assert.equal(reset.stats.todayYouTubeUsedSeconds, 0);
  now += 5000;
  const afterReset = await controller.handleMessage({ type: "YOUTUBE_WATCH_HEARTBEAT", deltaSeconds: 0 });
  assert.equal(afterReset.isLimitReached, false);
});
