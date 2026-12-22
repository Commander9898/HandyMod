package de.ja45.handy.erweiterung.addons.ui;

import com.mojang.blaze3d.platform.InputConstants;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.addons.AddonLogik;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonEinstellung;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.api.AddonTaste;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * Zeichnet die Zeilen eines Addons (alle {@link AddonEinstellung.Art Arten}) und merkt sich, was gerade bearbeitet wird:
 * Textfeld, wartende Tastenbelegung, Rückfrage, Meldung und die Erklärung beim Zeigen auf eine Zeile. Eine je Seite.
 */
final class ZeilenListe {
    /** Bis zu so vielen Möglichkeiten blättert man mit ‹ ›, darüber öffnet sich eine Liste. */
    private static final int BLAETTERN_BIS = 4;
    private static final long HILFE_NACH_MS = 450;

    private final AddonApp app;
    private final Rollbereich rolle;
    /** Vorsatz für Schlüssel (Schalter-Animation, Ziehen am Regler). */
    private final String kennung;

    private final Eingabe eingabe = new Eingabe(4000, "");
    private String bearbeitet;
    private AddonEinstellung bearbeitetE;
    private boolean hinscrollen;

    private String wartet;
    private Consumer<AddonTaste> wartetZiel;
    private int nurZusatz = -1;
    /** Zusatztasten, die beim Antippen schon unten waren (die Bedien-Taste, meist Alt): Sie gehören nicht zur Kombination. */
    private int schonUnten;

    private String gezogen;
    private Object gezogenWert;

    private String gefragt;
    private long gefragtSeit;

    private String meldung;
    private boolean meldungFehler;
    private long meldungSeit;

    private String hilfe;
    private String hilfeText = "";
    private long hilfeSeit;
    private boolean hilfeGesehen;

    ZeilenListe(AddonApp app, Rollbereich rolle, String kennung) {
        this.app = app;
        this.rolle = rolle;
        this.kennung = "addon." + app.id() + "." + kennung + ".";
    }

    /** Zeichnet alle Gruppen und liefert die y-Position darunter. */
    int gruppen(Zeichner z, int x, int y, int b, List<AddonGruppe> gruppen) {
        for (AddonGruppe g : gruppen) {
            List<AddonEinstellung> zeilen = new ArrayList<>();
            for (AddonEinstellung e : g.einstellungen()) {
                if (e.sichtbar()) {
                    zeilen.add(e);
                }
            }
            if (zeilen.isEmpty()) {
                continue;
            }
            if (!g.name().isBlank()) {
                y = Bausteine.abschnitt(z, g.name(), y);
            }
            int[] hoehen = new int[zeilen.size()];
            int h = 0;
            for (int i = 0; i < hoehen.length; i++) {
                AddonEinstellung e = zeilen.get(i);
                hoehen[i] = hoehe(z, b, e, schluessel(g, e));
                h += hoehen[i];
            }
            Bausteine.karte(z, x, y, b, h);
            for (int i = 0; i < hoehen.length; i++) {
                AddonEinstellung e = zeilen.get(i);
                if (i > 0) {
                    Bausteine.linie(z, x + 8, y, b - 8);
                }
                String k = schluessel(g, e);
                if (rolle.sichtbar(y, hoehen[i]) || k.equals(bearbeitet)) {
                    try {
                        zeile(z, x, y, b, e, k);
                    } catch (RuntimeException | LinkageError f) {
                        z.text(z.gekuerzt(e.name() + ": Fehler", b - 16), x + 8, y + 7, Farben.ROT);
                        HandyErweiterung.LOG.debug("[HandyErweiterung] Addon-Zeile {}", k, f);
                    }
                }
                y += hoehen[i];
            }
            y += 8;
        }
        return y;
    }

    private String schluessel(AddonGruppe g, AddonEinstellung e) {
        return kennung + g.name() + "/" + e.id();
    }

    private static boolean mitRegler(AddonEinstellung e) {
        return (e.art() == AddonEinstellung.Art.ZAHL || e.art() == AddonEinstellung.Art.KOMMAZAHL) && e.reglerMax() > e.reglerMin()
                && Double.isFinite(e.reglerMax() - e.reglerMin());
    }

