package de.ja45.handy.erweiterung.familylink.ui;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.lwjgl.glfw.GLFW;

/**
 * Code eingeben. Mit dem Tippen auf "Beitreten" stimmt der Spieler ausdrücklich zu, dass die
 * andere Person seine Berechtigungen einstellen darf. Danach ist keine zweite Bestätigung nötig.
 */
public final class BeitretenSeite implements Seite {
    private final Eingabe name = new Eingabe(16, "Spielername");
    private final Eingabe code = new Eingabe(9, "XXXX-XXXX");
    private final Rollbereich scroll = new Rollbereich();
    private String fehler;
    private String gestartetFuer;
    private long gestartetUm;

    public BeitretenSeite() {
        name.fokus(true);
    }

    /** Öffnet die Seite mit vorausgefüllten Feldern (z. B. aus einem Chat-Link). Beitreten muss man selbst tippen. */
    public BeitretenSeite vorbelegen(String spieler, String einladungscode) {
        if (spieler != null) {
            name.setzen(spieler);
        }
        if (einladungscode != null) {
            code.setzen(einladungscode.toUpperCase());
        }
        name.fokus(false);
        code.fokus(false);
        return this;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        FamilyLinkDienst d = FamilyLink.dienst();
        int oben = Bausteine.seite(z, "Code eingeben");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = scroll.beginnen(z, oben);

        // Erfolg?
        if (gestartetFuer != null) {
            Optional<Verbindung> v = d.finden(gestartetFuer, Rolle.MITGLIED);
            if (v.isPresent() && v.get().seit >= gestartetUm && !v.get().beendet) {
                erfolg(z, v.get(), x, y, b);
                scroll.beenden(z, y + 120);
                return;
            }
        }

        y = Bausteine.absatz(z, "Gib den Namen der Person ein, die dir den Code gegeben hat, und den Code.",
                x + 4, y + 2, b - 8, Farben.TEXT_GRAU) + 6;

        y = Bausteine.abschnitt(z, "Spieler", y);
        name.zeichnen(z, x, y, b, 18);
        scroll.klickbar(z, x, y, b, 18, () -> {
            name.fokus(true);
            code.fokus(false);
        });
        y += 22;

        // Online-Spieler als Vorschläge
        List<String> vorschlaege = vorschlaege(name.text());
        int px = x;
        for (String s : vorschlaege) {
            int w = Bausteine.pillenBreite(z, s);
            if (px + w > x + b) {
                break;
            }
            Bausteine.pille(z, px, y, s, Farben.FLAECHE, Farben.TEXT, null);
            scroll.klickbar(z, px, y, w, 14, () -> {
                name.setzen(s);
                name.fokus(false);
                code.fokus(true);
            });
            px += w + 4;
        }
        if (!vorschlaege.isEmpty()) {
            y += 18;
        }

        y = Bausteine.abschnitt(z, "Code", y + 2);
        code.zeichnen(z, x, y, b, 18);
        scroll.klickbar(z, x, y, b, 18, () -> {
            code.fokus(true);
            name.fokus(false);
        });
        y += 24;

        // Zustimmung, klar formuliert
        int hh = Bausteine.absatzHoehe(z, zustimmungsText(), b - 16) + 10;
        Bausteine.karte(z, x, y, b, hh, Farben.mitAlpha(Farben.BLAU, 0x26));
        Bausteine.absatz(z, zustimmungsText(), x + 8, y + 5, b - 16, Farben.TEXT);
        y += hh + 6;

        Optional<String> laufend = d.laufenderBeitritt();
        if (laufend.isPresent()) {
            Bausteine.karte(z, x, y, b, 18);
            Bausteine.laden(z, x + 10, y + 9, Farben.BLAU);
            z.text(z.gekuerzt("Warte auf " + laufend.get() + " …", b - 30), x + 20, y + 5, Farben.TEXT_GRAU);
            y += 22;
            Bausteine.pille(z, x, y, "Abbrechen", Farben.FLAECHE_HELL, Farben.ROT, null);
            scroll.klickbar(z, x, y, Bausteine.pillenBreite(z, "Abbrechen"), 14, d::beitrittAbbrechen);
            y += 20;
        } else {
            boolean bereit = !name.text().isBlank() && code.text().replace("-", "").trim().length() >= 8;
            Bausteine.karte(z, x, y, b, 18, bereit ? Farben.BLAU : Farben.FLAECHE_HELL);
            z.textMitte("Beitreten", x + b / 2, y + 5, bereit ? Farben.WEISS : Farben.TEXT_GRAU);
            if (bereit) {
                scroll.klickbar(z, x, y, b, 18, this::absenden);
            }
            y += 24;
        }

        if (fehler != null) {
            y = Bausteine.absatz(z, fehler, x + 4, y, b - 8, Farben.ROT) + 4;
        }
        scroll.beenden(z, y);
    }

