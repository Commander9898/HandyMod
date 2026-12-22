package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.Minecraft;

/** Brett für Vier gewinnt und Tic-Tac-Toe gegen einen Freund. Züge laufen über den Messenger. */
public final class SpielSeite implements Seite {
    private static final int ROT = 0xFFFF453A;
    private static final int GELB = 0xFFFFD60A;
    private static final long FALLEN_MS = 350;
    private final String sid;
    private boolean aufgebenFrage;
    private int gesehen = -1;
    private long letzterZug;

    public SpielSeite(String sid) {
        this.sid = sid;
    }

    public String sid() {
        return sid;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        MessengerDaten.Partie p = Spiele.partie(sid);
        BrettSpiel b = Spiele.brett(p);
        int y = Bausteine.seite(z, b == null ? "Spiel" : b.art().name);
        int x = z.x + Bausteine.RAND;
        int w = z.b - 2 * Bausteine.RAND;
        if (p == null || b == null) {
            Bausteine.absatz(z, "Dieses Spiel gibt es nicht mehr.", x + 4, y + 8, w - 8, Farben.TEXT_GRAU);
            return;
        }
        if (gesehen != b.zuege().size()) {
            letzterZug = gesehen < 0 ? 0 : System.currentTimeMillis(); // beim Öffnen nichts fallen lassen
            gesehen = b.zuege().size();
            aufgebenFrage = false;
        }
        boolean dran = Spiele.ichBinDran(p, b);
        boolean vorbei = Spiele.vorbei(p, b);
        // Spieler
        Freund f = Relay.freund(p.mit);
        spieler(z, x, y, w / 2 - 3, "Du", Minecraft.getInstance().getUser().getProfileId(), Relay.ichSkin(), p.ichBin, b, dran);
        spieler(z, x + w / 2 + 3, y, w / 2 - 3, p.mit, f == null ? null : f.uuid(), f == null ? null : f.skin(), 3 - p.ichBin, b, !dran && !vorbei);
        y += 32;
        String stand = Spiele.stand(p);
        z.textMitte(stand, z.x + z.b / 2, y, vorbei ? 0xFF30D158 : dran ? Farben.TEXT : Farben.TEXT_GRAU);
        y += 14;
        y = b.art() == BrettSpiel.Art.VIER ? vier(z, p, b, x, y, w, dran) : ttt(z, p, b, x, y, w, dran);
        y += 10;
        if (vorbei) {
            Bausteine.karte(z, x, y, w, 20, 0xFF30D158);
            z.textMitte("Nochmal spielen", x + w / 2, y + 6, Farben.WEISS);
            z.klickbar(x, y, w, 20, () -> {
                MessengerDaten.Partie neu = Spiele.einladen(p.mit, b.art());
                HandyIntegration.zurueck();
                HandyIntegration.oeffnen(new SpielSeite(neu.sid));
            });
        } else {
            Bausteine.karte(z, x, y, w, 18);
            z.textMitte(aufgebenFrage ? "Wirklich aufgeben?" : "Aufgeben", x + w / 2, y + 5, Farben.ROT);
            z.klickbar(x, y, w, 18, () -> {
                if (aufgebenFrage) {
                    Spiele.aufgeben(p);
                }
                aufgebenFrage = !aufgebenFrage;
            });
        }
        y += 24;
        if (!Relay.angemeldet()) {
            Bausteine.absatz(z, "Keine Verbindung – dein Zug geht raus, sobald du wieder verbunden bist.", x + 2, y, w - 4, 0xFFFF9F0A);
        } else if (!vorbei && !dran) {
            Bausteine.absatz(z, "Du bekommst eine Mitteilung, wenn " + p.mit + " gezogen hat – du kannst das Handy zumachen.", x + 2, y, w - 4,
                    Farben.TEXT_GRAU);
        }
    }

    private static int farbe(int spieler) {
        return spieler == 1 ? ROT : GELB;
    }

    private void spieler(Zeichner z, int x, int y, int b, String name, java.util.UUID uuid, String skin, int nr, BrettSpiel brett, boolean dran) {
        Bausteine.karte(z, x, y, b, 26, dran ? Farben.FLAECHE_HELL : Farben.FLAECHE);
        if (dran) {
            z.rund(x, y + 24, b, 2, 1f, brett.art() == BrettSpiel.Art.VIER ? farbe(nr) : MessengerSeite.BLAU);
        }
        Bitmoji.kopf(z, uuid, skin, x + 5, y + 5, 16, 0);
        z.text(z.gekuerzt(name, b - 44), x + 25, y + 9, Farben.TEXT);
        float cx = x + b - 11;
        if (brett.art() == BrettSpiel.Art.VIER) {
            z.kreis(cx, y + 13, 5f, farbe(nr));
        } else {
            zeichen(z, cx, y + 13, 5, nr);
        }
    }

    // ------------------------------------------------------------------ Vier gewinnt

