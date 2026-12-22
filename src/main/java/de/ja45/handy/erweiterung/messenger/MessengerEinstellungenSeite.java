package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import org.lwjgl.glfw.GLFW;

/** Server-Adresse, Standort-Freigabe und Geistmodus. */
public final class MessengerEinstellungenSeite implements Seite {
    private final Eingabe adresse = new Eingabe(120, "ws://server:25580");
    private final Rollbereich rolle = new Rollbereich();

    public MessengerEinstellungenSeite() {
        adresse.setzen(Relay.daten().server);
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Messenger");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        y = Bausteine.abschnitt(z, "Server", y);
        adresse.zeichnen(z, x, y, b, 18);
        rolle.klickbar(z, x, y, b, 18, () -> adresse.fokus(true));
        y += 22;
        Bausteine.karte(z, x, y, b, 18, MessengerSeite.BLAU);
        z.textMitte("Verbinden", x + b / 2, y + 5, Farben.WEISS);
        rolle.klickbar(z, x, y, b, 18, this::verbinden);
        y += 24;
        if (!Relay.daten().server.equalsIgnoreCase(Relay.STANDARD_SERVER)) {
            Bausteine.karte(z, x, y, b, 18, MessengerSeite.GRUEN);
            z.textMitte(z.gekuerzt("HandyMod-Server benutzen", b - 8), x + b / 2, y + 5, Farben.WEISS);
            rolle.klickbar(z, x, y, b, 18, () -> {
                adresse.setzen(Relay.STANDARD_SERVER);
                verbinden();
            });
            y += 24;
        }
        String status = switch (Relay.zustand()) {
            case ANGEMELDET -> "Verbunden als " + Relay.ich();
            case VERBINDET -> "Verbinde …";
            case FEHLER -> "Fehler: " + (Relay.fehler() == null ? "unbekannt" : Relay.fehler());
            default -> Relay.daten().server.isEmpty() ? "Kein Server eingetragen" : "Getrennt";
        };
        int farbe = Relay.angemeldet() ? Farben.GRUEN : Relay.zustand() == Relay.Zustand.FEHLER ? Farben.ROT : Farben.TEXT_GRAU;
        y = Bausteine.absatz(z, status, x + 2, y, b - 4, farbe) + 6;
        y = Bausteine.absatz(z, "Die Anmeldung läuft über dein Minecraft-Konto wie auf einem Server: Dein Zugang geht nur an Mojang, "
                + "der Relay sieht ihn nie.", x + 2, y, b - 4, Farben.TEXT_GRAU) + 8;

        y = Bausteine.abschnitt(z, "Standort", y);
        MessengerDaten d = Relay.daten();
        Bausteine.karte(z, x, y, b, 22);
        z.text("Standort teilen", x + 8, y + 7, Farben.TEXT);
        Bausteine.schalter(z, "snap_teilen", x + b - 34, y + 4, d.standortTeilen, true, null);
        rolle.klickbar(z, x, y, b, 22, () -> Relay.standortTeilen(!d.standortTeilen));
        y += 26;
        Bausteine.karte(z, x, y, b, 22);
        z.text("Geistmodus", x + 8, y + 7, d.standortTeilen ? Farben.TEXT : Farben.TEXT_GRAU);
        Bausteine.schalter(z, "snap_geist", x + b - 34, y + 4, d.geist, d.standortTeilen, null);
        rolle.klickbar(z, x, y, b, 22, () -> Relay.geist(!d.geist));
        y += 26;
        y = Bausteine.absatz(z, "Nur deine Freunde sehen deinen Standort, und nur solange „Teilen“ an ist. Im Geistmodus bist du "
                + "für alle unsichtbar, siehst deine Freunde aber weiter.", x + 2, y, b - 4, Farben.TEXT_GRAU) + 6;
        y = Bausteine.abschnitt(z, "Anrufe", y);
        int sw = (b - 8) / 3;
        Bausteine.karte(z, x, y, b, 22);
        for (int i = 0; i < 3; i++) {
            boolean an = d.videoQualitaet == i;
            int sx = x + 4 + i * sw;
            if (an) {
                z.rund(sx, y + 3, sw, 16, 6f, Farben.BLAU);
            }
            z.textMitte(QUALITAET[i], sx + sw / 2, y + 7, an ? Farben.WEISS : Farben.TEXT);
            int stufe = i;
            rolle.klickbar(z, sx, y + 3, sw, 16, () -> Relay.videoQualitaet(stufe));
        }
        y += 26;
        y = Bausteine.absatz(z, QUALITAET_TEXT[Math.max(0, Math.min(2, d.videoQualitaet))], x + 2, y, b - 4, Farben.TEXT_GRAU) + 6;
        Bausteine.karte(z, x, y, b, 22);
        z.text("Direkte Verbindung", x + 8, y + 7, Farben.TEXT);
        Bausteine.schalter(z, "anruf_direkt", x + b - 34, y + 4, d.anrufDirekt, true, null);
        rolle.klickbar(z, x, y, b, 22, () -> Relay.anrufDirekt(!d.anrufDirekt));
        y += 26;
        y = Bausteine.absatz(z, d.anrufDirekt
                ? "Anrufe mit Freunden laufen direkt von PC zu PC: schärfer, flüssiger und ohne den Server. Dabei kann dein Freund "
                        + "technisch deine IP-Adresse sehen. Wer nicht dein Freund ist, läuft immer über den Server."
                : "Anrufe laufen über den Server. Deine IP-Adresse bleibt verborgen, das Bild ist dafür weniger scharf.",
                x + 2, y, b - 4, Farben.TEXT_GRAU) + 6;
        int p = Relay.datenProzent();
        if (p >= 0) {
            Bausteine.karte(z, x, y, b, 30);
            z.text("Server-Daten", x + 8, y + 6, Farben.TEXT);
            z.textRechts(p + " %", x + b - 8, y + 6, Farben.TEXT_GRAU);
            Bausteine.fortschritt(z, x + 8, y + 20, b - 16, 4, Math.min(1f, p / 100f), p >= 85 ? Farben.ROT : p >= 50 ? Bausteine.ORANGE : Farben.GRUEN);
            y += 34;
            y = Bausteine.absatz(z, switch (Relay.datenStufe()) {
                case 0 -> "So viel vom Monat ist verbraucht. Ab 50 % wird das Bild in Anrufen über den Server kleiner, ab 85 % geht nur noch "
                        + "Ton. So bleibt der Chat immer an. Direkte Anrufe zählen nicht mit.";
                case 1 -> "Über die Hälfte ist verbraucht: Anrufe über den Server haben bis zum Monatsende ein kleineres Bild. Direkte "
                        + "Anrufe bleiben scharf.";
                default -> "Fast alles ist verbraucht: Anrufe über den Server haben bis zum Monatsende nur Ton, damit der Chat an bleibt. "
                        + "Direkte Anrufe haben weiter Bild.";
            }, x + 2, y, b - 4, Farben.TEXT_GRAU) + 6;
        }
        rolle.beenden(z, y);
    }

    private static final String[] QUALITAET = {"Sparen", "Auto", "Scharf"};
    private static final String[] QUALITAET_TEXT = {
        "Wenig Daten: höchstens 432×768 Pixel mit 30 Bildern pro Sekunde.",
        "Passt sich an Internet und PC an, bis 720×1280 Pixel und 60 Bilder pro Sekunde. Flüssig geht vor scharf.",
        "Mehr Pixel statt mehr Bilder: bis 720×1280 mit 30 Bildern pro Sekunde, auch wenn das Internet knapp ist."};

    private void verbinden() {
        adresse.fokus(false);
        Relay.serverSetzen(adresse.text());
    }

    /** Für Tests. */
    public void testVerbinden(String a) {
        adresse.setzen(a);
        verbinden();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            verbinden();
            return true;
        }
        return adresse.fokus() && adresse.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return adresse.fokus() && adresse.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return adresse.fokus();
    }

    @Override
    public void fokusLoesen() {
        adresse.fokus(false);
    }
}
