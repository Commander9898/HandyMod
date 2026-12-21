package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.karte.Kartenbild;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

/**
 * Messenger im Snapchat-Stil: links Chat, in der Mitte Kamera, rechts Karte. Wischen oder unten antippen.
 */
public final class MessengerSeite implements Seite {
    public static final int GELB = 0xFFFFFC00;
    public static final int BLAU = 0xFF0FADFF;
    public static final int ROT = 0xFFF23C57;
    public static final int LILA = 0xFFA05DCD;
    public static final int GRUEN = 0xFF30D158;
    /** Höhe der Leiste unten; die unteren 10 Einheiten bleiben für den Home-Balken frei. */
    static final int NAV = 36;

    public enum Werkzeug { KEINS, STICKER, TEXT, ZUBEHOER, INFO }

    private static int seite = 1;
    private static float versatz = 0f;
    /** Empfänger, wenn die Kamera aus einem Chat heraus geöffnet wurde. */
    static String kameraFuer;
    static final Set<String> GESEHENE_STORYS = new HashSet<>();

    private final Rollbereich chatRolle = new Rollbereich();
    private final Rollbereich karteRolle = new Rollbereich();
    private final Eingabe text = new Eingabe(40, "Text aufs Bild …");
    private Werkzeug werkzeug = Werkzeug.KEINS;
    private String gewaehlterSticker;
    private boolean ziehen;
    private int zugStartX;
    private boolean gedrueckt;
    private static final Kartenbild BILD = new Kartenbild();
    private static int zoom = 1;
    private static final int[] ZOOM = {1, 2, 4, 8};

    public MessengerSeite() {
    }

    public MessengerSeite(int start) {
        seite = Math.max(0, Math.min(2, start));
        versatz = 0;
    }

    /** Kamera, um direkt an einen Freund zu schicken. */
    public static MessengerSeite kameraFuer(String name) {
        kameraFuer = name;
        return new MessengerSeite(1);
    }

    public static int aktuelleSeite() {
        return seite;
    }

    public static void seite(int s) {
        seite = Math.max(0, Math.min(2, s));
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        if (erstes) {
            erstes = false;
            aktuell = -seite * z.b;
        }
        wischen(z);
        int inhaltH = z.h - NAV;
        float ziel = -seite * z.b;
        float soll = ziehen ? ziel + versatz : ziel;
        aktuell += (soll - aktuell) * (ziehen ? 1f : 0.3f);
        if (Math.abs(soll - aktuell) < 0.5f) {
            aktuell = soll;
        }
        for (int i = 0; i < 3; i++) {
            int px = Math.round(z.x + i * z.b + aktuell);
            if (px + z.b <= z.x || px >= z.x + z.b) {
                continue;
            }
            // Tippflächen der Seiten erst sammeln: sie lösen beim Loslassen aus, nicht schon beim Drücken –
            // sonst öffnet ein Wischen, das auf einem Chat beginnt, sofort diesen Chat.
            List<Zeichner.Ziel> eigene = new ArrayList<>();
            Zeichner t = new Zeichner(z.g, px, z.y, z.b, inhaltH, z.mausX, z.mausY, z.faktor, eigene);
            z.schere(Math.max(z.x, px), z.y, Math.min(z.x + z.b, px + z.b), z.y + inhaltH);
            switch (i) {
                case 0 -> chat(t);
                case 1 -> kamera(t);
                default -> karte(t);
            }
            z.schereAus();
            boolean ganz = px == z.x;
            for (Zeichner.Ziel flaeche : eigene) {
                if (!ganz) {
                    continue; // während der Animation nichts antippen
                }
                Runnable aktion = flaeche.aktion();
                z.klickbar(flaeche.x(), flaeche.y(), flaeche.b(), flaeche.h(), () -> wartend = aktion);
            }
        }
        // Wartende Tippaktion ausführen, sobald losgelassen und nicht gewischt wurde
        if (wartend != null && !mausUnten) {
            Runnable a = wartend;
            wartend = null;
            if (!gewischt) {
                a.run();
            }
        }
        gewischt = false;
        leiste(z, inhaltH);
    }

    private float aktuell;
    private boolean erstes = true;
    private Runnable wartend;
    private boolean mausUnten;
    private boolean gewischt;
    private boolean zugAktiv;
    private int zugStartY;