    private int hoehe(Zeichner z, int b, AddonEinstellung e, String k) {
        int h = Zeilen.H;
        if (mitRegler(e)) {
            h = 38;
        } else if (e.art() == AddonEinstellung.Art.INFO && !passtInZeile(z, b, e)) {
            h = 19 + Bausteine.absatzHoehe(z, e.text(), b - 16);
        }
        return h + (k.equals(bearbeitet) ? 40 + hinweisHoehe(z, b, e) : 0);
    }

    private static boolean passtInZeile(Zeichner z, int b, AddonEinstellung e) {
        return z.font.width(e.name()) + z.font.width(e.text()) + 24 <= b;
    }

    private static int hinweisHoehe(Zeichner z, int b, AddonEinstellung e) {
        return e.textHinweis().isBlank() ? 0 : Bausteine.absatzHoehe(z, e.textHinweis(), b - 14) + 2;
    }

    private void zeile(Zeichner z, int x, int y, int b, AddonEinstellung e, String k) {
        int h = mitRegler(e) ? 38 : Zeilen.H;
        zeigtAuf(z, x, y, b, h, k, e.beschreibung());
        switch (e.art()) {
            case SCHALTER -> {
                boolean an = Boolean.TRUE.equals(e.wert());
                Zeilen.schalter(z, rolle, x, y, b, k, e.name(), an, () -> setzen(e, !an), null, 8);
            }
            case ZAHL, KOMMAZAHL -> {
                if (mitRegler(e)) {
                    regler(z, x, y, b, e, k);
                } else {
                    wertZeile(z, x, y, b, e.name(), AddonLogik.zahlText(e, e.wert()), () -> bearbeiten(e, k));
                }
            }
            case AUSWAHL -> {
                List<String> o = e.optionen();
                int i = o.indexOf(String.valueOf(e.wert()));
                if (i >= 0 && o.size() <= BLAETTERN_BIS) {
                    Zeilen.auswahl(z, rolle, x, y, b, e.name(), i, o, n -> setzen(e, o.get(n)));
                } else {
                    wertZeile(z, x, y, b, e.name(), e.text(), () -> HandyIntegration.oeffnen(AddonListeSeite.ausOptionen(app, e)));
                }
            }
            case FARBE -> farbe(z, x, y, b, e);
            case TASTE -> tastenZeile(z, x, y, b, e.name(), e.text(), k, t -> setzen(e, t));
            case TEXT -> wertZeile(z, x, y, b, e.name(), e.text().isBlank() ? e.leer() : e.text(), () -> bearbeiten(e, k));
            case LISTE -> wertZeile(z, x, y, b, e.name(), e.text(), () -> HandyIntegration.oeffnen(new AddonListeSeite(app, e)));
            case SEITE -> wertZeile(z, x, y, b, e.name(), e.text(),
                    () -> HandyIntegration.oeffnen(new AddonUnterSeite(app, e.name(), e.id(), e.beschreibung(), e::inhalt)));
            case AKTION -> aktion(z, x, y, b, e, k);
            case INFO -> {
                z.text(z.gekuerzt(e.name(), b - 16), x + 8, y + 7, Farben.TEXT);
                if (passtInZeile(z, b, e)) {
                    z.textRechts(e.text(), x + b - 8, y + 7, Farben.TEXT_GRAU);
                } else {
                    Bausteine.absatz(z, e.text(), x + 8, y + 18, b - 16, Farben.TEXT_GRAU);
                }
            }
        }
        if (k.equals(bearbeitet)) {
            textfeld(z, x, y + h, b, e);
        }
    }

    // ---------------------------------------------------------------- einzelne Arten

    private void regler(Zeichner z, int x, int y, int b, AddonEinstellung e, String k) {
        Object wert = e.wert();
        if (k.equals(gezogen)) {
            wert = gezogenWert;
            if (!MausTaste.links()) {
                gezogen = null;
                setzen(e, wert);
            }
        }
        double d = wert instanceof Number n ? n.doubleValue() : 0;
        String text = AddonLogik.zahlText(e, wert);
        Object jetzt = wert;
        Zeilen.regler(z, rolle, x, y, b, k, e.name(), d, e.reglerMin(), e.reglerMax(), text, t -> {
            Object neu = AddonLogik.reglerWert(e, t);
            if (e.erstBeimLoslassen()) {
                gezogen = k;
                gezogenWert = neu;
            } else if (!Objects.equals(neu, jetzt)) {
                setzen(e, neu);
            }
        });
        // Zahl antippen: genauen Wert eintippen, auch außerhalb des Reglers
        int zb = Math.max(30, z.font.width(text) + 16);
        rolle.klickbar(z, x + b - zb, y, zb, 16, () -> bearbeiten(e, k));
    }

