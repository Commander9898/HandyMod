/*
 * Läuft in den Webseiten von YouTube, Twitch und Discord, bevor sie selbst starten. Verbindet die Seite mit dem Handy: meldet,
 * welches Video gerade läuft, wo es liegt und ob es im Vollbild ist, regelt die Lautstärke und nimmt einfache Befehle an.
 * Liest keine Passwörter und keine Cookies. Nachrichten gehen direkt an die HandyMod, nie ins Internet.
 */
(function () {
  'use strict';
  if (window.top !== window || window.__handyApp) { return; }
  var E = __HANDY_APP__;
  var holen = window.fetch.bind(window);
  var ruf = window['__HANDY_RUF__'];
  try { delete window['__HANDY_RUF__']; } catch (e) { /* bleibt eben stehen */ }
  // Nachrichten können sich unterwegs überholen: Seite und laufende Nummer sagen, welche die neueste ist
  var ich = Date.now(), nummer = 0;
  function melde(o) {
    o.id = ich;
    o.nr = ++nummer;
    // Emojis überleben den Weg ins Spiel nur so
    var s = JSON.stringify(o).replace(/[\u0080-\uffff]/g, function (c) { return '\\u' + ('000' + c.charCodeAt(0).toString(16)).slice(-4); });
    if (ruf) { ruf(s); } else { holen('__HANDY_POST__?' + encodeURIComponent(s), { cache: 'no-store', credentials: 'omit' }).catch(function () { }); }
  }
  function eigen(host) {
    return E.hosts.some(function (h) { return host === h || host.slice(-h.length - 1) === '.' + h; });
  }
  var daheim = eigen(location.hostname) || location.host === E.probe;
  // Nur Discord bringt einen Zusatz mit (discord.js)
  var zusatz = typeof ZUSATZ === 'function' && daheim ? ZUSATZ(melde, E) : null;

  // ---------------------------------------------------------------- Lautstärke: was die Seite will, mal was das Handy will
  var P = HTMLMediaElement.prototype;
  var V = Object.getOwnPropertyDescriptor(P, 'volume');
  var laut = E.laut;
  var wunsch = new WeakMap();
  function anwenden(e) {
    try { V.set.call(e, Math.max(0, Math.min(1, (wunsch.has(e) ? wunsch.get(e) : 1) * laut))); } catch (x) { /* egal */ }
  }
  Object.defineProperty(P, 'volume', {
    configurable: true, enumerable: true,
    get: function () { return wunsch.has(this) ? wunsch.get(this) : 1; }, // die Seite merkt nichts vom Regler des Handys
    set: function (v) {
      v = +v;
      if (!(v >= 0 && v <= 1)) { V.set.call(this, v); return; } // wirft den üblichen Fehler
      wunsch.set(this, v);
      anwenden(this);
    }
  });
  ['play', 'playing', 'loadedmetadata'].forEach(function (n) {
    document.addEventListener(n, function (ev) { if (ev.target instanceof HTMLMediaElement) { anwenden(ev.target); } }, true);
  });

  // ---------------------------------------------------------------- Welches Video ist gemeint?
  function flaeche(r) {
    return Math.max(0, Math.min(r.right, innerWidth) - Math.max(r.left, 0)) * Math.max(0, Math.min(r.bottom, innerHeight) - Math.max(r.top, 0));
  }
  function hauptvideo() {
    var voll = document.fullscreenElement;
    if (voll && voll.tagName === 'VIDEO') { return voll; }
    var best = null, wert = 0;
    [].forEach.call((voll || document).querySelectorAll('video'), function (v) {
      if (!v.currentSrc && !v.srcObject || zusatz && zusatz.eigenes(v)) { return; }
      var w = flaeche(v.getBoundingClientRect()) * (v.paused ? 1 : 3) * (v.muted ? 1 : 2);
      if (zusatz && v.srcObject) { w *= 20; } // ein Stream geht vor GIFs im Chat
      if (w > wert) { wert = w; best = v; }
    });
    return best;
  }
  /** Wo das Bild wirklich liegt, ohne schwarze Ränder. */
  function bild(v) {
    var r = v.getBoundingClientRect(), b = v.videoWidth, h = v.videoHeight;
    if (!b || !h || !r.width || !r.height) { return [r.left, r.top, r.width, r.height]; }
    var f = getComputedStyle(v).objectFit;
    if (f === 'cover' || f === 'fill') { return [r.left, r.top, r.width, r.height]; }
    var m = Math.min(r.width / b, r.height / h);
    return [r.left + (r.width - b * m) / 2, r.top + (r.height - h * m) / 2, b * m, h * m];
  }

  function innerstes(e) {
    while (e && e.shadowRoot && e.shadowRoot.activeElement) { e = e.shadowRoot.activeElement; }
    return e;
  }
  function schreibfeld(e) {
    e = innerstes(e);
    return !!e && (e.isContentEditable || e.tagName === 'TEXTAREA'
      || (e.tagName === 'INPUT' && !/^(button|submit|checkbox|radio|range|file|image|reset|color)$/i.test(e.type)));
  }

  // Leisten, an denen man zieht (Fortschritt, Lautstärke): dort verschiebt Ziehen nicht das Handy
  var REGLER = 'input[type="range"],[role="slider"],[class*="rogress"],[class*="eekbar"],[class*="eek-bar"],[class*="crub"]';
  function regler() {
    var l = [];
    [].forEach.call((document.fullscreenElement || document).querySelectorAll(REGLER), function (e) {
      var r = e.getBoundingClientRect();
      if (r.width < 60 || r.height > 70 || r.bottom < 0 || r.top > innerHeight || l.length > 7) { return; }
      if (getComputedStyle(e).visibility === 'hidden') { return; }
      var y = r.top - Math.max(0, 28 - r.height) / 2; // ein Finger ist breiter als die Leiste
      l.push([r.left, y, r.width, Math.max(28, r.height)].map(Math.round));
    });
    return l;
  }

  // Eingebettete Seiten anderer Anbieter („Ich bin kein Roboter“, Bezahlen). Was darin ist, sieht diese Seite nicht
  function rahmen() {
    var l = [];
    [].forEach.call(document.querySelectorAll('iframe'), function (e) {
      if (l.length > 7) { return; }
      try { if (e.contentDocument) { return; } } catch (x) { /* fremd */ }
      var r = e.getBoundingClientRect();
      if (r.width > 20 && r.height > 20 && flaeche(r) > 0 && getComputedStyle(e).visibility !== 'hidden') { l.push([r.left, r.top, r.width, r.height].map(Math.round)); }
    });
    return l;
  }

  // Knöpfe, die nur in die echte App führen würden
  var APP = /^\s*(app öffnen|in der app öffnen|open app|open in app|app holen|get app|get the app|app installieren|install app|use app)\s*$/i;
  function appKnoepfe() {
    if (!daheim) { return; }
    [].forEach.call(document.querySelectorAll('button:not([data-handy]),a:not([data-handy]),[role="button"]:not([data-handy])'), function (e) {
      var t = e.textContent;
      if (!t || t.length > 40) { return; }
      e.setAttribute('data-handy', '1');
      if (APP.test(t)) { e.style.setProperty('display', 'none', 'important'); }
    });
  }

  // ---------------------------------------------------------------- Zustand melden (nur bei Änderung)
  var letzter = '', runde = 0;
  function zustand() {
    if (++runde % 3 === 0 && !zusatz) { appKnoepfe(); }
    var v = hauptvideo(), voll = !!document.fullscreenElement, feld = innerstes(document.activeElement), fremdes = !!feld && feld.tagName === 'IFRAME';
    var o = {
      t: 'zustand', pfad: location.pathname.slice(0, 80), daheim: daheim, tippt: fremdes || schreibfeld(feld), fremdes: fremdes, rahmen: rahmen(),
      da: document.readyState !== 'loading' && !!document.body && document.body.childElementCount > 0,
      voll: voll, regler: voll ? regler() : []
    };
    if (v) {
      o.v = {
        l: !v.paused && !v.ended, s: v.muted || !(V.get.call(v) > 0), e: v.ended, w: v.readyState < 3 && !v.paused,
        b: v.videoWidth, h: v.videoHeight, r: bild(v).map(Math.round), live: v.duration === Infinity, strom: !!v.srcObject
      };
    }
    if (zusatz) { zusatz.zustand(o); }
    var s = JSON.stringify(o);
    if (s !== letzter) { letzter = s; melde(o); }
  }
  setInterval(zustand, 250);
  ['play', 'playing', 'pause', 'ended', 'volumechange', 'loadedmetadata', 'resize', 'waiting'].forEach(function (n) {
    document.addEventListener(n, function () { zustand(); }, true);
  });
  ['focusin', 'focusout', 'fullscreenchange', 'pointerup'].forEach(function (n) {
    document.addEventListener(n, function () { setTimeout(zustand, 0); }, true);
  });
  window.addEventListener('resize', function () { setTimeout(zustand, 60); });

  // ---------------------------------------------------------------- Links: Eigenes bleibt hier, Fremdes geht in den Browser des Handys
  function ziel(u) {
    try { u = new URL(u, location.href); } catch (e) { return null; }
    if (!/^https?:$/.test(u.protocol)) { return 'app'; } // intent:, twitch:, vnd.youtube: …
    if (u.pathname === '/redirect' && u.searchParams.get('q')) { return { fremd: u.href }; }
    if (/^(play\.google|apps\.apple|itunes\.apple)\.com$/.test(u.hostname)) { return 'app'; }
    return eigen(u.hostname) || u.host === location.host ? { hier: u.href } : { fremd: u.href };
  }
  document.addEventListener('click', function (ev) {
    var a = ev.target && ev.target.closest && ev.target.closest('a[href]');
    if (!a || !daheim || zusatz && zusatz.link(a, ev)) { return; }
    var z = ziel(a.getAttribute('href'));
    if (z === 'app') { ev.preventDefault(); return; }
    if (!z) { return; }
    if (z.fremd) {
      ev.preventDefault();
      ev.stopPropagation();
      if (ev.isTrusted) { melde({ t: 'extern', url: z.fremd }); }
    } else if (a.target && a.target !== '_self') {
      a.removeAttribute('target');
    }
  }, true);
  window.open = new Proxy(window.open, {
    apply: function (f, das, a) {
      if (zusatz) { zusatz.fenster(a[0], a[1]); return null; }
      var z = a[0] && ziel(a[0]);
      if (z && z.hier) { location.href = z.hier; } else if (z && z.fremd) { if (daheim) { melde({ t: 'extern', url: z.fremd }); } else { location.href = z.fremd; } }
      return null;
    }
  });
  // Bei langem Druck öffnet Chromium das Menü je nach System sofort oder erst beim Loslassen, und unter Windows zieht es Bilder und Links
  // heraus. Das Handy entscheidet selbst, wann es so weit ist, und schickt dann einen Rechtsklick mit der Maus
  window.addEventListener('contextmenu', function (ev) { if (ev.pointerType === 'touch') { ev.preventDefault(); ev.stopImmediatePropagation(); } }, true);
  window.addEventListener('dragstart', function (ev) { if (navigator.maxTouchPoints) { ev.preventDefault(); ev.stopImmediatePropagation(); } }, true);
  // Langes Drücken öffnet am Handy kein Rechtsklick-Menü – außer Discords eigenem, das dann vorher schon dran war
  (zusatz ? window : document).addEventListener('contextmenu', function (ev) { if (!schreibfeld(ev.target)) { ev.preventDefault(); } }, !zusatz);

  // ---------------------------------------------------------------- Auswahllisten: Das Aufklappen kann der eingebaute Browser nicht zeigen
  document.addEventListener('mousedown', function (ev) {
    var s = ev.target && ev.target.closest && ev.target.closest('select');
    if (!s || s.disabled || s.multiple) { return; }
    ev.preventDefault();
    auswahl(s);
  }, true);
  function auswahl(s) {
    var d = document.createElement('dialog'), dunkel = matchMedia('(prefers-color-scheme: dark)').matches;
    function stil(e, o) { for (var k in o) { e.style.setProperty(k, o[k], 'important'); } }
    stil(d, {
      position: 'fixed', margin: '0', left: '0', right: '0', top: 'auto', bottom: '0', width: '100%', 'max-width': '100%', 'max-height': '60%', padding: '8px 0 12px',
      border: '0', 'border-radius': '16px 16px 0 0', 'overflow-y': 'auto', background: dunkel ? '#26262c' : '#fff', color: dunkel ? '#fff' : '#111',
      'font': '16px sans-serif', 'box-shadow': '0 0 0 100vmax #0008', 'box-sizing': 'border-box'
    });
    function weg() { d.close(); d.remove(); }
    [].forEach.call(s.options, function (o) {
      if (o.hidden) { return; }
      var z = document.createElement('div');
      z.textContent = o.label || o.text;
      stil(z, { padding: '13px 20px', 'font-weight': o.selected ? '700' : '400', opacity: o.disabled ? '0.4' : '1', color: 'inherit' });
      z.addEventListener('click', function () {
        if (o.disabled) { return; }
        weg();
        s.value = o.value;
        s.selectedIndex = o.index;
        s.dispatchEvent(new Event('input', { bubbles: true }));
        s.dispatchEvent(new Event('change', { bubbles: true }));
      });
      d.appendChild(z);
      if (o.selected) { setTimeout(function () { z.scrollIntoView({ block: 'center' }); }, 0); }
    });
    d.addEventListener('click', function (ev) { if (ev.target === d) { weg(); } });
    document.documentElement.appendChild(d);
    d.showModal();
  }

  // ---------------------------------------------------------------- Aussehen
  function aussehen() {
    if (!E.css || !daheim) { return; }
    try {
      var b = new CSSStyleSheet();
      b.replaceSync(E.css);
      document.adoptedStyleSheets = document.adoptedStyleSheets.concat(b);
    } catch (e) { /* Seite läuft auch so */ }
  }
  aussehen();

  // ---------------------------------------------------------------- Befehle aus dem Handy
  var angehalten = null;
  window.__handyApp = {
    laut: function (v) {
      laut = v;
      [].forEach.call(document.querySelectorAll('video,audio'), anwenden);
      zustand();
    },
    pause: function () {
      var v = hauptvideo();
      angehalten = v && !v.paused ? v : angehalten;
      [].forEach.call(document.querySelectorAll('video,audio'), function (e) { e.pause(); });
      zustand();
    },
    /** Nur weiter, was {@code pause} angehalten hat. */
    weiter: function () {
      if (angehalten && angehalten.isConnected) { angehalten.play().catch(function () { }); }
      angehalten = null;
    },
    umschalten: function () {
      var v = hauptvideo();
      angehalten = null;
      if (v) { if (v.paused) { v.play().catch(function () { }); } else { v.pause(); } }
    },
    spulen: function (s) {
      var v = hauptvideo();
      if (!v || !v.seekable.length) { return; }
      var z = Math.max(v.seekable.start(0), Math.min(v.seekable.end(v.seekable.length - 1), v.currentTime + s));
      if (isFinite(z)) { v.currentTime = z; }
    },
    vollbildAus: function () { if (document.fullscreenElement) { document.exitFullscreen(); } },
    /** Fürs kleine Fenster muss das Video auf der Seite zu sehen sein, nicht weggerollt. */
    insBild: function () {
      var v = hauptvideo();
      v = v || [].filter.call(document.querySelectorAll('video'), function (e) { return !e.paused; })[0];
      if (!v) { return; }
      var r = v.getBoundingClientRect();
      if (r.width && flaeche(r) < r.width * r.height * 0.95) { v.scrollIntoView({ block: 'nearest', behavior: 'instant' }); }
      zustand();
    },
    zustand: zustand
  };
  if (zusatz) { Object.assign(window.__handyApp, zusatz.befehle); }
  melde({ t: 'start' });
  // „Zurück“ holt eine Seite fertig aus dem Speicher, dann läuft dieses Skript nicht noch einmal
  window.addEventListener('pageshow', function (ev) {
    if (ev.persisted) {
      ich = Date.now();
      nummer = 0;
      letzter = '';
      melde({ t: 'start' });
      zustand();
    }
  });
})();