    /** Mit gedrückter Maustaste nach links/rechts ziehen wechselt die Seite. */
    private void wischen(Zeichner z) {
        long fenster = Minecraft.getInstance().getWindow().handle();
        boolean unten = GLFW.glfwGetMouseButton(fenster, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        mausUnten = unten;
        boolean mausGueltig = z.mausX >= 0 && z.mausY >= 0;
        boolean drin = mausGueltig && z.ueber(z.x, z.y + 30, z.b, z.h - NAV - 30);
        if (unten && !gedrueckt) {
            // Nur ein Druck, der im Inhalt beginnt, kann wischen
            zugAktiv = drin;
            zugStartX = z.mausX;
            zugStartY = z.mausY;
            ziehen = false;
        }
        if (unten && gedrueckt && zugAktiv && mausGueltig) {
            int dx = z.mausX - zugStartX;
            int dy = z.mausY - zugStartY;
            if (!ziehen && Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                ziehen = true;
                wartend = null; // es wird gewischt, nicht getippt
            }
            if (ziehen) {
                versatz = dx;
                if ((seite == 0 && versatz > 0) || (seite == 2 && versatz < 0)) {
                    versatz *= 0.3f;
                }
            }
        }
        if (!unten && gedrueckt && ziehen) {
            if (versatz < -z.b / 6f) {
                seite(seite + 1);
            } else if (versatz > z.b / 6f) {
                seite(seite - 1);
            }
            gewischt = true;
            wartend = null;
        }
        if (!unten) {
            ziehen = false;
            versatz = 0;
            zugAktiv = false;
        }
        gedrueckt = unten;
    }

    private void leiste(Zeichner z, int y) {
        z.rechteck(z.x, z.y + y, z.b, NAV, 0xFF000000);
        int[] farbe = {BLAU, GELB, GRUEN};
        String[] name = {"Chat", "Kamera", "Karte"};
        int w = z.b / 3;
        for (int i = 0; i < 3; i++) {
            int cx = z.x + i * w + w / 2;
            int cy = z.y + y + 9;
            int f = i == seite ? farbe[i] : 0xFF8E8E93;
            switch (i) {
                case 0 -> {
                    z.rund(cx - 7, cy - 6, 14, 10, 4f, f);
                    z.rund(cx - 5, cy + 2, 4, 4, 1f, f);
                    int n = ungelesen();
                    if (n > 0) {
                        z.kreis(cx + 7, cy - 6, 4.5f, ROT);
                        z.textMitte(String.valueOf(Math.min(9, n)), cx + 7, cy - 10, Farben.WEISS);
                    }
                }
                case 1 -> {
                    z.kreis(cx, cy, 7f, f);
                    z.kreis(cx, cy, 5f, 0xFF000000);
                }
                default -> {
                    z.kreis(cx, cy - 2, 5.5f, f);
                    z.kreis(cx, cy - 2, 2f, 0xFF000000);
                    for (int k = 0; k < 5; k++) {
                        z.rund(cx - 2.5f + k * 0.5f, cy + 2 + k, 5 - k, 1.2f, 0f, f);
                    }
                }
            }
            z.textKleinMitte(name[i], cx, cy + 8, 0.7f, f);
            final int s = i;
            z.klickbar(z.x + i * w, z.y + y, w, NAV - 8, () -> seite(s));
        }
    }

    public static int ungelesenGesamt() {
        return ungelesen();
    }

    static int ungelesen() {
        int n = 0;
        for (MessengerDaten.Chat c : Relay.daten().chats.values()) {
            n += c.ungelesen;
        }
        return n;
    }

    // ================================================================== Chat

    private void chat(Zeichner z) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFFFFFFFF);
        int x = z.x + 8;
        int b = z.b - 16;
        int y = z.y + 18;
        // Kopf: eigenes Bitmoji (Einstellungen), Titel, Freunde hinzufügen
        Bitmoji.kopf(z, Minecraft.getInstance().getUser().getProfileId(), Relay.ichSkin(), x, y, 16, GELB);
        z.klickbar(x - 2, y - 2, 20, 20, () -> HandyIntegration.oeffnen(new MessengerEinstellungenSeite()));
        Bausteine.textSkaliert(z, "Chat", z.x + z.b / 2 - Math.round(z.font.width("Chat") * 0.65f), y + 3, 1.3f, 0xFF16191C);
        int fx = z.x + z.b - 26;
        z.kreis(fx + 9, y + 8, 9f, 0xFFF0F0F2);
        z.textMitte("+", fx + 9, y + 4, 0xFF16191C);
        z.klickbar(fx, y - 1, 18, 18, () -> HandyIntegration.oeffnen(new FreundeSeite()));
        if (!Relay.anfragen().isEmpty()) {
            z.kreis(fx + 16, y + 1, 4f, ROT);
        }
        y += 24;
        if (!Relay.angemeldet()) {
            y = verbindungsHinweis(z, x, y, b);
        }
        int yRoll = chatRolle.beginnen(z, y);
        int ry = yRoll;
        // Storys
        ry = storys(z, x, ry, b);
        // Freunde und Gruppen, zuletzt aktive oben
        List<Object> liste = new ArrayList<>(Relay.freunde());
        liste.addAll(Relay.gruppen());
        liste.sort((a, c) -> Long.compare(Relay.chat(schluessel(c)).zuletzt, Relay.chat(schluessel(a)).zuletzt));
        if (liste.isEmpty() && Relay.angemeldet()) {
            ry = Bausteine.absatz(z, "Noch keine Freunde. Tippe oben rechts auf +, um jemanden hinzuzufügen. Family-Link-Personen "
                    + "kommen automatisch dazu, sobald sie den Messenger auch öffnen.", x + 4, ry + 4, b - 8, 0xFF6B6F76) + 8;
        }
        for (Object o : liste) {
            int h = 30;
            String k = schluessel(o);
            if (chatRolle.sichtbar(ry, h)) {
                if (o instanceof Freund f) {
                    zeile(z, f, x, ry, b, h);
                } else {
                    zeileGruppe(z, (Relay.Gruppe) o, x, ry, b);
                }
                chatRolle.klickbar(z, x, ry, b, h, () -> HandyIntegration.oeffnen(new ChatSeite(k)));
            }
            ry += h;
        }
        if (Relay.angemeldet() && Relay.freunde().size() >= 2) {
            ry += 4;
            z.text("+ Neue Gruppe", x + 4, ry, BLAU);
            chatRolle.klickbar(z, x, ry - 3, b, 14, () -> HandyIntegration.oeffnen(new GruppenSeite(null)));
            ry += 14;
        }
        ry += 6;
        chatRolle.beenden(z, ry);
    }

    private int verbindungsHinweis(Zeichner z, int x, int y, int b) {
        String server = Relay.daten().server;
        String titel;
        String unter;
        if (server.isEmpty()) {
            titel = "Messenger-Server verbinden";
            unter = "Tippe hier und gib die Adresse deines Relay-Servers ein.";
        } else if (Relay.zustand() == Relay.Zustand.VERBINDET) {
            titel = "Verbinde …";
            unter = server;
        } else {
            titel = "Nicht verbunden";
            unter = Relay.fehler() == null ? server : Relay.fehler();
        }
        int h = 12 + Bausteine.absatzHoehe(z, unter, b - 16) + 8;
        z.rund(x, y, b, h, 8f, 0xFFFFF7C2);
        z.text(titel, x + 8, y + 6, 0xFF16191C);
        Bausteine.absatz(z, unter, x + 8, y + 17, b - 16, 0xFF6B6F76);
        z.klickbar(x, y, b, h, () -> HandyIntegration.oeffnen(new MessengerEinstellungenSeite()));
        return y + h + 6;
    }

    private int storys(Zeichner z, int x, int y, int b) {
        List<Relay.Story> alle = Relay.storys();
        if (!Relay.angemeldet() && alle.isEmpty()) {
            return y;
        }
        // nach Person gruppieren
        List<String> personen = new ArrayList<>();
        String ich = Relay.ich();
        for (Relay.Story s : alle) {
            if (!s.von().equalsIgnoreCase(ich) && !personen.contains(s.von())) {
                personen.add(s.von());
            }
        }
        z.text("Storys", x + 2, y, 0xFF16191C);
        y += 12;
        int g = 22;
        int abstand = 34;
        int sx = x + 4;
        // eigene Story
        boolean eigene = alle.stream().anyMatch(s -> s.von().equalsIgnoreCase(ich));
        z.kreis(sx + g / 2f, y + g / 2f, g / 2f + 2, eigene ? LILA : 0xFFD8D8DC);
        Bitmoji.kopf(z, Minecraft.getInstance().getUser().getProfileId(), Relay.ichSkin(), sx + 3, y + 3, g - 6, 0);
        if (!eigene) {
            z.kreis(sx + g - 2, y + g - 2, 4.5f, BLAU);
            z.textMitte("+", sx + g - 2, y + g - 6, Farben.WEISS);
        }
        z.textKleinMitte("Meine Story", sx + g / 2, y + g + 3, 0.65f, 0xFF16191C);
        chatRolle.klickbar(z, sx - 4, y, abstand, g + 10, () -> {
            if (eigene) {
                HandyIntegration.oeffnen(new StorySeite(ich));
            } else {
                seite(1);
            }
        });
        sx += abstand;
        for (String p : personen) {
            if (sx + g > x + b) {
                break;
            }
            Freund f = Relay.freund(p);
            boolean neu = alle.stream().anyMatch(s -> s.von().equals(p) && !GESEHENE_STORYS.contains(s.id()));
            z.kreis(sx + g / 2f, y + g / 2f, g / 2f + 2, neu ? LILA : 0xFFD8D8DC);
            z.kreis(sx + g / 2f, y + g / 2f, g / 2f, Farben.WEISS);
            Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), sx + 3, y + 3, g - 6, 0);
            z.textKleinMitte(z.gekuerzt(p, 40), sx + g / 2, y + g + 3, 0.65f, 0xFF16191C);
            chatRolle.klickbar(z, sx - 4, y, abstand, g + 10, () -> HandyIntegration.oeffnen(new StorySeite(p)));
            sx += abstand;
        }
        y += g + 12;
        z.rechteck(x, y, b, 1, 0xFFEDEDF0);
        return y + 4;
    }

    private void zeile(Zeichner z, Freund f, int x, int y, int b, int h) {
        Bitmoji.kopf(z, f.uuid(), f.skin(), x + 3, y + 5, 20, f.online() ? 0xFFE8F8EC : 0xFFF0F0F2);
        if (f.online()) {
            z.kreis(x + 22, y + 24, 3f, Farben.WEISS);
            z.kreis(x + 22, y + 24, 2.2f, GRUEN);
        }
        z.text(z.gekuerzt(f.name(), b - 40), x + 32, y + 6, 0xFF16191C);
        MessengerDaten.Chat c = Relay.chat(f.name());
        MessengerDaten.Nachricht letzte = c.nachrichten.isEmpty() ? null : c.nachrichten.get(c.nachrichten.size() - 1);
        int sy = y + 17;
        int sx = x + 32;
        String status;
        int farbe;
        boolean voll;
        if (Relay.wartet(f)) {
            z.text(z.gekuerzt("Kommt zurück, sobald " + f.name() + " online ist", b - 40), sx, sy, 0xFFFF9F0A);
            return;
        }
        if (Relay.tippt(f.name())) {
            status = "tippt …";
            farbe = BLAU;
            voll = false;
            z.text(status, sx, sy, farbe);
            return;
        } else if (letzte == null) {
            status = "Tippe zum Chatten";
            farbe = 0xFF8E8E93;
            voll = false;
        } else if (!letzte.vonMir && letzte.audio != null) {
            status = letzte.gesehen ? "Sprachnachricht" : "Neue Sprachnachricht";
            farbe = LILA;
            voll = !letzte.gesehen;
        } else if (!letzte.vonMir) {
            boolean snap = letzte.bild != null;
            boolean neu = !letzte.gesehen;
            status = neu ? (snap ? "Neuer Snap" : "Neuer Chat") : "Empfangen";
            farbe = snap ? ROT : BLAU;
            voll = neu;
        } else {
            boolean snap = letzte.bild != null;
            status = switch (letzte.status) {
                case "geoeffnet" -> "Geöffnet";
                case "zugestellt" -> "Zugestellt";
                case "gesendet" -> "Gesendet";
                default -> "Wird gesendet …";
            };
            farbe = snap ? ROT : BLAU;
            voll = false;
        }
        if (voll) {
            z.rund(sx, sy + 1, 6, 6, 1f, farbe);
        } else {
            z.rund(sx, sy + 1, 6, 6, 1f, farbe);
            z.rund(sx + 1, sy + 2, 4, 4, 0.5f, Farben.WEISS);
        }
        String zeit = letzte == null ? "" : " · " + vor(letzte.zeit);
        z.text(z.gekuerzt(status + zeit, b - 44), sx + 9, sy, voll ? farbe : 0xFF8E8E93);
    }

    private static String schluessel(Object o) {
        return o instanceof Freund f ? f.name() : "#" + ((Relay.Gruppe) o).id();
    }

    private void zeileGruppe(Zeichner z, Relay.Gruppe g, int x, int y, int b) {
        ChatSeite.gruppenBild(z, g, x + 3, y + 5, 20);
        z.text(z.gekuerzt(g.name(), b - 40), x + 32, y + 6, 0xFF16191C);
        String k = "#" + g.id();
        MessengerDaten.Chat c = Relay.chat(k);
        MessengerDaten.Nachricht letzte = c.nachrichten.isEmpty() ? null : c.nachrichten.get(c.nachrichten.size() - 1);
        int sy = y + 17;
        String wer = Relay.tipptInGruppe(k);
        if (wer != null) {
            z.text(wer + " tippt …", x + 32, sy, BLAU);
            return;
        }
        boolean neu = letzte != null && !letzte.vonMir && !letzte.gesehen;
        String status = letzte == null ? g.mitglieder().size() + " Mitglieder"
                : (letzte.vonMir ? "Du" : letzte.von) + ": " + (letzte.audio != null ? "Sprachnachricht" : letzte.bild != null ? "Snap" : letzte.text);
        int farbe = letzte != null && letzte.bild != null ? ROT : BLAU;
        z.rund(x + 32, sy + 1, 6, 6, 1f, farbe);
        if (!neu) {
            z.rund(x + 33, sy + 2, 4, 4, 0.5f, Farben.WEISS);
        }
        z.text(z.gekuerzt(status + (letzte == null ? "" : " · " + vor(letzte.zeit)), b - 44), x + 41, sy, neu ? farbe : 0xFF8E8E93);
    }

    static String vor(long zeit) {
        long s = Math.max(0, (System.currentTimeMillis() - zeit) / 1000);
        if (s < 60) {
            return "jetzt";
        }
        if (s < 3600) {
            return s / 60 + " Min.";
        }
        if (s < 86400) {
            return s / 3600 + " Std.";
        }
        return s / 86400 + " T.";
    }

    // ================================================================== Kamera

    private void kamera(Zeichner z) {
        SnapKamera.sucher(z, z.x, z.y, z.b, z.h);
        // Tippen aufs Bild setzt den gewählten Sticker
        if (gewaehlterSticker != null) {
            String st = gewaehlterSticker;
            z.klickbar(z.x, z.y + 20, z.b - 30, z.h - 80, () -> {
                float fx = (z.mausX - z.x) / (float) z.b;
                float fy = (z.mausY - z.y) / (float) z.h;
                SnapKamera.ELEMENTE.add(new SnapKamera.Element(SnapKamera.Art.STICKER, st, fx, fy));
                gewaehlterSticker = null;
                werkzeug = Werkzeug.KEINS;
            });
        }
        // oben: Empfänger
        if (kameraFuer != null) {
            String t = "an " + kameraFuer;
            int pb = z.font.width(t) + 20;
            z.rund(z.x + (z.b - pb) / 2f, z.y + 16, pb, 13, 6.5f, 0xB0000000);
            z.textMitte(t, z.x + z.b / 2, z.y + 19, Farben.WEISS);
            z.text("×", z.x + (z.b + pb) / 2 - 9, z.y + 19, 0xFFB0B0B0);
            z.klickbar(z.x + (z.b + pb) / 2 - 12, z.y + 15, 12, 15, () -> kameraFuer = null);
        }
        // rechts: Werkzeuge
        int wx = z.x + z.b - 22;
        int wy = z.y + 18;
        knopf(z, wx, wy, "⟲", false, () -> {
            KameraLive.umschalten();
            if (!KameraLive.selfie() && werkzeug == Werkzeug.ZUBEHOER) {
                werkzeug = Werkzeug.KEINS;
            }
        });
        wy += 22;
        knopf(z, wx, wy, "T", werkzeug == Werkzeug.TEXT, () -> {
            werkzeug = werkzeug == Werkzeug.TEXT ? Werkzeug.KEINS : Werkzeug.TEXT;
            text.setzen(SnapKamera.beschriftung);
            text.fokus(werkzeug == Werkzeug.TEXT);
        });
        wy += 22;
        knopf(z, wx, wy, "☺", werkzeug == Werkzeug.STICKER, () -> werkzeug = werkzeug == Werkzeug.STICKER ? Werkzeug.KEINS : Werkzeug.STICKER);
        wy += 22;
        if (KameraLive.selfie()) {
            knopf(z, wx, wy, "♛", werkzeug == Werkzeug.ZUBEHOER || SnapKamera.zubehoer != null,
                    () -> werkzeug = werkzeug == Werkzeug.ZUBEHOER ? Werkzeug.KEINS : Werkzeug.ZUBEHOER);
            wy += 22;
        }
        knopf(z, wx, wy, "⌚", werkzeug == Werkzeug.INFO, () -> werkzeug = werkzeug == Werkzeug.INFO ? Werkzeug.KEINS : Werkzeug.INFO);
        wy += 22;
        if (!SnapKamera.ELEMENTE.isEmpty() || !SnapKamera.beschriftung.isEmpty()) {
            knopf(z, wx, wy, "↶", false, () -> {
                if (!SnapKamera.ELEMENTE.isEmpty()) {
                    SnapKamera.ELEMENTE.remove(SnapKamera.ELEMENTE.size() - 1);
                } else {
                    SnapKamera.beschriftung = "";
                    text.leeren();
                }
            });
        }
        // Werkzeug-Felder
        switch (werkzeug) {
            case STICKER -> stickerAuswahl(z);
            case ZUBEHOER -> zubehoerAuswahl(z);
            case INFO -> infoAuswahl(z);
            case TEXT -> {
                int ty = z.y + Math.round(z.h * 0.72f) - 9;
                text.zeichnen(z, z.x + 6, ty, z.b - 34, 18);
                SnapKamera.beschriftung = text.text();
            }
            default -> {
            }
        }
        if (gewaehlterSticker != null) {
            String t = "Tippe aufs Bild";
            int pb = z.font.width(t) + 12;
            z.rund(z.x + (z.b - pb) / 2f, z.y + z.h / 2f - 6, pb, 13, 6.5f, 0xB0000000);
            z.textMitte(t, z.x + z.b / 2, z.y + z.h / 2 - 3, GELB);
        }
        // unten: Filter und Auslöser
        filterLeiste(z, z.y + z.h - 64);
        float mitte = z.x + z.b / 2f;
        float ky = z.y + z.h - 22;
        z.kreis(mitte, ky, 15f, 0xE0FFFFFF);
        z.kreis(mitte, ky, 12.5f, 0x30FFFFFF);
        z.klickbar(Math.round(mitte - 15), Math.round(ky - 15), 30, 30, this::ausloesen);
        // Galerie links
        int gx = z.x + 12;
        z.rund(gx, ky - 9, 18, 18, 4f, 0xC0FFFFFF);
        z.rund(gx + 3, ky - 6, 12, 12, 2f, 0xFF2C2C2E);
        z.textKleinMitte("Galerie", gx + 9, Math.round(ky + 11), 0.65f, Farben.WEISS);
        z.klickbar(gx - 2, Math.round(ky - 11), 22, 30, () -> HandyIntegration.oeffnen(new GalerieSeite()));
        // Blitz nach dem Auslösen
        long seit = System.currentTimeMillis() - blitz;
        if (seit < 250) {
            z.rechteck(z.x, z.y, z.b, z.h, ((int) (220 * (1 - seit / 250f)) << 24) | 0xFFFFFF);
        }
    }

    private long blitz;

    private void ausloesen() {
        text.fokus(false);
        if (werkzeug == Werkzeug.TEXT) {
            werkzeug = Werkzeug.KEINS;
        }
        String an = kameraFuer;
        boolean ok = SnapKamera.ausloesen(p -> HandyIntegration.oeffnen(new FotoSeite(p, true, an)));
        if (ok) {
            blitz = System.currentTimeMillis();
        }
    }

    /** Für Tests. */
    public Werkzeug testWerkzeug() {
        return werkzeug;
    }

    /** Für Tests. */
    public void testAusloesen() {
        ausloesen();
    }

    private static void knopf(Zeichner z, int x, int y, String zeichen, boolean an, Runnable aktion) {
        z.kreis(x + 9, y + 9, 9f, an ? 0xF0FFFFFF : 0x80000000);
        z.textMitte(zeichen, x + 9, y + 5, an ? 0xFF000000 : Farben.WEISS);
        z.klickbar(x - 1, y - 1, 20, 20, aktion);
    }

    private void filterLeiste(Zeichner z, int y) {
        Filter[] alle = Filter.values();
        int aktiv = SnapKamera.filter.ordinal();
        String name = SnapKamera.filter.name;
        int nb = z.font.width(name) + 12;
        z.rund(z.x + (z.b - nb) / 2f, y - 15, nb, 12, 6f, 0x90000000);
        z.textMitte(name, z.x + z.b / 2, y - 13, Farben.WEISS);
        float abstand = 17;
        float start = z.x + z.b / 2f - aktiv * abstand;
        for (int i = 0; i < alle.length; i++) {
            float cx = start + i * abstand;
            if (cx < z.x + 6 || cx > z.x + z.b - 6) {
                continue;
            }
            boolean an = i == aktiv;
            if (an) {
                z.kreis(cx, y + 6, 7.5f, Farben.WEISS);
            }
            z.kreis(cx, y + 6, an ? 6f : 4.5f, alle[i].farbe);
            final Filter f = alle[i];
            z.klickbar(Math.round(cx - 8), y - 2, 16, 16, () -> SnapKamera.filter = f);
        }
    }

    private void stickerAuswahl(Zeichner z) {
        int n = SnapKamera.STICKER.length;
        int g = 22;
        int pb = Math.min(z.b - 40, n * (g + 4) + 6);
        int spalten = Math.max(1, (pb - 6) / (g + 4));
        int zeilen = (n + spalten - 1) / spalten;
        int px = z.x + 8;
        int py = z.y + 40;
        z.rund(px, py, pb, zeilen * (g + 4) + 6, 8f, 0xD0101012);
        for (int i = 0; i < n; i++) {
            int sx = px + 5 + (i % spalten) * (g + 4);
            int sy = py + 5 + (i / spalten) * (g + 4);
            String st = SnapKamera.STICKER[i];
            Bilder.Pixel p = Bilder.sprite(st);
            int w = Math.round(g * Math.min(1f, p.breite() / (float) p.hoehe()));
            int h = Math.round(g * Math.min(1f, p.hoehe() / (float) p.breite()));
            z.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Bilder.spriteId(st), sx + (g - w) / 2, sy + (g - h) / 2,
                    0f, 0f, w, h, p.breite(), p.hoehe(), p.breite(), p.hoehe());
            z.klickbar(sx, sy, g, g, () -> {
                gewaehlterSticker = st;
                werkzeug = Werkzeug.KEINS;
            });
        }
    }

    private void zubehoerAuswahl(Zeichner z) {
        int px = z.x + 8;
        int py = z.y + 40;
        int pb = z.b - 42;
        int n = SnapKamera.ZUBEHOER.length + 1;
        z.rund(px, py, pb, n * 18 + 6, 8f, 0xD0101012);
        for (int i = 0; i < n; i++) {
            int y = py + 4 + i * 18;
            String id = i == 0 ? null : SnapKamera.ZUBEHOER[i - 1];
            String name = i == 0 ? "Kein Zubehör" : SnapKamera.ZUBEHOER_NAMEN[i - 1];
            boolean an = java.util.Objects.equals(id, SnapKamera.zubehoer);
            if (an) {
                z.rund(px + 3, y, pb - 6, 16, 5f, 0x40FFFFFF);
            }
            if (id != null) {
                Bilder.Pixel p = Bilder.sprite(id);
                int w = 20;
                int h = Math.max(4, w * p.hoehe() / p.breite());
                z.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Bilder.spriteId(id), px + 6, y + 8 - h / 2, 0f, 0f, w, h,
                        p.breite(), p.hoehe(), p.breite(), p.hoehe());
            }
            z.text(name, px + 32, y + 4, an ? GELB : Farben.WEISS);
            z.klickbar(px, y, pb, 18, () -> {
                SnapKamera.zubehoer = id;
                werkzeug = Werkzeug.KEINS;
            });
        }
    }

    private void infoAuswahl(Zeichner z) {
        int px = z.x + 8;
        int py = z.y + 40;
        int pb = z.b - 42;
        z.rund(px, py, pb, 42, 8f, 0xD0101012);
        z.text("Uhrzeit", px + 8, py + 8, Farben.WEISS);
        Bausteine.schalter(z, "snap_uhr", px + pb - 30, py + 5, SnapKamera.uhrzeit, true, null);
        z.klickbar(px, py, pb, 20, () -> SnapKamera.uhrzeit = !SnapKamera.uhrzeit);
        z.text("Koordinaten", px + 8, py + 27, Farben.WEISS);
        Bausteine.schalter(z, "snap_koord", px + pb - 30, py + 24, SnapKamera.koordinaten, true, null);
        z.klickbar(px, py + 20, pb, 20, () -> SnapKamera.koordinaten = !SnapKamera.koordinaten);
    }

    // ================================================================== Karte

    private void karte(Zeichner z) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF101114);
        LocalPlayer p = Minecraft.getInstance().player;
        int x = z.x;
        int b = z.b;
        int y = z.y + 14;
        if (p == null) {
            return;
        }
        BILD.setSchritt(ZOOM[zoom]);
        BILD.aktualisieren();
        int n = Kartenbild.GROESSE;
        int kh = Math.min(b, z.h - 110);
        float zelle = Math.max(b, kh) / (float) n;
        z.schere(x, y, x + b, y + kh);
        float ox = x + b / 2f - n * zelle / 2f;
        float oy = y + kh / 2f - n * zelle / 2f;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int f = BILD.farbe(r, c);
                if (f != 0) {
                    z.rund(ox + c * zelle, oy + r * zelle, zelle + 0.35f, zelle + 0.35f, 0f, f);
                }
            }
        }
        double s = BILD.schritt();
        float mx = x + b / 2f + (float) ((p.getX() - BILD.mitteX() - 0.5) / s * zelle);
        float my = y + kh / 2f + (float) ((p.getZ() - BILD.mitteZ() - 0.5) / s * zelle);
        String dim = p.level().dimension().identifier().toString();
        String welt = Relay.welt();
        List<Freund> andere = new ArrayList<>();
        int fig = 22;
        for (Freund f : Relay.freunde()) {
            Freund.Standort st = f.standort();
            if (st == null) {
                continue;
            }
            if (!st.welt().equals(welt) || !st.dim().equals(dim)) {
                andere.add(f);
                continue;
            }
            float fx = x + b / 2f + (float) ((st.x() - BILD.mitteX()) / s * zelle);
            float fy = y + kh / 2f + (float) ((st.z() - BILD.mitteZ()) / s * zelle);
            boolean draussen = fx < x + 8 || fy < y + 12 || fx > x + b - 8 || fy > y + kh - 4;
            if (draussen) {
                fx = Math.max(x + 10, Math.min(x + b - 10, fx));
                fy = Math.max(y + 12, Math.min(y + kh - 12, fy));
                Bitmoji.kopf(z, f.uuid(), f.skin(), Math.round(fx - 6), Math.round(fy - 6), 12, Farben.WEISS);
            } else {
                z.rund(fx - 6, fy - 1.5f, 12, 3, 1.5f, 0x60000000);
                Bitmoji.figur(z, f.uuid(), f.skin(), Math.round(fx - fig / 4f), Math.round(fy - fig), fig);
                int nb = z.font.width(f.name());
                z.rund(fx - nb * 0.35f - 3, fy + 2, nb * 0.7f + 6, 8, 4f, 0xD0FFFFFF);
                z.textKleinMitte(f.name(), Math.round(fx), Math.round(fy + 3), 0.7f, 0xFF16191C);
            }
        }
        // ich
        z.rund(mx - 6, my - 1.5f, 12, 3, 1.5f, 0x60000000);
        Bitmoji.figur(z, p.getUUID(), Relay.ichSkin(), Math.round(mx - fig / 4f), Math.round(my - fig), fig);
        z.schereAus();
        // Zoom und Norden
        z.rund(x + 4, y + 4, 11, 11, 5.5f, 0xB0000000);
        z.textMitte("N", x + 10, y + 6, 0xFFFF6B6B);
        int zx = x + b - 34;
        z.rund(zx, y + 4, 30, 13, 6.5f, 0xB0000000);
        z.textMitte("−", zx + 8, y + 6, Farben.WEISS);
        z.textMitte("+", zx + 22, y + 6, Farben.WEISS);
        z.klickbar(zx, y + 4, 15, 13, () -> zoom = Math.min(ZOOM.length - 1, zoom + 1));
        z.klickbar(zx + 15, y + 4, 15, 13, () -> zoom = Math.max(0, zoom - 1));
        // Freigabe
        MessengerDaten d = Relay.daten();
        String freigabe = !d.standortTeilen ? "Standort: aus" : d.geist ? "Geistmodus" : "Standort: an";
        int fb = z.font.width(freigabe) + 14;
        int fc = !d.standortTeilen ? 0xD0303034 : d.geist ? 0xD08E8E93 : 0xD030D158;
        z.rund(x + (b - fb) / 2f, y + kh - 18, fb, 13, 6.5f, fc);
        z.textMitte(freigabe, x + b / 2, y + kh - 15, Farben.WEISS);
        z.klickbar(x + (b - fb) / 2, y + kh - 18, fb, 13, () -> HandyIntegration.oeffnen(new MessengerEinstellungenSeite()));
        // Liste
        int ly = karteRolle.beginnen(z, y + kh + 4);
        int lx = x + 8;
        int lb = b - 16;
        List<Freund> mitStandort = new ArrayList<>();
        for (Freund f : Relay.freunde()) {
            if (f.standort() != null) {
                mitStandort.add(f);
            }
        }
        if (mitStandort.isEmpty()) {
            ly = Bausteine.absatz(z, Relay.angemeldet() ? "Gerade teilt keiner deiner Freunde seinen Standort."
                    : "Verbinde den Messenger-Server, um Freunde auf der Karte zu sehen.", lx, ly + 2, lb, 0xFF8E8E93) + 4;
        }
        for (Freund f : mitStandort) {
            Freund.Standort st = f.standort();
            Bitmoji.kopf(z, f.uuid(), f.skin(), lx + 2, ly + 3, 16, 0xFF2C2C2E);
            z.text(z.gekuerzt(f.name(), lb - 30), lx + 26, ly + 2, Farben.WEISS);
            String info;
            if (!st.welt().equals(welt)) {
                info = "spielt woanders";
            } else if (!st.dim().equals(dim)) {
                info = Navigation.dimensionName(st.dim()) + " · X " + Math.round(st.x()) + " Z " + Math.round(st.z());
            } else {
                double dx = st.x() - p.getX();
                double dz = st.z() - p.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                info = Navigation.entfernungText(dist) + " · X " + Math.round(st.x()) + " Y " + Math.round(st.y()) + " Z " + Math.round(st.z());
            }
            z.text(z.gekuerzt(info + " · " + vor(st.zeit()), lb - 30), lx + 26, ly + 12, 0xFF8E8E93);
            karteRolle.klickbar(z, lx, ly, lb, 22, () -> HandyIntegration.oeffnen(new ChatSeite(f.name())));
            ly += 24;
        }
        karteRolle.beenden(z, ly);
    }

    // ================================================================== Eingaben

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        if (seite == 0) {
            return chatRolle.rad(delta);
        }
        if (seite == 2) {
            return karteRolle.rad(delta);
        }
        return false;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (seite == 1 && werkzeug == Werkzeug.TEXT && text.fokus()) {
            if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
                text.fokus(false);
                werkzeug = Werkzeug.KEINS;
                return true;
            }
            return text.taste(taste, mods);
        }
        return false;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return seite == 1 && werkzeug == Werkzeug.TEXT && text.fokus() && text.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return seite == 1 && werkzeug == Werkzeug.TEXT && text.fokus();
    }

    @Override
    public void fokusLoesen() {
        text.fokus(false);
    }

    /** Für Tests: Werkzeugzustand. */
    public void testSticker(String name, float x, float y) {
        SnapKamera.ELEMENTE.add(new SnapKamera.Element(SnapKamera.Art.STICKER, name, x, y));
    }

    static String klein(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
