package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.networking.MinecraftTransport;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.FormattedCharSequence;

/**
 * Wiederverwendbare Oberflächen-Bausteine im Stil der HandyMod. Alles wird mit dem {@link Zeichner}
 * der HandyMod gezeichnet und nutzt deren Farben, damit die neuen Apps wie die eingebauten aussehen.
 */
public final class Bausteine {
    public static final int RAND = 6;
    public static final int ZEILE = 24;
    public static final int GELB = 0xFFFFD60A;
    public static final int ORANGE = 0xFFFF9F0A;
    public static final int LILA = 0xFFBF5AF2;
    public static final int TUERKIS = 0xFF64D2FF;

    private static final Map<String, Float> ANIMATIONEN = new HashMap<>();
    private static long letzterFrame = System.currentTimeMillis();
    private static float frameZeit = 0.016f;

    private Bausteine() {
    }

    /** Einmal pro Frame am Anfang von zeichnen() aufrufen, damit Animationen gleichmäßig laufen. */
    public static void frame() {
        long jetzt = System.currentTimeMillis();
        long dt = jetzt - letzterFrame;
        if (dt < 2) {
            return; // mehrfacher Aufruf im selben Frame
        }
        frameZeit = Math.min(0.1f, dt / 1000f);
        letzterFrame = jetzt;
    }

    /** Weicher Übergang eines Werts zu seinem Ziel (für Schalter, Fortschritt, Einblenden). */
    public static float animiert(String schluessel, float ziel, float geschwindigkeit) {
        float aktuell = ANIMATIONEN.getOrDefault(schluessel, ziel);
        float faktor = 1f - (float) Math.exp(-geschwindigkeit * frameZeit);
        aktuell += (ziel - aktuell) * faktor;
        if (Math.abs(ziel - aktuell) < 0.002f) {
            aktuell = ziel;
        }
        ANIMATIONEN.put(schluessel, aktuell);
        return aktuell;
    }

