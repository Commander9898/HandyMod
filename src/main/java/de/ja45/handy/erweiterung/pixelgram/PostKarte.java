package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Bilder;
import de.ja45.handy.erweiterung.messenger.Bitmoji;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.FormattedCharSequence;

/** Ein Post wie bei Instagram: Kopf, Foto (Doppelklick = Like), Herz, Kommentare, Bildtext. */
final class PostKarte {
    static final int HERZ = 0xFFFF3040;
    static final int GRAU = 0xFF8E8E93;
    private static final long DOPPEL_MS = 350;
    private static final long HERZ_MS = 800;

    private static String letzterKlick;
    private static long letzterKlickZeit;
    private static final Map<String, Long> GROSSES_HERZ = new HashMap<>();
    /** Post, dessen „⋯“-Menü gerade offen ist. */
    static String menue;
    private static boolean loeschenFrage;

    private PostKarte() {
    }

    private static void klick(Zeichner z, Rollbereich r, int x, int y, int b, int h, Runnable a) {
        if (r == null) {
            z.klickbar(x, y, b, h, a);
        } else {
            r.klickbar(z, x, y, b, h, a);
        }
    }

    /** Höhe des Fotos bei Breite {@code b} (hochkant höchstens 5:4, sonst wie das Foto). */
    static int bildHoehe(Bilder.Textur t, int b) {
        if (t == null) {
            return b;
        }
        float v = t.hoehe() / (float) t.breite();
        return Math.round(b * Math.max(0.5f, Math.min(1.25f, v)));
    }

    /**
     * Zeichnet den Post ab {@code y} und liefert die Höhe. {@code vorschau}: im Feed (Bildtext gekürzt, die letzten
     * Kommentare, „Alle … ansehen“); sonst in der Einzelansicht.
     */
    static int zeichnen(Zeichner z, Rollbereich r, Pixelgram.Post p, int x, int y, int b, boolean vorschau) {
        int y0 = y;
        boolean sichtbar = r == null || r.sichtbar(y, 400);
        // Kopf
        if (sichtbar) {
            Bitmoji.kopf(z, p.uuid(), p.skin(), x + 4, y + 3, 14, 0);
            z.text("§l" + z.gekuerzt(p.von(), b - 60), x + 22, y + 7, Farben.TEXT);
            z.textRechts("⋯", x + b - 6, y + 6, Farben.TEXT);
            klick(z, r, x, y, b - 22, 20, () -> HandyIntegration.oeffnen(new ProfilSeite(p.von())));
            klick(z, r, x + b - 22, y, 22, 20, () -> {
                menue = p.id();
                loeschenFrage = false;
            });
        }
        y += 20;
        // Foto
        Path pfad = sichtbar ? Pixelgram.bild(p.id()) : null;
        Bilder.Textur t = pfad == null ? null : Bilder.foto(pfad);
        int bh = bildHoehe(t, b);
        if (r == null || r.sichtbar(y, bh)) {
            if (t != null) {
                Bilder.zeichnen(z, t, x, y, b, bh, true);
            } else {
                z.rechteck(x, y, b, bh, Farben.FLAECHE);
                Bausteine.laden(z, x + b / 2, y + bh / 2, GRAU);
            }
            if (p.versteckt()) {
                z.rechteck(x, y, b, bh, 0xB0000000);
                z.textMitte("Ausgeblendet (gemeldet)", x + b / 2, y + bh / 2 - 4, Farben.WEISS);
            }
            Long seit = GROSSES_HERZ.get(p.id());
            if (seit != null) {
                float f = (System.currentTimeMillis() - seit) / (float) HERZ_MS;
                if (f >= 1f) {
                    GROSSES_HERZ.remove(p.id());
                } else {
                    float s = 3f + 1.5f * (float) Math.sin(Math.min(1f, f * 3f) * Math.PI / 2);
                    int a = f < 0.6f ? 255 : (int) (255 * (1f - (f - 0.6f) / 0.4f));
                    Bausteine.textSkaliert(z, "♥", x + b / 2 - Math.round(3 * s), y + bh / 2 - Math.round(4 * s), s, (a << 24) | 0xFFFFFF);
                }
            }
            klick(z, r, x, y, b, bh, () -> bildKlick(p));
        }
        y += bh + 3;
        // Herz und Kommentar
        boolean an = p.geliked();
        Bausteine.textSkaliert(z, an ? "♥" : "♡", x + 5, y, 1.4f, an ? HERZ : Farben.TEXT);
        klick(z, r, x + 2, y - 2, 18, 16, () -> Pixelgram.liken(p.id(), !p.geliked()));
        sprechblase(z, x + 26, y + 2, Farben.TEXT);
        if (vorschau) {
            klick(z, r, x + 22, y - 2, 18, 16, () -> HandyIntegration.oeffnen(new PostSeite(p.id())));
        }
        y += 15;
        if (p.likes() > 0) {
            z.text("§l" + (p.likes() == 1 ? "1 Mal „Gefällt mir“" : p.likes() + " Mal „Gefällt mir“"), x + 5, y, Farben.TEXT);
            y += 11;
        }
        // Bildtext
        if (p.text() != null) {
            var zeilen = z.umbrechen("§l" + p.von() + "§r " + p.text(), b - 10);
            int max = vorschau ? 2 : zeilen.size();
            for (int i = 0; i < Math.min(max, zeilen.size()); i++) {
                FormattedCharSequence s = zeilen.get(i);
                z.zeile(s, x + 5, y, Farben.TEXT);
                y += 10;
            }
            if (zeilen.size() > max) {
                z.text("… mehr", x + 5, y, GRAU);
                klick(z, r, x, y - 1, b, 11, () -> HandyIntegration.oeffnen(new PostSeite(p.id())));
                y += 10;
            }
        }
        if (vorschau) {
            if (p.kommentare() > 2) {
                z.text("Alle " + p.kommentare() + " Kommentare ansehen", x + 5, y + 1, GRAU);
                klick(z, r, x, y, b, 11, () -> HandyIntegration.oeffnen(new PostSeite(p.id())));
                y += 11;
            }
            for (Pixelgram.Kommentar k : p.letzte()) {
                z.text(z.gekuerzt("§l" + k.von() + "§r " + k.text(), b - 10), x + 5, y + 1, Farben.TEXT);
                klick(z, r, x, y, b, 11, () -> HandyIntegration.oeffnen(new PostSeite(p.id())));
                y += 11;
            }
            if (p.kommentare() == 0) {
                z.text("Kommentieren …", x + 5, y + 1, GRAU);
                klick(z, r, x, y, b, 11, () -> HandyIntegration.oeffnen(new PostSeite(p.id())));
                y += 11;
            }
        }
        Bausteine.textSkaliert(z, Mitteilungen.vor(p.zeit()), x + 5, y + 2, 0.7f, GRAU);
        y += 12;
        return y - y0;
    }

