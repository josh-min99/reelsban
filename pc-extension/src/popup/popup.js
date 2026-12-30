import { formatSavedDuration } from "../core/statsLogic.js";

const DAY_NAMES = ["일", "월", "화", "수", "목", "금", "토"];

const el = {
  statusSubtitle: document.getElementById("statusSubtitle"),
  toggleMaster: document.getElementById("toggleMaster"),
  incognitoBanner: document.getElementById("incognitoBanner"),
  btnOpenExtensions: document.getElementById("btnOpenExtensions"),
  todayCount: document.getElementById("todayCount"),
  todaySaved: document.getElementById("todaySaved"),
  todayYt: document.getElementById("todayYt"),
  todayIg: document.getElementById("todayIg"),
  totalCount: document.getElementById("totalCount"),
  totalSaved: document.getElementById("totalSaved"),
  streakDays: document.getElementById("streakDays"),
  ytMeta: document.getElementById("ytMeta"),
  igMeta: document.getElementById("igMeta"),
  toggleYt: document.getElementById("toggleYt"),
  toggleIg: document.getElementById("toggleIg"),
  toggleHideUi: document.getElementById("toggleHideUi"),
  toggleToast: document.getElementById("toggleToast"),
  toggleYtLimit: document.getElementById("toggleYtLimit"),
  ytLimitMeta: document.getElementById("ytLimitMeta"),
  ytLimitBar: document.getElementById("ytLimitBar"),
  ytLimitChips: document.getElementById("ytLimitChips"),
  btnResetYtUsage: document.getElementById("btnResetYtUsage"),
  minutesChips: document.getElementById("minutesChips"),
  weeklyChart: document.getElementById("weeklyChart"),
  recentList: document.getElementById("recentList"),
  btnResetStats: document.getElementById("btnResetStats"),
  resetConfirm: document.getElementById("resetConfirm"),
  btnCancelReset: document.getElementById("btnCancelReset"),
  btnConfirmReset: document.getElementById("btnConfirmReset"),
};

function formatDayLabel(dateIso) {
  const [y, m, d] = dateIso.split("-").map(Number);
  return DAY_NAMES[new Date(y, m - 1, d).getDay()];
}

function formatEventTime(epochMillis) {
  const d = new Date(epochMillis);
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  const dd = String(d.getDate()).padStart(2, "0");
  const hh = String(d.getHours()).padStart(2, "0");
  const mi = String(d.getMinutes()).padStart(2, "0");
  return `${mm}/${dd} ${hh}:${mi}`;
}

function renderChart(last7Days) {
  el.weeklyChart.textContent = "";
  const maxTotal = Math.max(1, ...last7Days.map((d) => d.totalCount));
  const lastIndex = last7Days.length - 1;

  last7Days.forEach((day, idx) => {
    const isToday = idx === lastIndex;
    const col = document.createElement("div");
    col.className = "bar-col";

    const countEl = document.createElement("div");
    countEl.className = `bar-count${isToday ? " today" : ""}`;
    countEl.textContent = day.totalCount > 0 ? String(day.totalCount) : "";

    const track = document.createElement("div");
    track.className = "bar-track";

    if (day.totalCount === 0) {
      const empty = document.createElement("div");
      empty.className = "bar-empty";
      track.appendChild(empty);
    } else {
      const totalPx = Math.max(10, Math.round((day.totalCount / maxTotal) * 70));
      const stack = document.createElement("div");
      stack.className = "bar-stack";
      stack.style.height = `${totalPx}px`;

      if (day.instagramCount > 0) {
        const igSeg = document.createElement("div");
        igSeg.className = "bar-seg ig";
        igSeg.style.flexGrow = String(day.instagramCount);
        stack.appendChild(igSeg);
      }
      if (day.youtubeCount > 0) {
        const ytSeg = document.createElement("div");
        ytSeg.className = "bar-seg yt";
        ytSeg.style.flexGrow = String(day.youtubeCount);
        stack.appendChild(ytSeg);
      }
      track.appendChild(stack);
    }

    const label = document.createElement("div");
    label.className = `bar-day${isToday ? " today" : ""}`;
    label.textContent = formatDayLabel(day.dateIso);

    col.appendChild(countEl);
    col.appendChild(track);
    col.appendChild(label);
    el.weeklyChart.appendChild(col);
  });
}

function renderRecent(recentEvents) {
  el.recentList.textContent = "";
  const items = Array.isArray(recentEvents) ? recentEvents.slice(0, 10) : [];
  if (items.length === 0) {
    const empty = document.createElement("div");
    empty.className = "recent-empty";
    empty.textContent = "아직 차단 기록이 없습니다. 쇼츠·릴스에 들어가면 자동으로 여기에 쌓여요.";
    el.recentList.appendChild(empty);
    return;
  }

  for (const event of items) {
    const row = document.createElement("div");
    row.className = "recent-item";

    const meta = document.createElement("div");
    meta.className = "recent-meta";

    const tag = document.createElement("span");
    const isYt = event.platform === "YOUTUBE_SHORTS";
    tag.className = `platform-tag ${isYt ? "yt" : "ig"}`;
    tag.textContent = isYt ? "YouTube 쇼츠" : "Instagram 릴스";

    const time = document.createElement("span");
    time.className = "recent-time";
    time.textContent = formatEventTime(event.timestampMillis);

    const reason = document.createElement("div");
    reason.className = "recent-reason";
    reason.textContent = event.reason || (isYt ? "YouTube 쇼츠 차단" : "Instagram 릴스 차단");

    meta.appendChild(tag);
    meta.appendChild(time);
    row.appendChild(meta);
    row.appendChild(reason);
    el.recentList.appendChild(row);
  }
}

