package de.ja45.handy.erweiterung.messenger.ton;

import de.ja45.handy.erweiterung.messenger.Freund;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Handy-Einstellungen › Audio & Mikrofon: Geräte, Mikrofon-Lautstärke mit Test, Lautstärke pro Spieler. */
public final class AudioSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private List<String> mikrofone;
    private List<String> ausgaben;
    private long geraeteZeit;

    private void geraeteLaden() {
        if (mikrofone == null || System.currentTimeMillis() - geraeteZeit > 5000) {
            mikrofone = TonEinstellungen.mikrofone();
            ausgaben = TonEinstellungen.ausgaben();
            geraeteZeit = System.currentTimeMillis();
        }
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        geraeteLaden();
        MikrofonTest.gesehen();
        TonEinstellungen.Daten d = TonEinstellungen.daten();
        int y0 = Bausteine.seite(z, "Audio & Mikrofon");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);

        // Mikrofon
        y = Bausteine.abschnitt(z, "Mikrofon", y);
        y = geraeteListe(z, x, y, b, mikrofone, d.mikrofon, n -> {
            d.mikrofon = n;
            TonEinstellungen.speichern();
            if (MikrofonTest.laeuft()) {
                MikrofonTest.stopp();
                MikrofonTest.umschalten();
            }
        });
        y += 4;
        Bausteine.karte(z, x, y, b, 38 + Zeilen.H + 14);
        Zeilen.regler(z, rolle, x, y, b, "audio.mikro", "Lautstärke", d.mikrofonProzent, 0, 200, d.mikrofonProzent + " %",
                t -> {
                    d.mikrofonProzent = (int) Math.round(t * 200 / 5.0) * 5;
                    TonEinstellungen.speichern();
                });
        int my = y + 38;
        Bausteine.linie(z, x + 8, my, b - 8);
        Zeilen.schalter(z, rolle, x, my, b, "audio.test", "Mikrofon testen", MikrofonTest.laeuft(), MikrofonTest::umschalten, null, 8);
        my += Zeilen.H;
        float p = MikrofonTest.pegel();
        z.rund(x + 10, my + 2, b - 20, 6, 3f, Farben.FLAECHE_HELL);
        if (p > 0.001f) {
            z.rund(x + 10, my + 2, Math.max(3, (b - 20) * Math.min(1, p * 1.6f)), 6, 3f, p > 0.55f ? 0xFFFF9F0A : 0xFF30D158);
        }
        y += 38 + Zeilen.H + 14 + 4;
        String fehler = MikrofonTest.fehler();
        y = Bausteine.absatz(z, fehler != null ? fehler
                : MikrofonTest.laeuft() ? "Sprich etwas – der Balken zeigt, wie laut du bei den anderen ankommst."
                : "100 % = unverändert. Mehr macht dich lauter, weniger leiser.", x + 4, y, b - 8,
                fehler != null ? 0xFFFF9F0A : Farben.TEXT_GRAU) + 6;

        // Ausgabe
        y = Bausteine.abschnitt(z, "Ausgabe (Lautsprecher)", y);
        y = geraeteListe(z, x, y, b, ausgaben, d.ausgabe, n -> {
            d.ausgabe = n;
            TonEinstellungen.speichern();
        });
        y = Bausteine.absatz(z, "Gilt ab dem nächsten Anruf oder der nächsten Sprachnachricht. Die Gesamtlautstärke kommt aus den "
                + "Minecraft-Einstellungen (Musik & Geräusche › Stimme/Sprache).", x + 4, y + 2, b - 8, Farben.TEXT_GRAU) + 6;

        // Spieler
        y = Bausteine.abschnitt(z, "Lautstärke der Spieler", y);
        List<String> namen = new ArrayList<>();
        for (Freund f : Relay.freunde()) {
            namen.add(f.name());
        }
        for (String n : d.spieler.keySet()) {
            if (namen.stream().noneMatch(m -> m.equalsIgnoreCase(n))) {
                namen.add(n);
            }
        }
        if (namen.isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Messenger-Freunde.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 6;
        } else {
            Bausteine.karte(z, x, y, b, namen.size() * 38);
            for (int i = 0; i < namen.size(); i++) {
                String n = namen.get(i);
                int zy = y + i * 38;
                if (i > 0) {
                    Bausteine.linie(z, x + 8, zy, b - 8);
                }
                int pr = TonEinstellungen.spielerProzent(n);
                Zeilen.regler(z, rolle, x, zy, b, "audio.sp." + n, n, pr, 0, 200, pr == 0 ? "stumm" : pr + " %", t -> {
                    TonEinstellungen.spielerSetzen(n, (int) Math.round(t * 200 / 5.0) * 5);
                    TonEinstellungen.speichern();
                });
            }
            y += namen.size() * 38 + 4;
            if (!d.spieler.isEmpty()) {
                Bausteine.pille(z, x + 2, y, "Alle auf 100 %", Farben.FLAECHE_HELL, Farben.BLAU, null);
                rolle.klickbar(z, x, y - 2, 90, 16, () -> {
                    d.spieler.clear();
                    TonEinstellungen.speichern();
                });
                y += 18;
            }
            y = Bausteine.absatz(z, "Gilt in Anrufen, Gruppenanrufen und bei Sprachnachrichten – nur bei dir.", x + 4, y, b - 8,
                    Farben.TEXT_GRAU);
        }
        rolle.beenden(z, y + 8);
    }

    private int geraeteListe(Zeichner z, int x, int y, int b, List<String> geraete, String gewaehlt, Consumer<String> waehlen) {
        List<String> alle = new ArrayList<>();
        alle.add("");
        alle.addAll(geraete);
        boolean fehlt = !gewaehlt.isEmpty() && !geraete.contains(gewaehlt);
        if (fehlt) {
            alle.add(gewaehlt);
        }
        Zeilen.gruppe(z, x, y, b, alle.size());
        for (String n : alle) {
            boolean an = n.equals(gewaehlt);
            String text = n.isEmpty() ? "Standard (System)" : n + (n.equals(gewaehlt) && fehlt ? " – nicht angeschlossen" : "");
            z.text(z.gekuerzt(text, b - 30), x + 8, y + 7, n.isEmpty() ? Farben.TEXT : Farben.TEXT);
            if (an) {
                z.textRechts("✓", x + b - 8, y + 7, Farben.BLAU);
            }
            rolle.klickbar(z, x, y, b, Zeilen.H, () -> waehlen.accept(n));
            y += Zeilen.H;
        }
        return y + 4;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public void fokusLoesen() {
        Zeilen.ziehenBeenden();
    }
}
