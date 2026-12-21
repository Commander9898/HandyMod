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

/**
 * Ein Chat wie bei Snapchat: Namen als farbige Überschriften, Snaps als Bild, Sprachnachrichten, „Zugestellt“/
 * „Geöffnet“, „tippt …“. {@code schluessel} ist der Name eines Freundes oder „#id“ für eine Gruppe.
 */
public final class ChatSeite implements Seite {
    private static final int[] GRUPPEN_FARBEN = {0xFF0FADFF, 0xFF9B55A0, 0xFF30A14E, 0xFFFF8A00, 0xFF00A3A3, 0xFFD6336C};
    private final String schluessel;
    private final boolean gruppe;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe eingabe = new Eingabe(1000, "Chat senden");
    private int anzahl = -1;

    public ChatSeite(String schluessel) {
        this.schluessel = schluessel;
        this.gruppe = schluessel.startsWith("#");
        eingabe.fokus(true);
    }

    public String name() {
        return schluessel;
    }

    private String titel() {
        if (!gruppe) {
            return schluessel;
        }
        Relay.Gruppe g = Relay.gruppe(schluessel.substring(1));
        return g != null ? g.name() : Relay.chat(schluessel).name;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        inhaltZeichnen(z, anzeige);
        SnapVersand.banner(z, z.y + z.h - 52);
    }