    /** Einblend-Faktor 0..1 seit einem Zeitpunkt (für Seitenwechsel). */
    public static float einblenden(long seit, long dauerMs) {
        float t = Math.min(1f, (System.currentTimeMillis() - seit) / (float) dauerMs);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    public static int mischen(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /**
     * Beginnt eine Seite wie die eingebauten Seiten der HandyMod: schwarzer Hintergrund und Kopfzeile
     * mit "Zurück". Liefert die absolute y-Position, ab der Inhalt gezeichnet werden kann.
     */
    public static int seite(Zeichner z, String titel) {
        frame();
        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        // Kopfzeile der HandyMod nur für "Zurück"; der Titel steht groß darunter (passt auch auf schmale Handys).
        int y = z.y + z.kopf("", de.ja45.handy.erweiterung.integration.HandyIntegration::zurueck) + 4;
        textPassend(z, titel, z.x + RAND + 2, y, z.b - 2 * RAND - 4, 1.5f, 0.65f, Farben.TEXT);
        return y + 17;
    }

    /** true, wenn der Bildschirm schmal ist (kleines Fenster oder kleines Handy). */
    public static boolean schmal(Zeichner z) {
        return z.b < 150;
    }

    /** Linksbündiger Text in beliebiger Größe. */
    public static void textSkaliert(Zeichner z, String text, int x, int y, float skala, int farbe) {
        if (Math.abs(skala - 1f) < 0.001f) {
            z.text(text, x, y, farbe);
            return;
        }
        float f = KleineSchrift.skala(skala, z.nativ());
        text = KleineSchrift.passend(text, z.font.width(text), skala, f, z::gekuerzt);
        z.g.pose().pushMatrix();
        z.g.pose().translate(x, y);
        z.g.pose().scale(f, f);
        z.text(text, 0, 0, farbe);
        z.g.pose().popMatrix();
    }

    /**
     * Zeichnet Text so groß wie möglich (höchstens maxSkala), verkleinert ihn bis minSkala, damit er
     * in die Breite passt, und kürzt erst danach.
     */
    public static void textPassend(Zeichner z, String text, int x, int y, int breite, float maxSkala, float minSkala, int farbe) {
        int w = Math.max(1, z.font.width(text));
        float s = Math.min(maxSkala, breite / (float) w);
        if (s >= minSkala) {
            textSkaliert(z, text, x, y, s, farbe);
        } else {
            textSkaliert(z, z.gekuerzt(text, (int) (breite / minSkala)), x, y, minSkala, farbe);
        }
    }

    /** Die erste Variante, die in die Breite passt (sonst die letzte, gekürzt). */
    public static String passend(Zeichner z, int breite, String... varianten) {
        for (String v : varianten) {
            if (z.font.width(v) <= breite) {
                return v;
            }
        }
        return z.gekuerzt(varianten[varianten.length - 1], breite);
    }

    /**
     * Beschriftung links, Wert rechtsbündig bis {@code xRechts}. Der Wert bleibt ganz; die Beschriftung nimmt die erste
     * passende Variante (mit „|“ getrennt) oder wird gekürzt – vorher liefen lange Beschriftungen in den Wert hinein.
     */
    public static void linksRechts(Zeichner z, String links, int x, String rechts, int xRechts, int y, int farbeLinks,
            int farbeRechts) {
        int platz = xRechts - x - z.font.width(rechts) - 6;
        z.text(passend(z, platz, links.split("\\|")), x, y, farbeLinks);
        z.textRechts(rechts, xRechts, y, farbeRechts);
    }

    /**
     * Kleiner Text, mittig, in höchstens {@code breite} Einheiten: nimmt die erste Variante, die bei scharfer Schrift
     * (siehe {@link KleineSchrift}) hineinpasst, sonst die letzte gekürzt.
     */
    public static void kleinMitte(Zeichner z, int mitteX, int y, int breite, float skala, int farbe, String... varianten) {
        float f = KleineSchrift.skala(skala, z.nativ());
        z.textKleinMitte(passend(z, (int) (breite / f), varianten), mitteX, y, f, farbe);
    }

    /** Wie viele Zeilen {@link #kleinAbsatzMitte} bräuchte. */
    public static int kleinZeilen(Zeichner z, String text, int breite, float skala) {
        float f = KleineSchrift.skala(skala, z.nativ());
        return z.font.split(net.minecraft.network.chat.Component.literal(text), (int) (breite / f)).size();
    }

    /** Kleiner Absatz, mittig umgebrochen auf {@code breite} Einheiten. Liefert die Zahl der Zeilen. */
    public static int kleinAbsatzMitte(Zeichner z, String text, int mitteX, int y, int breite, int zeilenHoehe, float skala,
            int farbe) {
        float f = KleineSchrift.skala(skala, z.nativ());
        List<FormattedCharSequence> zeilen = z.font.split(net.minecraft.network.chat.Component.literal(text), (int) (breite / f));
        for (int i = 0; i < zeilen.size(); i++) {
            FormattedCharSequence s = zeilen.get(i);
            z.g.pose().pushMatrix();
            z.g.pose().translate(mitteX - z.font.width(s) * f / 2f, y + i * zeilenHoehe);
            z.g.pose().scale(f, f);
            z.g.drawString(z.font, s, 0, 0, farbe, false);
            z.g.pose().popMatrix();
        }
        return zeilen.size();
    }

    public static void karte(Zeichner z, int x, int y, int b, int h) {
        z.rund(x, y, b, h, 7f, Farben.FLAECHE);
    }

    public static void karte(Zeichner z, int x, int y, int b, int h, int farbe) {
        z.rund(x, y, b, h, 7f, farbe);
    }

    /** Überschrift einer Gruppe, wie in den Einstellungen von iOS. */
    public static int abschnitt(Zeichner z, String titel, int y) {
        z.text(z.gekuerzt(titel.toUpperCase(java.util.Locale.ROOT), z.b - 2 * RAND - 6), z.x + RAND + 4, y, Farben.TEXT_GRAU);
        return y + 11;
    }

    /** Trennlinie innerhalb einer Karte. */
    public static void linie(Zeichner z, int x, int y, int b) {
        z.rechteck(x, y, b, 1, Farben.LINIE);
    }

    /**
     * Animierter Ein/Aus-Schalter (22×13). Grün = erlaubt / an.
     *
     * @param aktiv false = ausgegraut und nicht klickbar
     */
    public static void schalter(Zeichner z, String schluessel, int x, int y, boolean an, boolean aktiv, Runnable aktion) {
        float t = animiert("schalter:" + schluessel, an ? 1f : 0f, 18f);
        int b = 22;
        int h = 13;
        int hintergrund = mischen(Farben.FLAECHE_HELL, Farben.GRUEN, t);
        if (!aktiv) {
            hintergrund = Farben.mitAlpha(hintergrund, 0x80);
        }
        z.rund(x, y, b, h, h / 2f, hintergrund);
        float knopfX = x + 1.5f + t * (b - h);
        z.kreis(knopfX + (h - 3) / 2f, y + h / 2f, (h - 3) / 2f, aktiv ? Farben.WEISS : 0xFFB0B0B0);
        if (aktiv && aktion != null) {
            z.klickbar(x - 4, y - 4, b + 8, h + 8, aktion);
        }
    }

    /** Fortschrittsbalken mit abgerundeten Enden. */
    public static void fortschritt(Zeichner z, int x, int y, int b, int h, float wert, int farbe) {
        z.rund(x, y, b, h, h / 2f, Farben.FLAECHE_HELL);
        int f = Math.max(h, Math.round(b * Math.max(0f, Math.min(1f, wert))));
        z.rund(x, y, f, h, h / 2f, farbe);
    }

    /** Kleiner Punkt für den Online-Status. */
    public static void statusPunkt(Zeichner z, int x, int y, boolean online) {
        z.kreis(x, y, 3.5f, Farben.FLAECHE);
        z.kreis(x, y, 2.5f, online ? Farben.GRUEN : 0xFF636366);
    }

    /** Drehender Lade-Indikator aus drei Punkten. */
    public static void laden(Zeichner z, int cx, int cy, int farbe) {
        double t = (System.currentTimeMillis() % 1200) / 1200.0 * Math.PI * 2;
        for (int i = 0; i < 3; i++) {
            double w = t + i * (Math.PI * 2 / 3);
            int a = 0x60 + i * 0x4F;
            z.kreis((float) (cx + Math.cos(w) * 3.5), (float) (cy + Math.sin(w) * 3.5), 1.4f, Farben.mitAlpha(farbe, a));
        }
    }

    /**
     * Spielerprofilbild: echtes Skin-Gesicht, wenn der Spieler online ist, sonst der farbige
     * Avatar der HandyMod mit Anfangsbuchstaben.
     */
    public static void gesicht(Zeichner z, UUID uuid, String name, int x, int y, int groesse) {
        PlayerInfo info = MinecraftTransport.info(name);
        if (info != null) {
            z.rund(x - 1, y - 1, groesse + 2, groesse + 2, 3f, Farben.FLAECHE_HELL);
            PlayerFaceRenderer.draw(z.g, info.getSkin(), x, y, groesse);
        } else {
            // HandyMod: avatar(uuid, name, mitteX, mitteY, radius)
            z.avatar(uuid, name, x + groesse / 2, y + groesse / 2, groesse / 2);
        }
    }

    /** App-Icon aus assets/handymod/textures/gui/&lt;symbol&gt;.png, wie auf dem Startbildschirm. */
    public static void icon(Zeichner z, String symbol, int x, int y, int groesse) {
        z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + symbol + ".png"), x, y, 0f, 0f,
                groesse, groesse, groesse, groesse);
    }

