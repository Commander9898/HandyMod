package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;

/**
 * Handy-Haustier: ein kleines Axolotl. Hunger und Laune sinken mit der echten Zeit (auch wenn das Spiel zu ist,
 * aber nie unter 0 – es kann nicht sterben). Füttern und Streicheln macht es glücklich.
 */
public final class Haustier implements Seite {
    /** Pro Minute: Hunger −0,5, Laune −0,4. */
    static final double HUNGER_PRO_MIN = 0.5;
    static final double LAUNE_PRO_MIN = 0.4;
    private record Herz(float x, float y, long start) {
    }

    private static final List<Herz> HERZEN = new ArrayList<>();
    private static long letzteMahlzeit;
    private final Eingabe name = new Eingabe(16, "Name");
    private boolean umbenennen;

    private static boolean installiert() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert("haustier");
    }

    /** Werte bis jetzt fortschreiben. */
    static void aktualisieren() {
        Spass.Daten d = Spass.daten();
        long jetzt = System.currentTimeMillis();
        if (d.tierZeit == 0) {
            d.tierZeit = jetzt;
            return;
        }
        double min = (jetzt - d.tierZeit) / 60000.0;
        if (min < 0.05) {
            return;
        }
        d.hunger = Math.max(0, d.hunger - min * HUNGER_PRO_MIN);
        d.laune = Math.max(0, d.laune - min * LAUNE_PRO_MIN - (d.hunger < 20 ? min * 0.4 : 0));
        d.tierZeit = jetzt;
    }

    static void tick() {
        if (!installiert()) {
            return;
        }
        aktualisieren();
        Spass.Daten d = Spass.daten();
        if (d.hunger < 20 && !d.hungerGemeldet) {
            d.hungerGemeldet = true;
            Mitteilungen.hinzufuegen("Haustier", "app_haustier", d.tierName + " hat Hunger!", "Tippe, um es zu füttern.",
                    () -> HandyIntegration.oeffnen(new Haustier()));
            Spass.speichern();
        }
        Spass.spaeterSpeichern();
    }

    public static void fuettern() {
        if (System.currentTimeMillis() - letzteMahlzeit < 1500) {
            return;
        }
        letzteMahlzeit = System.currentTimeMillis();
        aktualisieren();
        Spass.Daten d = Spass.daten();
        d.hunger = Math.min(100, d.hunger + 25);
        d.laune = Math.min(100, d.laune + 5);
        d.gefuettert++;
        d.hungerGemeldet = false;
        Spass.ton(SoundEvents.GENERIC_EAT, 1.3f);
        Spass.speichern();
    }

    public static void streicheln(float x, float y) {
        aktualisieren();
        Spass.Daten d = Spass.daten();
        d.laune = Math.min(100, d.laune + 8);
        HERZEN.add(new Herz(x, y, System.currentTimeMillis()));
        Spass.ton(SoundEvents.AXOLOTL_IDLE_AIR, 1.2f);
        Spass.spaeterSpeichern();
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        aktualisieren();
        Spass.Daten d = Spass.daten();
        int y = Bausteine.seite(z, d.tierName);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        // Aquarium
        int ah = Math.min(130, z.h / 2);
        z.rund(x, y, b, ah, 12f, 0xFF2E86C1);
        z.rund(x, y + ah - 14, b, 14, 6f, 0xFFD4AC6E);
        long t = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            float bx = x + 12 + ((i * 37 + t / 40) % (b - 24));
            float by = y + ah - 20 - ((t / 25 + i * 53) % (ah - 30));
            z.kreis(bx, by, 2.2f, 0x70FFFFFF);
        }
        float schwimm = (float) Math.sin(t / 600.0) * (b / 4f);
        float wipp = (float) Math.sin(t / 250.0) * 3;
        int g = Math.min(70, b / 3);
        int tx = Math.round(z.x + z.b / 2f - g / 2f + schwimm);
        int ty = Math.round(y + ah / 2f - g / 3f + wipp);
        axolotl(z, tx, ty, g, d.laune, d.hunger);
        z.klickbar(x, y, b, ah, () -> streicheln(z.mausX, z.mausY));
        // Herzen
        HERZEN.removeIf(h -> t - h.start() > 1200);
        for (Herz h : HERZEN) {
            float a = (t - h.start()) / 1200f;
            int farbe = ((int) (255 * (1 - a)) << 24) | 0xFF4D6D;
            z.textMitte("❤", Math.round(h.x()), Math.round(h.y() - a * 30), farbe);
        }
        y += ah + 8;
        balken(z, x, y, b, "Hunger", d.hunger, 0xFFFF9F0A);
        y += 22;
        balken(z, x, y, b, "Laune", d.laune, 0xFFFF4D8D);
        y += 24;
        String stimmung = d.hunger < 20 ? d.tierName + " hat großen Hunger!" : d.laune < 25 ? d.tierName + " ist traurig. Streichel es!"
                : d.laune > 75 ? d.tierName + " ist super glücklich!" : d.tierName + " schwimmt zufrieden herum.";
        z.textMitte(stimmung, z.x + z.b / 2, y, Farben.TEXT_GRAU);
        y += 14;
        int w = (b - 6) / 2;
        Bausteine.karte(z, x, y, w, 22, 0xFFFF9F0A);
        z.textMitte("Füttern", x + w / 2, y + 7, Farben.WEISS);
        z.klickbar(x, y, w, 22, Haustier::fuettern);
        Bausteine.karte(z, x + w + 6, y, w, 22, 0xFFFF4D8D);
        z.textMitte("Streicheln", x + w + 6 + w / 2, y + 7, Farben.WEISS);
        z.klickbar(x + w + 6, y, w, 22, () -> streicheln(tx + g / 2f, ty));
        y += 28;
        if (umbenennen) {
            name.zeichnen(z, x, y, b - 50, 18);
            Bausteine.karte(z, x + b - 46, y, 46, 18, Farben.BLAU);
            z.textMitte("OK", x + b - 23, y + 5, Farben.WEISS);
            z.klickbar(x + b - 46, y, 46, 18, this::umbenennenFertig);
        } else {
            z.text("Gefüttert: " + d.gefuettert + "×", x + 2, y + 4, Farben.TEXT_GRAU);
            z.textRechts("Umbenennen", x + b, y + 4, Farben.BLAU);
            z.klickbar(x + b - 70, y, 70, 14, () -> {
                umbenennen = true;
                name.setzen(d.tierName);
                name.fokus(true);
            });
        }
    }

    private void umbenennenFertig() {
        String n = name.text().strip();
        if (!n.isEmpty()) {
            Spass.daten().tierName = n;
            Spass.speichern();
        }
        umbenennen = false;
        name.fokus(false);
    }

    private static void balken(Zeichner z, int x, int y, int b, String titel, double wert, int farbe) {
        z.text(titel, x + 2, y, Farben.TEXT);
        z.textRechts(Math.round(wert) + " %", x + b, y, Farben.TEXT_GRAU);
        Bausteine.fortschritt(z, x, y + 11, b, 5, (float) (wert / 100), wert < 20 ? Farben.ROT : farbe);
    }

    /** Pixel-Axolotl von der Seite, Größe g. */
    static void axolotl(Zeichner z, int x, int y, int g, double laune, double hunger) {
        String[] px = {
                "..K..........",
                ".KKK.........",
                "..PPPPPPP....",
                ".PPPPPPPPP...",
                "KPPEPPPPPPPPP",
                ".PPPPPPPPPPPT",
                "..PMMPPPPPPTT",
                "...PPP..PP...",
                "...P.....P..."};
        float s = g / 13f;
        for (int r = 0; r < px.length; r++) {
            for (int c = 0; c < px[r].length(); c++) {
                char ch = px[r].charAt(c);
                int farbe = switch (ch) {
                    case 'P' -> 0xFFF7A6C8;
                    case 'K' -> 0xFFE0457B;
                    case 'T' -> 0xFFE88AB0;
                    case 'E' -> 0xFF1C1C1E;
                    case 'M' -> laune > 50 ? 0xFFC2185B : laune > 20 ? 0xFFE88AB0 : 0xFF5C3A4A;
                    default -> 0;
                };
                if (farbe != 0) {
                    z.rund(x + c * s, y + r * s, s + 0.3f, s + 0.3f, 0f, farbe);
                }
            }
        }
        if (laune < 25) {
            z.kreis(x + 3.5f * s, y + 5.5f * s, s * 0.45f, 0xFF64B5F6); // Träne
        }
        if (hunger < 20) {
            z.text("?", Math.round(x + 9 * s), Math.round(y - 4), 0xFFFFFFFF);
        }
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (umbenennen && (taste == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || taste == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            umbenennenFertig();
            return true;
        }
        return name.fokus() && name.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return name.fokus() && name.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return name.fokus();
    }

    @Override
    public void fokusLoesen() {
        name.fokus(false);
    }
}
