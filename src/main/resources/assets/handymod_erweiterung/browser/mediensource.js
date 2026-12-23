/*
 * Brücke für Seiten, die ihr Video stückweise an den Player geben (Media Source): Das eingebaute Chromium kann kein
 * H.264/AAC. Dieses Skript sagt der Seite, dass es geht, reicht die Stücke an die HandyMod weiter (MedienStrom.java) und gibt
 * dem echten Player, was von dort umgewandelt zurückkommt. Alles andere (VP9, AV1, Opus) läuft unberührt.
 * Es läuft vor den Skripten der Seite. __HANDY_POST__ ist eine geheime Adresse, die nie ins Internet geht.
 */
(function () {
  'use strict';
  var PFAD = '__HANDY_POST__/strom';
  var welt = self;
  var MS = welt.MediaSource;
  if (!MS || !MS.isTypeSupported || welt.__handyStrom) {
    return;
  }
  Object.defineProperty(welt, '__handyStrom', { value: 1 });
  var holen = welt.fetch.bind(welt);
  var nummer = 0;
  var kennung = Math.random().toString(36).slice(2) + Date.now().toString(36);

  // ---------------------------------------------------------------- was sich umwandeln lässt

  var echterTyp = MS.isTypeSupported.bind(MS);

  function codecs(typ) {
    var m = /^\s*(?:video|audio)\/mp4\s*;\s*codecs\s*=\s*"?([^";]*)"?/i.exec(String(typ || ''));
    return m ? m[1].split(',').map(function (c) { return c.trim().toLowerCase(); }) : [];
  }

  /** {bild, ton}, wenn dieser Typ umgewandelt werden muss und kann, sonst null. */
  function umwandeln(typ) {
    var l = codecs(typ);
    if (!l.length || echterTyp(typ)) {
      return null;
    }
    var r = { bild: false, ton: false };
    for (var i = 0; i < l.length; i++) {
      if (/^avc[13](\.|$)/.test(l[i])) {
        r.bild = true;
      } else if (/^mp4a(\.40|\.67|$)/.test(l[i])) {
        r.ton = true;
      } else {
        return null;
      }
    }
    return r;
  }

  function neuerTyp(art) {
    return art.bild ? 'video/webm; codecs="' + (art.ton ? 'vp8,opus' : 'vp8') + '"' : 'audio/webm; codecs="opus"';
  }

  MS.isTypeSupported = new Proxy(MS.isTypeSupported, {
    apply: function (f, das, a) {
      return echterTyp(a[0]) || !!umwandeln(a[0]);
    }
  });
  // In einem Hintergrundprozess der Seite käme dieses Skript nicht an den Puffer; dann nimmt der Player den normalen Weg
  try {
    Object.defineProperty(MS, 'canConstructInDedicatedWorker', { get: function () { return false; }, configurable: true });
  } catch (e) { /* dann eben nicht */ }

  function faehigkeiten(nav) {
    var mc = nav && nav.mediaCapabilities;
    if (!mc || !mc.decodingInfo) {
      return;
    }
    var echt = mc.decodingInfo.bind(mc);
    Object.getPrototypeOf(mc).decodingInfo = new Proxy(mc.decodingInfo, {
      apply: function (f, das, a) {
        var c = a[0] || {};
        var teile = [c.video, c.audio].filter(Boolean);
        var fremd = c.type === 'media-source' && !c.keySystemConfiguration && teile.some(function (t) { return umwandeln(t.contentType); });
        var geht = fremd && teile.every(function (t) { return umwandeln(t.contentType) || echterTyp(t.contentType); });
        if (!geht) {
          return echt(c);
        }
        return Promise.resolve({ supported: true, smooth: true, powerEfficient: false, keySystemAccess: null, configuration: c });
      }
    });
  }
  faehigkeiten(welt.navigator);

  if (typeof welt.document === 'undefined') {
    return; // im Hintergrundprozess reicht die Auskunft
  }

  // ---------------------------------------------------------------- dieselbe Auskunft in Hintergrundprozessen der Seite

  var ICH = '__HANDY_ICH__';
  if (welt.Worker && ICH.length > 40) {
    welt.Worker = new Proxy(welt.Worker, {
      construct: function (W, a, neu) {
        try {
          var u = String(a[0]);
          if (u.indexOf('blob:') === 0) {
            var x = new XMLHttpRequest();
            x.open('GET', u, false);
            x.send();
            var b = URL.createObjectURL(new Blob([ICH + '\n' + x.responseText], { type: 'text/javascript' }));
            return Reflect.construct(W, [b].concat(Array.prototype.slice.call(a, 1)), neu);
          }
        } catch (e) { /* dann unverändert */ }
        return Reflect.construct(W, a, neu);
      }
    });
  }

  // ---------------------------------------------------------------- Puffer

  var SP = welt.SourceBuffer.prototype;
  var MP = MS.prototype;
  var hoeren = EventTarget.prototype.addEventListener;
  var feld = function (p, n) { return Object.getOwnPropertyDescriptor(p, n); };
  var echt = {
    dazu: MP.addSourceBuffer, ende: MP.endOfStream, dauer: feld(MP, 'duration'), stand: feld(MP, 'readyState'),
    anhaengen: SP.appendBuffer, abbruch: SP.abort, weg: SP.remove, wechsel: SP.changeType,
    laeuft: feld(SP, 'updating'), versatz: feld(SP, 'timestampOffset'), inhalt: feld(SP, 'buffered')
  };
  var puffer = new WeakMap(); // echter SourceBuffer → Hülle
  var EREIGNISSE = ['updatestart', 'update', 'updateend', 'error', 'abort'];

  /** Aufgabe hinten anstellen, ohne die Bremse, die Chromium Zeitgebern in verdeckten Seiten verpasst. */
  var kanal = new MessageChannel();
  var spaeter = [];
  kanal.port1.onmessage = function () { spaeter.shift()(); };
  function bald(f) {
    spaeter.push(f);
    kanal.port2.postMessage(0);
  }

  function falsch(text) {
    return new DOMException(text, 'InvalidStateError');
  }

  // Zeiträume rechnen wir als Liste [[von, bis], …] und geben sie der Seite als TimeRanges

  function liste(r) {
    var l = [];
    for (var i = 0; i < r.length; i++) { l.push([r.start(i), r.end(i)]); }
    return l;
  }

  function vereinigt(l) {
    var r = [];
    l.slice().sort(function (a, b) { return a[0] - b[0]; }).forEach(function (z) {
      var v = r[r.length - 1];
      if (v && z[0] <= v[1] + 0.06) { v[1] = Math.max(v[1], z[1]); } else { r.push([z[0], z[1]]); }
    });
    return r;
  }

  function gemeinsam(a, b) {
    var r = [];
    a.forEach(function (x) {
      b.forEach(function (y) {
        var von = Math.max(x[0], y[0]), bis = Math.min(x[1], y[1]);
        if (bis > von) { r.push([von, bis]); }
      });
    });
    return r;
  }

  function zeitraeume(l) {
    function stelle(k) {
      return function (i) {
        i = i >>> 0;
        if (i >= l.length) { throw new DOMException('Index ' + i, 'IndexSizeError'); }
        return l[i][k];
      };
    }
    return Object.create(TimeRanges.prototype, { length: { value: l.length }, start: { value: stelle(0) }, end: { value: stelle(1) } });
  }

  function Huelle(sb, ms, art) {
    this.sb = sb;
    this.ms = ms;
    this.art = art;       // null = Chromium spielt es selbst
    this.typ = art ? neuerTyp(art) : '';
    this.nr = kennung + '-' + (++nummer);
    this.arbeitet = false; // so sieht es die Seite
    this.lauf = 0;
    this.versatz = 0;
    this.neuBeginn = false;
    this.verwerfen = false;
    this.zuhoerer = {};
    this.reihe = Promise.resolve();   // Arbeiten am echten Puffer, eine nach der anderen
    this.auslesen = Promise.resolve(); // Sitzungen, eine nach der anderen
    this.gesendet = Promise.resolve();
    this.offen = [];      // angehängt, aber noch nicht (ganz) umgewandelt: {s: Sitzung, von, bis}
    this.vorbei = {};     // Sitzungen, von denen nichts mehr kommt
    this.benutzt = false;
    this.zu = false;
    this.einrichten();
  }

  Huelle.prototype = {
    einrichten: function () {
      var h = this, sb = this.sb;
      function eigen(n, d) {
        d.configurable = true;
        Object.defineProperty(sb, n, d);
      }
      function methode(n, f) {
        eigen(n, { value: f, writable: true });
      }
      methode('appendBuffer', function (d) { h.anhaengen(d); });
      methode('abort', function () { h.abbruch(); });
      methode('remove', function (a, b) { h.entfernen(a, b); });
      methode('changeType', function (t) { h.wechsel(t); });
      eigen('updating', { get: function () { return h.arbeitet; } });
      eigen('buffered', { get: function () { return zeitraeume(h.inhalt()); } });
      eigen('timestampOffset', {
        get: function () { return h.versatz; },
        set: function (v) {
          if (h.arbeitet) { throw falsch('updating'); }
          h.versatz = +v;
          if (!h.art) { h.amPuffer(function () { echt.versatz.set.call(sb, h.versatz); }); }
        }
      });
      methode('addEventListener', function (t, f, o) {
        if (EREIGNISSE.indexOf(t) < 0) { return hoeren.call(sb, t, f, o); }
        var l = h.zuhoerer[t] = h.zuhoerer[t] || [];
        if (f && !l.some(function (z) { return z.f === f; })) { l.push({ f: f, einmal: !!(o && o.once) }); }
      });
      methode('removeEventListener', function (t, f, o) {
        if (EREIGNISSE.indexOf(t) < 0) { return EventTarget.prototype.removeEventListener.call(sb, t, f, o); }
        h.zuhoerer[t] = (h.zuhoerer[t] || []).filter(function (z) { return z.f !== f; });
      });
      EREIGNISSE.forEach(function (t) {
        var f = null;
        eigen('on' + t, { get: function () { return f; }, set: function (n) { f = typeof n === 'function' ? n : null; } });
      });
      hoeren.call(this.ms, 'sourceclose', function () { h.schliessen(); });
    },

    melden: function (t) {
      var sb = this.sb, e = new Event(t);
      ['target', 'currentTarget', 'srcElement'].forEach(function (n) { Object.defineProperty(e, n, { value: sb }); });
      var l = (this.zuhoerer[t] || []).slice();
      if (sb['on' + t]) { l.unshift({ f: sb['on' + t] }); }
      for (var i = 0; i < l.length; i++) {
        if (l[i].einmal) { sb.removeEventListener(t, l[i].f); }
        try {
          if (typeof l[i].f === 'function') { l[i].f.call(sb, e); } else { l[i].f.handleEvent(e); }
        } catch (x) {
          setTimeout(function (x) { throw x; }, 0, x);
        }
      }
    },

    /** Erst weiter, wenn der echte Puffer Zeit hat. */
    amPuffer: function (arbeit) {
      var h = this, sb = this.sb;
      var p = this.reihe.then(function () {
        return new Promise(function (gut, schlecht) {
          if (h.zu) { return schlecht(falsch('zu')); }
          var wert = arbeit();
          if (!echt.laeuft.get.call(sb)) { return gut(wert); }
          var c = new AbortController(), fehler = false;
          hoeren.call(sb, 'error', function () { fehler = true; }, { signal: c.signal });
          hoeren.call(sb, 'updateend', function () {
            c.abort();
            if (fehler) { schlecht(new Error('decode')); } else { gut(wert); }
          }, { signal: c.signal });
        });
      });
      this.reihe = p.catch(function () { });
      return p;
    },

    /** Für die Seite: Arbeit läuft, und danach die üblichen Ereignisse. */
    beginnen: function () {
      if (this.zu) { throw falsch('SourceBuffer entfernt'); }
      if (this.arbeitet) { throw falsch('updating'); }
      this.arbeitet = true;
      var h = this, lauf = ++this.lauf;
      bald(function () { if (h.lauf === lauf) { h.melden('updatestart'); } });
      return function (fehler) {
        bald(function () {
          if (h.lauf !== lauf || !h.arbeitet) { return; }
          h.arbeitet = false;
          h.melden(fehler ? 'error' : 'update');
          h.melden('updateend');
        });
      };
    },

    /**
     * Was im Puffer ist, so wie es die Seite sehen soll. ffmpeg hält immer einen kleinen Rest zurück, bis mehr kommt. Ohne ihn
     * hielten viele Player das Stück für unvollständig und würden es endlos neu laden.
     */
    inhalt: function () {
      var l = liste(echt.inhalt.get.call(this.sb));
      if (!this.offen.length) { return l; }
      this.offen = this.offen.filter(function (o) {
        return !l.some(function (r) { return r[0] <= o.von + 0.1 && r[1] >= o.bis - 0.03; });
      });
      return vereinigt(l.concat(this.offen.map(function (o) { return [o.von, o.bis]; })));
    },

    /** Diese Zeiten sind angenommen; bis sie wirklich im Puffer sind, stehen sie in der Liste. */
    angenommen: function (l, versatz) {
      var h = this, sb = this.sb;
      this.benutzt = true;
      if (sb.mode === 'sequence') { return; }
      l.forEach(function (b) {
        var von = Math.max(b[1] + versatz, sb.appendWindowStart), bis = Math.min(b[2] + versatz, sb.appendWindowEnd);
        if (bis > von && !h.vorbei[b[0]]) { h.offen.push({ s: b[0], von: von, bis: bis }); }
      });
    },

    /** Der Player steht am Ende: Ist da noch etwas, das ffmpeg zurückhält? Dann soll es herausgeben, was es hat. */
    rest: function (zeit) {
      if (!this.art || this.arbeitet || this.schluss || this.zu || !this.offen.length) { return; }
      var ende = zeit;
      liste(echt.inhalt.get.call(this.sb)).forEach(function (r) {
        if (r[0] <= zeit + 0.1 && r[1] > ende) { ende = r[1]; }
      });
      if (ende < zeit + 0.5 && this.inhalt().some(function (r) { return r[0] <= ende + 0.1 && r[1] > ende + 0.03; })) {
        this.rufen('&r=1').catch(function () { });
      }
    },

    anhaengen: function (d) {
      var b = d instanceof ArrayBuffer ? new Uint8Array(d) : new Uint8Array(d.buffer, d.byteOffset, d.byteLength);
      var fertig = this.beginnen(), h = this;
      if (this.schluss) { this.schluss = false; }
      b = b.slice(); // die Seite darf ihren Speicher gleich wiederverwenden
      if (!this.art) {
        this.amPuffer(function () { echt.anhaengen.call(h.sb, b); }).then(function () { fertig(); }, function (e) { fertig(e); });
        return;
      }
      var versatz = this.versatz, q = '&v=' + versatz + (this.neuBeginn ? '&n=1' : '') + (this.verwerfen ? '&w=1' : '');
      this.neuBeginn = this.verwerfen = false;
      this.rufen(q, b).then(function (o) {
        h.angenommen(o.b, versatz);
        fertig();
      }, function (e) { fertig(e); });
    },

    rufen: function (frage, koerper) {
      var h = this;
      var p = holen(PFAD + '?i=' + this.nr + frage, { method: 'POST', body: koerper || new Uint8Array(1), cache: 'no-store', credentials: 'omit' })
        .then(function (r) {
          if (!r.ok) { throw new Error('Umwandlung: ' + r.status); }
          return r.json();
        }).then(function (o) {
          o.s.forEach(function (s) { h.sitzung(s[0], s[1], s[2]); });
          return o;
        });
      this.gesendet = p.catch(function () { });
      return p;
    },

    /** Eine Sitzung = ein durchgehendes Stück umgewandeltes Video. Kommt dran, wenn die davor zu Ende ist. */
    sitzung: function (nr, versatz, typ) {
      var h = this;
      this.auslesen = this.auslesen.then(function () {
        if (h.zu) { return; }
        return holen(PFAD + '?i=' + h.nr + '&s=' + nr, { cache: 'no-store', credentials: 'omit' }).then(function (r) {
          if (!r.ok || !r.body) { return; }
          var l = r.body.getReader();
          h.leser = l;
          return h.amPuffer(function () {
            if (echt.stand.get.call(h.ms) === 'open') { echt.abbruch.call(h.sb); } // falls die letzte Sitzung mittendrin endete
            if (typ !== h.typ && echt.wechsel) {
              echt.wechsel.call(h.sb, typ);
              h.typ = typ;
            }
            echt.versatz.set.call(h.sb, versatz);
          }).then(function weiter() {
            return l.read().then(function (x) {
              if (x.done) { return; }
              return h.dazu(x.value).then(weiter);
            });
          });
        });
      }).catch(function (e) {
        if (!h.zu && e && e.message === 'decode') { h.melden('error'); }
      }).then(function () {
        // mehr kommt davon nicht, also zählt nur noch, was wirklich da ist
        h.vorbei[nr] = true;
        h.offen = h.offen.filter(function (o) { return o.s !== nr; });
      });
    },

    dazu: function (stueck) {
      var h = this;
      return this.amPuffer(function () { echt.anhaengen.call(h.sb, stueck); }).catch(function (e) {
        if (!e || e.name !== 'QuotaExceededError') { throw e; }
        // Puffer voll: Gesehenes wegwerfen und gleich noch einmal
        var v = h.video(), t = v ? v.currentTime : 0;
        return h.amPuffer(function () {
          var g = echt.inhalt.get.call(h.sb);
          if (g.length && t - 10 > g.start(0)) { echt.weg.call(h.sb, 0, t - 10); }
        }).then(function () {
          return new Promise(function (r) { setTimeout(r, 300); });
        }).then(function () { return h.dazu(stueck); });
      });
    },

    video: function () {
      var ms = this.ms;
      return spieler.get(ms) || Array.prototype.find.call(document.querySelectorAll('video,audio'), function (v) {
        return v.srcObject === ms || v.src && v.src === ms.__handyAdresse;
      }) || document.querySelector('video');
    },

    abbruch: function () {
      if (echt.stand.get.call(this.ms) !== 'open') { throw falsch('MediaSource zu'); }
      this.neuBeginn = true;
      if (this.arbeitet) {
        this.lauf++;
        this.arbeitet = false;
        this.melden('abort');
        this.melden('updateend');
      }
    },

    entfernen: function (a, b) {
      var fertig = this.beginnen(), h = this, bleibt = [];
      this.offen.forEach(function (o) {
        if (o.von < a) { bleibt.push({ s: o.s, von: o.von, bis: Math.min(o.bis, a) }); }
        if (o.bis > b) { bleibt.push({ s: o.s, von: Math.max(o.von, b), bis: o.bis }); }
      });
      this.offen = bleibt;
      if (this.art && b === Infinity) {
        // was noch umgewandelt wird, soll auch nicht mehr kommen
        this.verwerfen = true;
        if (this.leser) { this.leser.cancel().catch(function () { }); }
      }
      this.amPuffer(function () { echt.weg.call(h.sb, a, b); }).then(function () { fertig(); }, function () { fertig(); });
    },

    wechsel: function (typ) {
      if (this.arbeitet) { throw falsch('updating'); }
      var art = umwandeln(typ), h = this;
      if (!art && !echterTyp(typ)) { throw new DOMException(typ, 'NotSupportedError'); }
      this.art = art;
      this.neuBeginn = true;
      if (!art) {
        this.auslesen.then(function () {
          return h.amPuffer(function () {
            echt.wechsel.call(h.sb, typ);
            h.typ = '';
          });
        });
      }
    },

    /** Alles da: Rest umwandeln und in den Puffer, dann ist der Strom zu Ende. */
    beenden: function () {
      var h = this;
      this.schluss = true;
      return this.gesendet.then(function () { return h.art ? h.rufen('&e=1') : null; }).then(function () { return h.auslesen; })
        .then(function () { return h.reihe; }).catch(function () { });
    },

    schliessen: function () {
      if (this.zu) { return; }
      this.zu = true;
      if (this.leser) { this.leser.cancel().catch(function () { }); }
      if (this.art) { holen(PFAD + '?i=' + this.nr + '&z=1', { method: 'POST', body: new Uint8Array(1), keepalive: true }).catch(function () { }); }
    }
  };

  MP.addSourceBuffer = new Proxy(MP.addSourceBuffer, {
    apply: function (f, ms, a) {
      var art = umwandeln(a[0]);
      var sb = Reflect.apply(f, ms, [art ? neuerTyp(art) : a[0]]);
      if (art) {
        puffer.set(sb, new Huelle(sb, ms, art));
        quelle(ms);
      }
      return sb;
    }
  });

  if (echt.wechsel) {
    // ein normaler Puffer, der auf H.264 umschaltet
    SP.changeType = new Proxy(SP.changeType, {
      apply: function (f, sb, a) {
        var art = umwandeln(a[0]);
        if (!art) { return Reflect.apply(f, sb, a); }
        if (echt.laeuft.get.call(sb)) { throw falsch('updating'); }
        var ms = eltern.get(sb);
        if (!ms) { return Reflect.apply(f, sb, a); }
        Reflect.apply(f, sb, [neuerTyp(art)]);
        var h = new Huelle(sb, ms, art);
        h.versatz = echt.versatz.get.call(sb);
        puffer.set(sb, h);
        quelle(ms);
      }
    });
  }

  // zu jedem Puffer die MediaSource merken
  var eltern = new WeakMap();
  MP.addSourceBuffer = new Proxy(MP.addSourceBuffer, {
    apply: function (f, ms, a) {
      var sb = Reflect.apply(f, ms, a);
      eltern.set(sb, ms);
      return sb;
    }
  });

  function huellen(ms) {
    return Array.prototype.map.call(ms.sourceBuffers, function (sb) { return puffer.get(sb); }).filter(Boolean);
  }

  /** Länge und Ende verwaltet die Seite so, als wäre alles schon umgewandelt. */
  function quelle(ms) {
    if (Object.prototype.hasOwnProperty.call(ms, 'endOfStream')) {
      return;
    }
    quellen.add(ms);
    hoeren.call(ms, 'sourceclose', function () { quellen.delete(ms); });
    var dauer = null, amEnde = false;
    Object.defineProperty(ms, 'duration', {
      configurable: true,
      get: function () { return dauer === null ? echt.dauer.get.call(ms) : dauer; },
      set: function (v) {
        var l = huellen(ms);
        if (l.some(function (h) { return h.arbeitet; })) { throw falsch('updating'); }
        try {
          echt.dauer.set.call(ms, v);
        } catch (e) {
          if (e.name !== 'InvalidStateError' || echt.stand.get.call(ms) !== 'open') { throw e; }
          dauer = +v;
          (function nochmal(n) {
            Promise.all(l.map(function (h) { return h.reihe; })).then(function () {
              if (dauer !== +v) { return; }
              try {
                echt.dauer.set.call(ms, v);
                dauer = null;
              } catch (x) {
                if (n < 50) { setTimeout(nochmal, 20, n + 1); } else { dauer = null; }
              }
            });
          })(0);
        }
      }
    });
    Object.defineProperty(ms, 'readyState', {
      configurable: true,
      get: function () {
        var s = echt.stand.get.call(ms);
        return s === 'open' && amEnde && huellen(ms).every(function (h) { return h.schluss || !h.art; }) ? 'ended' : s;
      }
    });
    Object.defineProperty(ms, 'endOfStream', {
      configurable: true, writable: true,
      value: function (fehler) {
        if (echt.stand.get.call(ms) !== 'open') { throw falsch('MediaSource zu'); }
        var l = huellen(ms);
        if (fehler || !l.some(function (h) { return h.art; })) { return echt.ende.apply(ms, arguments); }
        if (l.some(function (h) { return h.arbeitet; })) { throw falsch('updating'); }
        amEnde = true;
        Promise.all(l.map(function (h) { return h.beenden(); })).then(function () {
          amEnde = false;
          if (l.every(function (h) { return h.schluss; }) && echt.stand.get.call(ms) === 'open') {
            try { echt.ende.call(ms); } catch (e) { /* Seite hängt schon wieder an */ }
          }
        });
      }
    });
  }

  // ---------------------------------------------------------------- was der Player davon sieht

  var quellen = new Set();     // offene MediaSources mit umgewandelten Puffern
  var spieler = new WeakMap(); // MediaSource → Player, sobald wir ihn kennen
  var wartet = new WeakSet();
  var bekannt = new WeakSet();
  var gesehen = feld(HTMLMediaElement.prototype, 'buffered');

  function quelleVon(v) {
    var q = null;
    quellen.forEach(function (ms) {
      if (v.srcObject === ms || v.src && v.src === ms.__handyAdresse) { q = ms; }
    });
    if (q) {
      spieler.set(q, v);
      if (!bekannt.has(v)) {
        // direkt am Player hören: In einem abgeschotteten Teil der Seite käme das Ereignis sonst nicht bis hierher
        bekannt.add(v);
        HAENGT.forEach(function (n) { hoeren.call(v, n, stehtSeit); });
      }
    }
    return q;
  }

  /** Der Player spielt nur, was in allen Puffern ist. */
  function abspielbar(ms) {
    var l = [], ende = 0;
    Array.prototype.forEach.call(ms.sourceBuffers, function (sb) {
      var h = puffer.get(sb);
      if (h ? h.benutzt : Array.prototype.indexOf.call(ms.activeSourceBuffers, sb) >= 0) {
        l.push(h ? h.inhalt() : liste(sb.buffered));
      }
    });
    l.forEach(function (r) { if (r.length) { ende = Math.max(ende, r[r.length - 1][1]); } });
    if (ms.readyState === 'ended') {
      l.forEach(function (r) { if (r.length) { r[r.length - 1][1] = ende; } });
    }
    return l.length ? l.reduce(gemeinsam) : [];
  }

  Object.defineProperty(HTMLMediaElement.prototype, 'buffered', {
    configurable: true, enumerable: gesehen.enumerable,
    get: new Proxy(gesehen.get, {
      apply: function (f, v) {
        var ms = quellen.size ? quelleVon(v) : null;
        if (ms && huellen(ms).some(function (h) { return h.offen.length; })) {
          return zeitraeume(abspielbar(ms));
        }
        return Reflect.apply(f, v, []);
      }
    })
  });

  // Bleibt der Player am Ende des Puffers stehen, fehlt vielleicht nur der Rest, den ffmpeg zurückhält
  var HAENGT = ['waiting', 'seeking'];
  function stehtSeit(e) {
    var v = e.target;
    if (!(v instanceof HTMLMediaElement) || wartet.has(v)) { return; }
    wartet.add(v);
    (function nochmal() {
      setTimeout(function () {
        var ms = quellen.size ? quelleVon(v) : null;
        if (!ms || v.readyState >= 3) {
          wartet.delete(v);
          return;
        }
        huellen(ms).forEach(function (h) { h.rest(v.currentTime); });
        nochmal();
      }, 500);
    })();
  }
  HAENGT.forEach(function (n) { welt.addEventListener(n, stehtSeit, true); });

  // für video(): welche Adresse gehört zu welcher MediaSource
  var adresse = URL.createObjectURL;
  URL.createObjectURL = new Proxy(adresse, {
    apply: function (f, das, a) {
      var u = Reflect.apply(f, URL, a);
      if (a[0] instanceof MS) {
        Object.defineProperty(a[0], '__handyAdresse', { value: u, configurable: true });
      }
      return u;
    }
  });

  // ---------------------------------------------------------------- „Kannst du MP4?“ für ganze Dateien (VideoUmwandler.java)

  if (!welt.__handyShim) {
    welt.__handyShim = 1;
    HTMLMediaElement.prototype.canPlayType = new Proxy(HTMLMediaElement.prototype.canPlayType, {
      apply: function (f, v, a) {
        var r = Reflect.apply(f, v, a);
        return !r && /^\s*(video|audio)\/(mp4|quicktime|x-m4v)/i.test(a[0] || '') ? 'probably' : r;
      }
    });
  }
})();
