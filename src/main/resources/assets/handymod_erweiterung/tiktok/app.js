/*
 * Läuft in TikToks Webseite, bevor sie selbst startet. Baut die PC-Ansicht zum Handyformat um und verbindet sie mit der
 * TikTok-App der HandyMod: Die Seite meldet, was unter der Maus liegt, die App schickt Befehle („nächstes Video“).
 * Liest keine Passwörter und keine Cookies.
 */
(function () {
  'use strict';
  if (window.top !== window || window.__handyTikTok) return;
  // Nur auf TikTok selbst, nicht auf fremden Seiten (z. B. bei „Weiter mit …“)
  if (!/(^|\.)tiktok\.com$/.test(location.hostname) && location.host !== window.__handyHost) return;

  // Nachrichten an die App: Diese Adresse fängt die HandyMod ab, die Anfrage verlässt den PC nicht
  var holen = window.fetch.bind(window);
  function melde(o) {
    holen('__HANDY_POST__?' + encodeURIComponent(JSON.stringify(o)), { cache: 'no-store', credentials: 'omit' }).catch(function () { });
  }

  // MP4 mit H.264 wandelt die HandyMod um. Bei HEVC und TikToks eigenen Formaten bleibt es beim „nein“ von Chromium,
  // sonst schickt TikTok Fassungen, die viel länger zum Umwandeln brauchen oder gar kein Bild haben.
  try {
    var alt = HTMLMediaElement.prototype.canPlayType;
    HTMLMediaElement.prototype.canPlayType = function (t) {
      var r = alt.call(this, t);
      return !r && /^(video|audio)\/(mp4|quicktime|x-m4v)/i.test(t || '') && !/hvc|hev1|bvc|dvh|vvc/i.test(t) ? 'probably' : r;
    };
    window.__handyShim = 1;
  } catch (e) { /* Seite läuft auch so */ }
  // Mit Media Source holt TikTok das Video erst in Häppchen, scheitert am fehlenden H.264 und lädt dann alles noch einmal als
  // ganze Datei. Ohne nimmt es gleich die ganze Datei: Das spart bei jedem Video über eine Sekunde.
  ['MediaSource', 'ManagedMediaSource', 'WebKitMediaSource', 'SourceBuffer', 'ManagedSourceBuffer'].forEach(function (n) {
    try { delete window[n]; } catch (e) { /* bleibt */ }
  });

  // ---------------------------------------------------------------- Anhalten
  // Ist die App zu oder die Seite nur im Voraus geladen, darf nichts spielen. Das gilt auch für die Musik unter Fotos, die TikTok
  // nicht in die Seite hängt; darum hier mitzählen, was gerade läuft.
  var angehalten = document.visibilityState === 'hidden', laeuft = new Set(), gleich = new Set();
  function merken(e) {
    laeuft.add(e);
    if (e.handyMerkt) return;
    e.handyMerkt = 1;
    e.addEventListener('play', function () { laeuft.add(e); });
    ['pause', 'ended', 'emptied'].forEach(function (n) { e.addEventListener(n, function () { laeuft.delete(e); }); });
  }
  function anhalten(e) { gleich.add(e); e.pause(); }
  // Was mit autoplay in die Seite kommt, liefe sonst einen Moment, bevor es angehalten wird
  var neues = new MutationObserver(function (liste) {
    liste.forEach(function (m) {
      m.addedNodes.forEach(function (n) {
        if (n.nodeType !== 1) return;
        [n].concat(Array.from(n.querySelectorAll('video,audio'))).forEach(function (e) {
          if (e instanceof HTMLMediaElement && e.autoplay) { e.autoplay = false; merken(e); anhalten(e); }
        });
      });
    });
  });
  var abspielen = HTMLMediaElement.prototype.play;
  HTMLMediaElement.prototype.play = function () {
    merken(this);
    var p = abspielen.apply(this, arguments);
    if (angehalten) anhalten(this);
    return p;
  };
  document.addEventListener('play', function (ev) {
    if (!(ev.target instanceof HTMLMediaElement)) return;
    merken(ev.target);
    if (angehalten) anhalten(ev.target);
  }, true);

  function q(s, w) { return (w || document).querySelector(s); }
  function sichtbar(e) { if (!e) return false; var r = e.getBoundingClientRect(); return r.width > 0 && r.height > 0; }

  // ---------------------------------------------------------------- Aussehen
  var stil = null;
  function aussehen() {
    if (stil || !window.__handyCss) return;
    try {
      stil = new CSSStyleSheet();
      stil.replaceSync(window.__handyCss);
      document.adoptedStyleSheets = document.adoptedStyleSheets.concat(stil);
    } catch (e) { stil = null; }
  }

  // ---------------------------------------------------------------- Was liegt unter der Maus?
  var ROH = '[id*="captcha" i],[class*="captcha" i],[class*="secsdk" i],[role="slider"],input[type="range"],iframe,'
    + '[data-e2e="anchoring-progress-bar"],[class*="DivSeekBar"],[class*="DivVideoProgress"],[class*="DivProgressBar"]';
  var VIDEO = '[data-e2e="feed-video"],[data-e2e="anchoring-player-column"],[data-e2e="anchoring-chrome-host"],[data-e2e="browse-video"],'
    + 'article[data-e2e="recommend-list-item-container"],[class*="DivVideoContainer"],[class*="DivVideoPlayerContainer"]';
  var KNOPF = 'button,a,[role="button"],[data-e2e$="-icon"],[data-e2e="multiline-text-content"]';
  var DIALOG = '[role="dialog"],[id*="login-modal"],[class*="DivModalContainer"]';

  function rollbar(e) {
    for (; e && e !== document.body; e = e.parentElement) {
      if (e.scrollHeight > e.clientHeight + 4) {
        var o = getComputedStyle(e).overflowY;
        if (o === 'auto' || o === 'scroll') return e;
      }
    }
    return null;
  }

  function art(e) {
    if (!e || !e.closest) return 'liste';
    if (e.closest(ROH)) return 'roh';
    if (e.closest(DIALOG)) return 'liste';
    var v = e.closest(VIDEO);
    if (v) {
      var r = rollbar(e); // z. B. aufgeklappte Beschreibung oder Kommentare über dem Video
      if (r && v.contains(r) && r !== v && !r.querySelector('video')) return 'liste';
      return e.closest(KNOPF) ? 'knopf' : 'video';
    }
    return 'liste';
  }

  function schreibfeld(e) {
    return !!e && (e.isContentEditable || e.tagName === 'TEXTAREA'
      || (e.tagName === 'INPUT' && !/^(button|submit|checkbox|radio|range|file|image|reset|color)$/i.test(e.type)));
  }

  // ---------------------------------------------------------------- Seitenleiste
  // Der Stil blendet sie aus. Baut TikTok die Seite wieder um, greift er vielleicht nicht mehr: dann hier den Kasten suchen,
  // in dem das Menü steckt, aber nicht der Inhalt.
  var INHALT = 'main,[id^="main-content"],[data-e2e="user-page"],#grid-main,video,[role="dialog"]';
  function seitenleiste() {
    var e = q('[data-e2e="nav-foryou"]') || q('[data-e2e="tiktok-logo"]');
    if (!sichtbar(e) || e.closest('[role="dialog"]') || e.closest('[data-handy-weg]')) return;
    while (e.parentElement && e.parentElement.id !== 'app' && e.parentElement !== document.body && !q(INHALT, e.parentElement)) e = e.parentElement;
    if (!q(INHALT, e)) e.setAttribute('data-handy-weg', '');
  }

  // ---------------------------------------------------------------- Suche: TikToks Suchfeld steckt in der Seitenleiste
  var suche = null;
  function sucheBauen() {
    if (suche && suche.isConnected) return suche;
    var f = document.createElement('form'), zurueck = document.createElement('button'), feld = document.createElement('input'), los = document.createElement('button');
    f.id = 'handy-suche';
    zurueck.type = 'button'; zurueck.className = 'zurueck'; zurueck.textContent = '\u2039';
    zurueck.addEventListener('click', function () { history.back(); });
    feld.type = 'text'; feld.placeholder = 'Suchen'; feld.autocomplete = 'off'; feld.spellcheck = false;
    los.type = 'submit'; los.textContent = 'Suchen';
    f.append(zurueck, feld, los);
    f.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var t = feld.value.trim();
      if (t) location.href = '/search?q=' + encodeURIComponent(t);
    });
    document.body.appendChild(f);
    return suche = f;
  }
  function sucheZeigen(an) {
    if (!document.body) return;
    document.body.classList.toggle('handy-mit-suche', an);
    if (!an) { if (suche) suche.remove(); return; }
    var neu = !suche || !suche.isConnected;
    var f = sucheBauen(), feld = q('input', f), treffer = /^\/search/.test(location.pathname);
    f.classList.toggle('mit-zurueck', treffer);
    if (neu) feld.value = treffer && new URLSearchParams(location.search).get('q') || '';
    if (sucheGleich()) { sucheGleich(false); feld.focus(); }
  }
  // Von der Lupe her soll man sofort lostippen können, auch wenn TikTok dafür eine neue Seite lädt
  function sucheGleich(an) {
    try {
      if (an === undefined) return sessionStorage.getItem('handy-suche') === '1';
      if (an) sessionStorage.setItem('handy-suche', '1'); else sessionStorage.removeItem('handy-suche');
    } catch (e) { /* dann eben einmal tippen */ }
    return false;
  }

  // ---------------------------------------------------------------- Läuft der Ton, aber das Bild steht?
  // Sollte nie vorkommen. Falls doch: erst an derselben Stelle neu ansetzen, dann das Video neu umwandeln lassen.
  var wacht = { v: null, src: '', bilder: 0, zeit: 0, stufe: 0 };
  function bildPruefen() {
    var v = aktivesVideo();
    if (!v || v.paused || v.seeking || v.readyState < 3 || !v.videoWidth || document.visibilityState !== 'visible') { wacht.v = null; return; }
    var n = v.getVideoPlaybackQuality().totalVideoFrames, src = v.currentSrc.replace(/#.*$/, '');
    if (v !== wacht.v || src !== wacht.src || n !== wacht.bilder || v.currentTime < wacht.zeit) {
      wacht = { v: v, src: src, bilder: n, zeit: v.currentTime, stufe: src === wacht.src ? wacht.stufe : 0 };
      return;
    }
    if (v.currentTime - wacht.zeit < 1.2 || wacht.stufe > 1) return;
    wacht.stufe++;
    wacht.v = null;
    melde({ t: 'haengt', src: src, stufe: wacht.stufe, zeit: Math.round(v.currentTime * 10) / 10, bilder: n, breite: v.videoWidth });
    if (wacht.stufe === 1) v.currentTime = v.currentTime; else setTimeout(function () { neuLaden(v, src); }, 200);
  }
  // Mit src fragt Chromium wirklich neu an: Eine bekannte Adresse nimmt es minutenlang aus seinem eigenen Speicher
  function neuLaden(v, src) {
    var stelle = v.currentTime, lief = !v.paused;
    if (src) v.src = src + '#' + Date.now(); else v.load();
    if (stelle > 1) v.addEventListener('loadedmetadata', function () { v.currentTime = stelle; }, { once: true });
    if (lief) v.play().catch(function () { });
  }

  // ---------------------------------------------------------------- Zustand melden (nur bei Änderung)
  var letzter = '';
  var unterMaus = 'liste';
  function bereich() {
    var p = location.pathname;
    if (/^\/login|^\/signup/.test(p)) return 'anmelden';
    if (p === '/' || /^\/(foryou|[a-z]{2}(-[A-Z]{2})?\/?$)/.test(p)) return 'start';
    if (/^\/following/.test(p)) return 'folge';
    if (/^\/(explore|search|tag|music|discover|topics)/.test(p)) return 'entdecken';
    if (/^\/messages/.test(p)) return 'postfach';
    if (/^\/@[^/]+\/?$/.test(p)) return 'profil';
    if (/^\/(tiktokstudio|upload|creator)/.test(p)) return 'hochladen';
    return 'andere';
  }
  // „Weiter mit Google/Facebook/Apple“ braucht ein zweites Fenster, das es hier nicht gibt – tote Knöpfe ausblenden
  function toteKnoepfe() {
    [].forEach.call(document.querySelectorAll('[data-e2e="channel-item"]:not([data-handy])'), function (e) {
      e.setAttribute('data-handy', '1');
      if (/facebook|google|apple|line|kakao|twitter|instagram/i.test(e.textContent)) e.style.setProperty('display', 'none', 'important');
    });
  }

  function zustand() {
    aussehen();
    toteKnoepfe();
    seitenleiste();
    var b = bereich();
    var vollbild = !!q('[data-e2e="anchoring-player-column"],[data-e2e="browse-video"],article[data-e2e="recommend-list-item-container"]');
    if (document.body) document.body.classList.toggle('handy-seite', !vollbild && b !== 'hochladen');
    var mitSuche = !vollbild && /^\/(explore|search)/.test(location.pathname);
    sucheZeigen(mitSuche);
    var gast = !!q('[data-e2e="top-login-button"],#header-login-button,#top-right-login-button');
    var o = {
      t: 'zustand', art: unterMaus, bereich: b, video: vollbild, tippt: schreibfeld(document.activeElement),
      gast: gast, da: !!q('#app') && (vollbild || gast || !!q('[data-e2e="nav-profile"]') || b === 'anmelden'),
      suche: mitSuche, angehalten: angehalten,
      dialog: [].some.call(document.querySelectorAll('[role="dialog"],[data-e2e="login-modal"],[id*="captcha" i]'), sichtbar),
      ton: Array.from(laeuft).some(function (v) { return !v.paused && !v.muted && v.volume > 0; })
    };
    var s = JSON.stringify(o);
    if (s !== letzter) { letzter = s; melde(o); }
  }

  function maus(ev) {
    var a = art(ev.target);
    if (a !== unterMaus) { unterMaus = a; zustand(); }
  }
  window.addEventListener('mousemove', maus, true);
  window.addEventListener('mouseover', maus, true);
  window.addEventListener('focusin', function () { zustand(); }, true);
  window.addEventListener('focusout', function () { setTimeout(zustand, 0); }, true);
  // Spulen: Die App lässt die Umwandlung dann mit voller Kraft laufen
  document.addEventListener('seeking', function (ev) {
    if (ev.target && ev.target.currentTime > 1) melde({ t: 'spulen', src: String(ev.target.currentSrc || '') });
  }, true);
  // Reißt ein Video mittendrin ab (Leitung weg, neu umgewandelt), an derselben Stelle neu laden – höchstens zweimal
  document.addEventListener('error', function (ev) {
    var v = ev.target;
    if (!(v instanceof HTMLMediaElement) || !v.error || (v.error.code !== 2 && v.error.code !== 3) || !/^https?:/.test(v.currentSrc)) return;
    if (v.handyVon !== v.currentSrc) { v.handyVon = v.currentSrc; v.handyMal = 0; }
    if (v.handyMal++ >= 2) return;
    ev.stopImmediatePropagation();
    neuLaden(v);
  }, true);
  setInterval(function () { zustand(); bildPruefen(); }, 400);

  // Neue Tabs gibt es im Handy nicht: TikTok-Seiten hier öffnen, fremde im Browser des Handys
  document.addEventListener('click', function (ev) {
    var a = ev.target && ev.target.closest && ev.target.closest('a[target="_blank"][href]');
    if (!a || !/^https?:$/.test(a.protocol)) return;
    if (/(^|\.)tiktok\.com$/.test(a.hostname) && !/^\/link\//.test(a.pathname)) { a.removeAttribute('target'); return; }
    ev.preventDefault();
    if (ev.isTrusted) melde({ t: 'extern', url: a.href });
  }, true);

  // ---------------------------------------------------------------- Befehle aus der App
  function druecke(sel) {
    var e = q(sel);
    if (!e) return false;
    (e.closest('a,button,[role="button"]') || q('a,button', e) || e).click();
    return true;
  }
  function aktivesVideo() {
    var v = [].slice.call(document.querySelectorAll('video')), best = null, flaeche = 0;
    v.forEach(function (e) {
      var r = e.getBoundingClientRect();
      var f = Math.max(0, Math.min(r.right, innerWidth) - Math.max(r.left, 0)) * Math.max(0, Math.min(r.bottom, innerHeight) - Math.max(r.top, 0));
      if (f > flaeche) { flaeche = f; best = e; }
    });
    return best;
  }
  window.__handyTikTok = {
    weiter: function (richtung) {
      if (richtung > 0 ? druecke('[data-e2e="feed-navigation-next"],[data-e2e="arrow-right"]')
        : druecke('[data-e2e="feed-navigation-prev"],[data-e2e="arrow-left"]')) return;
      var k = richtung > 0 ? 'ArrowDown' : 'ArrowUp', c = richtung > 0 ? 40 : 38;
      document.dispatchEvent(new KeyboardEvent('keydown', { key: k, code: k, keyCode: c, which: c, bubbles: true }));
    },
    gefaellt: function () {
      var e = q('[data-e2e="like-icon"],[data-e2e="browse-like-icon"]');
      var k = e && (e.closest('button') || q('button', e) || e);
      // nur geben, nie wegnehmen
      if (k && k.getAttribute('aria-pressed') !== 'true' && e.getAttribute('aria-pressed') !== 'true') k.click();
    },
    gehe: function (ziel) {
      var n = { start: 'nav-foryou', folge: 'nav-following', entdecken: 'nav-explore', postfach: 'nav-messages', profil: 'nav-profile' }[ziel];
      if (n && druecke('[data-e2e="' + n + '"]')) return;
      if (ziel === 'suche') { sucheGleich(true); if (!druecke('[data-e2e="nav-explore"]')) location.href = '/explore'; return; }
      var u = { hochladen: '/tiktokstudio/upload?from=webapp', start: '/foryou', folge: '/following', entdecken: '/explore', postfach: '/messages', profil: '/profile' }[ziel];
      if (u) location.href = u;
    },
    pausieren: function () { var v = aktivesVideo(); if (v) { if (v.paused) v.play().catch(function () { }); else v.pause(); } },
    pause: function () {
      angehalten = true;
      Array.from(laeuft).forEach(anhalten);
      neues.observe(document, { childList: true, subtree: true });
      zustand();
    },
    spiel: function () {
      angehalten = false;
      neues.disconnect();
      var l = Array.from(gleich);
      gleich.clear();
      l.forEach(function (e) { if (e.isConnected || e instanceof HTMLAudioElement) e.play().catch(function () { }); });
      zustand();
    }
  };
  melde({ t: 'start' });
  // Die ersten Videos stehen schon im HTML – sofort Bescheid geben, damit ihr Anfang bereitliegt, wenn TikTok sie braucht
  var daten = new MutationObserver(function () {
    var e = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
    if (e && (e.nextSibling || document.readyState !== 'loading')) { daten.disconnect(); melde({ t: 'daten' }); }
  });
  daten.observe(document, { childList: true, subtree: true });
})();
