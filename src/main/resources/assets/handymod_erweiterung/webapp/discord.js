/*
 * Zusatz für die Discord-App, läuft zusammen mit webapp.js nur auf der obersten Seite. Fragt das Handy, bevor Discord Mikrofon,
 * Kamera oder Bildschirm bekommt, reicht Mitteilungen ans Handy weiter und meldet, ob man gerade im Sprachkanal ist.
 * Fasst weder Anmeldung noch Nachrichten an: Zugangsdaten und Chats bleiben zwischen Chromium und Discord.
 */
function ZUSATZ(melde, E) {
  'use strict';
  function sichtbar(e) {
    var r = e.getBoundingClientRect();
    return r.width > 1 && r.height > 1 && r.right > 0 && r.bottom > 0 && r.left < innerWidth && r.top < innerHeight;
  }

  // ---------------------------------------------------------------- Mikrofon, Kamera, Bildschirm: erst fragt das Handy
  var fragen = {}, fragenZahl = 0;
  function frage(was) {
    return new Promise(function (fertig) {
      var n = ++fragenZahl;
      fragen[n] = fertig;
      melde({ t: 'frage', frage: n, was: was });
    });
  }
  function nein() { return new DOMException('Permission denied', 'NotAllowedError'); }
  function zahl(c, name, sonst) {
    var v = c && c[name];
    if (v && typeof v === 'object') { v = v.exact || v.ideal || v.max; }
    return v > 0 ? Math.round(v) : sonst;
  }
  var mikro = [], schirm = [];
  var P = window.MediaDevices && MediaDevices.prototype;
  if (P && P.getUserMedia) {
    var holen = P.getUserMedia, teilen = P.getDisplayMedia;
    P.getUserMedia = function getUserMedia(c) {
      var das = this;
      c = c || {};
      return frage(c.video ? (c.audio ? 'beides' : 'kamera') : 'mikrofon').then(function (a) {
        if (!a) { throw nein(); }
        return holen.call(das, c);
      }).then(function (s) {
        mikro = mikro.filter(lebt).concat(s.getAudioTracks());
        return s;
      });
    };
    P.getDisplayMedia = function getDisplayMedia(c) {
      var das = this, v = c && typeof c.video === 'object' ? c.video : {};
      return frage('bildschirm').then(function (a) {
        if (!a) { throw nein(); }
        // Nur das Minecraft-Fenster: Alles andere auf dem PC bleibt privat
        return typeof a === 'string' ? holen.call(das, { video: { mandatory: {
          chromeMediaSource: 'desktop', chromeMediaSourceId: a, maxWidth: zahl(v, 'width', 1920), maxHeight: zahl(v, 'height', 1080),
          maxFrameRate: zahl(v, 'frameRate', 30)
        } } }) : teilen.call(das, { video: c && c.video || true });
      }).then(function (s) {
        schirm = schirm.filter(lebt).concat(s.getVideoTracks());
        return s;
      });
    };
  }
  function lebt(t) { return t.readyState === 'live'; }

  // ---------------------------------------------------------------- Im Sprachkanal?
  var leitungen = [], PC = window.RTCPeerConnection;
  if (PC) {
    var Neu = class RTCPeerConnection extends PC {
      constructor() {
        super(...arguments);
        leitungen = leitungen.filter(function (l) { return l.connectionState !== 'closed'; }).concat(this);
      }
    };
    window.RTCPeerConnection = Neu;
    if (window.webkitRTCPeerConnection) { window.webkitRTCPeerConnection = Neu; }
  }

  // ---------------------------------------------------------------- Mitteilungen erscheinen auf dem Handy
  var mitteilungen = new Map(), mitteilungenZahl = 0;
  var Mitteilung = class Notification extends EventTarget {
    constructor(titel, o) {
      super();
      o = o || {};
      this.title = String(titel);
      this.body = String(o.body || '');
      this.tag = String(o.tag || '');
      this.icon = String(o.icon || '');
      this.data = o.data;
      this.silent = !!o.silent;
      this.onclick = this.onclose = this.onshow = this.onerror = null;
      this.__nr = ++mitteilungenZahl;
      mitteilungen.set(this.__nr, this);
      if (mitteilungen.size > 60) { mitteilungen.delete(mitteilungen.keys().next().value); }
      melde({ t: 'mitteilung', mitteilung: this.__nr, titel: this.title.slice(0, 120), text: this.body.slice(0, 300) });
      setTimeout(ereignis, 0, this, 'show');
    }
    close() { if (mitteilungen.delete(this.__nr)) { ereignis(this, 'close'); } }
    static get permission() { return 'granted'; }
    static get maxActions() { return 0; }
    static requestPermission(f) { if (f) { f('granted'); } return Promise.resolve('granted'); }
  };
  function ereignis(m, art) {
    var e = new Event(art);
    if (typeof m['on' + art] === 'function') { try { m['on' + art](e); } catch (x) { console.error(x); } }
    m.dispatchEvent(e);
  }
  Object.defineProperty(window, 'Notification', { value: Mitteilung, configurable: true, writable: true });

  // Im Browser sind Discords Mitteilungen von Haus aus aus. Einmal einschalten; danach gilt, was man in Discord selbst einstellt
  try {
    var speicher = window.localStorage;
    if (!speicher.getItem('handymod-mitteilungen')) {
      var alt = JSON.parse(speicher.getItem('notifications') || '{"_state":{},"_version":1}');
      if (alt && alt._state) {
        alt._state.desktopType = 'ALL';
        speicher.setItem('notifications', JSON.stringify(alt));
        speicher.setItem('handymod-mitteilungen', '1');
      }
    }
  } catch (e) { /* dann eben in den Einstellungen von Discord */ }

  // ---------------------------------------------------------------- Zurück: Menü oder Fenster zu, dann die Kanalliste
  // Hinweisblasen („Neu: …“) schließt Escape nicht, nur ihr eigener Knopf. Gemerkt am Text, weil Discord sie laufend neu aufbaut
  var klebt = new Set();
  function offene() {
    return [].filter.call(document.querySelectorAll('[aria-modal="true"],[role="menu"],[role="dialog"]'), sichtbar);
  }
  function kennung(e) { return e.textContent.slice(0, 80); }
  function darueber() { return offene().some(function (e) { return !klebt.has(kennung(e)); }); }
  function blasen() { return offene().filter(function (e) { return e.getAttribute('role') === 'dialog' && e.getAttribute('aria-modal') !== 'true'; }).map(kennung); }

  var ZURUECK = /^(zurück|back|retour|atrás|volver|voltar|indietro|terug|wstecz|zpět|geri|tillbaka|tilbage|назад|戻る|뒤로|返回)$/i;
  /** Der Pfeil oben links in Fenstern mit mehreren Ebenen, oder null. */
  function zurueckKnopf() {
    return [].filter.call(document.querySelectorAll('button[aria-label]'), function (b) {
      var r = b.getBoundingClientRect(), o = r.width && document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2);
      return r.left < 60 && r.top < 80 && ZURUECK.test(b.getAttribute('aria-label')) && o && b.contains(o);
    })[0] || null;
  }

  // ---------------------------------------------------------------- Menüs ganz ins Bild: Discord rechnet nicht mit so schmalen Fenstern
  function einpassen() {
    offene().forEach(function (e) {
      var r = e.getBoundingClientRect(), v = /^(-?[\d.]+)px(?: (-?[\d.]+)px)?$/.exec(e.style.translate || '0px 0px') || [0, 0, 0];
      if (r.width > innerWidth || r.height > innerHeight) { return; }
      // Was die ganze Breite oder Höhe füllt, soll am Rand liegen
      var dx = r.width > innerWidth - 8 ? 0 : r.right > innerWidth - 4 ? innerWidth - 4 - r.right : r.left < 4 ? 4 - r.left : 0;
      var dy = r.height > innerHeight - 8 ? 0 : r.bottom > innerHeight - 4 ? innerHeight - 4 - r.bottom : r.top < 4 ? 4 - r.top : 0;
      if (Math.abs(dx) > 1 || Math.abs(dy) > 1) { e.style.translate = (+v[1] + dx) + 'px ' + (+(v[2] || 0) + dy) + 'px'; }
    });
  }
  ['click', 'contextmenu'].forEach(function (n) {
    window.addEventListener(n, function () { [30, 120, 300].forEach(function (t) { setTimeout(einpassen, t); }); }, true);
  });
  function kanalliste() {
    var k = document.querySelector('button[class*="amburger"],section[class*="themedMobile"] button');
    return k && sichtbar(k) ? k : null;
  }

  // ---------------------------------------------------------------- Regler, die nur eine Maus kennen
  // Ältere Regler von Discord (z. B. Mikrofonempfindlichkeit) reagieren auf keinen Finger. Für sie wird aus der Berührung wieder eine Maus
  var griff = null, gezogen = false;
  function maus(art, p) {
    griff.dispatchEvent(new MouseEvent(art, { bubbles: true, cancelable: true, composed: true, view: window, button: 0, buttons: art === 'mousedown' || art === 'mousemove' ? 1 : 0,
      clientX: p.clientX, clientY: p.clientY, screenX: p.screenX, screenY: p.screenY, detail: 1 }));
  }
  window.addEventListener('touchstart', function (ev) {
    var r = ev.touches.length === 1 && ev.target.closest && ev.target.closest('[role="slider"]');
    griff = r && r.tagName !== 'INPUT' && !r.querySelector('input') ? ev.target : null;
    gezogen = false;
    if (griff) { ev.preventDefault(); maus('mousedown', ev.touches[0]); }
  }, { capture: true, passive: false });
  window.addEventListener('touchmove', function (ev) {
    if (griff) { ev.preventDefault(); gezogen = true; maus('mousemove', ev.touches[0]); }
  }, { capture: true, passive: false });
  ['touchend', 'touchcancel'].forEach(function (n) {
    window.addEventListener(n, function (ev) {
      if (!griff) { return; }
      ev.preventDefault();
      maus('mouseup', ev.changedTouches[0]);
      if (n === 'touchend' && !gezogen) { maus('click', ev.changedTouches[0]); }
      griff = null;
    }, { capture: true, passive: false });
  });

  // ---------------------------------------------------------------- Enter schickt ab
  // In der Handy-Ansicht macht Enter eine neue Zeile, weil echte Handys keine Taste dafür haben. Umschalt+Enter bleibt neue Zeile.
  window.addEventListener('keydown', function (ev) {
    var f = ev.target;
    if (ev.key !== 'Enter' || ev.shiftKey || ev.ctrlKey || ev.altKey || ev.isComposing || !f || f.tagName !== 'TEXTAREA') { return; }
    var form = f.closest('form');
    if (!form || form.querySelector('[role="listbox"],[role="option"]')) { return; } // Vorschläge (@Name, :emoji:) nimmt Discord selbst an
    var k = [].filter.call(form.querySelectorAll('button,[role="button"]'), sichtbar).pop();
    if (!k) { return; }
    ev.preventDefault();
    ev.stopImmediatePropagation();
    if (!k.disabled && k.getAttribute('aria-disabled') !== 'true') { k.click(); }
  }, true);

  // ---------------------------------------------------------------- Links
  var DATEI = /^(cdn|media)\.discordapp\.(com|net)$/;
  var DRIN = /^\/(channels|app|login|register|invite|oauth2|verify|reset|authorize-ip|disable|mfa|ra|handoff|gifts|template)(\/|$)/;
  function drin(u) { return u.host === location.host || u.hostname === 'discord.com' && DRIN.test(u.pathname) || /(^|\.)discord\.gg$/.test(u.hostname); }
  /** @return true, wenn der Link erledigt ist */
  function link(a, ev) {
    if (a.hasAttribute('download') || a.protocol === 'blob:') { return true; } // legt Discord selbst als Datei ab
    if (!/^https?:$/.test(a.protocol)) { return false; }
    var u = new URL(a.href);
    var datei = DATEI.test(u.hostname) && u.pathname.indexOf('/attachments/') === 0;
    if (!datei && drin(u) && (u.host !== location.host || DRIN.test(u.pathname))) { return false; }
    ev.preventDefault();
    ev.stopPropagation();
    if (ev.isTrusted) { melde({ t: datei ? 'laden' : 'extern', url: u.href }); }
    return true;
  }
  function fenster(url, name) {
    if (/popout/i.test(String(name || '') + String(url || ''))) { melde({ t: 'klein' }); return; } // eigenes Fenster = kleines Fenster im Spiel
    var u;
    try { u = new URL(url || 'about:blank', location.href); } catch (e) { return; }
    if (!/^https?:$/.test(u.protocol)) { return; }
    if (DATEI.test(u.hostname) && u.pathname.indexOf('/attachments/') === 0) { melde({ t: 'laden', url: u.href }); } else { melde({ t: 'extern', url: u.href }); }
  }

  return {
    link: link,
    fenster: fenster,
    zustand: function (o) {
      var an = leitungen.some(function (l) { return l.connectionState === 'connected'; });
      o.sprache = an;
      o.stumm = !mikro.some(function (t) { return lebt(t) && t.enabled; });
      o.teilt = schirm.some(lebt);
      einpassen();
      o.tiefe = darueber() ? 2 : kanalliste() ? 1 : 0;
    },
    /** Eigene Übertragung und eigene Kamera sind nicht das, was man anschauen will. */
    eigenes: function (v) {
      var t = v.srcObject && v.srcObject.getVideoTracks && v.srcObject.getVideoTracks()[0];
      return !!t && schirm.some(function (s) { return s === t || s.id === t.id; });
    },
    befehle: {
      antwort: function (n, a) {
        var f = fragen[n];
        delete fragen[n];
        if (f) { f(a); }
      },
      mitteilung: function (n) {
        var m = mitteilungen.get(n);
        if (m) { window.focus(); ereignis(m, 'click'); }
      },
      zurueck: function () {
        if (darueber()) {
          var eins = zurueckKnopf();
          if (eins) { eins.click(); return; } // in den Einstellungen erst zur Übersicht; Escape schlösse gleich alles
          var davor = blasen();
          melde({ t: 'esc' });
          [500, 1500].forEach(function (t) {
            setTimeout(function () { blasen().forEach(function (k) { if (davor.indexOf(k) >= 0) { klebt.add(k); } }); }, t);
          });
          return;
        }
        var k = kanalliste();
        if (k) {
          if (document.activeElement) { document.activeElement.blur(); } // sonst tippt man in ein Feld, das nicht mehr zu sehen ist
          k.click();
        }
      }
    }
  };
}