function renderState({ settings, stats }) {
  el.statusSubtitle.textContent = settings.isMasterEnabled ? "실시간 보호 중" : "일시 정지됨";
  el.statusSubtitle.classList.toggle("paused", !settings.isMasterEnabled);

  el.toggleMaster.checked = settings.isMasterEnabled;
  el.toggleYt.checked = settings.blockYouTubeShorts;
  el.toggleIg.checked = settings.blockInstagramReels;
  el.toggleHideUi.checked = settings.hideFeedUi;
  el.toggleToast.checked = settings.showToastFeedback;

  el.todayCount.textContent = `${stats.todayTotalCount}회 방어`;
  el.todaySaved.textContent = `아낀 시간 약 ${formatSavedDuration(stats.todaySavedMinutes)}`;
  el.todayYt.textContent = `${stats.todayYouTubeCount}회`;
  el.todayIg.textContent = `${stats.todayInstagramCount}회`;
  el.totalCount.textContent = `${stats.totalCount}회`;
  el.totalSaved.textContent = formatSavedDuration(stats.totalSavedMinutes);
  el.streakDays.textContent = `${stats.activeDaysStreak}일`;

  el.ytMeta.textContent = `오늘 ${stats.todayYouTubeCount}회 · 누적 ${stats.totalYouTubeCount}회`;
  el.igMeta.textContent = `오늘 ${stats.todayInstagramCount}회 · 누적 ${stats.totalInstagramCount}회`;

  el.minutesChips.querySelectorAll(".chip").forEach((chip) => {
    const minutes = Number(chip.dataset.minutes);
    chip.classList.toggle("selected", minutes === settings.minutesSavedPerBlock);
  });

  const limitMinutes = Number(settings.youtubeDailyLimitMinutes) || 60;
  const usedSeconds = Number(stats.todayYouTubeUsedSeconds) || 0;
  const usedMinutes = Math.floor(usedSeconds / 60);
  const ratio = Math.min(100, Math.round((usedSeconds / (limitMinutes * 60)) * 100));
  el.toggleYtLimit.checked = Boolean(settings.youtubeDailyLimitEnabled);
  el.ytLimitMeta.textContent = `오늘 ${usedMinutes}분 / ${limitMinutes}분 사용 (자정 초기화)`;
  el.ytLimitBar.style.width = `${ratio}%`;
  el.ytLimitBar.classList.toggle("warn", ratio >= 80 && ratio < 100);
  el.ytLimitBar.classList.toggle("full", ratio >= 100);
  el.ytLimitChips.querySelectorAll(".chip").forEach((chip) => {
    const preset = Number(chip.dataset.limit);
    chip.classList.toggle("selected", preset === limitMinutes);
  });

  renderChart(stats.last7Days || []);
  renderRecent(stats.recentEvents || []);
}

function sendMessage(payload) {
  return new Promise((resolve) => {
    chrome.runtime.sendMessage(payload, (response) => {
      resolve(response);
    });
  });
}

async function patchSettings(patch) {
  const res = await sendMessage({ type: "UPDATE_SETTINGS", patch });
  if (res?.ok) renderState(res);
}

async function init() {
  const res = await sendMessage({ type: "GET_STATE" });
  if (res?.ok) renderState(res);

  if (chrome.extension?.isAllowedIncognitoAccess) {
    chrome.extension.isAllowedIncognitoAccess((allowed) => {
      el.incognitoBanner.classList.toggle("hidden", Boolean(allowed));
    });
  }

  el.btnOpenExtensions.addEventListener("click", () => {
    const url = `chrome://extensions/?id=${chrome.runtime.id}`;
    chrome.tabs.create({ url });
  });

  el.toggleMaster.addEventListener("change", (e) => {
    void patchSettings({ isMasterEnabled: e.target.checked });
  });
  el.toggleYt.addEventListener("change", (e) => {
    void patchSettings({ blockYouTubeShorts: e.target.checked });
  });
  el.toggleIg.addEventListener("change", (e) => {
    void patchSettings({ blockInstagramReels: e.target.checked });
  });
  el.toggleHideUi.addEventListener("change", (e) => {
    void patchSettings({ hideFeedUi: e.target.checked });
  });
  el.toggleToast.addEventListener("change", (e) => {
    void patchSettings({ showToastFeedback: e.target.checked });
  });

  el.minutesChips.querySelectorAll(".chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      void patchSettings({ minutesSavedPerBlock: Number(chip.dataset.minutes) });
    });
  });

  el.toggleYtLimit.addEventListener("change", (e) => {
    void patchSettings({ youtubeDailyLimitEnabled: e.target.checked });
  });

  el.ytLimitChips.querySelectorAll(".chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      void patchSettings({ youtubeDailyLimitMinutes: Number(chip.dataset.limit) });
    });
  });

  el.btnResetYtUsage.addEventListener("click", async () => {
    const res = await sendMessage({ type: "RESET_YOUTUBE_USAGE" });
    if (res?.ok) renderState(res);
  });

  el.btnResetStats.addEventListener("click", () => {
    el.resetConfirm.classList.remove("hidden");
  });
  el.btnCancelReset.addEventListener("click", () => {
    el.resetConfirm.classList.add("hidden");
  });
  el.btnConfirmReset.addEventListener("click", async () => {
    el.resetConfirm.classList.add("hidden");
    const res = await sendMessage({ type: "RESET_STATS" });
    if (res?.ok) renderState(res);
  });
}

void init();
