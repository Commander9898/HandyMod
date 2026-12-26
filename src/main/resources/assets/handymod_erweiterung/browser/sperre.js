/*
 * Mikrofon, Kamera und Bildschirm gibt es im Handy nur für Discord. Chromium kennt dafür nur einen Schalter für alle Seiten,
 * darum sperrt dieses Skript sie überall sonst, bevor die Seite selbst startet.
 */
(function () {
  'use strict';
  var erlaubt = '__HANDY_ERLAUBT__';
  if (window.__handySperre || erlaubt && window.top === window && location.host === erlaubt) { return; }
  Object.defineProperty(window, '__handySperre', { value: true });
  function fehler() { return new DOMException('Permission denied', 'NotAllowedError'); }
  function nein() { return Promise.reject(fehler()); }
  var P = window.MediaDevices && MediaDevices.prototype;
  ['getUserMedia', 'getDisplayMedia', 'getViewportMedia'].forEach(function (n) {
    if (P && n in P) { Object.defineProperty(P, n, { value: nein }); }
  });
  ['getUserMedia', 'webkitGetUserMedia'].forEach(function (n) {
    if (n in Navigator.prototype) { Object.defineProperty(Navigator.prototype, n, { value: function (c, ja, x) { if (x) { x(fehler()); } } }); }
  });
  // Eingebettete fremde Seiten bekommen die Rechte nur, wenn die äußere Seite sie weitergibt
  var RECHT = /^\s*(microphone|camera|display-capture)\b/i;
  function rahmen(f) {
    var a = f.getAttribute('allow');
    if (!a || !a.split(';').some(function (r) { return RECHT.test(r); })) { return; }
    f.setAttribute('allow', a.split(';').filter(function (r) { return !RECHT.test(r); }).join(';'));
    if (f.getAttribute('src')) { f.setAttribute('src', f.getAttribute('src')); } // gilt erst ab dem nächsten Laden
  }
  new MutationObserver(function (l) {
    l.forEach(function (m) {
      if (m.type === 'attributes') { if (m.target.tagName === 'IFRAME') { rahmen(m.target); } return; }
      [].forEach.call(m.addedNodes, function (n) {
        if (n.tagName === 'IFRAME') { rahmen(n); } else if (n.querySelectorAll) { [].forEach.call(n.querySelectorAll('iframe[allow]'), rahmen); }
      });
    });
  }).observe(document, { childList: true, subtree: true, attributes: true, attributeFilter: ['allow'] });
})();
