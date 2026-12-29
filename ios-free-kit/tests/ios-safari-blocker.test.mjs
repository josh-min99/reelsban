import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import vm from "node:vm";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, "..", "..");
const USERSCRIPT_PATH = path.join(ROOT, "ios-free-kit", "reelsban-ios-safari.user.js");
const SAFARI_RES = path.join(ROOT, "ios", "ReelsBanSafariExtension", "Resources");

function createMockElement(tagName, { attrs = {}, textContent = "", parent = null, children = [] } = {}) {
  const attrMap = new Map(Object.entries(attrs));
  const classSet = new Set();
  const el = {
    tagName: tagName.toUpperCase(),
    textContent,
    parent,
    children: [...children],
    style: {},
    className: "",
    classList: {
      add: (...names) => names.forEach((n) => classSet.add(n)),
      remove: (...names) => names.forEach((n) => classSet.delete(n)),
      contains: (n) => classSet.has(n),
    },
    getAttribute: (name) => (attrMap.has(name) ? attrMap.get(name) : null),
    setAttribute: (name, value) => attrMap.set(name, String(value)),
    removeAttribute: (name) => attrMap.delete(name),
    hasAttribute: (name) => attrMap.has(name),
    appendChild: (child) => {
      child.parent = el;
      el.children.push(child);
      if (child.id) el._registerById?.(child.id, child);
      return child;
    },
    remove: () => {
      if (el.parent) {
        el.parent.children = el.parent.children.filter((c) => c !== el);
      }
    },
    querySelector: (selector) => {
      if (selector === 'a[href*="/shorts/"]' || selector === 'a[href*="/shorts"]') {
        return el.children.find(
          (c) => c.tagName === "A" && (c.getAttribute("href") || "").includes("/shorts"),
        ) ?? null;
      }
      if (selector === "#title") {
        return el.children.find((c) => c.getAttribute("id") === "title") ?? null;
      }
      return null;
    },
    querySelectorAll: (selector) => {
      if (selector === "a") {
        return el.children.filter((c) => c.tagName === "A");
      }
      return [];
    },
    closest: (selector) => {
      let cur = el;
      while (cur) {
        if (selector === '[role="dialog"]' && cur.getAttribute("role") === "dialog") return cur;
        if (selector === "div" && cur.tagName === "DIV") return cur;
        cur = cur.parent;
      }
      return null;
    },
  };
  return el;
}

function createHarness({ url, nodes = [], extApi = null }) {
  let currentUrl = new URL(url);
  const redirects = [];
  const listeners = new Map();
  const storageMap = new Map();
  const sessionMap = new Map();
  const byId = new Map();

  const htmlEl = createMockElement("html");
  const headEl = createMockElement("head");
  const bodyEl = createMockElement("body");
  headEl._registerById = (id, node) => byId.set(id, node);
  htmlEl.appendChild(headEl);
  htmlEl.appendChild(bodyEl);

  const storageObj = (map) => ({
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k),
  });

  const document = {
    documentElement: htmlEl,
    head: headEl,
    body: bodyEl,
    getElementById: (id) => byId.get(id) ?? null,
    createElement: (tag) => {
      const created = createMockElement(tag);
      Object.defineProperty(created, "id", {
        get: () => created.getAttribute("id") || "",
        set: (v) => {
          created.setAttribute("id", v);
          byId.set(v, created);
        },
      });
      return created;
    },
    querySelector: () => null,
    querySelectorAll: (selector) => {
      const parts = selector.split(",").map((s) => s.trim());
      return nodes.filter((node) => {
        for (const p of parts) {
          const tag = node.tagName.toLowerCase();
          if (p === tag) return true;
          if (p === 'a[href="/reels/"]' && tag === "a" && node.getAttribute("href") === "/reels/") return true;
          if (p === 'a[href="/reels"]' && tag === "a" && node.getAttribute("href") === "/reels") return true;
          if (p === 'a[href^="/reels/"]' && tag === "a" && (node.getAttribute("href") || "").startsWith("/reels/")) return true;
          if (p === "a[aria-label]" && tag === "a" && node.hasAttribute("aria-label")) return true;
          if (p === "button[aria-label]" && tag === "button" && node.hasAttribute("aria-label")) return true;
          if (p === '[data-reelsban-hidden="true"]' && node.getAttribute("data-reelsban-hidden") === "true") return true;
        }
        return false;
      });
    },
  };

  const windowObj = {
    URL,
    document,
    location: {
      get href() { return currentUrl.href; },
      get hostname() { return currentUrl.hostname; },
      get pathname() { return currentUrl.pathname; },
      replace: (next) => {
        redirects.push(next);
        currentUrl = new URL(next);
      },
    },
    history: {
      pushState: (_state, _title, nextUrl) => {
        if (nextUrl) currentUrl = new URL(nextUrl, currentUrl);
      },
      replaceState: (_state, _title, nextUrl) => {
        if (nextUrl) currentUrl = new URL(nextUrl, currentUrl);
      },
    },
    localStorage: storageObj(storageMap),
    sessionStorage: storageObj(sessionMap),
    requestAnimationFrame: (cb) => cb(),
    setTimeout: (cb) => {
      cb();
      return 1;
    },
    addEventListener: (event, cb) => {
      const list = listeners.get(event) ?? [];
      list.push(cb);
      listeners.set(event, list);
    },
    dispatchEvent: (eventName) => {
      for (const cb of listeners.get(eventName) ?? []) cb();
    },
  };

  const context = vm.createContext({
    window: windowObj,
    globalThis: windowObj,
    document,
    URL,
    Date,
    JSON,
    Math,
    Number,
    String,
    Set,
    Map,
    Array,
    Object,
    RegExp,
    MutationObserver: class {
      observe() {}
      disconnect() {}
    },
    ...(extApi ? { browser: extApi } : {}),
  });
  if (extApi) windowObj.browser = extApi;

  return { windowObj, document, htmlEl, headEl, redirects, storageMap, sessionMap, context };
}

