package de.ja45.handy.erweiterung.familylink.ui;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** Verwaltungsmenü einer verbundenen Person. */
public final class PersonSeite implements Seite {
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yy").withZone(ZoneId.systemDefault());

    private final String name;
    private final Rolle rolle;
    private final Rollbereich scroll = new Rollbereich();
    private final long geoeffnet = System.currentTimeMillis();
    private long trennenBestaetigenBis;
    private long entfernenBestaetigenBis;

    public PersonSeite(String name, Rolle rolle) {
        this.name = name;
        this.rolle = rolle;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        FamilyLinkDienst d = FamilyLink.dienst();
        int oben = Bausteine.seite(z, "Person");
        Optional<Verbindung> ov = d.finden(name, rolle);
        if (ov.isEmpty()) {
            z.textMitte("Nicht mehr verbunden", z.x + z.b / 2, oben + 24, Farben.TEXT_GRAU);
            Bausteine.pille(z, z.x + z.b / 2 - Bausteine.pillenBreite(z, "Zurück") / 2, oben + 40, "Zurück",
                    Farben.FLAECHE_HELL, Farben.BLAU, HandyIntegration::zurueck);
            return;
        }
        Verbindung v = ov.get();
        boolean online = d.istOnline(v.name);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        float ein = Bausteine.einblenden(geoeffnet, 250);
        int y = scroll.beginnen(z, oben) + Math.round((1f - ein) * 10);

        // Profil
        int gross = 36;
        Bausteine.gesicht(z, FamilyLink.uuidVon(v), v.name, z.x + z.b / 2 - gross / 2, y + 2, gross);
        if (!v.beendet) {
            z.kreis(z.x + z.b / 2f + gross / 2f - 2, y + gross, 4.5f, Farben.HINTERGRUND);
            z.kreis(z.x + z.b / 2f + gross / 2f - 2, y + gross, 3.2f, online ? Farben.GRUEN : 0xFF636366);
        }
        y += gross + 8;
        z.textMitte(v.name, z.x + z.b / 2, y, Farben.TEXT);
        y += 11;
        String rolleText = v.istVerwalter() ? (b >= 140 ? "Du verwaltest diese Person" : "Du verwaltest")
                : (b >= 140 ? "Diese Person verwaltet dich" : "Verwaltet dich");
        z.textMitte(z.gekuerzt(rolleText, b), z.x + z.b / 2, y, Farben.TEXT_GRAU);
        y += 14;

        // Status-Karte
        int sh = 46;
        Bausteine.karte(z, x, y, b, sh);
        boolean breit = b - 16 - z.font.width("Status") - 6 >= z.font.width("Wird abgeglichen");
        if (breit) {
            statusZeile(z, x + 8, y + 6, b - 16, "Online", v.beendet ? "–" : online ? "Ja" : "Nein",
                    online && !v.beendet ? Farben.GRUEN : Farben.TEXT_GRAU);
            statusZeile(z, x + 8, y + 18, b - 16, "Status", verbindungsStatus(v, b >= 150),
                    v.beendet ? Farben.ROT : v.pausiert ? Bausteine.ORANGE : Farben.GRUEN);
            statusZeile(z, x + 8, y + 30, b - 16, "Seit", v.seit > 0 ? DATUM.format(Instant.ofEpochMilli(v.seit)) : "–",
                    Farben.TEXT_GRAU);
        } else {
            z.text(z.gekuerzt(v.beendet ? "–" : online ? "● Online" : "○ Offline", b - 16), x + 8, y + 6,
                    online && !v.beendet ? Farben.GRUEN : Farben.TEXT_GRAU);
            z.text(z.gekuerzt(verbindungsStatus(v, false), b - 16), x + 8, y + 18,
                    v.beendet ? Farben.ROT : v.pausiert ? Bausteine.ORANGE : Farben.GRUEN);
            z.text(z.gekuerzt("Seit " + (v.seit > 0 ? DATUM.format(Instant.ofEpochMilli(v.seit)) : "–"), b - 16), x + 8, y + 30,
                    Farben.TEXT_GRAU);
        }
        y += sh + 8;

        // Aktionen
        y = Bausteine.abschnitt(z, "Aktionen", y);
        boolean gewaehlt = v.name.equalsIgnoreCase(d.daten().ausgewaehlt);
        int zh = 22;
        int anzahl = v.beendet ? 2 : (v.istMitglied() ? 3 : 2);
        Bausteine.karte(z, x, y, b, zh * anzahl);
        int zy = y;

        // 1) Person auswählen
        z.text(z.gekuerzt(gewaehlt ? "Ausgewählt" : (b >= 130 ? "Person auswählen" : "Auswählen"), b - 24), x + 8, zy + 7,
                gewaehlt ? Farben.BLAU : Farben.TEXT);
        if (gewaehlt) {
            z.textRechts("✓", x + b - 8, zy + 7, Farben.BLAU);
        }
        scroll.klickbar(z, x, zy, b, zh, () -> d.auswaehlen(gewaehlt ? null : v.name));
        zy += zh;

        if (!v.beendet) {
            // 2) Berechtigungen anzeigen
            Bausteine.linie(z, x + 8, zy, b - 8);
            z.text(z.gekuerzt("Berechtigungen", b - 24), x + 8, zy + 7, Farben.TEXT);
            int n = Sperrmaske.anzahlGesperrt(v.gesperrt);
            String rechts = n == 0 ? "alle erlaubt" : n + " gesperrt";
            if (b - 30 - z.font.width("Berechtigungen") > z.font.width(rechts)) {
                z.textRechts(rechts, x + b - 16, zy + 7, Farben.TEXT_GRAU);
            }
            Bausteine.pfeil(z, x + b - 6, zy + 7);
            scroll.klickbar(z, x, zy, b, zh, () -> HandyIntegration.oeffnen(new BerechtigungenSeite(v.name, v.rolle)));
            zy += zh;

            // 3) Nur Mitglied: Pausieren direkt hier
            if (v.istMitglied()) {
                Bausteine.linie(z, x + 8, zy, b - 8);
                z.text(z.gekuerzt(b >= 160 ? "Einschränkungen pausieren" : "Pausieren", b - 44), x + 8, zy + 7, Farben.TEXT);
                Bausteine.schalter(z, "person:pause:" + v.name, x + b - 30, zy + 5, v.pausiert, true, null);
                scroll.klickbar(z, x, zy, b, zh, () -> d.pausieren(v.name, !v.pausiert));
                zy += zh;
            }
        } else {
            Bausteine.linie(z, x + 8, zy, b - 8);
            z.text(z.gekuerzt("Berechtigungen (beendet)", b - 16), x + 8, zy + 7, Farben.TEXT_GRAU);
            zy += zh;
        }
        y = zy + 10;

        // Gefährliche Aktionen
        if (!v.beendet) {
            boolean best = System.currentTimeMillis() < trennenBestaetigenBis;
            Bausteine.karte(z, x, y, b, 20);
            z.textMitte(z.gekuerzt(best ? (b >= 160 ? "Wirklich beenden? Nochmal tippen" : "Nochmal tippen") : (b >= 120 ? "Verbindung beenden" : "Beenden"), b - 8), x + b / 2, y + 6, Farben.ROT);
            scroll.klickbar(z, x, y, b, 20, () -> {
                if (System.currentTimeMillis() < trennenBestaetigenBis) {
                    d.trennen(v.name, v.rolle);
                    trennenBestaetigenBis = 0;
                } else {
                    trennenBestaetigenBis = System.currentTimeMillis() + 3000;
                }
            });
            y += 24;
        }
        boolean bestE = System.currentTimeMillis() < entfernenBestaetigenBis;
        Bausteine.karte(z, x, y, b, 20);
        z.textMitte(z.gekuerzt(bestE ? (b >= 160 ? "Wirklich entfernen? Nochmal tippen" : "Nochmal tippen") : (b >= 120 ? "Aus Liste entfernen" : "Entfernen"), b - 8), x + b / 2, y + 6, Farben.ROT);
        scroll.klickbar(z, x, y, b, 20, () -> {
            if (System.currentTimeMillis() < entfernenBestaetigenBis) {
                d.entfernen(v.name, v.rolle);
                entfernenBestaetigenBis = 0;
                HandyIntegration.zurueck();
            } else {
                entfernenBestaetigenBis = System.currentTimeMillis() + 3000;
            }
        });
        y += 24;
        if (!v.beendet) {
            y = Bausteine.absatz(z, "Entfernen beendet auch die Verbindung.", x + 4, y, b - 8, Farben.TEXT_GRAU);
        }
        scroll.beenden(z, y + 4);
    }

    private static void statusZeile(Zeichner z, int x, int y, int b, String titel, String wert, int farbe) {
        z.text(titel, x, y, Farben.TEXT_GRAU);
        z.textRechts(z.gekuerzt(wert, b - z.font.width(titel) - 6), x + b, y, farbe);
    }

    static String verbindungsStatus(Verbindung v, boolean lang) {
        if (v.beendet) {
            return "Beendet";
        }
        if (v.pausiert) {
            return lang ? (v.istVerwalter() ? "Pausiert (von " + v.name + ")" : "Pausiert (von dir)") : "Pausiert";
        }
        if (v.istVerwalter() && !v.synchronisiert()) {
            return lang ? "Wird abgeglichen" : "Abgleich";
        }
        return "Verbunden";
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }
}
