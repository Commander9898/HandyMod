package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonBau;
import de.ja45.handy.erweiterung.api.AddonEinstellung;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Eine Farbe einstellen: Palette, Rot, Grün, Blau, Deckkraft, genauer Farbcode und Regenbogen. */
final class AddonFarbSeite extends AddonGeruest {
    private final AddonEinstellung e;
    private final List<AddonGruppe> gruppen;

    AddonFarbSeite(AddonApp app, AddonEinstellung e) {
        super(app, e.name(), "farbe." + e.id(), null);
        this.e = e;
        this.gruppen = List.of(
                AddonBau.gruppe("", kanal("Rot", 16), kanal("Grün", 8), kanal("Blau", 0),
                        AddonBau.zahl("deckkraft", "Deckkraft in %", "0 ist unsichtbar.", () -> Math.round((farbe() >>> 24) / 2.55f),
                                v -> e.setzen(Math.round(v * 2.55f) << 24 | farbe() & 0xFFFFFF), 0, 100)),
                AddonBau.gruppe("",
                        AddonBau.text("code", "Farbcode", "", "#RRGGBB, mit Deckkraft #RRGGBBAA", () -> AddonBau.farbText(farbe()), t -> {
                            Integer f = AddonBau.farbeLesen(t);
                            return f != null && e.setzen(f);
                        }).standard(e::zuruecksetzen),
                        AddonBau.schalter("regenbogen", "Regenbogen", "Die Farbe läuft durch alle Farbtöne.", e::regenbogen, e::regenbogenSetzen)
                                .sichtbarWenn(e::hatRegenbogen),
                        AddonBau.aktion("standard", "Auf Standard", "", () -> {
                            e.zuruecksetzen();
                            return null;
                        })));
    }

    private int farbe() {
        return e.wert() instanceof Number n ? n.intValue() : 0xFFFFFFFF;
    }

    private AddonEinstellung kanal(String name, int bit) {
        return AddonBau.zahl(name, name, "", () -> farbe() >> bit & 255, v -> e.setzen(farbe() & ~(255 << bit) | v << bit), 0, 255)
                .standard(e::zuruecksetzen);
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        int f = farbe();
        // Vorschau vor heller und dunkler Hälfte, damit man die Deckkraft sieht
        z.rund(x, y, b, 26, 7f, 0xFFE8E8EC);
        z.rechteck(x + b / 2, y, b / 2 - 7, 26, 0xFF101014);
        z.rund(x + b - 14, y, 14, 26, 7f, 0xFF101014);
        z.rund(x + 8, y + 5, b - 16, 16, 5f, f);
        y += 32;

        int punkt = 14;
        int proZeile = Math.max(4, (b - 12 + 4) / (punkt + 4));
        int n = Zeilen.PALETTE.length;
        int hoehe = (n + proZeile - 1) / proZeile * (punkt + 4) + 8;
        int links = x + (b - Math.min(n, proZeile) * (punkt + 4) + 4) / 2;
        Bausteine.karte(z, x, y, b, hoehe);
        for (int i = 0; i < n; i++) {
            int c = Zeilen.PALETTE[i];
            int px = links + i % proZeile * (punkt + 4);
            int py = y + 6 + i / proZeile * (punkt + 4);
            boolean gewaehlt = (c & 0xFFFFFF) == (f & 0xFFFFFF);
            z.kreis(px + punkt / 2f, py + punkt / 2f, punkt / 2f + (gewaehlt ? 1.5f : 0.7f), gewaehlt ? Farben.BLAU : Farben.LINIE);
            z.kreis(px + punkt / 2f, py + punkt / 2f, punkt / 2f, c);
            rolle.klickbar(z, px - 1, py - 1, punkt + 2, punkt + 2, () -> {
                int alpha = f >>> 24 == 0 ? 255 : f >>> 24; // eine unsichtbare Farbe auswählen soll sie sichtbar machen
                e.setzen(alpha << 24 | c & 0xFFFFFF);
                AddonApps.geaendert(app);
            });
        }
        return zeilen.gruppen(z, x, y + hoehe + 8, b, gruppen);
    }
}
