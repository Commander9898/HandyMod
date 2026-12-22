package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.addons.AddonLogik;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonBau;
import de.ja45.handy.erweiterung.api.AddonEinstellung;
import de.ja45.handy.erweiterung.api.AddonWahl;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Einträge aus einer langen Liste auswählen (Blöcke, Items, Kreaturen …), mit Suche und Bildern. */
public final class AddonListeSeite extends AddonGeruest {
    private static final int H = 20;

    private final AddonEinstellung e;
    private final List<AddonWahl> alle;
    private final Map<String, ItemStack> bilder = new HashMap<>();
    private boolean nurGewaehlte;
    private Set<String> gewaehlt = Set.of();
    private long gelesen;
    private List<AddonWahl> zeigt = List.of();
    private String zeigtFuer;

    public AddonListeSeite(AddonApp app, AddonEinstellung e) {
        this(app, e, e.moegliche());
    }

    private AddonListeSeite(AddonApp app, AddonEinstellung e, List<AddonWahl> alle) {
        super(app, e.name(), "liste." + e.id(), alle.size() > 8 ? "Suchen" : null);
        this.e = e;
        this.alle = alle;
    }

    /** Eine Auswahl mit vielen Möglichkeiten als Liste. */
    static AddonListeSeite ausOptionen(AddonApp app, AddonEinstellung e) {
        return new AddonListeSeite(app, AddonBau.liste(e.id(), e.name(), e.beschreibung(), true, e::text,
                () -> e.optionen().stream().map(o -> new AddonWahl(o, o, "")).toList(), () -> Set.of(String.valueOf(e.wert())),
                ids -> ids.forEach(e::setzen)).standard(e::zuruecksetzen));
    }

    @Override
    int kopf(Zeichner z, int x, int y, int b) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - gelesen > 500) { // der Wert kann sich auch anderswo ändern
            gelesen = jetzt;
            gewaehlt = e.gewaehlte();
        }
        int h = super.kopf(z, x, y, b);
        if (e.einzeln()) {
            return h;
        }
        int mitte = b / 2;
        umschalter(z, x, y + h, mitte - 2, "Alle", !nurGewaehlte, false);
        umschalter(z, x + mitte + 2, y + h, b - mitte - 2, "Gewählt (" + gewaehlt.size() + ")", nurGewaehlte, true);
        return h + 18;
    }

    private void umschalter(Zeichner z, int x, int y, int b, String text, boolean an, boolean ziel) {
        z.rund(x, y, b, 14, 7f, an ? Farben.FLAECHE_HELL : Farben.FLAECHE);
        z.textMitte(z.gekuerzt(text, b - 6), x + b / 2, y + 3, an ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, y, b, 14, () -> {
            nurGewaehlte = ziel;
            rolle.nachOben();
        });
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        String text = suche == null ? "" : suche.text().strip();
        String fuer = text + "\n" + (nurGewaehlte ? gewaehlt : "");
        if (!fuer.equals(zeigtFuer)) {
            zeigtFuer = fuer;
            zeigt = AddonLogik.filtern(alle, text, gewaehlt, nurGewaehlte);
        }
        if (zeigt.isEmpty()) {
            y = Bausteine.absatz(z, nurGewaehlte && text.isEmpty() ? "Noch nichts ausgewählt." : "Nichts gefunden.", x + 4, y + 4, b - 8,
                    Farben.TEXT_GRAU) + 8;
        } else {
            Bausteine.karte(z, x, y, b, zeigt.size() * H);
            for (int i = 0; i < zeigt.size(); i++) {
                if (rolle.sichtbar(y, H)) {
                    if (i > 0) {
                        Bausteine.linie(z, x + 8, y, b - 8);
                    }
                    eintrag(z, x, y, b, zeigt.get(i));
                }
                y += H;
            }
            y += 8;
        }
        int px = x;
        if (!e.einzeln()) {
            if (!nurGewaehlte && !zeigt.isEmpty()) {
                px += knopf(z, px, y, text.isEmpty() ? "Alle" : "Alle Treffer", () -> {
                    Set<String> neu = new LinkedHashSet<>(gewaehlt);
                    zeigt.forEach(w -> neu.add(w.id()));
                    waehlen(neu);
                });
            }
            px += knopf(z, px, y, "Keine", () -> waehlen(Set.of()));
        }
        knopf(z, px, y, "Standard", () -> {
            e.zuruecksetzen();
            neuLesen();
        });
        return y + 16;
    }

    private int knopf(Zeichner z, int x, int y, String text, Runnable aktion) {
        int b = Bausteine.pille(z, x, y, text, Farben.FLAECHE, Farben.BLAU, null);
        rolle.klickbar(z, x, y, b, 14, aktion);
        return b + 4;
    }

    private void eintrag(Zeichner z, int x, int y, int b, AddonWahl w) {
        if (rolle.ueber(z, x, y, b, H)) {
            z.rund(x, y, b, H, 7f, Farben.mitAlpha(Farben.WEISS, 0x10));
        }
        zeilen.zeigtAuf(z, x, y, b, H, w.id(), w.id().equals(w.name()) ? "" : w.id()); // gleiche Namen unterscheiden (Schild an der Wand)
        int tx = x + 8;
        if (!w.item().isEmpty()) {
            ItemStack bild = bilder.computeIfAbsent(w.item(), AddonListeSeite::bild);
            if (!bild.isEmpty()) {
                ItemZeichnen.item(z, bild, x + 6, y + 3, 14);
                tx = x + 25;
            }
        }
        boolean an = gewaehlt.contains(w.id());
        z.text(z.gekuerzt(w.name(), x + b - 20 - tx), tx, y + 6, Farben.TEXT);
        if (an) {
            z.kreis(x + b - 11, y + H / 2f, 5.5f, Farben.BLAU);
            z.textMitte("✔", x + b - 11, y + 6, Farben.WEISS);
        } else if (!e.einzeln()) {
            z.kreis(x + b - 11, y + H / 2f, 5.5f, Farben.LINIE);
            z.kreis(x + b - 11, y + H / 2f, 4.5f, Farben.FLAECHE);
        }
        rolle.klickbar(z, x, y, b, H, () -> waehlen(AddonLogik.getippt(gewaehlt, w.id(), e.einzeln())));
    }

    private static ItemStack bild(String id) {
        Identifier i = Identifier.tryParse(id);
        return i == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(i).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private void waehlen(Set<String> ids) {
        e.waehlen(ids);
        neuLesen();
    }

    private void neuLesen() {
        gewaehlt = e.gewaehlte();
        gelesen = System.currentTimeMillis();
        AddonApps.geaendert(app);
    }
}