function runScript(scriptPath, harness) {
  const code = fs.readFileSync(scriptPath, "utf8");
  vm.runInContext(code, harness.context, { filename: scriptPath });
}

test("userscript metadata header is valid and matches YouTube & Instagram", () => {
  const code = fs.readFileSync(USERSCRIPT_PATH, "utf8");
  assert.match(code, /\/\/ ==UserScript==/);
  assert.match(code, /\/\/ @match\s+\*:\/\/\*\.youtube\.com\/\*/);
  assert.match(code, /\/\/ @match\s+\*:\/\/\*\.instagram\.com\/\*/);
  assert.match(code, /\/\/ @run-at\s+document-start/);
  assert.match(code, /\/\/ @grant\s+none/);
  assert.match(code, /env\(safe-area-inset-bottom/);
});

test("userscript redirects mobile & desktop Shorts/Reels preserving host and skips watch/DM/stories", () => {
  const cases = [
    { url: "https://m.youtube.com/shorts/abc123", expected: "https://m.youtube.com/" },
    { url: "https://www.youtube.com/shorts/xyz789", expected: "https://www.youtube.com/" },
    { url: "https://www.instagram.com/reels/r1/", expected: "https://www.instagram.com/" },
    { url: "https://m.instagram.com/reel/r2/", expected: "https://m.instagram.com/" },
  ];

  for (const tc of cases) {
    const h = createHarness({ url: tc.url });
    runScript(USERSCRIPT_PATH, h);
    assert.deepEqual(h.redirects, [tc.expected], `Failed for ${tc.url}`);
    assert.ok(h.storageMap.has("reelsban_ios_daily_stats"));
    assert.ok(h.sessionMap.has("__reelsban_ios_pending_toast__"));
  }

  for (const safeUrl of [
    "https://m.youtube.com/watch?v=12345",
    "https://www.instagram.com/direct/inbox/",
    "https://www.instagram.com/stories/user/123/",
  ]) {
    const h = createHarness({ url: safeUrl });
    runScript(USERSCRIPT_PATH, h);
    assert.deepEqual(h.redirects, [], `Should NOT redirect ${safeUrl}`);
  }
});

test("userscript intercepts history.pushState SPA navigation and tags mobile Shorts/Reels DOM safely", () => {
  const shortsTab = createMockElement("ytm-pivot-bar-item-renderer", { attrs: { "aria-label": "쇼츠" } });
  const homeTab = createMockElement("ytm-pivot-bar-item-renderer", { attrs: { "aria-label": "홈" } });
  const reelShelf = createMockElement("ytm-reel-shelf-renderer");

  const yt = createHarness({
    url: "https://m.youtube.com/",
    nodes: [shortsTab, homeTab, reelShelf],
  });
  runScript(USERSCRIPT_PATH, yt);
  assert.equal(shortsTab.getAttribute("data-reelsban-hidden"), "true");
  assert.equal(reelShelf.getAttribute("data-reelsban-hidden"), "true");
  assert.equal(homeTab.getAttribute("data-reelsban-hidden"), null);
  assert.ok(yt.document.getElementById("reelsban-ios-style"));

  yt.windowObj.history.pushState({}, "", "/shorts/spa1");
  assert.deepEqual(yt.redirects, ["https://m.youtube.com/"]);

  // Instagram DM page must NOT hide DM reels links
  const dmReelsLink = createMockElement("a", { attrs: { href: "/reels/" } });
  const igDm = createHarness({
    url: "https://www.instagram.com/direct/t/999/",
    nodes: [dmReelsLink],
  });
  runScript(USERSCRIPT_PATH, igDm);
  assert.equal(igDm.htmlEl.getAttribute("data-reelsban-ig-safe"), "on");
  assert.equal(dmReelsLink.getAttribute("data-reelsban-hidden"), null);

  // Instagram Home MUST hide reels nav link and intercept SPA pushState
  const homeReelsLink = createMockElement("a", { attrs: { href: "/reels/" } });
  const igHome = createHarness({
    url: "https://www.instagram.com/",
    nodes: [homeReelsLink],
  });
  runScript(USERSCRIPT_PATH, igHome);
  assert.equal(homeReelsLink.getAttribute("data-reelsban-hidden"), "true");
  igHome.windowObj.history.pushState({}, "", "/reels/spa2/");
  assert.deepEqual(igHome.redirects, ["https://www.instagram.com/"]);
});

test("Safari Web Extension manifest, content script, and background worker bridge work cleanly", async () => {
  const manifest = JSON.parse(fs.readFileSync(path.join(SAFARI_RES, "manifest.json"), "utf8"));
  assert.equal(manifest.manifest_version, 3);
  assert.ok(manifest.permissions.includes("storage"));
  assert.ok(manifest.permissions.includes("nativeMessaging"));
  assert.ok(manifest.host_permissions.includes("*://*.youtube.com/*"));
  assert.ok(manifest.host_permissions.includes("*://*.instagram.com/*"));

  const sentMessages = [];
  const fakeExtApi = {
    storage: {
      local: {
        get: async () => ({}),
        set: async () => {},
      },
      onChanged: { addListener: () => {} },
    },
    runtime: {
      sendMessage: async (msg) => {
        sentMessages.push(msg);
        return { ok: true, todayTotalCount: 3 };
      },
    },
  };
  const h = createHarness({ url: "https://m.youtube.com/shorts/ext1", extApi: fakeExtApi });
  runScript(path.join(SAFARI_RES, "content.js"), h);
  assert.deepEqual(h.redirects, ["https://m.youtube.com/"]);
  assert.equal(sentMessages[0]?.type, "RECORD_BLOCK");
  assert.equal(sentMessages[0]?.platform, "YOUTUBE_SHORTS");

  // Import Safari background worker and test native sync + fallback + cooldown dedupe
  const bg = await import(`file://${path.join(SAFARI_RES, "background.js").replace(/\\/g, "/")}`);
  const nativeCalls = [];
  const guard = new bg.SafariCooldownGuard(2500);
  const nativeApi = {
    storage: { local: { get: async () => ({}), set: async () => {} } },
    runtime: {
      sendNativeMessage: async (appId, msg) => {
        nativeCalls.push({ appId, msg });
        return { ok: true, todayTotalCount: 7 };
      },
    },
  };

  const r1 = await bg.handleRuntimeMessage(
    { type: "RECORD_BLOCK", platform: "INSTAGRAM_REELS", reason: "test" },
    { tab: { id: 1 } },
    { api: nativeApi, guard, nowMillis: 10000 },
  );
  assert.equal(r1.source, "native");
  assert.equal(r1.todayTotalCount, 7);
  assert.equal(nativeCalls[0].appId, "com.reelsban.ios");

  // Deduped within 2500ms
  const rDup = await bg.handleRuntimeMessage(
    { type: "RECORD_BLOCK", platform: "INSTAGRAM_REELS", reason: "dup" },
    { tab: { id: 1 } },
    { api: nativeApi, guard, nowMillis: 11000 },
  );
  assert.equal(rDup.deduped, true);

  // Fallback when nativeMessaging throws
  const memStore = {};
  const fallbackApi = {
    storage: {
      local: {
        get: async () => ({ ...memStore }),
        set: async (obj) => Object.assign(memStore, obj),
      },
    },
    runtime: {
      sendNativeMessage: async () => {
        throw new Error("no native host");
      },
    },
  };
  const rFallback = await bg.handleRuntimeMessage(
    { type: "RECORD_BLOCK", platform: "YOUTUBE_SHORTS", reason: "fallback" },
    { tab: { id: 2 } },
    { api: fallbackApi, guard, nowMillis: 10000 },
  );
  assert.equal(rFallback.source, "local");
  assert.equal(rFallback.todayTotalCount, 1);
});
