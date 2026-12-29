(() => {
  "use strict";
  const extApi = globalThis.browser ?? globalThis.chrome;

  const els = {
    badge: document.getElementById("status-badge"),
    master: document.getElementById("toggle-master"),
    yt: document.getElementById("toggle-yt"),
    ig: document.getElementById("toggle-ig"),
    ui: document.getElementById("toggle-ui"),
    todayTotal: document.getElementById("today-total"),
    ytCount: document.getElementById("yt-count"),
    igCount: document.getElementById("ig-count"),
    resetBtn: document.getElementById("btn-reset"),
  };

  function sendMessage(msg) {
    return new Promise((resolve) => {
      if (!extApi?.runtime?.sendMessage) {
        resolve(null);
        return;
      }
      const maybePromise = extApi.runtime.sendMessage(msg, (resp) => resolve(resp ?? null));
      if (maybePromise && typeof maybePromise.then === "function") {
        maybePromise.then((resp) => resolve(resp ?? null)).catch(() => resolve(null));
      }
    });
  }

  function render(state) {
    if (!state) return;
    const settings = state.settings || {};
    const stats = state.stats || {};
    const enabled = settings.isMasterEnabled !== false;
    els.master.checked = enabled;
    els.yt.checked = settings.blockYouTubeShorts !== false;
    els.ig.checked = settings.blockInstagramReels !== false;
    els.ui.checked = settings.hideFeedUi !== false;
    els.badge.textContent = enabled ? "보호 중" : "일시정지";
    els.badge.classList.toggle("paused", !enabled);
    els.todayTotal.textContent = `${stats.todayTotalCount || 0}회`;
    els.ytCount.textContent = `${stats.todayYouTubeCount || 0}`;
    els.igCount.textContent = `${stats.todayInstagramCount || 0}`;
  }

  async function refresh() {
    render(await sendMessage({ type: "GET_STATE" }));
  }

  async function pushSettings() {
    render(
      await sendMessage({
        type: "UPDATE_SETTINGS",
        settings: {
          isMasterEnabled: els.master.checked,
          blockYouTubeShorts: els.yt.checked,
          blockInstagramReels: els.ig.checked,
          hideFeedUi: els.ui.checked,
        },
      }),
    );
  }

  els.master.addEventListener("change", pushSettings);
  els.yt.addEventListener("change", pushSettings);
  els.ig.addEventListener("change", pushSettings);
  els.ui.addEventListener("change", pushSettings);
  els.resetBtn.addEventListener("click", async () => {
    render(await sendMessage({ type: "RESET_STATS" }));
  });

  refresh();
})();
