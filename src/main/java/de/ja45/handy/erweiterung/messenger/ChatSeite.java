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
    /** Nachricht, deren Menü gerade offen ist (Id), sonst null. */
    private String menue;
    private boolean loeschenFrage;
    /** Nachricht, auf die gerade geantwortet wird. */
    private MessengerDaten.Nachricht antwortAuf;
    /** „+“: Standort und Spiele. */
    private boolean plus;
    private String hinweis;
    private long hinweisBis;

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
        var banner = de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.banner();
        if (banner != null && "Messenger".equals(banner.app()) && schluessel.equalsIgnoreCase(banner.titel())) {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg(); // der Chat ist ja schon offen
        }
        inhaltZeichnen(z, anzeige);
        SnapVersand.banner(z, z.y + z.h - 52);
        if (hinweis != null && System.currentTimeMillis() < hinweisBis) {
            int hb = Math.min(z.b - 16, z.font.width(hinweis) + 16);
            z.rund(z.x + (z.b - hb) / 2f, z.y + z.h - 46, hb, 14, 7f, 0xE8202024);
            z.textMitte(z.gekuerzt(hinweis, hb - 8), z.x + z.b / 2, z.y + z.h - 43, Farben.WEISS);
        }
        menueZeichnen(z);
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
        int eingabeH = 22 + (plus ? 30 : 0) + (antwortAuf != null ? 16 : 0);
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
        long letzteZeit = 0;
        MessengerDaten.Nachricht letzteEigene = null;
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            if (n.vonMir && n.anruf == null && !n.geloescht) {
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
            // Neuer Tag: Datum in der Mitte
            if (letzteZeit == 0 || !ChatZeit.gleicherTag(letzteZeit, n.zeit)) {
                ry += 5;
                if (rolle.sichtbar(ry, 10)) {
                    inhalt.textKleinMitte(ChatZeit.tag(n.zeit), z.x + z.b / 2, ry, 0.75f, 0xFF8E8E93);
                }
                ry += 10;
                letzterAbsender = null;
            }
            boolean pause = n.zeit - letzteZeit > ChatZeit.PAUSE_MS;
            letzteZeit = n.zeit;
            if (n.anruf != null) {
                ry = anrufZeile(inhalt, n, x, ry, b);
                letzterAbsender = null;
                continue;
            }
            String absender = n.vonMir ? "ICH" : (gruppe && n.von != null ? n.von : schluessel).toUpperCase();
            int farbe = n.vonMir ? MessengerSeite.ROT : gruppe ? GRUPPEN_FARBEN[Math.floorMod(absender.hashCode(), GRUPPEN_FARBEN.length)]
                    : MessengerSeite.BLAU;
            if (!absender.equals(letzterAbsender) || pause) {
                ry += 4;
                if (rolle.sichtbar(ry, 9)) {
                    inhalt.textKleinMitte(absender, x + 2 + Math.round(inhalt.font.width(absender) * 0.35f), ry, 0.7f, farbe);
                    String um = ChatZeit.uhrzeit(n.zeit);
                    inhalt.textKleinMitte(um, x + b - 2 - Math.round(inhalt.font.width(um) * 0.35f), ry, 0.7f, 0xFFB0B0B6);
                }
                ry += 9;
                letzterAbsender = absender;
            }
            int start = ry;
            ry = nachricht(inhalt, n, x, ry, b, farbe);
            inhalt.rechteck(x + 1, start, 2, ry - start, farbe);
            ry += 3;
            boolean fehlgeschlagen = "fehler".equals(n.status) && n.vonMir;
            if (fehlgeschlagen) {
                int h = 11;
                if (rolle.sichtbar(ry, h)) {
                    String t = "Nicht gesendet" + (n.grund == null ? "" : ": " + n.grund);
                    inhalt.text(inhalt.gekuerzt("! " + t, b - 8), x + 6, ry, 0xFFFF453A);
                    rolle.klickbar(inhalt, x, ry - 1, b, h, () -> menueOeffnen(n));
                }
                ry += h;
            } else if (!gruppe && n == letzteEigene && n == c.nachrichten.get(c.nachrichten.size() - 1)) {
                String st = switch (n.status) {
                    case "geoeffnet" -> "Geöffnet";
                    case "zugestellt" -> "Zugestellt";
                    case "gesendet" -> "Gesendet";
                    default -> !Relay.angemeldet() ? "Wartet auf Verbindung" : n.grund != null ? n.grund : "Wird gesendet …";
                };
                st = inhalt.gekuerzt(st, Math.round((b - 8) / 0.7f));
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
        int ey = z.y + z.h - 26;
        if (antwortAuf != null) {
            antwortVorschau(z, ey - 16);
        }
        if (plus) {
            plusLeiste(z, ey - 30 - (antwortAuf != null ? 16 : 0));
        }
        eingabeZeile(z, ey, 22);
    }

    // ------------------------------------------------------------------ Eine Nachricht

    /** Zeichnet den Inhalt einer Nachricht ab y und liefert die Unterkante. */
    private int nachricht(Zeichner inhalt, MessengerDaten.Nachricht n, int x, int ry, int b, int farbe) {
        int start = ry;
        if (n.geloescht) {
            if (rolle.sichtbar(ry, 10)) {
                inhalt.text("§oNachricht gelöscht", x + 6, ry, 0xFF9A9AA0);
                rolle.klickbar(inhalt, x, ry, b, 10, () -> menueOeffnen(n));
            }
            return ry + 10;
        }
        if (n.antwort != null) {
            if (rolle.sichtbar(ry, 13)) {
                inhalt.rund(x + 6, ry, b - 12, 12, 3f, 0xFFF0F0F2);
                inhalt.rechteck(x + 6, ry, 2, 12, 0xFFB0B0B6);
                String z = n.antwort.von + ": " + n.antwort.text;
                inhalt.text(inhalt.gekuerzt(z, b - 24), x + 11, ry + 2, 0xFF6B6F76);
            }
            ry += 14;
        }
        boolean medien = n.bild != null || n.audio != null || n.ort != null || n.spiel != null;
        if (n.bild != null) {
            java.nio.file.Path p = Relay.ordner().resolve("bilder").resolve(n.bild);
            int bh = 64;
            if (rolle.sichtbar(ry, bh)) {
                Bilder.Textur t = Bilder.foto(p);
                if (t != null) {
                    int bw = Math.min(b - 26, Math.round(bh * t.breite() / (float) t.hoehe()));
                    Bilder.zeichnen(inhalt, t, x + 6, ry + 2, bw, bh, true);
                } else {
                    inhalt.rund(x + 6, ry + 2, 48, bh, 4f, 0xFFEDEDF0);
                }
                rolle.klickbar(inhalt, x + 6, ry + 2, b - 24, bh, () -> HandyIntegration.oeffnen(
                        n.vonMir ? new FotoSeite(p, false, null) : FotoSeite.empfangen(p, schluessel)));
            }
            ry += bh + 4;
        }
        if (n.audio != null) {
            if (rolle.sichtbar(ry, 20)) {
                sprache(inhalt, n, x + 6, ry + 1, Math.min(b - 26, 130), farbe);
            }
            ry += 22;
        }
        if (n.ort != null) {
            if (rolle.sichtbar(ry, 30)) {
                ort(inhalt, n, x + 6, ry + 1, b - 26);
            }
            ry += 32;
        } else if (n.spiel != null) {
            if (rolle.sichtbar(ry, 30)) {
                spiel(inhalt, n, x + 6, ry + 1, b - 26);
            }
            ry += 32;
        } else if (n.text != null) {
            List<FormattedCharSequence> zeilen = inhalt.umbrechen(n.text, b - 12);
            int oben = ry;
            for (FormattedCharSequence zl : zeilen) {
                if (rolle.sichtbar(ry, 10)) {
                    inhalt.zeile(zl, x + 6, ry, 0xFF16191C);
                }
                ry += 10;
            }
            rolle.klickbar(inhalt, x, oben, b, ry - oben, () -> menueOeffnen(n));
        }
        if (medien && rolle.sichtbar(start, 14)) {
            inhalt.text("⋯", x + b - 11, start + 2, 0xFF8E8E93);
            rolle.klickbar(inhalt, x + b - 16, start, 16, 16, () -> menueOeffnen(n));
        }
        if (n.reaktionen != null) {
            if (rolle.sichtbar(ry, 13)) {
                reaktionen(inhalt, n, x + 6, ry + 1);
            }
            ry += 14;
        }
        return ry;
    }

    /** Reaktionen unter der Nachricht: jedes Bild einmal, dahinter die Anzahl. */
    private void reaktionen(Zeichner z, MessengerDaten.Nachricht n, int x, int y) {
        for (Reaktion r : Reaktion.values()) {
            long wie = n.reaktionen.values().stream().filter(r.id::equals).count();
            if (wie == 0) {
                continue;
            }
            String t = wie > 1 ? String.valueOf(wie) : "";
            int w = 15 + (t.isEmpty() ? 0 : z.font.width(t) + 2);
            z.rund(x, y, w, 12, 6f, 0xFFF0F0F2);
            r.zeichnen(z, x + 3, y + 1.5f, 1f);
            if (!t.isEmpty()) {
                z.text(t, x + 14, y + 2, 0xFF6B6F76);
            }
            rolle.klickbar(z, x, y, w, 12, () -> menueOeffnen(n));
            x += w + 3;
        }
    }

    private int anrufZeile(Zeichner z, MessengerDaten.Nachricht n, int x, int ry, int b) {
        ry += 3;
        int h = 16;
        if (rolle.sichtbar(ry, h)) {
            boolean verpasst = "verpasst".equals(n.anruf);
            z.rund(x + 2, ry, b - 4, h, 8f, verpasst ? 0xFFFFE9EB : 0xFFF0F0F2);
            de.ja45.handy.erweiterung.musik.Symbole.telefon(z, x + 12, ry + 8, 8, verpasst ? MessengerSeite.ROT : 0xFF6B6F76);
            String um = ChatZeit.uhrzeit(n.zeit);
            z.textRechts(um, x + b - 8, ry + 4, 0xFF8E8E93);
            z.text(z.gekuerzt(ChatLogik.anrufText(n), b - 36 - z.font.width(um)), x + 21, ry + 4, verpasst ? MessengerSeite.ROT : 0xFF16191C);
            rolle.klickbar(z, x, ry, b, h, () -> AnrufListeSeite.zurueckrufen(schluessel, n.video));
        }
        return ry + h + 3;
    }

    private void ort(Zeichner z, MessengerDaten.Nachricht n, int x, int y, int b) {
        MessengerDaten.Ort o = n.ort;
        z.rund(x, y, b, 29, 6f, 0xFFE8F8EC);
        z.kreis(x + 13, y + 11, 6f, MessengerSeite.GRUEN);
        z.kreis(x + 13, y + 11, 2.2f, 0xFFFFFFFF);
        for (int i = 0; i < 6; i++) {
            z.rund(x + 10 + i * 0.5f, y + 15 + i, 6 - i, 1.2f, 0f, MessengerSeite.GRUEN);
        }
        String titel = o.name == null || o.name.isBlank() ? "Standort" : o.name;
        z.text(z.gekuerzt(titel, b - 30), x + 25, y + 4, 0xFF16191C);
        z.text(z.gekuerzt(o.x + " / " + o.y + " / " + o.z + " · " + de.ja45.handy.erweiterung.werkzeuge.karte.Navigation.dimensionName(o.dim),
                b - 30), x + 25, y + 15, 0xFF6B6F76);
        rolle.klickbar(z, x, y, b, 29, () -> alsZiel(n));
    }

    private void alsZiel(MessengerDaten.Nachricht n) {
        MessengerDaten.Ort o = n.ort;
        if (o.welt != null && !o.welt.isEmpty() && !o.welt.equals(Relay.welt())) {
            hinweis("Das ist auf einem anderen Server");
            return;
        }
        String von = n.vonMir ? "mir" : n.von != null ? n.von : schluessel;
        String name = o.name == null || o.name.isBlank() || o.name.startsWith("Standort") ? "Standort von " + von : o.name;
        de.ja45.handy.erweiterung.werkzeuge.karte.Karte.zielAusChat(name, o.x, o.y, o.z, o.dim);
        hinweis("Als Ziel gesetzt – folge dem Pfeil");
    }

    private void spiel(Zeichner z, MessengerDaten.Nachricht n, int x, int y, int b) {
        var art = de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel.Art.von(n.spiel.art);
        MessengerDaten.Partie p = Spiele.partie(n.spiel.sid);
        z.rund(x, y, b, 29, 6f, 0xFFEFEAFB);
        // kleines Brett als Symbol
        for (int i = 0; i < 9; i++) {
            z.kreis(x + 8 + i % 3 * 6, y + 8 + i / 3 * 6, 2.4f, i % 4 == 0 ? MessengerSeite.ROT : i % 2 == 0 ? 0xFFFFC83D : 0xFFC9BFE8);
        }
        z.text(z.gekuerzt(art == null ? "Spiel" : art.name, b - 34), x + 28, y + 4, 0xFF16191C);
        String stand = art == null ? "Bitte HandyMod aktualisieren" : Spiele.stand(p);
        z.text(z.gekuerzt(stand, b - 34), x + 28, y + 15, stand.equals("Du bist dran") ? MessengerSeite.LILA : 0xFF6B6F76);
        if (p != null && art != null) {
            rolle.klickbar(z, x, y, b, 29, () -> HandyIntegration.oeffnen(new SpielSeite(p.sid)));
        }
    }

    private void hinweis(String t) {
        hinweis = t;
        hinweisBis = System.currentTimeMillis() + 2500;
    }

    // ------------------------------------------------------------------ Menü, Antwort, „+“

    private void menueOeffnen(MessengerDaten.Nachricht n) {
        menue = n.id;
        loeschenFrage = false;
        plus = false;
    }

    private void menueZeichnen(Zeichner z) {
        if (menue == null) {
            return;
        }
        MessengerDaten.Nachricht n = ChatLogik.finden(Relay.chat(schluessel), menue);
        if (n == null) {
            menue = null;
            return;
        }
        z.g.nextStratum();
        z.rechteck(z.x, z.y, z.b, z.h, 0x80000000);
        z.klickbar(z.x, z.y, z.b, z.h, () -> menue = null);
        boolean geht = n.normal() && (Relay.serverNeu() || !Relay.angemeldet());
        boolean nochmal = n.vonMir && "fehler".equals(n.status);
        boolean reagieren = geht && !nochmal;
        java.util.List<String> zeilen = new java.util.ArrayList<>();
        if (nochmal) {
            zeilen.add("Nochmal senden");
        }
        if (reagieren) {
            zeilen.add("Antworten");
        }
        if (n.text != null && n.spiel == null) {
            zeilen.add("Kopieren");
        }
        boolean fuerAlle = n.vonMir && n.normal() && !"wartet".equals(n.status) && !nochmal && Relay.serverNeu();
        zeilen.add(loeschenFrage ? "Wirklich löschen?" : fuerAlle ? "Für alle löschen" : "Bei mir löschen");
        int zh = 19;
        int rh = reagieren ? 28 : 0;
        int h = rh + zeilen.size() * zh + 6;
        int x = z.x + 8;
        int b = z.b - 16;
        int y = z.y + z.h - h - 30;
        z.rund(x, y, b, h, 10f, 0xFFFFFFFF);
        z.klickbar(x, y, b, h, () -> {
        });
        if (reagieren) {
            String ich = Relay.ich() == null ? "" : Relay.ich();
            float w = (b - 8) / 6f;
            for (int i = 0; i < 6; i++) {
                Reaktion r = Reaktion.values()[i];
                int rx = Math.round(x + 4 + i * w);
                boolean an = n.reaktionen != null && r.id.equals(n.reaktionen.get(ich));
                if (an || z.ueber(rx, y + 4, Math.round(w), 22)) {
                    z.rund(rx + w / 2 - 10, y + 4, 20, 20, 10f, an ? 0xFFD6ECFF : 0xFFF0F0F2);
                }
                r.zeichnen(z, rx + w / 2 - Reaktion.G * 0.75f, y + 14 - Reaktion.G * 0.75f, 1.5f);
                z.klickbar(rx, y + 2, Math.round(w), 24, () -> {
                    Relay.reagieren(schluessel, n, r.id);
                    menue = null;
                });
            }
            z.rechteck(x + 6, y + rh, b - 12, 1, 0xFFEDEDF0);
        }
        int zy = y + rh + 3;
        for (String t : zeilen) {
            boolean rot = t.contains("löschen");
            if (z.ueber(x, zy, b, zh)) {
                z.rund(x + 3, zy, b - 6, zh, 6f, 0xFFF4F4F6);
            }
            z.text(t, x + 12, zy + 5, rot ? 0xFFFF3B30 : 0xFF16191C);
            z.klickbar(x, zy, b, zh, () -> menueAktion(t, n));
            zy += zh;
        }
    }

    private void menueAktion(String t, MessengerDaten.Nachricht n) {
        switch (t) {
            case "Antworten" -> {
                antwortAuf = n;
                eingabe.fokus(true);
            }
            case "Kopieren" -> {
                net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(
                        n.ort != null ? n.ort.x + " " + n.ort.y + " " + n.ort.z : n.text);
                hinweis("Kopiert");
            }
            case "Nochmal senden" -> Relay.nochmalSenden(schluessel, n);
            case "Wirklich löschen?" -> Relay.loeschen(schluessel, n);
            default -> {
                loeschenFrage = true; // erst nachfragen
                return;
            }
        }
        menue = null;
    }

    private void antwortVorschau(Zeichner z, int y) {
        z.rund(z.x + 6, y, z.b - 12, 14, 4f, 0xFFF0F0F2);
        z.rechteck(z.x + 6, y, 2, 14, MessengerSeite.BLAU);
        String wem = antwortAuf.vonMir ? "dich selbst" : antwortAuf.von != null ? antwortAuf.von : schluessel;
        z.text(z.gekuerzt("An " + wem + ": " + ChatLogik.vorschau(antwortAuf), z.b - 40), z.x + 12, y + 3, 0xFF6B6F76);
        z.text("✕", z.x + z.b - 17, y + 3, 0xFF8E8E93);
        z.klickbar(z.x + z.b - 24, y, 18, 14, () -> antwortAuf = null);
    }

    private void plusLeiste(Zeichner z, int y) {
        boolean spiele = !gruppe && Relay.freund(schluessel) != null;
        String[] namen = spiele ? new String[] {"Standort", "4 gewinnt", "Tic-Tac-Toe"} : new String[] {"Standort"};
        int n = namen.length;
        int w = (z.b - 12 - (n - 1) * 4) / n;
        for (int i = 0; i < n; i++) {
            int x = z.x + 6 + i * (w + 4);
            z.rund(x, y, w, 26, 7f, z.ueber(x, y, w, 26) ? 0xFFE5E5EA : 0xFFF0F0F2);
            float cx = x + w / 2f;
            if (i == 0) {
                z.kreis(cx, y + 8, 4.5f, MessengerSeite.GRUEN);
                z.kreis(cx, y + 8, 1.7f, 0xFFF0F0F2);
            } else if (i == 1) {
                z.kreis(cx - 5, y + 8, 4f, MessengerSeite.ROT);
                z.kreis(cx + 5, y + 8, 4f, 0xFFFFC83D);
            } else {
                z.textMitte("× ○", Math.round(cx), y + 4, MessengerSeite.LILA);
            }
            z.textKleinMitte(namen[i], Math.round(cx), y + 16, 0.75f, 0xFF16191C);
            int k = i;
            z.klickbar(x, y, w, 26, () -> plusAktion(k));
        }
    }

    private void plusAktion(int k) {
        plus = false;
        if (k == 0) {
            var p = net.minecraft.client.Minecraft.getInstance().player;
            if (p == null) {
                hinweis("Nur in einer Welt möglich");
                return;
            }
            MessengerDaten.Ort o = new MessengerDaten.Ort();
            o.x = p.getBlockX();
            o.y = p.getBlockY();
            o.z = p.getBlockZ();
            o.dim = p.level().dimension().identifier().toString();
            o.welt = Relay.welt();
            o.name = "";
            Relay.ortSenden(schluessel, o);
            rolle.nachUnten();
            return;
        }
        if (Relay.angemeldet() && !Relay.serverNeu()) {
            hinweis("Der Messenger-Server ist dafür zu alt");
            return;
        }
        var partie = Spiele.einladen(schluessel, k == 1 ? de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel.Art.VIER
                : de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel.Art.TTT);
        HandyIntegration.oeffnen(new SpielSeite(partie.sid));
    }

    private void eingabeZeile(Zeichner z, int ey, int eingabeH) {
        if (Sprachnachrichten.nimmtAuf(schluessel)) {
            Sprachnachrichten.sichtbar();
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
        // „+“: Standort und Spiele
        z.kreis(z.x + 12, ey + 9, 7f, plus ? 0xFFD6ECFF : 0xFFF0F0F2);
        z.rechteck(z.x + 9, ey + 8, 7, 1, 0xFF16191C);
        z.rechteck(z.x + 12, ey + 5, 1, 7, 0xFF16191C);
        z.klickbar(z.x + 3, ey, 17, 18, () -> plus = !plus);
        z = new Zeichner(z.g, z.x + 17, z.y, z.b - 17, z.h, z.mausX, z.mausY, z.faktor, z.ziele());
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
        Relay.antworten(schluessel, t, antwortAuf);
        antwortAuf = null;
        eingabe.leeren();
        rolle.nachUnten();
    }

    private void zurueck() {
        Relay.offenerChat(null);
        Sprachnachrichten.abbrechen();
        HandyIntegration.zurueck();
    }

    /** Für Tests: Menü einer Nachricht öffnen (Index von hinten, 0 = neueste). */
    public void testMenue(int vonHinten) {
        List<MessengerDaten.Nachricht> l = Relay.chat(schluessel).nachrichten;
        menueOeffnen(l.get(l.size() - 1 - vonHinten));
    }

    public void testMenueAktion(String t) {
        menueAktion(t, ChatLogik.finden(Relay.chat(schluessel), menue));
    }

    public void testPlus(int k) {
        plus = true;
        if (k >= 0) {
            plusAktion(k);
        }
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
            if (menue != null || plus || antwortAuf != null) {
                menue = null; // erst das Offene schließen, nicht gleich den Chat
                plus = false;
                antwortAuf = null;
                return true;
            }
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