    /** Pillenförmiger Knopf mit zentriertem Text. Liefert die Breite. */
    public static int pille(Zeichner z, int x, int y, String text, int hintergrund, int textFarbe, Runnable aktion) {
        int b = z.font.width(text) + 14;
        int h = 14;
        boolean ueber = aktion != null && z.ueber(x, y, b, h);
        z.rund(x, y, b, h, h / 2f, ueber ? Zeichner.heller(hintergrund) : hintergrund);
        z.textMitte(text, x + b / 2, y + 3, textFarbe);
        if (aktion != null) {
            z.klickbar(x, y, b, h, aktion);
        }
        return b;
    }

    public static int pillenBreite(Zeichner z, String text) {
        return z.font.width(text) + 14;
    }

    /** Großer Knopf über die volle Breite. */
    public static void knopf(Zeichner z, int x, int y, int b, String text, int farbe, Runnable aktion) {
        z.knopf(x, y, b, 18, text, farbe, aktion);
    }

    /** Text mit Zeilenumbruch. Liefert die y-Position unter dem Text. */
    public static int absatz(Zeichner z, String text, int x, int y, int breite, int farbe) {
        List<FormattedCharSequence> zeilen = z.umbrechen(text, breite);
        for (FormattedCharSequence s : zeilen) {
            z.zeile(s, x, y, farbe);
            y += 10;
        }
        return y;
    }

    /** Höhe, die {@link #absatz} brauchen würde. */
    public static int absatzHoehe(Zeichner z, String text, int breite) {
        return z.umbrechen(text, breite).size() * 10;
    }

    /** Pfeil "›" am rechten Rand einer Zeile. */
    public static void pfeil(Zeichner z, int rechts, int y) {
        z.textRechts("›", rechts, y, Farben.TEXT_GRAU);
    }

    /** Runder Buchstaben-Kreis als Symbol für Berechtigungen. */
    public static void symbolKreis(Zeichner z, int x, int y, int groesse, int farbe, String zeichen) {
        z.rund(x, y, groesse, groesse, 5f, farbe);
        z.textMitte(zeichen, x + groesse / 2, y + (groesse - 8) / 2, Farben.WEISS);
    }
}
