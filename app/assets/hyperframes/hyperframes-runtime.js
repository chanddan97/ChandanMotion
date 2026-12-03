/**
 * ChandanMotion In-Built HyperFrames Seek Runtime
 * Implements deterministic frame-by-frame timeline seeking for GSAP (__timelines),
 * CSS/WAAPI animations, .clip windows (data-start/data-duration), and hf-seek Canvas listeners.
 */
(function () {
  window.__timelines = window.__timelines || {};
  window.__hf = window.__hf || { buildReady: {} };
  window.__hyperframes = window.__hyperframes || {
    fitTextFontSize: function (text, opts) {
      var maxW = (opts && opts.maxWidth) || 600;
      var len = Math.max(1, (text || "").length);
      return { fontSize: Math.max(18, Math.min(84, Math.floor((maxW / len) * 1.65))) };
    }
  };

  window.__hfInit = function () {
    if (window.gsap) {
      try { gsap.ticker.lagSmoothing(0); } catch (e) {}
    }
    try {
      if (document.getAnimations) {
        document.getAnimations().forEach(function (a) { a.pause(); });
      }
    } catch (e) {}
  };

  window.__hfSeek = function (tSec) {
    try {
      // 1. Visibility window for .clip elements [data-start, data-start + data-duration)
      var clips = document.querySelectorAll('.clip');
      for (var i = 0; i < clips.length; i++) {
        var el = clips[i];
        var st = parseFloat(el.getAttribute('data-start') || '0');
        var du = parseFloat(el.getAttribute('data-duration') || '9999');
        var inside = (tSec >= st && tSec < (st + du));
        el.style.visibility = inside ? 'visible' : 'hidden';
        el.style.opacity = el.dataset.baseOpacity || '';
      }

      // 2. Seek GSAP timelines registered in window.__timelines
      if (window.__timelines) {
        Object.keys(window.__timelines).forEach(function (key) {
          var tl = window.__timelines[key];
          if (tl && typeof tl.seek === 'function') {
            var host = document.querySelector('[data-composition-id="' + key + '"]');
            var hostStart = host ? parseFloat(host.getAttribute('data-start') || '0') : 0;
            var localT = Math.max(0, tSec - hostStart);
            if (typeof tl.pause === 'function') tl.pause();
            tl.seek(localT, false);
          }
        });
      }

      // 3. Seek CSS / WAAPI animations deterministically
      if (document.getAnimations) {
        var anims = document.getAnimations();
        for (var j = 0; j < anims.length; j++) {
          try {
            anims[j].pause();
            anims[j].currentTime = tSec * 1000;
          } catch (e) {}
        }
      }

      // 4. Dispatch hf-seek for custom canvas / generative animations
      window.dispatchEvent(new CustomEvent('hf-seek', { detail: { time: tSec } }));
      if (typeof window.__seekTo === 'function') window.__seekTo(tSec);
    } catch (err) {
      window.__hfLastError = String(err);
    }
  };
})();
