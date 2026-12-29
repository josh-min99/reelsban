import assert from "node:assert/strict";
import test from "node:test";
import { TabBlockCooldown } from "../../src/core/cooldown.js";

test("prevents duplicate redirects and stat double-counting for same tab and platform", () => {
  const cooldown = new TabBlockCooldown({
    redirectCooldownMillis: 700,
    statDedupeWindowMillis: 2500,
  });

  assert.deepEqual(cooldown.evaluate(1, "YOUTUBE_SHORTS", 1000), {
    shouldRedirect: true,
    shouldRecordStat: true,
  });
  assert.deepEqual(cooldown.evaluate(1, "YOUTUBE_SHORTS", 1300), {
    shouldRedirect: false,
    shouldRecordStat: false,
  });
  assert.deepEqual(cooldown.evaluate(1, "YOUTUBE_SHORTS", 1800), {
    shouldRedirect: true,
    shouldRecordStat: false,
  });
  assert.deepEqual(cooldown.evaluate(1, "YOUTUBE_SHORTS", 3600), {
    shouldRedirect: true,
    shouldRecordStat: true,
  });
});

test("tracks different tabs and platforms independently", () => {
  const cooldown = new TabBlockCooldown();
  assert.deepEqual(cooldown.evaluate(1, "YOUTUBE_SHORTS", 1000), {
    shouldRedirect: true,
    shouldRecordStat: true,
  });
  assert.deepEqual(cooldown.evaluate(2, "YOUTUBE_SHORTS", 1050), {
    shouldRedirect: true,
    shouldRecordStat: true,
  });
  assert.deepEqual(cooldown.evaluate(1, "INSTAGRAM_REELS", 1100), {
    shouldRedirect: true,
    shouldRecordStat: true,
  });

  assert.equal(cooldown.canRecordStat(1, "YOUTUBE_SHORTS", 1200), false);
  cooldown.resetTab(1);
  assert.equal(cooldown.canRecordStat(1, "YOUTUBE_SHORTS", 1250), true);
  assert.equal(cooldown.canRecordStat(2, "YOUTUBE_SHORTS", 1250), false);
});