    private static void bildKlick(Pixelgram.Post p) {
        long jetzt = System.currentTimeMillis();
        if (p.id().equals(letzterKlick) && jetzt - letzterKlickZeit < DOPPEL_MS) {
            letzterKlick = null;
            GROSSES_HERZ.put(p.id(), jetzt);
            Pixelgram.liken(p.id(), true); // Doppelklick nimmt das Herz nie weg – wie bei Instagram
        } else {
            letzterKlick = p.id();
            letzterKlickZeit = jetzt;
        }
    }

    /** Kleine Sprechblase als Kommentar-Symbol. */
    static void sprechblase(Zeichner z, int x, int y, int farbe) {
        z.rund(x, y, 11, 9, 4f, farbe);
        z.rund(x + 1.3f, y + 1.3f, 8.4f, 6.4f, 3f, Farben.HINTERGRUND);
        z.rechteck(x + 2, y + 8, 2, 2, farbe);
    }

    /** Das „⋯“-Menü über allem: Löschen (eigener Post) oder Melden. Liefert true, wenn es offen ist. */
    static boolean menueZeichnen(Zeichner z) {
        if (menue == null) {
            return false;
        }
        Pixelgram.Post p = Pixelgram.post(menue);
        if (p == null) {
            menue = null;
            return false;
        }
        String id = menue;
        z.rechteck(z.x, z.y, z.b, z.h, 0x80000000);
        z.klickbar(z.x, z.y, z.b, z.h, () -> menue = null);
        int b = z.b - 16;
        int h = 58;
        int x = z.x + 8;
        int y = z.y + z.h - h - 8;
        z.rund(x, y, b, h, 10f, Farben.FLAECHE);
        z.klickbar(x, y, b, h, () -> {
        });
        if (Pixelgram.eigener(p)) {
            String t = loeschenFrage ? "Wirklich löschen?" : "Beitrag löschen";
            z.textMitte(t, x + b / 2, y + 10, Farben.ROT);
            z.klickbar(x, y + 2, b, 22, () -> {
                if (loeschenFrage) {
                    Pixelgram.loeschen(id);
                    menue = null;
                    PostSeite.zurueckWennOffen(id);
                } else {
                    loeschenFrage = true;
                }
            });
        } else {
            z.textMitte("Melden", x + b / 2, y + 10, Farben.ROT);
            z.klickbar(x, y + 2, b, 22, () -> {
                Pixelgram.melden(id);
                menue = null;
                PostSeite.zurueckWennOffen(id);
            });
        }
        z.rechteck(x + 6, y + 28, b - 12, 1, Farben.LINIE);
        z.textMitte("Abbrechen", x + b / 2, y + 38, Farben.TEXT);
        z.klickbar(x, y + 30, b, 26, () -> menue = null);
        return true;
    }
}