    private void farbe(Zeichner z, int x, int y, int b, AddonEinstellung e) {
        int f = e.wert() instanceof Number n ? n.intValue() : 0;
        hervorheben(z, x, y, b);
        String dazu = e.regenbogen() ? "Bunt" : f >>> 24 != 255 ? Math.round((f >>> 24) / 2.55f) + " %" : "";
        z.text(z.gekuerzt(e.name(), b - 54 - z.font.width(dazu)), x + 8, y + 7, Farben.TEXT);
        z.textRechts(dazu, x + b - 40, y + 7, Farben.TEXT_GRAU);
        z.rund(x + b - 35, y + 4, 20, 14, 4f, Farben.LINIE);
        z.rund(x + b - 34, y + 5, 18, 12, 3f, 0xFF000000 | f);
        Bausteine.pfeil(z, x + b - 5, y + 7);
        rolle.klickbar(z, x, y, b, Zeilen.H, () -> HandyIntegration.oeffnen(new AddonFarbSeite(app, e)));
    }

    private void aktion(Zeichner z, int x, int y, int b, AddonEinstellung e, String k) {
        boolean frage = k.equals(gefragt) && System.currentTimeMillis() - gefragtSeit < 4000;
        hervorheben(z, x, y, b);
        z.text(z.gekuerzt(frage ? "Wirklich? Nochmal tippen" : e.name(), b - 16), x + 8, y + 7, e.nachfragen() ? Farben.ROT : Farben.BLAU);
        rolle.klickbar(z, x, y, b, Zeilen.H, () -> {
            if (e.nachfragen() && !frage) {
                gefragt = k;
                gefragtSeit = System.currentTimeMillis();
                return;
            }
            gefragt = null;
            melden(e.ausfuehren(), false);
            AddonApps.geaendert(app);
            if (e.schliesst()) {
                HandyIntegration.zurueck();
            }
        });
    }

    /** Name links, Wert rechts, dazwischen Platz; antippen öffnet etwas. */
    private void wertZeile(Zeichner z, int x, int y, int b, String name, String wert, Runnable aktion) {
        hervorheben(z, x, y, b);
        int nb = z.font.width(name);
        int platz = b - 32;
        int wb = Math.min(z.font.width(wert), Math.max(platz - nb, platz * 2 / 5)); // der Name darf kürzen, aber nie auf null
        z.text(z.gekuerzt(name, platz - wb), x + 8, y + 7, Farben.TEXT);
        z.textRechts(z.gekuerzt(wert, wb), x + b - 14, y + 7, Farben.TEXT_GRAU);
        Bausteine.pfeil(z, x + b - 5, y + 7);
        rolle.klickbar(z, x, y, b, Zeilen.H, aktion);
    }

    private void hervorheben(Zeichner z, int x, int y, int b) {
        if (rolle.ueber(z, x, y, b, Zeilen.H)) {
            z.rund(x, y, b, Zeilen.H, 7f, Farben.mitAlpha(Farben.WEISS, 0x10));
        }
    }

    private void setzen(AddonEinstellung e, Object wert) {
        if (e.setzen(wert)) {
            AddonApps.geaendert(app);
        } else {
            melden("Das geht hier nicht.", true);
        }
    }

    // ---------------------------------------------------------------- Tasten belegen