    private String zustimmungsText() {
        String wer = name.text().isBlank() ? "diese Person" : name.text().trim();
        return "Mit „Beitreten“ erlaubst du " + wer + ", einzustellen, was du im Spiel tun darfst. "
                + "Du siehst das immer in Family Link und kannst es jederzeit pausieren oder beenden.";
    }

    private void erfolg(Zeichner z, Verbindung v, int x, int y, int b) {
        Bausteine.symbolKreis(z, z.x + z.b / 2 - 14, y + 10, 28, Farben.GRUEN, "✓");
        z.textMitte("Verbunden!", z.x + z.b / 2, y + 46, Farben.TEXT);
        Bausteine.absatz(z, v.name + " erscheint jetzt in deiner Family-Link-App.", x + 4, y + 60, b - 8, Farben.TEXT_GRAU);
        int w = Bausteine.pillenBreite(z, "Fertig");
        Bausteine.pille(z, z.x + z.b / 2 - w / 2, y + 90, "Fertig", Farben.BLAU, Farben.WEISS, null);
        scroll.klickbar(z, z.x + z.b / 2 - w / 2, y + 90, w, 14, HandyIntegration::zurueck);
    }

    private void absenden() {
        String n = name.text().trim();
        String c = code.text().trim();
        long vorher = System.currentTimeMillis();
        fehler = FamilyLink.dienst().beitreten(n, c);
        if (fehler == null) {
            gestartetFuer = n;
            gestartetUm = vorher - 1;
            name.fokus(false);
            code.fokus(false);
        }
    }

    private static List<String> vorschlaege(String anfang) {
        List<String> r = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener c = mc.getConnection();
        if (c == null || mc.player == null) {
            return r;
        }
        String ich = mc.player.getGameProfile().name();
        String a = anfang == null ? "" : anfang.trim().toLowerCase();
        for (PlayerInfo p : c.getOnlinePlayers()) {
            String n = p.getProfile().name();
            if (n == null || n.equalsIgnoreCase(ich) || n.equalsIgnoreCase(a)) {
                continue;
            }
            if (n.toLowerCase().startsWith(a)) {
                r.add(n);
            }
            if (r.size() >= 4) {
                break;
            }
        }
        r.sort(String.CASE_INSENSITIVE_ORDER);
        return r;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_TAB) {
            boolean n = name.fokus();
            name.fokus(!n);
            code.fokus(n);
            return true;
        }
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            if (name.fokus()) {
                name.fokus(false);
                code.fokus(true);
            } else if (FamilyLink.dienst().laufenderBeitritt().isEmpty()) {
                absenden();
            }
            return true;
        }
        if (name.fokus()) {
            return name.taste(taste, mods);
        }
        if (code.fokus()) {
            return code.taste(taste, mods);
        }
        return false;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (name.fokus()) {
            if (!zeichen.matches("[A-Za-z0-9_]*")) {
                return true;
            }
            return name.zeichen(zeichen);
        }
        if (code.fokus()) {
            if (!zeichen.matches("[A-Za-z0-9 -]*")) {
                return true;
            }
            return code.zeichen(zeichen.toUpperCase());
        }
        return false;
    }

    @Override
    public boolean textAktiv() {
        return name.fokus() || code.fokus();
    }

    @Override
    public void fokusLoesen() {
        name.fokus(false);
        code.fokus(false);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }
}
