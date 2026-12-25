/* Cobweb page bridge — media playing state + long-press link Peek.
 * Runs at document start and on page finish via WebView document-start script.
 * Reports to native through WebViewCompat web message listener "cobwebCurtain".
 */
(function () {
  if (window.__cobwebBridgeInstalled) return;
  window.__cobwebBridgeInstalled = true;

  function post(payload) {
    try {
      var text = JSON.stringify(payload);
      if (window.cobwebCurtain && typeof window.cobwebCurtain.postMessage === 'function') {
        window.cobwebCurtain.postMessage(text);
      }
    } catch (e) {}
  }

  // ---- Media playing state -------------------------------------------------
  var lastPlaying = false;
  function mediaPlaying() {
    try {
      var nodes = document.querySelectorAll('video, audio');
      for (var i = 0; i < nodes.length; i++) {
        var m = nodes[i];
        if (!m.paused && !m.ended && m.readyState >= 2) return true;
      }
    } catch (e) {}
    return false;
  }
  function reportMedia() {
    var playing = mediaPlaying();
    if (playing !== lastPlaying) {
      lastPlaying = playing;
      post({ type: 'cobweb-media', playing: playing });
    }
  }
  ['play', 'playing', 'pause', 'ended', 'emptied', 'suspend', 'loadeddata'].forEach(function (evt) {
    document.addEventListener(evt, function () {
      setTimeout(reportMedia, evt === 'play' || evt === 'playing' ? 120 : 40);
    }, true);
  });
  window.__cobwebPauseMedia = function () {
    try {
      var nodes = document.querySelectorAll('video, audio');
      for (var i = 0; i < nodes.length; i++) nodes[i].pause();
    } catch (e) {}
    setTimeout(reportMedia, 60);
  };

  // ---- Long-press link Peek ------------------------------------------------
  var pressTimer = null;
  var pressStart = null;
  var anchorTarget = null;
  var suppressClickUntil = 0;

  function anchorFrom(node) {
    try {
      var el = node && node.nodeType === 1 ? node : (node && node.parentElement);
      return el && el.closest ? el.closest('a[href]') : null;
    } catch (e) { return null; }
  }
  function reportPeek(anchor) {
    if (!anchor) return false;
    var url = anchor.href || '';
    if (!/^https?:\/\//i.test(url)) return false;
    var label = (anchor.getAttribute('aria-label') || anchor.title || anchor.innerText || '').replace(/\s+/g, ' ').trim().slice(0, 120);
    suppressClickUntil = Date.now() + 900;
    post({ type: 'cobweb-peek', url: url, label: label });
    return true;
  }
  function cancelPress() {
    if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
    pressStart = null;
    anchorTarget = null;
  }

  document.addEventListener('touchstart', function (e) {
    if (!e.touches || e.touches.length !== 1) { cancelPress(); return; }
    var anchor = anchorFrom(e.target);
    if (!anchor) return;
    pressStart = { x: e.touches[0].clientX, y: e.touches[0].clientY };
    anchorTarget = anchor;
    if (pressTimer) clearTimeout(pressTimer);
    pressTimer = setTimeout(function () {
      if (anchorTarget && reportPeek(anchorTarget)) {
        try { if (navigator.vibrate) navigator.vibrate(12); } catch (err) {}
      }
      pressTimer = null;
    }, 520);
  }, { capture: true, passive: true });

  document.addEventListener('touchmove', function (e) {
    if (!pressStart || !e.touches || !e.touches.length) return;
    var dx = e.touches[0].clientX - pressStart.x;
    var dy = e.touches[0].clientY - pressStart.y;
    if (dx * dx + dy * dy > 144) cancelPress();
  }, { capture: true, passive: true });

  document.addEventListener('touchend', cancelPress, { capture: true, passive: true });
  document.addEventListener('touchcancel', cancelPress, { capture: true, passive: true });

  document.addEventListener('click', function (e) {
    if (Date.now() < suppressClickUntil) {
      e.preventDefault();
      e.stopImmediatePropagation();
    }
  }, true);

  document.addEventListener('contextmenu', function (e) {
    var anchor = anchorFrom(e.target);
    if (anchor && reportPeek(anchor)) {
      e.preventDefault();
      e.stopPropagation();
    }
  }, true);
})();
