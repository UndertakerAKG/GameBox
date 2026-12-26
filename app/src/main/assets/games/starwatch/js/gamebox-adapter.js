(function () {
  'use strict';
  const bridge = window.GameBoxBridge || null;
  const PROGRESS_KEY = 'astral_bastion_progress_v2';
  const MUSIC_KEY = 'astral_music_settings';

  // 1. Hydrate localStorage from native Android CollectionStorage so progress survives every APK OTA update!
  if (bridge) {
    try {
      const savedProgress = bridge.loadNativeJson(PROGRESS_KEY);
      if (savedProgress && savedProgress.startsWith('{')) {
        window.localStorage.setItem(PROGRESS_KEY, savedProgress);
      }
      const savedMusic = bridge.loadNativeJson(MUSIC_KEY);
      if (savedMusic && savedMusic.startsWith('{')) {
        window.localStorage.setItem(MUSIC_KEY, savedMusic);
      }
    } catch (_) {}
  }

  // 2. Mirror localStorage writes back to native Android CollectionStorage & sync Hub card stats live
  const origSetItem = Storage.prototype.setItem;
  Storage.prototype.setItem = function (key, value) {
    try { origSetItem.call(this, key, value); } catch (_) {}
    if (!bridge || this !== window.localStorage) return;
    if (key === PROGRESS_KEY || key === MUSIC_KEY) {
      try { bridge.saveNativeJson(key, String(value)); } catch (_) {}
    }
    if (key === PROGRESS_KEY) {
      try {
        const p = JSON.parse(String(value));
        const starsMap = (p && p.stars) ? p.stars : {};
        let totalStars = 0;
        let clearedCount = 0;
        for (const k in starsMap) {
          const st = Number(starsMap[k]) || 0;
          if (st > 0) {
            totalStars += st;
            clearedCount++;
          }
        }
        const tutorialDone = !!(p && p.tutorialComplete);
        const endlessBest = Number(p && p.endlessBest) || 0;
        bridge.syncHubProgress(totalStars, clearedCount, endlessBest, tutorialDone);
      } catch (_) {}
    }
  };

  // 3. Apply GameBox 4-tier control size & expose host hooks
  function applyControlSize(sizeId) {
    if (!document.body) return;
    document.body.classList.remove('gb-size-small', 'gb-size-medium', 'gb-size-large', 'gb-size-xlarge');
    document.body.classList.add('gb-size-' + (sizeId || 'large'));
  }

  window.onGameBoxConfigChanged = function (cfg) {
    if (cfg && cfg.controlSize) applyControlSize(cfg.controlSize);
  };

  window.onGameBoxRestart = function () {
    const backBtn = document.getElementById('leave') || document.getElementById('backBtn');
    const battleEl = document.getElementById('battle');
    if (backBtn && battleEl && !battleEl.classList.contains('hidden')) {
      backBtn.click();
      return;
    }
    window.scrollTo(0, 0);
  };

  window.addEventListener('DOMContentLoaded', function () {
    if (bridge) {
      try {
        applyControlSize(bridge.getControlSize());
      } catch (_) {}
    }
  });
})();
