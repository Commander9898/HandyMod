package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Ein Rezept im Gitter plus Mengenrechner („Wie viel brauche ich für 64 Stück?“). */
public final class RezeptSeite implements Seite {
    private static final int[] MENGEN = {1, 8, 16, 32, 64, 128, 256, 512};
    private final RezeptEintrag r;
    private final Rollbereich scroll = new Rollbereich();
    private int mengeIndex;

    public RezeptSeite(RezeptEintrag r) {
        this.r = r;
        // Bei Stapel-Ergebnissen (z. B. 4 Fackeln) gleich 64 vorschlagen
        mengeIndex = r.menge() > 1 ? 4 : 0;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, r.name());
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = scroll.beginnen(z, y0);
        z.text(r.art().name, x + 2, y, Farben.TEXT_GRAU);
        y += 14;

        // Gitter
        int zelle = Math.min(26, (b - 60) / 4);
        int gitterB = 3 * zelle;
        int gx = x + (b - (gitterB + zelle + 18 + zelle)) / 2;
        Bausteine.karte(z, x, y, b, gitterB + 16);
        int gy = y + 8;
        int ox = gx + (3 - r.breite()) * zelle / 2;
        int oy = gy + (3 - r.hoehe()) * zelle / 2;
        if (r.art() == RezeptEintrag.Art.GEFORMT || r.art() == RezeptEintrag.Art.FORMLOS) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    z.rund(gx + col * zelle + 1, gy + row * zelle + 1, zelle - 2, zelle - 2, 4f, Farben.FLAECHE_HELL);
                }
            }
            for (int i = 0; i < r.zellen().size(); i++) {
                int col = i % r.breite();
                int row = i / r.breite();
                ItemStack s = ItemZeichnen.wechselnd(r.zellen().get(i));
                float g = zelle - 8;
                ItemZeichnen.item(z, s, ox + col * zelle + 4, oy + row * zelle + 4, g);
            }
        } else {
            // Ofen/Steinsäge: Zutat oben, Brennstoff unten
            int cx = gx + zelle;
            z.rund(cx + 1, gy + 1, zelle - 2, zelle - 2, 4f, Farben.FLAECHE_HELL);
            ItemZeichnen.item(z, ItemZeichnen.wechselnd(r.zellen().get(0)), cx + 4, gy + 4, zelle - 8);
            if (r.art() == RezeptEintrag.Art.OFEN) {
                z.kreis(cx + zelle / 2f, gy + zelle + zelle / 2f, zelle / 5f, 0xFFFF9F0A);
                z.kreis(cx + zelle / 2f, gy + zelle + zelle / 2f + 1, zelle / 9f, 0xFFFFD60A);
                z.rund(cx + 1, gy + 2 * zelle + 1, zelle - 2, zelle - 2, 4f, Farben.FLAECHE_HELL);
                ItemZeichnen.item(z, ItemZeichnen.wechselnd(r.brennstoff()), cx + 4, gy + 2 * zelle + 4, zelle - 8);
            }
        }
        int px = gx + gitterB + 4;
        z.textMitte("→", px + 7, gy + gitterB / 2 - 4, Farben.TEXT_GRAU);
        int ex = px + 18;
        z.rund(ex, gy + zelle - 2, zelle + 4, zelle + 4, 5f, Farben.BLAU);
        ItemZeichnen.item(z, r.ergebnis(), ex + 4, gy + zelle + 2, zelle - 4);
        if (r.menge() > 1) {
            z.textRechts("×" + r.menge(), ex + zelle + 3, gy + 2 * zelle - 6, Farben.WEISS);
        }
        y += gitterB + 22;

        // Mengenrechner
        y = Bausteine.abschnitt(z, "Wie viele brauchst du?", y);
        int px2 = x;
        int py = y;
        for (int i = 0; i < MENGEN.length; i++) {
            String t = String.valueOf(MENGEN[i]);
            int w = Bausteine.pillenBreite(z, t);
            if (px2 + w > x + b) {
                px2 = x;
                py += 18;
            }
            final int idx = i;
            int breite = Bausteine.pille(z, px2, py, t, i == mengeIndex ? Farben.BLAU : Farben.FLAECHE, i == mengeIndex ? Farben.WEISS : Farben.TEXT, null);
            scroll.klickbar(z, px2, py, breite, 14, () -> mengeIndex = idx);
            px2 += breite + 4;
        }
        y = py + 22;

        long ziel = MENGEN[mengeIndex];
        long vorgaenge = Bedarf.vorgaenge(ziel, r.menge());
        String einheit = r.art() == RezeptEintrag.Art.OFEN ? "× schmelzen" : "× herstellen";
        z.text(vorgaenge + " " + einheit + " → " + vorgaenge * r.menge() + " Stück", x + 2, y, Farben.TEXT);
        y += 14;

        // Zutaten zusammenzählen (erste mögliche Variante je Zelle)
        List<String> schluessel = new ArrayList<>();
        Map<String, ItemStack> bild = new HashMap<>();
        for (List<ItemStack> moeglich : r.zellen()) {
            if (moeglich.isEmpty()) {
                continue;
            }
            ItemStack s = moeglich.get(0);
            String k = BuiltInRegistries.ITEM.getKey(s.getItem()).toString() + (moeglich.size() > 1 ? "*" : "");
            schluessel.add(k);
            bild.putIfAbsent(k, s);
        }
        List<Bedarf.Posten> posten = Bedarf.zutaten(schluessel, vorgaenge);
        int h = 22;
        Bausteine.karte(z, x, y, b, Math.max(1, posten.size()) * h);
        for (int i = 0; i < posten.size(); i++) {
            Bedarf.Posten p = posten.get(i);
            int zy = y + i * h;
            if (i > 0) {
                Bausteine.linie(z, x + 26, zy, b - 26);
            }
            ItemStack s = bild.get(p.schluessel());
            ItemZeichnen.item(z, s, x + 5, zy + 3, 16);
            String name = s.getHoverName().getString() + (p.schluessel().endsWith("*") ? " (o. ä.)" : "");
            z.text(z.gekuerzt(name, b - 90), x + 26, zy + 7, Farben.TEXT);
            z.textRechts(Bedarf.menge(p.anzahl()), x + b - 6, zy + 7, Farben.TEXT_GRAU);
        }
        y += Math.max(1, posten.size()) * h + 6;
        if (r.art() == RezeptEintrag.Art.OFEN) {
            y = Bausteine.absatz(z, "Brennstoff: 1 Kohle reicht für 8 Items (" + (vorgaenge + 7) / 8 + " Kohle).", x + 4, y, b - 8,
                    Farben.TEXT_GRAU);
        }
        if (r.herstellbar()) {
            y = Bausteine.absatz(z, "● Du hast genug für mindestens einmal.", x + 4, y + 2, b - 8, Farben.GRUEN);
        }
        scroll.beenden(z, y + 6);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }

    /** Für Tests. */
    public void mengeSetzen(int index) {
        mengeIndex = index;
    }
}