    private int vier(Zeichner z, MessengerDaten.Partie p, BrettSpiel b, int x, int y, int w, boolean dran) {
        int sp = b.art().spalten;
        int zl = b.art().zeilen;
        float g = w / (float) sp;
        int h = Math.round(g * zl);
        // Vorschau über dem Brett: hier fällt der Stein
        int ueber = -1;
        if (dran && z.ueber(x, y, w, h + 12)) {
            ueber = Math.min(sp - 1, (int) ((z.mausX - x) / g));
        }
        if (ueber >= 0 && b.ziel(ueber) >= 0) {
            z.kreis(x + (ueber + 0.5f) * g, y + 5, 4f, farbe(p.ichBin));
        }
        y += 12;
        z.rund(x - 2, y - 2, w + 4, h + 4, 8f, 0xFF1B4FBF);
        float fall = letzterZug == 0 ? 1f : Math.min(1f, (System.currentTimeMillis() - letzterZug) / (float) FALLEN_MS);
        for (int r = 0; r < zl; r++) {
            for (int s = 0; s < sp; s++) {
                float cx = x + (s + 0.5f) * g;
                float cy = y + (r + 0.5f) * g;
                z.kreis(cx, cy, g * 0.4f, s == ueber ? 0xFF16307A : 0xFF0E2458);
                int k = r * sp + s;
                int wer = b.feld(r, s);
                if (wer != 0 && !(k == b.letztes() && fall < 1f)) {
                    z.kreis(cx, cy, g * 0.4f, farbe(wer));
                    z.kreis(cx, cy, g * 0.29f, wer == 1 ? 0xFFD93027 : 0xFFE0B800);
                }
            }
        }
        if (fall < 1f && b.letztes() >= 0) {
            int s = b.letztes() % sp;
            float ziel = y + (b.letztes() / sp + 0.5f) * g;
            float von = y - 2;
            int wer = b.feld(b.letztes() / sp, s);
            z.kreis(x + (s + 0.5f) * g, von + (ziel - von) * fall * fall, g * 0.4f, farbe(wer));
        }
        boolean blink = System.currentTimeMillis() / 350 % 2 == 0;
        for (int k : b.linie()) {
            if (blink) {
                z.kreis(x + (k % sp + 0.5f) * g, y + (k / sp + 0.5f) * g, g * 0.16f, Farben.WEISS);
            }
        }
        if (dran) {
            for (int s = 0; s < sp; s++) {
                int spalte = s;
                z.klickbar(Math.round(x + s * g), y - 12, Math.round(g), h + 12, () -> zug(p, spalte));
            }
        }
        return y + h;
    }

    // ------------------------------------------------------------------ Tic-Tac-Toe

    private int ttt(Zeichner z, MessengerDaten.Partie p, BrettSpiel b, int x, int y, int w, boolean dran) {
        int g = Math.min(w, 132) / 3;
        int x0 = x + (w - 3 * g) / 2;
        for (int i = 0; i < 9; i++) {
            int fx = x0 + i % 3 * g;
            int fy = y + i / 3 * g;
            boolean ueber = dran && b.ziel(i) >= 0 && z.ueber(fx, fy, g, g);
            boolean gewinn = false;
            for (int k : b.linie()) {
                gewinn |= k == i;
            }
            z.rund(fx + 2, fy + 2, g - 4, g - 4, 7f, gewinn ? 0xFF1F5A33 : ueber ? Farben.FLAECHE_HELL : Farben.FLAECHE);
            int wer = b.feld(i / 3, i % 3);
            if (wer != 0) {
                zeichen(z, fx + g / 2f, fy + g / 2f, g * 0.27f, wer);
            }
            if (dran && wer == 0) {
                int feld = i;
                z.klickbar(fx, fy, g, g, () -> zug(p, feld));
            }
        }
        return y + 3 * g;
    }

    /** Kreuz (Spieler 1) oder Kreis (Spieler 2). */
    private static void zeichen(Zeichner z, float cx, float cy, float r, int wer) {
        float d = Math.max(1f, r * 0.24f);
        if (wer == 1) {
            for (float t = -r; t <= r; t += 0.6f) {
                z.kreis(cx + t, cy + t, d, ROT);
                z.kreis(cx + t, cy - t, d, ROT);
            }
        } else {
            for (int i = 0; i < 40; i++) {
                double w = Math.PI * 2 * i / 40;
                z.kreis(cx + (float) Math.cos(w) * r, cy + (float) Math.sin(w) * r, d, GELB);
            }
        }
    }

    private void zug(MessengerDaten.Partie p, int zug) {
        if (Spiele.ziehen(p, zug)) {
            try {
                de.ja45.handy.mod.Toene.spielen("tippen");
            } catch (RuntimeException ignored) {
                // Ton ist nicht wichtig
            }
        }
    }

    /** Für Tests. */
    public boolean testZug(int zug) {
        return Spiele.ziehen(Spiele.partie(sid), zug);
    }

    /** Ist gerade dieses Spiel zu sehen? */
    static boolean offen(String sid) {
        return HandyMod.anzeige() != null && HandyMod.anzeige().offen() && HandyMod.anzeige().aktuelle() instanceof SpielSeite s && s.sid.equals(sid);
    }
}
