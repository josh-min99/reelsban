/**
 * Per-(tabId, platform) cooldown guard so overlapping navigation signals
 * (onBeforeNavigate, onHistoryStateUpdated, tabs.onUpdated, content.js message)
 * never trigger redirect loops or double-count statistics.
 */
export class TabBlockCooldown {
  constructor({
    redirectCooldownMillis = 700,
    statDedupeWindowMillis = 2500,
  } = {}) {
    this.redirectCooldownMillis = redirectCooldownMillis;
    this.statDedupeWindowMillis = statDedupeWindowMillis;
    this.entries = new Map();
  }

  evaluate(tabId, platform, nowMillis = Date.now()) {
    const key = `${tabId}:${platform}`;
    const prev = this.entries.get(key) ?? {
      lastRedirectAt: -1,
      lastStatAt: -1,
    };

    const shouldRedirect =
      prev.lastRedirectAt < 0 ||
      nowMillis - prev.lastRedirectAt >= this.redirectCooldownMillis;

    const shouldRecordStat =
      prev.lastStatAt < 0 ||
      nowMillis - prev.lastStatAt >= this.statDedupeWindowMillis;

    if (shouldRedirect || shouldRecordStat) {
      this.entries.set(key, {
        lastRedirectAt: shouldRedirect ? nowMillis : prev.lastRedirectAt,
        lastStatAt: shouldRecordStat ? nowMillis : prev.lastStatAt,
      });
    }

    return { shouldRedirect, shouldRecordStat };
  }

  canRecordStat(tabId, platform, nowMillis = Date.now()) {
    const key = `${tabId}:${platform}`;
    const prev = this.entries.get(key) ?? {
      lastRedirectAt: -1,
      lastStatAt: -1,
    };
    const allowed =
      prev.lastStatAt < 0 ||
      nowMillis - prev.lastStatAt >= this.statDedupeWindowMillis;

    if (allowed) {
      this.entries.set(key, {
        lastRedirectAt: prev.lastRedirectAt,
        lastStatAt: nowMillis,
      });
    }
    return allowed;
  }

  resetTab(tabId) {
    const prefix = `${tabId}:`;
    for (const key of this.entries.keys()) {
      if (key.startsWith(prefix)) {
        this.entries.delete(key);
      }
    }
  }

  reset() {
    this.entries.clear();
  }
}
