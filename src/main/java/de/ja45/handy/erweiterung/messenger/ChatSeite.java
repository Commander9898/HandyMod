package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/** Ein Chat wie bei Snapchat: Namen als farbige Überschriften, Snaps als Bild, „Zugestellt“/„Geöffnet“, „tippt …“. */
public final class ChatSeite implements Seite {
    private final String name;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe eingabe = new Eingabe(1000, "Chat senden");
    private int anzahl = -1;

    public ChatSeite(String name) {
        this.name = name;
        eingabe.fokus(true);
    }

    public String name() {
        return name;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Relay.offenerChat(name);
        z.rechteck(z.x, z.y, z.b, z.h, 0xFFFFFFFF);
        MessengerDaten.Chat c = Relay.chat(name);
        if (c.ungelesen > 0 || c.nachrichten.stream().anyMatch(n -> !n.vonMir && !n.gesehen)) {
            Relay.gelesenMelden(name);
        }
        Freund f = Relay.freund(name);
        // Kopf
        int y = z.y + 16;
        z.text("‹", z.x + 6, y + 4, 0xFF16191C);
        z.klickbar(z.x, y - 2, 18, 20, this::zurueck);
        Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), z.x + 18, y, 16, 0xFFF0F0F2);
        z.text(z.gekuerzt(name, z.b - 70), z.x + 40, y, 0xFF16191C);
        String unter = Relay.tippt(name) ? "tippt …" : f == null ? "kein Freund" : f.online() ? "online" : "zuletzt " + MessengerSeite.vor(f.zuletzt());
        z.textKleinMitte(unter, z.x + 40 + Math.round(z.font.width(unter) * 0.35f), y + 10, 0.7f, Relay.tippt(name) ? MessengerSeite.BLAU : 0xFF8E8E93);
        // Kamera direkt an diesen Freund
        int kx = z.x + z.b - 24;
        z.kreis(kx + 8, y + 8, 8f, 0xFFF0F0F2);
        z.kreis(kx + 8, y + 8, 4f, 0xFF16191C);
        z.kreis(kx + 8, y + 8, 2f, 0xFFF0F0F2);
        z.klickbar(kx - 1, y - 1, 18, 18, () -> {
            Relay.offenerChat(null);
            HandyIntegration.oeffnen(MessengerSeite.kameraFuer(name));
        });
        y += 22;
        z.rechteck(z.x, y, z.b, 1, 0xFFEDEDF0);
        // Nachrichten
        int eingabeH = 22;
        Zeichner inhalt = new Zeichner(z.g, z.x, z.y, z.b, z.h - eingabeH - 4, z.mausX, z.mausY, z.faktor, z.ziele());
        if (c.nachrichten.size() != anzahl) {
            if (anzahl < 0 || rolle.unten()) {
                rolle.nachUnten();
            }
            anzahl = c.nachrichten.size();
        }
        int x = z.x + 8;
        int b = z.b - 16;
        int ry = rolle.beginnen(inhalt, y + 1);
        Boolean letzterVonMir = null;
        MessengerDaten.Nachricht letzteEigene = null;
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            if (n.vonMir) {
                letzteEigene = n;
            }
        }
        if (c.nachrichten.isEmpty()) {
            ry = de.ja45.handy.erweiterung.ui.Bausteine.absatz(z, f == null ? "Ihr seid (noch) keine Freunde – Nachrichten gehen erst nach "
                    + "der Freundschaft raus." : "Schreib " + name + " etwas oder schick einen Snap.", x + 4, ry + 8, b - 8, 0xFF8E8E93) + 6;
        }
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            int farbe = n.vonMir ? MessengerSeite.ROT : MessengerSeite.BLAU;
            if (letzterVonMir == null || letzterVonMir != n.vonMir) {
                ry += 4;
                inhalt.textKleinMitte(n.vonMir ? "ICH" : name.toUpperCase(), x + 2 + Math.round(inhalt.font.width(n.vonMir ? "ICH" : name.toUpperCase()) * 0.35f),
                        ry, 0.7f, farbe);
                ry += 9;
                letzterVonMir = n.vonMir;
            }
            int start = ry;
            if (n.bild != null) {
                java.nio.file.Path p = Relay.ordner().resolve("bilder").resolve(n.bild);
                int bh = 64;
                if (rolle.sichtbar(ry, bh)) {
                    Bilder.Textur t = Bilder.foto(p);
                    if (t != null) {
                        int bw = Math.min(b - 12, Math.round(bh * t.breite() / (float) t.hoehe()));
                        Bilder.zeichnen(inhalt, t, x + 6, ry + 2, bw, bh, true);
                    } else {
                        inhalt.rund(x + 6, ry + 2, 48, bh, 4f, 0xFFEDEDF0);
                    }
                    rolle.klickbar(inhalt, x + 6, ry + 2, b - 12, bh, () -> HandyIntegration.oeffnen(new FotoSeite(p, false, null)));
                }
                ry += bh + 4;
            }
            if (n.text != null) {
                List<FormattedCharSequence> zeilen = inhalt.umbrechen(n.text, b - 12);
                for (FormattedCharSequence zl : zeilen) {
                    if (rolle.sichtbar(ry, 10)) {
                        inhalt.zeile(zl, x + 6, ry, 0xFF16191C);
                    }
                    ry += 10;
                }
            }
            inhalt.rechteck(x + 1, start, 2, ry - start, farbe);
            ry += 3;
            if (n == letzteEigene && n == c.nachrichten.get(c.nachrichten.size() - 1)) {
                String st = switch (n.status) {
                    case "geoeffnet" -> "Geöffnet";
                    case "zugestellt" -> "Zugestellt";
                    case "gesendet" -> "Gesendet";
                    default -> Relay.angemeldet() ? "Wird gesendet …" : "Wartet auf Verbindung";
                };
                inhalt.textKleinMitte(st, x + b - Math.round(inhalt.font.width(st) * 0.35f) - 2, ry, 0.7f, 0xFF8E8E93);
                ry += 9;
            }
        }
        if (Relay.tippt(name)) {
            ry += 4;
            inhalt.textKleinMitte(name.toUpperCase() + " tippt …", x + 4 + Math.round(inhalt.font.width(name.toUpperCase() + " tippt …") * 0.35f),
                    ry, 0.7f, MessengerSeite.BLAU);
            ry += 10;
        }
        rolle.beenden(inhalt, ry + 4);
        // Eingabe
        int ey = z.y + z.h - eingabeH - 4;
        eingabe.zeichnen(z, z.x + 6, ey, z.b - 32, eingabeH - 4);
        z.klickbar(z.x + 6, ey, z.b - 32, eingabeH - 4, () -> eingabe.fokus(true));
        int sx = z.x + z.b - 22;
        z.kreis(sx + 8, ey + 9, 8f, eingabe.text().isBlank() ? 0xFFD8D8DC : MessengerSeite.BLAU);
        z.textMitte("➤", sx + 8, ey + 5, Farben.WEISS);
        z.klickbar(sx - 1, ey, 18, 18, this::senden);
    }

    private void senden() {
        String t = eingabe.text();
        if (t.isBlank()) {
            return;
        }
        Relay.schreiben(name, t, null);
        eingabe.leeren();
        rolle.nachUnten();
    }

    private void zurueck() {
        Relay.offenerChat(null);
        HandyIntegration.zurueck();
    }

    /** Für Tests. */
    public void testSenden(String t) {
        eingabe.setzen(t);
        senden();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            senden();
            return true;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            Relay.offenerChat(null);
            return false;
        }
        boolean r = eingabe.fokus() && eingabe.taste(taste, mods);
        if (r && !eingabe.text().isEmpty()) {
            Relay.tippe(name);
        }
        return r;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        boolean r = eingabe.fokus() && eingabe.zeichen(zeichen);
        if (r) {
            Relay.tippe(name);
        }
        return r;
    }

    @Override
    public boolean textAktiv() {
        return eingabe.fokus();
    }

    @Override
    public void fokusLoesen() {
        eingabe.fokus(false);
    }
}
