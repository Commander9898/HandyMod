package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.KleineSchrift;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Pfeil;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

/** Server-Info: Adresse, Ping, Spieler, TPS (mit Verlauf) und wie lange du online bist. */
public final class ServerInfoSeite implements Seite {
    private static final int GRUEN = 0xFF30D158;
    private static final int GELB = 0xFFFFD60A;
    private static final int ROT = 0xFFFF453A;
    private static final int ORT_FARBE = 0xFFD1D1D6;
    private static final float ORT_SKALA = 0.8f;
    private static final int PFEIL = 10;
    private static final int PFEIL_ABSTAND = 4;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe suche = new Eingabe(16, "Spieler suchen");
    private boolean listeOffen;
    /** Entfernung unter den Koordinaten statt daneben; bleibt so, bis die Liste zugeht. */
    private boolean untereinander;
    /** Einträge der offenen Liste, einmal je Spieltick neu: Auf vollen Servern wäre es in jedem Bild zu viel. */
    private List<Zeile> zeilen = List.of();
    private long zeilenVon;
    private String zeilenSuche = "";

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Server-Info");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        Minecraft mc = Minecraft.getInstance();
        int y = rolle.beginnen(z, y0);
        // Kopf
        Bausteine.karte(z, x, y, b, 30);
        String name;
        String unter;
        if (mc.getSingleplayerServer() != null) {
            name = mc.getSingleplayerServer().getWorldData().getLevelName();
            unter = "Einzelspieler";
        } else if (mc.getCurrentServer() != null) {
            name = mc.getCurrentServer().name;
            unter = mc.getCurrentServer().ip;
        } else {
            name = "Nicht verbunden";
            unter = "";
        }
        z.text(z.gekuerzt(name, b - 16), x + 8, y + 5, Farben.TEXT);
        z.text(z.gekuerzt(unter, b - 16), x + 8, y + 17, Farben.TEXT_GRAU);
        y += 34;
        // Kacheln
        int w = (b - 4) / 2;
        double tps = ServerInfo.tps();
        int tpsFarbe = tps < 0 ? Farben.TEXT_GRAU : tps >= 18 ? GRUEN : tps >= 12 ? GELB : ROT;
        kachel(z, x, y, w, "TPS", tps < 0 ? "misst …" : String.format(java.util.Locale.GERMAN, "%.1f", tps), tpsFarbe);
        int ping = ServerInfo.ping();
        int pingFarbe = ping < 0 ? Farben.TEXT_GRAU : ping < 80 ? GRUEN : ping < 200 ? GELB : ROT;
        kachel(z, x + w + 4, y, w, "Ping", ping < 0 ? "–" : ping + " ms", pingFarbe);
        y += 40;
        kachel(z, x, y, w, "Spieler", String.valueOf(ServerInfo.spieler()), Farben.TEXT);
        long s = ServerInfo.onlineSeitMs() / 1000;
        kachel(z, x + w + 4, y, w, "Online seit", s / 3600 + ":" + String.format("%02d:%02d", (s / 60) % 60, s % 60), Farben.TEXT);
        y += 40;
        y = spielerListe(z, x, y, b);
        double mspt = ServerInfo.mspt();
        if (mspt >= 0) {
            z.text(String.format(java.util.Locale.GERMAN, "%.1f ms pro Tick (gut: unter 50)", mspt), x + 2, y, Farben.TEXT_GRAU);
            y += 14;
        }
        y = diagramm(z, x, y, b, "TPS (letzte Minute)", ServerInfo.verlauf(true), 200, GRUEN);
        y = diagramm(z, x, y, b, "Ping (letzte Minute)", ServerInfo.verlauf(false), -1, Farben.BLAU);
        y = Bausteine.absatz(z, "Die TPS werden aus der Spielzeit geschätzt, die der Server etwa jede Sekunde schickt. Auf Servern, "
                + "die das verändern, kann der Wert abweichen.", x + 2, y, b - 4, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    /** Aufklappbare Liste aller Spieler auf dem Server. */
    private int spielerListe(Zeichner z, int x, int y, int b) {
        List<SpielerListe.Spieler> alle = SpielerListe.holen();
        int kopf = 22;
        boolean ueber = rolle.ueber(z, x, y, b, kopf);
        Bausteine.karte(z, x, y, b, kopf, ueber ? Farben.FLAECHE_HELL : Farben.FLAECHE);
        z.text("Wer ist online?", x + 8, y + 7, Farben.TEXT);
        z.textRechts(alle.size() + "  " + (listeOffen ? "▾" : "▸"), x + b - 8, y + 7, Farben.TEXT_GRAU);
        rolle.klickbar(z, x, y, b, kopf, () -> {
            listeOffen = !listeOffen;
            untereinander = false;
            if (!listeOffen) {
                suche.fokus(false);
            }
        });
        y += kopf + 4;
        if (!listeOffen) {
            return y + 4;
        }
        if (alle.size() > 8) {
            suche.zeichnen(z, x, y, b, 16);
            rolle.klickbar(z, x, y, b, 16, () -> suche.fokus(true));
            y += 20;
        }
        eintraegeHolen(alle);
        if (zeilen.isEmpty()) {
            y = Bausteine.absatz(z, alle.isEmpty() ? "Der Server schickt keine Spielerliste." : "Niemand gefunden.", x + 4, y,
                    b - 8, Farben.TEXT_GRAU);
            return y + 6;
        }
        float skala = KleineSchrift.skala(ORT_SKALA, z.nativ());
        if (!untereinander) {
            // Riesige Koordinaten oder kleine Anzeige: Dann bekommt die Entfernung überall eine eigene Zeile, damit die Liste nicht springt
            untereinander = zeilen.stream().anyMatch(r -> !r.passt(z, skala, b - 26 - 8));
        }
        int zeile = untereinander ? 42 : 29;
        Bausteine.karte(z, x, y, b, zeilen.size() * zeile);
        for (int i = 0; i < zeilen.size(); i++) {
            SpielerListe.Spieler s = zeilen.get(i).spieler;
            int zy = y + i * zeile;
            if (!rolle.sichtbar(zy, zeile)) {
                continue;
            }
            if (i > 0) {
                Bausteine.linie(z, x + 28, zy, b - 28);
            }
            Bausteine.gesicht(z, s.uuid(), s.name(), x + 6, zy + (zeile - 14) / 2, 14);
            ort(z, zeilen.get(i), x + 26, zy + 17, b - 26 - 8);
            String rechts = s.ping() < 0 ? "" : s.ping() + " ms";
            int rb = z.font.width(rechts);
            String unter = s.ich() ? "Du" : s.modus();
            String name = z.gekuerzt(s.name(), b - 34 - rb - (unter.isEmpty() ? 0 : z.font.width(unter) + 6));
            z.text(name, x + 26, zy + 5, s.modus().equals("Zuschauer") ? Farben.TEXT_GRAU : Farben.TEXT);
            if (!unter.isEmpty()) {
                z.text(unter, x + 26 + z.font.width(name) + 5, zy + 5, s.ich() ? Farben.BLAU : Farben.TEXT_GRAU);
            }
            int pf = s.ping() < 0 ? Farben.TEXT_GRAU : s.ping() < 80 ? GRUEN : s.ping() < 200 ? GELB : ROT;
            z.textRechts(rechts, x + b - 8, zy + 5, pf);
        }
        y += zeilen.size() * zeile + 4;
        y = erklaerung(z, zeilen, x, y, b);
        if (!suche.text().isBlank()) {
            z.text(zeilen.size() + " von " + alle.size(), x + 4, y, Farben.TEXT_GRAU);
            y += 12;
        }
        return y + 4;
    }

    private void eintraegeHolen(List<SpielerListe.Spieler> alle) {
        long jetzt = System.currentTimeMillis();
        if (Math.abs(jetzt - zeilenVon) < 50 && zeilenSuche.equals(suche.text())) {
            return;
        }
        zeilenVon = jetzt;
        zeilenSuche = suche.text();
        SpielerOrte orte = SpielerOrte.jetzt();
        String dim = SpielerOrte.dimension(Minecraft.getInstance());
        Player ich = Minecraft.getInstance().player;
        List<Zeile> neu = new ArrayList<>();
        for (SpielerListe.Spieler s : SpielerListe.sortiert(alle, suche.text())) {
            SpielerOrt o = orte.von(s);
            SpielerOrt.Peilung p = s.ich() || ich == null ? null : o.von(ich.getX(), ich.getZ(), dim);
            neu.add(new Zeile(s, o, o.text(dim), p, p == null ? "" : p.text(o.art() == SpielerOrt.Art.UNGEFAEHR)));
        }
        zeilen = neu;
    }

    /** Ein Eintrag mit fertigen Texten. {@code peilung} ist null, wenn es keine Entfernung und keine Richtung gibt. */
    private record Zeile(SpielerListe.Spieler spieler, SpielerOrt ort, String wo, SpielerOrt.Peilung peilung, String weg) {
        float rechtsBreite(Zeichner z, float skala) {
            return peilung == null ? 0 : z.font.width(weg) * skala + (peilung.beiDir() ? 0 : PFEIL + PFEIL_ABSTAND);
        }

        boolean passt(Zeichner z, float skala, int breite) {
            return z.font.width(wo) * skala + (peilung == null ? 0 : rechtsBreite(z, skala) + 5) <= breite;
        }
    }

    /** Koordinaten links, Entfernung und Richtung rechts oder darunter. */
    private void ort(Zeichner z, Zeile r, int x, int y, int b) {
        boolean bekannt = r.ort.art() == SpielerOrt.Art.GENAU || r.ort.art() == SpielerOrt.Art.UNGEFAEHR;
        float s = KleineSchrift.skala(ORT_SKALA, z.nativ());
        Bausteine.textPassend(z, r.wo, x, y, b, ORT_SKALA, 0.5f, bekannt ? ORT_FARBE : Farben.TEXT_GRAU);
        if (r.peilung == null) {
            return;
        }
        float w = r.rechtsBreite(z, s);
        int py = untereinander ? y + 12 : y;
        float px = untereinander ? x : x + b - w;
        Player ich = Minecraft.getInstance().player;
        if (!r.peilung.beiDir() && ich != null) {
            Pfeil.spitz(z, px + PFEIL / 2f, py + 3.5f * s, PFEIL, Navigation.wrap(r.peilung.yaw() - ich.getYRot()), Farben.BLAU);
            px += PFEIL + PFEIL_ABSTAND;
        }
        Bausteine.textSkaliert(z, r.weg, Math.round(px), py, ORT_SKALA, Farben.TEXT_GRAU);
    }

    /** Warum nicht überall genaue Zahlen stehen. Nur, was in der Liste gerade vorkommt. */
    private static int erklaerung(Zeichner z, List<Zeile> zeilen, int x, int y, int b) {
        StringBuilder s = new StringBuilder();
        if (zeilen.stream().anyMatch(r -> r.ort.art() == SpielerOrt.Art.UNGEFAEHR)) {
            s.append("≈ heißt: auf etwa 16 Blöcke genau. ");
        }
        if (zeilen.stream().anyMatch(r -> r.ort.art() == SpielerOrt.Art.RICHTUNG || r.ort.art() == SpielerOrt.Art.UNBEKANNT)) {
            s.append("Genaue Koordinaten schickt der Server nur von Spielern in deiner Nähe.");
        }
        return s.isEmpty() ? y : Bausteine.absatz(z, s.toString().strip(), x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
    }

    /** Für Tests. */
    public void listeOeffnen(boolean offen) {
        listeOffen = offen;
    }

    public boolean listeOffen() {
        return listeOffen;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (!suche.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE || taste == GLFW.GLFW_KEY_ENTER) {
            suche.fokus(false);
            return true;
        }
        return suche.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return suche.fokus() && suche.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return suche.fokus();
    }

    @Override
    public void fokusLoesen() {
        suche.fokus(false);
    }

    private static void kachel(Zeichner z, int x, int y, int w, String titel, String wert, int farbe) {
        Bausteine.karte(z, x, y, w, 36);
        z.text(titel, x + 6, y + 5, Farben.TEXT_GRAU);
        Bausteine.textSkaliert(z, wert, x + 6, y + 17, 1.4f, farbe);
    }

    private static int diagramm(Zeichner z, int x, int y, int b, String titel, int[] werte, int max, int farbe) {
        Bausteine.karte(z, x, y, b, 54);
        z.text(titel, x + 6, y + 4, Farben.TEXT_GRAU);
        int m = max;
        if (m < 0) {
            m = 50;
            for (int v : werte) {
                m = Math.max(m, v);
            }
        }
        int gx = x + 6;
        int gy = y + 16;
        int gb = b - 12;
        int gh = 32;
        float sw = gb / (float) werte.length;
        for (int i = 0; i < werte.length; i++) {
            if (werte[i] < 0) {
                continue;
            }
            float h = Math.max(1, gh * Math.min(1f, werte[i] / (float) m));
            z.rund(gx + i * sw, gy + gh - h, Math.max(1, sw - 0.5f), h, 0f, farbe);
        }
        return y + 58;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
