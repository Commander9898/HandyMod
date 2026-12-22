package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Snap verschicken wie bei Snapchat: Nach „Senden“ geht es sofort zurück zu den Chats, oben dreht sich ein Kreisel
 * („Wird gesendet …“), bis der Server den Snap bestätigt hat – dann kurz „Gesendet ✓“.
 */
public final class SnapVersand {
    /** So lange dreht sich der Kreisel mindestens, damit man ihn sieht. */
    static final long MIN_DREHEN = 900;
    private static final long GESENDET_ZEIGEN = 1800;

    private static long start;
    private static boolean laeuft;
    private static boolean gebaut;
    private static List<String> ids = List.of();
    private static int anzahl;
    private static boolean story;
    private static long fertigSeit;
    private static String fehler;
    private static String zuletztText = "";

    private SnapVersand() {
    }

    /**
     * Schickt ein Foto los. Mit {@code elemente} wird es vorher aus dem Rohbild fertiggestellt (und in der Galerie
     * gespeichert), sonst wird {@code bild} direkt verschickt.
     */
    public static void senden(Path bild, List<SnapKamera.Element> elemente, Set<String> an, boolean alsStory) {
        start = System.currentTimeMillis();
        laeuft = true;
        gebaut = false;
        ids = List.of();
        anzahl = an.size();
        story = alsStory;
        fertigSeit = 0;
        fehler = null;
        List<String> empfaenger = new ArrayList<>(an);
        if (elemente == null) {
            verschicken(bild, empfaenger, alsStory);
        } else {
            SnapKamera.fertigstellen(bild, elemente, p -> {
                if (p == null) {
                    fehler = "Snap konnte nicht erstellt werden";
                    gebaut = true;
                    return;
                }
                verschicken(p, empfaenger, alsStory);
            });
        }
    }

    private static void verschicken(Path p, List<String> an, boolean alsStory) {
        List<String> neu = new ArrayList<>();
        for (String n : an) {
            Relay.schreiben(n, null, p);
            var liste = Relay.chat(n).nachrichten;
            if (!liste.isEmpty() && liste.get(liste.size() - 1).vonMir && liste.get(liste.size() - 1).bild != null) {
                neu.add(liste.get(liste.size() - 1).id);
            }
        }
        if (alsStory) {
            Relay.storyPosten(p, null);
        }
        ids = neu;
        gebaut = true;
    }

    /** Nach dem Senden: aus Bearbeiten/Galerie raus – in den Chat, aus dem man kam, sonst zur Chatliste. */
    static void wegnavigieren(String ausChat, Set<String> an, boolean alsStory) {
        boolean zumChat = ausChat != null && an.size() == 1 && an.contains(ausChat) && !alsStory;
        for (int i = 0; i < 4; i++) {
            Seite s = HandyMod.anzeige() == null ? null : HandyMod.anzeige().aktuelle();
            if (s instanceof SnapEditor || s instanceof FotoSeite || s instanceof GalerieSeite) {
                HandyIntegration.zurueck();
            } else {
                break;
            }
        }
        Seite s = HandyMod.anzeige() == null ? null : HandyMod.anzeige().aktuelle();
        if (zumChat && s instanceof MessengerSeite) {
            HandyIntegration.zurueck();
            s = HandyMod.anzeige().aktuelle();
        }
        if (s instanceof MessengerSeite m) {
            m.zielVergessen();
            MessengerSeite.seite(0);
        }
    }

    /** 0 = nichts, 1 = wird gesendet, 2 = gesendet, 3 = wartet auf Verbindung, 4 = Fehler. */
    public static int zustand() {
        if (!laeuft) {
            return 0;
        }
        long jetzt = System.currentTimeMillis();
        if (fertigSeit == 0) {
            boolean fertig = gebaut && jetzt - start >= MIN_DREHEN && (fehler != null || !Relay.angemeldet() || alleBestaetigt());
            if (fertig) {
                fertigSeit = jetzt;
            }
        }
        if (fertigSeit != 0) {
            long dauer = fehler != null || !Relay.angemeldet() ? GESENDET_ZEIGEN + 1200 : GESENDET_ZEIGEN;
            if (jetzt - fertigSeit > dauer) {
                laeuft = false;
                return 0;
            }
            return fehler != null ? 4 : !alleBestaetigt() ? 3 : 2;
        }
        return 1;
    }

    private static boolean alleBestaetigt() {
        if (story && Relay.storyOffen()) {
            return false; // offline gepostet: geht erst beim nächsten Verbinden raus
        }
        for (String id : ids) {
            for (MessengerDaten.Chat c : Relay.daten().chats.values()) {
                for (MessengerDaten.Nachricht n : c.nachrichten) {
                    if (id.equals(n.id) && "wartet".equals(n.status)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Für Tests: Text des Banners. */
    public static String text() {
        return switch (zustand()) {
            case 1 -> "Wird gesendet …";
            case 2 -> "Gesendet ✓";
            case 3 -> "Wird gesendet, sobald du online bist";
            case 4 -> fehler;
            default -> "";
        };
    }

    /** Für Tests: welcher Text zuletzt zu sehen war. */
    public static String zuletzt() {
        return zuletztText;
    }

    /** Banner oben (wie Snapchat), mit drehendem Kreisel solange gesendet wird. */
    static void banner(Zeichner z, int y) {
        int zu = zustand();
        if (zu == 0) {
            return;
        }
        String t = text();
        zuletztText = t;
        if (zu == 2 || zu == 1) {
            String ziel = (anzahl > 0 ? (anzahl == 1 ? "Snap" : anzahl + " Snaps") : "") + (story ? (anzahl > 0 ? " + " : "") + "Story" : "");
            t = (zu == 1 ? ziel + " wird gesendet …" : ziel + " gesendet");
        }
        int tb = z.font.width(t);
        int pb = tb + 30;
        float px = z.x + (z.b - pb) / 2f;
        z.rund(px, y, pb, 16, 8f, 0xE8202024);
        float cx = px + 11;
        float cy = y + 8;
        if (zu == 1) {
            kreisel(z, cx, cy, 4.5f, Farben.WEISS);
        } else if (zu == 2) {
            z.kreis(cx, cy, 5.5f, MessengerSeite.ROT);
            z.textMitte("✔", Math.round(cx), Math.round(cy) - 4, Farben.WEISS);
        } else {
            z.kreis(cx, cy, 5.5f, zu == 4 ? 0xFFFF453A : 0xFF8E8E93);
            z.textMitte("!", Math.round(cx), Math.round(cy) - 4, Farben.WEISS);
        }
        z.text(t, Math.round(px) + 20, y + 4, Farben.WEISS);
    }

    /** Drehender Kreisel aus acht Punkten. */
    static void kreisel(Zeichner z, float cx, float cy, float r, int farbe) {
        int schritt = (int) ((System.currentTimeMillis() / 90) % 8);
        for (int i = 0; i < 8; i++) {
            double w = Math.PI * 2 * i / 8 - Math.PI / 2;
            int alter = (schritt - i + 8) % 8;
            int alpha = Math.max(50, 255 - alter * 28);
            z.kreis((float) (cx + Math.cos(w) * r), (float) (cy + Math.sin(w) * r), 1.1f, (alpha << 24) | (farbe & 0xFFFFFF));
        }
    }
}
