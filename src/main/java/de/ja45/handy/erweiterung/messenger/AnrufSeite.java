package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Anruf-Bildschirm: eingehend (Annehmen/Ablehnen), ausgehend (Auflegen) und verbunden (Stumm/Auflegen). */
public final class AnrufSeite implements Seite {
    private long endeGesehen;

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        // Hintergrund: dunkler Verlauf
        for (int i = 0; i < z.h; i += 4) {
            z.rechteck(z.x, z.y + i, z.b, Math.min(4, z.h - i), mischen(0xFF1E2A38, 0xFF0B0F14, i / (float) z.h));
        }
        Anrufe.Zustand st = Anrufe.zustand();
        String mit = Anrufe.mit();
        Freund f = mit == null ? null : Relay.freund(mit);
        int mitte = z.x + z.b / 2;
        int g = 52;
        int ky = z.y + 46;
        if (st == Anrufe.Zustand.VERBUNDEN) {
            float p = Anrufe.pegelAnderer();
            z.kreis(mitte, ky + g / 2f, g / 2f + 6 + p * 10, 0x3030D158);
        } else if (st == Anrufe.Zustand.KLINGELT) {
            float puls = (float) (Math.sin(System.currentTimeMillis() / 180.0) * 0.5 + 0.5);
            z.kreis(mitte, ky + g / 2f, g / 2f + 4 + puls * 8, 0x30FFFFFF);
        }
        Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), mitte - g / 2, ky, g, 0xFF2C2C2E);
        int ty = ky + g + 14;
        z.textKleinMitte(mit == null ? "" : mit, mitte, ty, 1.5f, Farben.WEISS);
        ty += 18;
        String unter = switch (st) {
            case KLINGELT -> "Messenger-Anruf …";
            case WAEHLT -> Anrufe.meldung() == null ? "Ruft an …" : Anrufe.meldung();
            case VERBUNDEN -> zeit(Anrufe.dauerMs());
            default -> Anrufe.meldung() == null ? "Anruf beendet" : Anrufe.meldung();
        };
        z.textMitte(unter, mitte, ty, 0xFFB0B8C4);
        String fehler = Anrufe.tonFehler();
        if (fehler != null) {
            z.textMitte(z.gekuerzt(fehler, z.b - 12), mitte, ty + 14, 0xFFFF9F0A);
        }
        int by = z.y + z.h - 56;
        switch (st) {
            case KLINGELT -> {
                knopf(z, z.x + z.b / 4, by, 0xFFFF3B30, "Ablehnen", Anrufe::ablehnen);
                knopf(z, z.x + 3 * z.b / 4, by, 0xFF30D158, "Annehmen", Anrufe::annehmen);
            }
            case WAEHLT -> knopf(z, mitte, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
            case VERBUNDEN -> {
                knopf(z, z.x + z.b / 4, by, Anrufe.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, Anrufe.stumm() ? "Stumm an" : "Stumm",
                        Anrufe::stummUmschalten);
                knopf(z, z.x + 3 * z.b / 4, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
                // Pegel
                float pi = Anrufe.pegelIch();
                z.rund(z.x + 20, by - 26, z.b - 40, 3, 1.5f, 0x40FFFFFF);
                z.rund(z.x + 20, by - 26, (z.b - 40) * Math.min(1f, pi), 3, 1.5f, 0xFF30D158);
                z.textKleinMitte("Mikrofon", mitte, by - 20, 0.7f, 0x90FFFFFF);
            }
            default -> {
                if (endeGesehen == 0) {
                    endeGesehen = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - endeGesehen > 1800) {
                    endeGesehen = 0;
                    HandyIntegration.zurueck();
                }
            }
        }
    }

    private static void knopf(Zeichner z, int cx, int y, int farbe, String text, Runnable aktion) {
        z.kreis(cx, y + 14, 15f, farbe);
        int textFarbe = farbe == 0xFFFFFFFF ? 0xFF000000 : Farben.WEISS;
        switch (text) {
            case "Annehmen" -> de.ja45.handy.erweiterung.musik.Symbole.telefon(z, cx, y + 14, 16, textFarbe);
            case "Ablehnen", "Auflegen" -> z.rund(cx - 7, y + 12, 14, 4, 2f, textFarbe);
            default -> de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, cx, y + 14, 16, textFarbe, text.equals("Stumm an"));
        }
        z.textKleinMitte(text, cx, y + 33, 0.75f, 0xFFD0D6DE);
        z.klickbar(cx - 16, y - 2, 32, 32, aktion);
    }

    public static String zeit(long ms) {
        long s = ms / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private static int mischen(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