    void tastenZeile(Zeichner z, int x, int y, int b, String name, String wert, String k, Consumer<AddonTaste> ziel) {
        boolean ich = k.equals(wartet);
        if (ich) {
            schonUnten &= zusatztastenUnten();
            int maus = MausTaste.zusatzNehmen();
            if (maus >= 0) {
                belegen(new AddonTaste(true, maus, 0));
            } else if (nurZusatz >= 0 && !InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), nurZusatz)) {
                belegen(new AddonTaste(false, nurZusatz, 0)); // nur Umschalt, Strg oder Alt gedrückt und wieder losgelassen
            }
        }
        String text = ich ? "Taste drücken" : wert.isBlank() ? "Keine" : wert;
        int pb = Math.min(b * 3 / 5, z.font.width(text) + 14);
        z.text(z.gekuerzt(name, b - pb - 16), x + 8, y + 7, Farben.TEXT);
        int px = x + b - 4 - pb;
        z.rund(px, y + 3, pb, 16, 8f, ich ? Farben.BLAU : Farben.FLAECHE_HELL);
        z.textMitte(z.gekuerzt(text, pb - 8), px + pb / 2, y + 7, Farben.WEISS);
        rolle.klickbar(z, x, y, b, Zeilen.H, () -> {
            if (ich) {
                return; // der Klick hat das Warten schon beendet
            }
            bearbeitet = null;
            MausTaste.zusatzNehmen();
            wartet = k;
            wartetZiel = ziel;
            nurZusatz = -1;
            schonUnten = zusatztastenUnten();
            melden("Taste, Kombination oder Maus-Seitentaste drücken. Entf löscht die Taste, Esc bricht ab.", false);
        });
    }

    /** Gedrückte Zusatztasten als GLFW-Bits: 1 Umschalt, 2 Strg, 4 Alt, 8 Windows. */
    private static int zusatztastenUnten() {
        int bits = 0;
        for (int t = GLFW.GLFW_KEY_LEFT_SHIFT; t <= GLFW.GLFW_KEY_RIGHT_SUPER; t++) {
            if (InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), t)) {
                bits |= 1 << (t - GLFW.GLFW_KEY_LEFT_SHIFT) % 4;
            }
        }
        return bits;
    }

    private void belegen(AddonTaste t) {
        Consumer<AddonTaste> ziel = wartetZiel;
        wartenBeenden();
        meldung = null;
        if (ziel != null) {
            ziel.accept(t);
            AddonApps.geaendert(app);
        }
    }

    private void wartenBeenden() {
        wartet = null;
        wartetZiel = null;
        nurZusatz = -1;
    }

    // ---------------------------------------------------------------- Text eingeben

    private void bearbeiten(AddonEinstellung e, String k) {
        if (!k.equals(bearbeitet)) {
            bearbeitet = k;
            bearbeitetE = e;
            hinscrollen = true;
            boolean zahl = e.art() == AddonEinstellung.Art.ZAHL || e.art() == AddonEinstellung.Art.KOMMAZAHL;
            eingabe.setzen(zahl ? AddonLogik.zahlText(e, e.wert()) : e.text());
        }
        eingabe.fokus(true);
    }

    private void textfeld(Zeichner z, int x, int y, int b, AddonEinstellung e) {
        int hh = hinweisHoehe(z, b, e);
        if (hinscrollen) {
            hinscrollen = false;
            rolle.zeigen(y, 40 + hh);
        }
        if (rolle.ganzSichtbar(y, 18)) {
            eingabe.zeichnen(z, x + 6, y, b - 12, 16);
        } else {
            z.rund(x + 6, y, b - 12, 16, 8f, Farben.FLAECHE_HELL);
        }
        int px = x + 6;
        px += pille(z, px, y + 20, "OK", Farben.BLAU, this::uebernehmen) + 4;
        px += pille(z, px, y + 20, "Standard", Farben.FLAECHE_HELL, () -> {
            e.zuruecksetzen();
            AddonApps.geaendert(app);
            bearbeitet = null;
        }) + 4;
        pille(z, px, y + 20, "×", Farben.FLAECHE_HELL, () -> bearbeitet = null);
        if (hh > 0) {
            Bausteine.absatz(z, e.textHinweis(), x + 7, y + 38, b - 14, Farben.TEXT_GRAU);
        }
    }

    private int pille(Zeichner z, int x, int y, String text, int farbe, Runnable aktion) {
        int b = Bausteine.pille(z, x, y, text, farbe, Farben.WEISS, null);
        rolle.klickbar(z, x, y, b, 14, aktion);
        return b;
    }

    private void uebernehmen() {
        AddonEinstellung e = bearbeitetE;
        if (bearbeitet == null || e == null) {
            return;
        }
        String t = eingabe.text().strip();
        if (e.textSetzen(t)) {
            AddonApps.geaendert(app);
            bearbeitet = null;
        } else {
            melden("„" + t + "“ passt nicht." + (e.textHinweis().isBlank() ? "" : " " + e.textHinweis()), true);
            eingabe.fokus(true);
        }
    }

    // ---------------------------------------------------------------- Meldung und Erklärung unten auf der Seite

    void melden(String text, boolean fehler) {
        if (text != null && !text.isBlank()) {
            meldung = text;
            meldungFehler = fehler;
            meldungSeit = System.currentTimeMillis();
        }
    }

    /** Merkt sich die Zeile unter der Maus; bleibt die Maus kurz stehen, erscheint die Erklärung. */
    void zeigtAuf(Zeichner z, int x, int y, int b, int h, String k, String text) {
        if (!rolle.ueber(z, x, y, b, h)) {
            return;
        }
        hilfeGesehen = true;
        if (!k.equals(hilfe)) {
            hilfe = k;
            hilfeSeit = System.currentTimeMillis();
        }
        hilfeText = text == null ? "" : text;
    }

    /** Nach dem Inhalt der Seite aufrufen: Meldung oder Erklärung in einem Kasten, der die Zeile unter der Maus frei lässt. */
    void darueber(Zeichner z, int oben) {
        long jetzt = System.currentTimeMillis();
        String text = null;
        int farbe = Farben.TEXT;
        if (!hilfeGesehen) {
            hilfe = null;
        }
        hilfeGesehen = false;
        if (meldung != null && jetzt - meldungSeit < 4000) {
            text = meldung;
            farbe = meldungFehler ? Farben.ROT : Farben.TEXT;
        } else if (hilfe != null && !hilfeText.isBlank() && jetzt - hilfeSeit > HILFE_NACH_MS && bearbeitet == null && !MausTaste.links()) {
            text = hilfeText;
        }
        if (text == null) {
            return;
        }
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        List<FormattedCharSequence> zeilen = z.umbrechen(text, b - 12);
        int n = Math.min(7, zeilen.size());
        int h = n * 10 + 7;
        int y = z.mausY > z.y + z.h * 0.55f ? oben + 2 : z.y + z.h - h - 15; // über dem Strich am unteren Rand
        z.rund(x - 1, y - 1, b + 2, h + 2, 7f, Farben.LINIE);
        z.rund(x, y, b, h, 6f, 0xFF101014);
        for (int i = 0; i < n; i++) {
            z.zeile(zeilen.get(i), x + 6, y + 4 + i * 10, farbe);
        }
    }

    // ---------------------------------------------------------------- Tastatur

    /** Nur aufrufen, solange {@link #textAktiv()} gilt. */
    void taste(int taste, int zusatz) {
        if (wartet != null) {
            if (taste == GLFW.GLFW_KEY_ESCAPE) {
                wartenBeenden();
                meldung = null;
            } else if (taste == GLFW.GLFW_KEY_DELETE || taste == GLFW.GLFW_KEY_BACKSPACE) {
                belegen(AddonTaste.KEINE);
            } else if (taste >= GLFW.GLFW_KEY_LEFT_SHIFT && taste <= GLFW.GLFW_KEY_RIGHT_SUPER) {
                nurZusatz = taste; // vielleicht kommt noch die eigentliche Taste
            } else {
                belegen(new AddonTaste(false, taste, zusatz & 0x0F & ~schonUnten));
            }
        } else if (taste == GLFW.GLFW_KEY_ESCAPE) {
            bearbeitet = null;
            eingabe.fokus(false);
        } else if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            uebernehmen();
            eingabe.fokus(bearbeitet != null);
        } else {
            eingabe.taste(taste, zusatz);
        }
    }

    boolean zeichen(String zeichen) {
        return wartet != null || bearbeitet != null && eingabe.fokus() && eingabe.zeichen(zeichen);
    }

    boolean textAktiv() {
        return wartet != null || bearbeitet != null && eingabe.fokus();
    }

    boolean tastenAbfangen() {
        return wartet != null;
    }

    /** Wird bei jedem Klick und beim Verlassen der Seite aufgerufen. */
    void fokusLoesen() {
        eingabe.fokus(false);
        if (wartet != null) {
            wartenBeenden();
            meldung = null;
        }
    }
}
