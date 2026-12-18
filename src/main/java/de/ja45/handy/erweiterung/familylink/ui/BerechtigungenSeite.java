package de.ja45.handy.erweiterung.familylink.ui;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Optional;

/**
 * Berechtigungsmenü einer Person.
 * Als Verwalter: sechs Schalter zum Ändern. Als Mitglied: dieselbe Liste nur zum Ansehen,
 * plus ein Schalter zum Pausieren – so sieht jeder seine eigenen Einschränkungen und kann sie aufheben.
 */
public final class BerechtigungenSeite implements Seite {
    private static final int[] FARBEN = {0xFF8E8E93, Bausteine.ORANGE, 0xFF30B0C7, 0xFFFF453A, 0xFF34C759, Bausteine.LILA};
    private static final String[] SYMBOLE = {"⛏", "▣", "»", "⚔", "●", "✋"};

    private final String name;
    private final Rolle rolle;
    private final Rollbereich scroll = new Rollbereich();
    private final long geoeffnet = System.currentTimeMillis();
    private long hinweisBis;

    public BerechtigungenSeite(String name, Rolle rolle) {
        this.name = name;
        this.rolle = rolle;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        FamilyLinkDienst d = FamilyLink.dienst();
        int oben = Bausteine.seite(z, "Berechtigungen");
        Optional<Verbindung> ov = d.finden(name, rolle);
        if (ov.isEmpty()) {
            z.textMitte("Nicht mehr verbunden", z.x + z.b / 2, oben + 24, Farben.TEXT_GRAU);
            return;
        }
        Verbindung v = ov.get();
        boolean bearbeitbar = v.istVerwalter() && !v.beendet;
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        float ein = Bausteine.einblenden(geoeffnet, 250);
        int y = scroll.beginnen(z, oben) + Math.round((1f - ein) * 10);

        // Kopf mit Gesicht
        Bausteine.gesicht(z, FamilyLink.uuidVon(v), v.name, x + 2, y + 2, 18);
        z.text(z.gekuerzt(v.name, b - 28), x + 26, y + 2, Farben.TEXT);
        String unter = v.istVerwalter() ? "Was darf " + v.name + "?" : "Für dich festgelegt";
        z.text(z.gekuerzt(unter, b - 28), x + 26, y + 12, Farben.TEXT_GRAU);
        y += 26;

        // Status der Synchronisierung
        y = syncZeile(z, d, v, x, y, b);

        // Die sechs Schalter
        Berechtigung[] alle = Berechtigung.values();
        int zh = 26;
        Bausteine.karte(z, x, y, b, zh * alle.length);
        for (int i = 0; i < alle.length; i++) {
            Berechtigung be = alle[i];
            int zy = y + i * zh;
            if (i > 0) {
                Bausteine.linie(z, x + 26, zy, b - 26);
            }
            boolean erlaubt = Sperrmaske.erlaubt(v.gesperrt, be);
            int farbe = erlaubt ? FARBEN[i] : Farben.mitAlpha(FARBEN[i], 0x70);
            String schalterKey = "recht:" + v.name + ":" + v.rolle + ":" + be.schluessel();
            int textB = b - 26 - 30;
            if (textB >= 30) {
                Bausteine.symbolKreis(z, x + 6, zy + 6, 14, farbe, SYMBOLE[i]);
                String titel = z.font.width(be.anzeigeName() + " erlauben") <= textB ? be.anzeigeName() + " erlauben" : be.anzeigeName();
                z.text(z.gekuerzt(titel, textB), x + 26, zy + 4, erlaubt ? Farben.TEXT : Farben.TEXT_GRAU);
                String zeileUnter = textB >= 70 ? be.beschreibung()
                        : (erlaubt ? Bausteine.passend(z, textB, "erlaubt", "an") : Bausteine.passend(z, textB, "gesperrt", "aus"));
                z.text(z.gekuerzt(zeileUnter, textB), x + 26, zy + 14, textB >= 70 ? Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0)
                        : (erlaubt ? Farben.GRUEN : Farben.ROT));
                Bausteine.schalter(z, schalterKey, x + b - 28, zy + 7, erlaubt, bearbeitbar, null);
            } else {
                // Sehr schmales Handy: Name oben, Schalter darunter.
                z.text(z.gekuerzt(be.anzeigeName(), b - 12), x + 6, zy + 3, erlaubt ? Farben.TEXT : Farben.TEXT_GRAU);
                Bausteine.schalter(z, schalterKey, x + 6, zy + 12, erlaubt, bearbeitbar, null);
                z.rund(x + b - 10, zy + 15, 5, 5, 2.5f, farbe);
            }
            if (bearbeitbar) {
                scroll.klickbar(z, x, zy, b, zh, () -> d.berechtigungSetzen(v.name, be, !Sperrmaske.erlaubt(v.gesperrt, be)));
            } else {
                scroll.klickbar(z, x, zy, b, zh, () -> hinweisBis = System.currentTimeMillis() + 4000);
            }
        }
        y += zh * alle.length + 6;

