package de.ja45.handy.erweiterung.werkzeuge.fuchs;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;

/** App „Fuchs-Zähler“: Anzahl im aktuellen Chunk, Höhenbereich und Anzeige über der Hotbar. */
public final class FuchsZaehlerSeite implements Seite {
    private static final int FUCHS = 0xFFFF8A3D;
    private final Rollbereich rolle = new Rollbereich();

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        FuchsZaehler.zaehlen();
        FuchsZaehler.Daten d = FuchsZaehler.daten();
        FuchsZaehler.Stand s = FuchsZaehler.stand();
        Minecraft mc = Minecraft.getInstance();
        int weltMin = mc.level == null ? -64 : mc.level.getMinY();
        int weltMax = mc.level == null ? 319 : mc.level.getMaxY();
        int meinY = mc.player == null ? 64 : mc.player.getBlockY();

        int y0 = Bausteine.seite(z, "Fuchs-Zähler");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);

        // Große Zahl
        Bausteine.karte(z, x, y, b, 74);
        String zahl = String.valueOf(s.gesamt());
        Bausteine.textSkaliert(z, zahl, x + b / 2 - Math.round(z.font.width(zahl) * 2.5f / 2), y + 8, 2.5f, FUCHS);
        String was = s.gesamt() == 1 ? "Fuchs im Chunk" : "Füchse im Chunk";
        z.textMitte(was, x + b / 2, y + 34, Farben.TEXT);
        z.textMitte(s.rot() + " rot · " + s.schnee() + " Schnee", x + b / 2, y + 46, Farben.TEXT_GRAU);
        z.textMitte("Chunk " + s.chunkX() + ", " + s.chunkZ() + " · Y " + s.von() + " bis " + s.bis(), x + b / 2, y + 58,
                Farben.TEXT_GRAU);
        y += 80;

        // Höhe
        y = Bausteine.abschnitt(z, "Höhe", y);
        int start = y;
        Bausteine.karte(z, x, y, b, hoehe > 0 ? hoehe : Zeilen.H);
        Zeilen.schalter(z, rolle, x, y, b, "fuchs.hoehe", "Höhe begrenzen", d.hoeheBegrenzt, () -> {
            d.hoeheBegrenzt = !d.hoeheBegrenzt;
            if (d.hoeheBegrenzt && d.von == 60 && d.bis == 100) {
                d.von = meinY - 10;
                d.bis = meinY + 10;
            }
            FuchsZaehler.speichern();
        }, null, 8);
        y += Zeilen.H;
        if (d.hoeheBegrenzt) {
            Bausteine.linie(z, x + 8, y, b - 8);
            y = grenze(z, x, y, b, "Von Y", d.von, weltMin, weltMax, meinY, FuchsZaehler::setzenVon);
            Bausteine.linie(z, x + 8, y, b - 8);
            y = grenze(z, x, y, b, "Bis Y", d.bis, weltMin, weltMax, meinY, FuchsZaehler::setzenBis);
        }
        hoehe = y - start;
        y += 4;
        y = Bausteine.absatz(z, d.hoeheBegrenzt
                ? "Gezählt werden nur Füchse, die zwischen beiden Höhen stehen (beide Grenzen zählen mit)."
                : "Gezählt wird die ganze Höhe des Chunks, von Y " + weltMin + " bis " + weltMax + ".",
                x + 4, y, b - 8, Farben.TEXT_GRAU) + 6;

        // Anzeige
        y = Bausteine.abschnitt(z, "Anzeige", y);
        Zeilen.gruppe(z, x, y, b, 1);
        Zeilen.schalter(z, rolle, x, y, b, "fuchs.hotbar", "Über der Hotbar", d.ueberHotbar, () -> {
            d.ueberHotbar = !d.ueberHotbar;
            FuchsZaehler.speichern();
        }, null, 8);
        y += Zeilen.H + 4;
        y = Bausteine.absatz(z, d.ueberHotbar ? "Im Spiel steht über der Hotbar: „" + FuchsZaehler.hudText() + "“."
                : "Die Anzahl siehst du nur hier in der App.", x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 6);
    }

    private int hoehe;

    /** Eine Höhengrenze: Name, Wert mit − / +, „Hier“ und Regler. */
    private int grenze(Zeichner z, int x, int y, int b, String name, int wert, int min, int max, int meinY, IntConsumer setzen) {
        z.text(name, x + 8, y + 7, Farben.TEXT);
        // − Wert + Hier
        int px = x + b - 4;
        int hb = Bausteine.pillenBreite(z, "Hier");
        px -= hb;
        Bausteine.pille(z, px, y + 4, "Hier", Farben.FLAECHE_HELL, Farben.BLAU, null);
        rolle.klickbar(z, px, y, hb, Zeilen.H, () -> setzen.accept(Math.max(min, Math.min(max, meinY))));
        px -= 18;
        Bausteine.pille(z, px, y + 4, "+", Farben.FLAECHE_HELL, Farben.TEXT, null);
        rolle.klickbar(z, px, y, 16, Zeilen.H, () -> setzen.accept(Math.min(max, wert + 1)));
        String w = String.valueOf(wert);
        int wb = Math.max(22, z.font.width(w) + 6);
        px -= wb + 2;
        z.textMitte(w, px + wb / 2, y + 7, FUCHS);
        px -= 18;
        Bausteine.pille(z, px, y + 4, "−", Farben.FLAECHE_HELL, Farben.TEXT, null);
        rolle.klickbar(z, px, y, 16, Zeilen.H, () -> setzen.accept(Math.max(min, wert - 1)));
        y += Zeilen.H;
        // Regler (ziehen)
        int lx = x + 10;
        int lb = b - 20;
        float t = (wert - min) / (float) Math.max(1, max - min);
        t = Math.max(0, Math.min(1, t));
        boolean aktiv = name.equals(zieht);
        z.rund(lx, y + 2, lb, 4, 2f, Farben.FLAECHE_HELL);
        z.rund(lx, y + 2, Math.max(4, lb * t), 4, 2f, FUCHS);
        z.kreis(lx + lb * t, y + 4, aktiv ? 6f : 5f, Farben.WEISS);
        rolle.klickbar(z, x, y - 3, b, 14, () -> {
            zieht = name;
            setzen.accept(wertAus(z.mausX, lx, lb, min, max));
        });
        if (aktiv) {
            long f = Minecraft.getInstance().getWindow().handle();
            if (org.lwjgl.glfw.GLFW.glfwGetMouseButton(f, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS) {
                int neu = wertAus(z.mausX, lx, lb, min, max);
                if (neu != wert) {
                    setzenOhneSpeichern(name, neu);
                }
            } else {
                zieht = null;
                FuchsZaehler.speichern();
            }
        }
        return y + 12;
    }

    private String zieht;

    static int wertAus(int mausX, int lx, int lb, int min, int max) {
        double t = Math.max(0, Math.min(1, (mausX - lx) / (double) Math.max(1, lb)));
        return (int) Math.round(min + t * (max - min));
    }

    private static void setzenOhneSpeichern(String name, int wert) {
        if (name.startsWith("Von")) {
            FuchsZaehler.daten().von = wert;
        } else {
            FuchsZaehler.daten().bis = wert;
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public void fokusLoesen() {
        if (zieht != null) {
            zieht = null;
            FuchsZaehler.speichern();
        }
    }
}
