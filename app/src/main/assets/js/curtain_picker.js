/* Cobweb Curtain — interactive element picker.
 * Highlights tapped elements and reports a minimal, resilient CSS selector
 * to the native app via WebViewCompat.addWebMessageListener("cobwebCurtain").
 */
(function () {
  if (window.__cobwebCurtainActive) return;
  window.__cobwebCurtainActive = true;

  var overlay = document.createElement('div');
  overlay.id = '__cobweb_curtain_overlay';
  overlay.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;' +
    'border:2px dashed #6366F1;background:rgba(99,102,241,0.14);' +
    'border-radius:4px;transition:all 80ms ease-out;display:none;box-sizing:border-box;';
  (document.body || document.documentElement).appendChild(overlay);

  function safeId(id) {
    return /^[A-Za-z][\w-]*$/.test(id || '') ? '#' + id : null;
  }

  function stableClass(el) {
    var classes = [];
    for (var i = 0; i < el.classList.length && classes.length < 2; i++) {
      var c = el.classList[i];
      if (/^[A-Za-z][\w-]{2,}$/.test(c) && !/^(ad|ads|sponsor|track|banner)/i.test(c)) {
        classes.push('.' + c);
      }
    }
    return classes.join('');
  }

  function selectorFor(el) {
    var byId = safeId(el.id);
    if (byId) return byId;
    var tag = el.tagName.toLowerCase();
    var byClass = stableClass(el);
    if (byClass) return tag + byClass;

    var parts = [];
    var node = el;
    for (var depth = 0; node && node.nodeType === 1 && depth < 5; depth++) {
      var part = node.tagName.toLowerCase();
      var id = safeId(node.id);
      if (id) { parts.unshift(id); break; }
      var cls = stableClass(node);
      if (cls) { parts.unshift(part + cls); break; }
      var parent = node.parentElement;
      if (parent) {
        var siblings = Array.prototype.filter.call(parent.children, function (s) {
          return s.tagName === node.tagName;
        });
        if (siblings.length > 1) {
          part += ':nth-of-type(' + (siblings.indexOf(node) + 1) + ')';
        }
      }
      parts.unshift(part);
      if (part === 'body' || part === 'html') break;
      node = parent;
    }
    return parts.join(' > ');
  }

  function labelFor(el) {
    var text = (el.innerText || el.getAttribute('aria-label') || el.tagName || '').trim();
    return (el.tagName || '').toLowerCase() + (text ? ' · ' + text.replace(/\s+/g, ' ').slice(0, 48) : '');
  }

  function report(selector, label) {
    var payload = JSON.stringify({ type: 'cobweb-curtain-candidate', selector: selector, label: label });
    try {
      if (window.cobwebCurtain && typeof window.cobwebCurtain.postMessage === 'function') {
        window.cobwebCurtain.postMessage(payload);
      } else if (window.webkit && window.webkit.messageHandlers &&
                 window.webkit.messageHandlers.cobwebCurtain) {
        window.webkit.messageHandlers.cobwebCurtain.postMessage(payload);
      }
    } catch (e) {}
  }

  function draw(el) {
    if (!el || el === document.documentElement || el === document.body) return;
    var r = el.getBoundingClientRect();
    if (r.width < 4 || r.height < 4) return;
    overlay.style.display = 'block';
    overlay.style.left = r.left + 'px';
    overlay.style.top = r.top + 'px';
    overlay.style.width = r.width + 'px';
    overlay.style.height = r.height + 'px';
  }

  function cleanup() {
    document.removeEventListener('mousemove', onHover, true);
    document.removeEventListener('click', onClick, true);
    if (overlay.parentNode) overlay.parentNode.removeChild(overlay);
    overlay.style.display = 'none';
    window.__cobwebCurtainActive = false;
    delete window.__cobwebCurtainCancel;
  }

  function onHover(e) { draw(e.target); }

  function onClick(e) {
    e.preventDefault();
    e.stopPropagation();
    var target = e.target;
    if (!target || target === document.documentElement) { cleanup(); return; }
    var selector = selectorFor(target);
    var label = labelFor(target);
    draw(target);
    cleanup();
    report(selector, label);
  }

  window.__cobwebCurtainCancel = cleanup;
  document.addEventListener('mousemove', onHover, true);
  document.addEventListener('click', onClick, true);
})();