        if (bearbeitbar) {
            boolean neben = (b - 4) / 2 >= z.font.width("Alles erlauben") + 8;
            int kb = neben ? (b - 4) / 2 : b;
            knopf(z, x, y, kb, "Alles erlauben", Farben.GRUEN, () -> d.maskeSetzen(v.name, Sperrmaske.KEINE));
            int y2 = neben ? y : y + 18;
            knopf(z, neben ? x + kb + 4 : x, y2, kb, "Alles sperren", Farben.ROT,
                    () -> d.maskeSetzen(v.name, Berechtigung.alleBits()));
            y = y2 + 20;
            y = Bausteine.absatz(z, v.name + " sieht diese Einstellungen und kann sie jederzeit pausieren oder die Verbindung beenden.",
                    x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
        } else if (v.istMitglied() && !v.beendet) {
            // Eigene Einschränkungen aufheben
            Bausteine.karte(z, x, y, b, 22);
            z.text(z.gekuerzt(b >= 170 ? "Pausieren (alles erlauben)" : "Pausieren", b - 44), x + 8, y + 7, Farben.TEXT);
            Bausteine.schalter(z, "recht:pause:" + v.name, x + b - 30, y + 5, v.pausiert, true, null);
            scroll.klickbar(z, x, y, b, 22, () -> d.pausieren(v.name, !v.pausiert));
            y += 26;
            int farbe = System.currentTimeMillis() < hinweisBis ? Bausteine.GELB : Farben.TEXT_GRAU;
            y = Bausteine.absatz(z, v.name + " hat diese Einstellungen festgelegt. Du kannst sie jederzeit pausieren "
                    + "oder unter „Person“ die Verbindung beenden. Gilt nur auf deinem Client.", x + 4, y, b - 8, farbe) + 4;
        } else {
            y = Bausteine.absatz(z, "Die Verbindung ist beendet. Es gilt nichts mehr.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
        }
        scroll.beenden(z, y);
    }

    private void knopf(Zeichner z, int x, int y, int b, String text, int textFarbe, Runnable aktion) {
        boolean ueber = scroll.ueber(z, x, y, b, 14);
        z.rund(x, y, b, 14, 7f, ueber ? Zeichner.heller(Farben.FLAECHE_HELL) : Farben.FLAECHE_HELL);
        z.textMitte(z.gekuerzt(text, b - 6), x + b / 2, y + 3, textFarbe);
        scroll.klickbar(z, x, y, b, 14, aktion);
    }

    private int syncZeile(Zeichner z, FamilyLinkDienst d, Verbindung v, int x, int y, int b) {
        String text;
        int farbe;
        boolean laedt = false;
        boolean online = d.istOnline(v.name);
        if (v.beendet) {
            text = "Verbindung beendet";
            farbe = Farben.ROT;
        } else if (v.istVerwalter()) {
            if (v.pausiert) {
                text = v.name + " hat pausiert";
                farbe = Bausteine.ORANGE;
            } else if (v.synchronisiert()) {
                text = "✓ Synchronisiert";
                farbe = Farben.GRUEN;
            } else if (!online) {
                text = b >= 150 ? "Offline – wird zugestellt" : "Wartet (offline)";
                farbe = Farben.TEXT_GRAU;
            } else {
                text = "Wird übertragen …";
                farbe = Farben.BLAU;
                laedt = true;
            }
        } else {
            text = v.pausiert ? (b >= 150 ? "Pausiert – gilt gerade nicht" : "Pausiert") : (b >= 150 ? "Aktiv auf deinem Client" : "Aktiv");
            farbe = v.pausiert ? Bausteine.ORANGE : Farben.GRUEN;
        }
        Bausteine.karte(z, x, y, b, 16, Farben.mitAlpha(farbe, 0x30));
        if (laedt) {
            Bausteine.laden(z, x + 9, y + 8, farbe);
            z.text(z.gekuerzt(text, b - 24), x + 18, y + 4, farbe);
        } else {
            z.text(z.gekuerzt(text, b - 12), x + 6, y + 4, farbe);
        }
        return y + 22;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }
}