    private void inhaltZeichnen(Zeichner z, HandyAnzeige anzeige) {
        Relay.offenerChat(schluessel);
        z.rechteck(z.x, z.y, z.b, z.h, 0xFFFFFFFF);
        MessengerDaten.Chat c = Relay.chat(schluessel);
        if (c.ungelesen > 0 || c.nachrichten.stream().anyMatch(n -> !n.vonMir && !n.gesehen)) {
            Relay.gelesenMelden(schluessel);
        }
        Freund f = gruppe ? null : Relay.freund(schluessel);
        Relay.Gruppe g = gruppe ? Relay.gruppe(schluessel.substring(1)) : null;
        // Kopf
        int y = z.y + 16;
        z.text("‹", z.x + 6, y + 4, 0xFF16191C);
        z.klickbar(z.x, y - 2, 18, 20, this::zurueck);
        if (gruppe) {
            gruppenBild(z, g, z.x + 18, y, 16);
            z.klickbar(z.x + 16, y - 2, z.b - 70, 20, () -> {
                if (g != null) {
                    HandyIntegration.oeffnen(new GruppenSeite(g.id()));
                }
            });
        } else {
            Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), z.x + 18, y, 16, 0xFFF0F0F2);
        }
        String kopf = z.gekuerzt(titel(), z.b - (gruppe ? 92 : 118));
        z.text(kopf, z.x + 40, y, 0xFF16191C);
        if (!gruppe) {
            Flammen.anzeigen(z, schluessel, z.x + 40 + z.font.width(kopf) + 4, y, 0xFF16191C);
        }
        String unter;
        boolean tippt = Relay.tippt(schluessel);
        if (gruppe) {
            String wer = Relay.tipptInGruppe(schluessel);
            unter = wer != null ? wer + " tippt …" : g == null ? "Gruppe" : g.mitglieder().size() + " Mitglieder";
        } else {
            unter = tippt ? "tippt …" : f == null ? "kein Freund" : f.online() ? "online" : "zuletzt " + MessengerSeite.vor(f.zuletzt());
        }
        String fehlt = gruppe || tippt ? null : Flammen.laeuftAb(schluessel) ? Flammen.fehlt(schluessel) : null;
        if (fehlt != null) {
            unter = fehlt.equals("du") ? "Schick noch einen Snap!" : fehlt.equals("ihr beide") ? "Schickt euch Snaps!" : fehlt + " muss noch snappen";
            if (z.font.width(unter) * 0.7f > z.b - 112) {
                unter = "Flamme in Gefahr!";
            }
        }
        z.textKleinMitte(unter, z.x + 40 + Math.round(z.font.width(unter) * 0.35f), y + 10, 0.7f, tippt ? MessengerSeite.BLAU : fehlt != null ? 0xFFFF8A1F : 0xFF8E8E93);
        // Anruf (nur 1:1) und Kamera
        int kx = z.x + z.b - 24;
        z.kreis(kx + 8, y + 8, 8f, 0xFFF0F0F2);
        z.kreis(kx + 8, y + 8, 4f, 0xFF16191C);
        z.kreis(kx + 8, y + 8, 2f, 0xFFF0F0F2);
        z.klickbar(kx - 1, y - 1, 18, 18, () -> {
            Relay.offenerChat(null);
            HandyIntegration.oeffnen(MessengerSeite.kameraFuer(schluessel));
        });
        if (gruppe && g != null) {
            // Gruppenanruf: Sprache und Video (wie bei WhatsApp)
            int ax = kx - 20;
            z.kreis(ax + 8, y + 8, 8f, 0xFFF0F0F2);
            de.ja45.handy.erweiterung.musik.Symbole.telefon(z, ax + 8, y + 8, 10, 0xFF16191C);
            z.klickbar(ax - 1, y - 1, 18, 18, () -> {
                GruppenAnruf.starten(g.id(), false);
                if (GruppenAnruf.aktiv()) {
                    HandyIntegration.oeffnen(new GruppenAnrufSeite());
                } else if (GruppenAnruf.meldung() != null) {
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Anruf nicht möglich",
                            GruppenAnruf.meldung(), null);
                }
            });
            int vx = ax - 20;
            z.kreis(vx + 8, y + 8, 8f, 0xFFF0F0F2);
            z.rund(vx + 3, y + 5, 7, 6, 1.5f, 0xFF16191C);
            de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, vx + 12, y + 8, 4f, false, 0xFF16191C);
            z.klickbar(vx - 1, y - 1, 18, 18, () -> {
                GruppenAnruf.starten(g.id(), true);
                if (GruppenAnruf.aktiv()) {
                    HandyIntegration.oeffnen(new GruppenAnrufSeite());
                } else if (GruppenAnruf.meldung() != null) {
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Anruf nicht möglich",
                            GruppenAnruf.meldung(), null);
                }
            });
        }
        if (!gruppe) {
            int ax = kx - 20;
            z.kreis(ax + 8, y + 8, 8f, 0xFFF0F0F2);
            de.ja45.handy.erweiterung.musik.Symbole.telefon(z, ax + 8, y + 8, 10, 0xFF16191C);
            z.klickbar(ax - 1, y - 1, 18, 18, () -> {
                Anrufe.anrufen(schluessel);
                HandyIntegration.oeffnen(new AnrufSeite());
            });
            // FaceTime-Videoanruf
            int vx = ax - 20;
            z.kreis(vx + 8, y + 8, 8f, 0xFFF0F0F2);
            z.rund(vx + 3, y + 5, 7, 6, 1.5f, 0xFF16191C);
            de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, vx + 12, y + 8, 4f, false, 0xFF16191C);
            z.klickbar(vx - 1, y - 1, 18, 18, () -> {
                Anrufe.anrufen(schluessel, true);
                HandyIntegration.oeffnen(new AnrufSeite());
            });
        }
        y += 22;
        z.rechteck(z.x, y, z.b, 1, 0xFFEDEDF0);
        // Gruppenanruf läuft (ohne dich): Banner „Beitreten“ wie bei WhatsApp
        GruppenAnruf.Laufend laeuft = g == null ? null : GruppenAnruf.laufend(g.id());
        if (laeuft != null && !laeuft.teilnehmer().isEmpty() && !(GruppenAnruf.aktiv() && laeuft.id().equals(GruppenAnruf.id()))) {
            int bh = 22;
            z.rechteck(z.x, y + 1, z.b, bh, 0xFFE8F8EC);
            de.ja45.handy.erweiterung.musik.Symbole.telefon(z, z.x + 12, y + 1 + bh / 2f, 9, 0xFF1F9D45);
            String t = (laeuft.video() ? "Video" : "Anruf") + " · " + laeuft.teilnehmer().size() + " dabei";
            z.text(z.gekuerzt(t, z.b - 80), z.x + 22, y + 8, 0xFF16191C);
            int px = z.x + z.b - 58;
            z.rund(px, y + 5, 52, 14, 7f, 0xFF30D158);
            z.textMitte("Beitreten", px + 26, y + 8, 0xFFFFFFFF);
            final String gid = g.id();
            z.klickbar(z.x, y + 1, z.b, bh, () -> {
                GruppenAnruf.beitreten(gid);
                if (GruppenAnruf.aktiv()) {
                    HandyIntegration.oeffnen(new GruppenAnrufSeite());
                }
            });
            y += bh + 1;
        } else if (GruppenAnruf.aktiv() && g != null && g.id().equals(GruppenAnruf.gruppe())) {
            // Du bist im Anruf dieser Gruppe: zurück in die Anruf-Ansicht
            int bh = 18;
            z.rechteck(z.x, y + 1, z.b, bh, 0xFF30D158);
            z.textMitte("Zurück zum Anruf · " + AnrufSeite.zeit(GruppenAnruf.dauerMs()), z.x + z.b / 2, y + 6, 0xFFFFFFFF);
            z.klickbar(z.x, y + 1, z.b, bh, AnrufRueckkehr::zurueck);
            y += bh + 1;
        }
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
        String letzterAbsender = null;
        MessengerDaten.Nachricht letzteEigene = null;
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            if (n.vonMir) {
                letzteEigene = n;
            }
        }
        if (c.nachrichten.isEmpty()) {
            String t = gruppe ? "Schreib der Gruppe etwas oder schick einen Snap."
                    : f == null ? "Ihr seid (noch) keine Freunde – Nachrichten gehen erst nach der Freundschaft raus."
                    : "Schreib " + schluessel + " etwas oder schick einen Snap.";
            ry = de.ja45.handy.erweiterung.ui.Bausteine.absatz(z, t, x + 4, ry + 8, b - 8, 0xFF8E8E93) + 6;
        }
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            String absender = n.vonMir ? "ICH" : (gruppe && n.von != null ? n.von : schluessel).toUpperCase();
            int farbe = n.vonMir ? MessengerSeite.ROT : gruppe ? GRUPPEN_FARBEN[Math.floorMod(absender.hashCode(), GRUPPEN_FARBEN.length)]
                    : MessengerSeite.BLAU;
            if (!absender.equals(letzterAbsender)) {
                ry += 4;
                inhalt.textKleinMitte(absender, x + 2 + Math.round(inhalt.font.width(absender) * 0.35f), ry, 0.7f, farbe);
                ry += 9;
                letzterAbsender = absender;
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
            if (n.audio != null) {
                if (rolle.sichtbar(ry, 20)) {
                    sprache(inhalt, n, x + 6, ry + 1, Math.min(b - 12, 130), farbe);
                }
                ry += 22;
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
            if (!gruppe && n == letzteEigene && n == c.nachrichten.get(c.nachrichten.size() - 1)) {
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
        if (tippt) {
            String wer = gruppe ? Relay.tipptInGruppe(schluessel) : schluessel;
            String t = (wer == null ? "Jemand" : wer).toUpperCase() + " tippt …";
            ry += 4;
            inhalt.textKleinMitte(t, x + 4 + Math.round(inhalt.font.width(t) * 0.35f), ry, 0.7f, MessengerSeite.BLAU);
            ry += 10;
        }
        rolle.beenden(inhalt, ry + 4);
        eingabeZeile(z, z.y + z.h - eingabeH - 4, eingabeH);
    }

    private void eingabeZeile(Zeichner z, int ey, int eingabeH) {
        if (Sprachnachrichten.nimmtAuf(schluessel)) {
            long d = Sprachnachrichten.aufnahmeDauer();
            z.rund(z.x + 6, ey, z.b - 32, eingabeH - 4, 9f, 0xFFFFE5E8);
            boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
            z.kreis(z.x + 16, ey + 9, 3.5f, blink ? MessengerSeite.ROT : 0xFFFFB3BD);
            String fehler = Sprachnachrichten.fehler();
            z.text(fehler != null ? z.gekuerzt(fehler, z.b - 70) : "Aufnahme " + AnrufSeite.zeit(d), z.x + 24, ey + 5, 0xFF16191C);
            float p = Sprachnachrichten.pegel();
            z.rund(z.x + z.b - 64, ey + 7, 20 * Math.min(1f, p * 1.5f) + 1, 4, 2f, MessengerSeite.ROT);
            z.text("✕", z.x + z.b - 40, ey + 5, 0xFF8E8E93);
            z.klickbar(z.x + z.b - 44, ey, 14, eingabeH - 4, Sprachnachrichten::abbrechen);
            int sx = z.x + z.b - 22;
            z.kreis(sx + 8, ey + 9, 8f, MessengerSeite.BLAU);
            z.textMitte("➤", sx + 8, ey + 5, Farben.WEISS);
            z.klickbar(sx - 1, ey, 18, 18, () -> {
                Sprachnachrichten.senden();
                rolle.nachUnten();
            });
            if (d > Sprachnachrichten.MAX_MS) {
                Sprachnachrichten.senden();
            }
            return;
        }
        // Mikrofon
        z.kreis(z.x + 14, ey + 9, 8f, 0xFFF0F0F2);
        de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, z.x + 14, ey + 9, 11, 0xFF16191C, false);
        z.klickbar(z.x + 5, ey, 18, 18, () -> {
            if (!Relay.serverAktuell() && Relay.angemeldet()) {
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Server veraltet",
                        "Für Sprachnachrichten den Relay-Server aktualisieren.", null);
                return;
            }
            Sprachnachrichten.starten(schluessel);
        });
        eingabe.zeichnen(z, z.x + 26, ey, z.b - 52, eingabeH - 4);
        z.klickbar(z.x + 26, ey, z.b - 52, eingabeH - 4, () -> eingabe.fokus(true));
        int sx = z.x + z.b - 22;
        z.kreis(sx + 8, ey + 9, 8f, eingabe.text().isBlank() ? 0xFFD8D8DC : MessengerSeite.BLAU);
        z.textMitte("➤", sx + 8, ey + 5, Farben.WEISS);
        z.klickbar(sx - 1, ey, 18, 18, this::senden);
    }

    private void sprache(Zeichner z, MessengerDaten.Nachricht n, int x, int y, int b, int farbe) {
        boolean spielt = Sprachnachrichten.spielt(n.id);
        z.rund(x, y, b, 18, 9f, 0xFFF0F0F2);
        z.kreis(x + 9, y + 9, 7f, farbe);
        if (spielt) {
            z.rund(x + 6, y + 6, 6, 6, 0.5f, Farben.WEISS);
        } else {
            for (int i = 0; i < 5; i++) {
                z.rund(x + 7 + i * 0.8f, y + 5 + i * 0.9f, 1.2f, 8 - i * 1.8f, 0f, Farben.WEISS);
            }
        }
        // Wellenform (aus der Id, damit sie gleich bleibt) mit Fortschritt
        float fort = Sprachnachrichten.fortschritt(n.id);
        int bx = x + 20;
        int bb = b - 52;
        java.util.Random r = new java.util.Random(n.id.hashCode());
        for (int i = 0; i < bb / 3; i++) {
            float h = 3 + r.nextFloat() * 9;
            boolean an = i / (float) (bb / 3) < fort;
            z.rund(bx + i * 3, y + 9 - h / 2, 2, h, 1f, an ? farbe : 0xFFB8B8C0);
        }
        z.textRechts(AnrufSeite.zeit(n.dauer), x + b - 5, y + 5, 0xFF6B6F76);
        java.nio.file.Path p = Relay.ordner().resolve("audio").resolve(n.audio);
        String sprecher = n.vonMir ? null : n.von != null ? n.von : (schluessel.startsWith("#") ? null : schluessel);
        rolle.klickbar(z, x, y, b, 18, () -> Sprachnachrichten.abspielen(n.id, p, sprecher));
    }

    static void gruppenBild(Zeichner z, Relay.Gruppe g, int x, int y, int groesse) {
        int k = Math.round(groesse * 0.72f);
        if (g != null && g.mitglieder().size() >= 2) {
            Freund a = g.mitglieder().get(0);
            Freund b = g.mitglieder().get(1);
            Bitmoji.kopf(z, b.uuid(), b.skin(), x + groesse - k, y + groesse - k, k, 0xFFFFFFFF);
            Bitmoji.kopf(z, a.uuid(), a.skin(), x, y, k, 0xFFFFFFFF);
        } else {
            z.kreis(x + groesse / 2f, y + groesse / 2f, groesse / 2f, MessengerSeite.LILA);
            z.textMitte("G", x + groesse / 2, y + groesse / 2 - 4, Farben.WEISS);
        }
    }

    private void senden() {
        String t = eingabe.text();
        if (t.isBlank()) {
            return;
        }
        Relay.schreiben(schluessel, t, null);
        eingabe.leeren();
        rolle.nachUnten();
    }

    private void zurueck() {
        Relay.offenerChat(null);
        Sprachnachrichten.abbrechen();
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
            Relay.tippe(schluessel);
        }
        return r;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        boolean r = eingabe.fokus() && eingabe.zeichen(zeichen);
        if (r) {
            Relay.tippe(schluessel);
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
