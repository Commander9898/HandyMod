package de.ja45.handy.relay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Alles, was der Relay-Server dauerhaft behält – als eine JSON-Datei plus Bilder der Storys. */
final class Speicher {
    static final class Benutzer {
        String uuid;
        String name;
        String skin;
        long zuletzt;
    }

    static final class Story {
        String id;
        String von;
        long zeit;
        String text;
        Set<String> gesehen = new LinkedHashSet<>();
    }

    static final class Gruppe {
        String id;
        String name;
        String ersteller;
        Set<String> mitglieder = new LinkedHashSet<>();
    }

    static final class Daten {
        Map<String, Gruppe> gruppen = new HashMap<>();
        Map<String, Benutzer> benutzer = new HashMap<>();
        Set<String> freunde = new HashSet<>();
        /** an-UUID → von-UUIDs */
        Map<String, Set<String>> anfragen = new HashMap<>();
        /** UUID → Namen (klein), die dieser Spieler über Family Link automatisch als Freunde will */
        Map<String, Set<String>> automatisch = new HashMap<>();
        Map<String, List<JsonObject>> warteschlange = new HashMap<>();
        List<Story> stories = new ArrayList<>();
        /** Kennung dieses Datenbestands – neu, wenn der Server ohne alte Daten startet (z. B. nach einem Neustart bei Render). */
        String instanz;
        /** Wiederherstellung: UUID → UUIDs, die dieser Spieler laut seiner Kopie als Freunde hatte (wartet auf Gegenseite). */
        Map<String, Set<String>> anspruch = new HashMap<>();
        /** Wiederhergestellte Gruppe → UUIDs, die laut der Kopie des Wiederherstellers Mitglied waren. */
        Map<String, Set<String>> gruppenErwartet = new HashMap<>();
        /** Absender-UUID → Nachrichten-Id → „zugestellt“/„geoeffnet“, solange der Absender offline ist. */
        Map<String, Map<String, String>> quittungen = new HashMap<>();
    }

    static final int MAX_WARTESCHLANGE = 300;
    /** So viele Zeichen (Bilder und Ton als Base64) dürfen pro Spieler warten – sonst läuft der kleine Server voll. */
    static final long MAX_WARTE_ZEICHEN = 30_000_000;
    static final int MAX_QUITTUNGEN = 500;
    static final long STORY_DAUER = 24L * 3600 * 1000;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson KOMPAKT = new GsonBuilder().disableHtmlEscaping().create();
    private final Path ordner;
    private final Path datei;
    private Daten d = new Daten();

    Speicher(Path ordner) throws IOException {
        this.ordner = ordner;
        this.datei = ordner.resolve("relay.json");
        Files.createDirectories(ordner.resolve("stories"));
        if (Files.exists(datei)) {
            try {
                Daten geladen = GSON.fromJson(Files.readString(datei, StandardCharsets.UTF_8), Daten.class);
                if (geladen != null) {
                    d = geladen;
                    geladenVonPlatte = true;
                }
            } catch (Exception e) {
                Files.copy(datei, ordner.resolve("relay.json.kaputt"), StandardCopyOption.REPLACE_EXISTING);
                System.err.println("[Relay] relay.json war kaputt und wurde gesichert: " + e);
            }
        }
        pruefen();
    }

    /** true, wenn beim Start schon Daten auf der Festplatte lagen (bei Render nach einem Neustart nie). */
    boolean geladenVonPlatte;

    /** Stand aus einer Sicherung übernehmen (z. B. Supabase). Liefert false, wenn sie unlesbar ist. */
    boolean uebernehmen(String json) {
        try {
            Daten geladen = GSON.fromJson(json, Daten.class);
            if (geladen == null || geladen.benutzer == null || geladen.benutzer.isEmpty()) {
                return false;
            }
            d = geladen;
            pruefen();
            // Bilder der Storys lagen nur auf der alten Festplatte
            d.stories.removeIf(s -> s == null || s.id == null || !Files.exists(storyDatei(s.id)));
            return true;
        } catch (RuntimeException e) {
            System.err.println("[Relay] Sicherung unlesbar: " + e);
            return false;
        }
    }

    private void pruefen() {
        if (d.benutzer == null) {
            d.benutzer = new HashMap<>();
        }
        if (d.freunde == null) {
            d.freunde = new HashSet<>();
        }
        if (d.anfragen == null) {
            d.anfragen = new HashMap<>();
        }
        if (d.automatisch == null) {
            d.automatisch = new HashMap<>();
        }
        if (d.warteschlange == null) {
            d.warteschlange = new HashMap<>();
        }
        if (d.stories == null) {
            d.stories = new ArrayList<>();
        }
        if (d.gruppen == null) {
            d.gruppen = new HashMap<>();
        }
        if (d.anspruch == null) {
            d.anspruch = new HashMap<>();
        }
        if (d.gruppenErwartet == null) {
            d.gruppenErwartet = new HashMap<>();
        }
        if (d.quittungen == null) {
            d.quittungen = new HashMap<>();
        }
        if (d.instanz == null || d.instanz.isBlank()) {
            d.instanz = java.util.HexFormat.of().formatHex(new java.security.SecureRandom().generateSeed(8));
        }
    }

    String instanz() {
        return d.instanz;
    }

    // ------------------------------------------------------------------ Wiederherstellung

    /**
     * Ein Spieler meldet aus seiner Kopie: „X war mein Freund“. Befreundet werden beide erst, wenn auch X das meldet
     * (beide haben früher zugestimmt). Liefert true, wenn daraus jetzt eine Freundschaft wurde.
     */
    boolean anspruchFreund(String von, String an) {
        if (von.equals(an) || befreundet(von, an)) {
            return false;
        }
        Set<String> gegen = d.anspruch.get(an);
        if (gegen != null && gegen.remove(von)) {
            if (gegen.isEmpty()) {
                d.anspruch.remove(an);
            }
            befreunden(von, an);
            return true;
        }
        Set<String> eigen = d.anspruch.computeIfAbsent(von, k -> new LinkedHashSet<>());
        if (eigen.size() < 500) {
            eigen.add(an);
        }
        return false;
    }

    Set<String> wartend(String uuid) {
        return new LinkedHashSet<>(d.anspruch.getOrDefault(uuid, Set.of()));
    }

    void anspruchWeg(String a, String b) {
        for (String[] p : new String[][] {{a, b}, {b, a}}) {
            Set<String> s = d.anspruch.get(p[0]);
            if (s != null) {
                s.remove(p[1]);
                if (s.isEmpty()) {
                    d.anspruch.remove(p[0]);
                }
            }
        }
    }

    /**
     * Gruppe aus einer Kopie wiederherstellen: fehlt sie, entsteht sie neu (mit derselben Id); sonst wird der Spieler
     * nur aufgenommen, wenn er laut der Kopie, mit der die Gruppe wiederhergestellt wurde, dazugehörte.
     * Liefert die Gruppe, wenn sich etwas geändert hat.
     */
    Gruppe anspruchGruppe(String von, String id, String name, Set<String> mitglieder) {
        Gruppe g = d.gruppen.get(id);
        if (g == null) {
            g = gruppeNeu(id, name, von, Set.of());
            Set<String> erwartet = new LinkedHashSet<>(mitglieder);
            erwartet.add(von);
            d.gruppenErwartet.put(id, erwartet);
            return g;
        }
        if (g.mitglieder.contains(von)) {
            return null;
        }
        Set<String> erwartet = d.gruppenErwartet.get(id);
        if (erwartet != null && erwartet.contains(von)) {
            g.mitglieder.add(von);
            return g;
        }
        return null;
    }

    void gruppeErwartetWeg(String id, String uuid) {
        Set<String> e = d.gruppenErwartet.get(id);
        if (e != null) {
            e.remove(uuid);
        }
    }

    /**
     * Aktueller Stand als Text. Nur aufrufen, während niemand sonst die Daten ändert (Sperre des {@link RelayServer}),
     * sonst bricht das Durchgehen der Listen mittendrin ab und nichts wird gespeichert.
     */
    String alsJson() {
        return KOMPAKT.toJson(d);
    }

    /** Wie {@link #alsJson()}, aber ohne wartende Bilder/Töne, falls das Ganze sonst zu groß für die Sicherung wäre. */
    String alsJsonHoechstens(int zeichen) {
        String alles = KOMPAKT.toJson(d);
        if (alles.length() <= zeichen) {
            return alles;
        }
        Daten k = KOMPAKT.fromJson(alles, Daten.class);
        for (List<JsonObject> l : k.warteschlange.values()) {
            l.removeIf(n -> n.has("bild") || n.has("audio"));
        }
        return KOMPAKT.toJson(k);
    }

    synchronized void schreiben(String json) {
        try {
            Path tmp = datei.resolveSibling("relay.json.tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            Files.move(tmp, datei, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            System.err.println("[Relay] Speichern fehlgeschlagen: " + e);
        }
    }

    // ------------------------------------------------------------------ Benutzer

    Benutzer anmelden(String uuid, String name, String skin) {
        Benutzer b = d.benutzer.computeIfAbsent(uuid, k -> new Benutzer());
        b.uuid = uuid;
        // Name kann sich geändert haben: alter Eintrag mit gleichem Namen aber anderer UUID wird frei
        for (Benutzer anderer : d.benutzer.values()) {
            if (anderer != b && anderer.name != null && anderer.name.equalsIgnoreCase(name)) {
                anderer.name = null;
            }
        }
        b.name = name;
        if (skin != null) {
            b.skin = skin;
        }
        b.zuletzt = System.currentTimeMillis();
        return b;
    }

    Benutzer benutzer(String uuid) {
        return d.benutzer.get(uuid);
    }

    Benutzer perName(String name) {
        if (name == null) {
            return null;
        }
        for (Benutzer b : d.benutzer.values()) {
            if (b.name != null && b.name.equalsIgnoreCase(name)) {
                return b;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ Freunde

    private static String paar(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    boolean befreundet(String a, String b) {
        return d.freunde.contains(paar(a, b));
    }

    void befreunden(String a, String b) {
        d.freunde.add(paar(a, b));
        entferneAnfrage(a, b);
        entferneAnfrage(b, a);
    }

    void entfreunden(String a, String b) {
        d.freunde.remove(paar(a, b));
        entferneAnfrage(a, b);
        entferneAnfrage(b, a);
    }

    List<String> freunde(String uuid) {
        List<String> l = new ArrayList<>();
        for (String p : d.freunde) {
            String[] t = p.split("\\|");
            if (t[0].equals(uuid)) {
                l.add(t[1]);
            } else if (t[1].equals(uuid)) {
                l.add(t[0]);
            }
        }
        return l;
    }

    void anfrage(String von, String an) {
        d.anfragen.computeIfAbsent(an, k -> new LinkedHashSet<>()).add(von);
    }

    boolean hatAnfrage(String von, String an) {
        return d.anfragen.getOrDefault(an, Set.of()).contains(von);
    }

    void entferneAnfrage(String von, String an) {
        Set<String> s = d.anfragen.get(an);
        if (s != null) {
            s.remove(von);
            if (s.isEmpty()) {
                d.anfragen.remove(an);
            }
        }
    }

    Set<String> eingehend(String uuid) {
        return new LinkedHashSet<>(d.anfragen.getOrDefault(uuid, Set.of()));
    }

    Set<String> gesendet(String uuid) {
        Set<String> l = new LinkedHashSet<>();
        d.anfragen.forEach((an, von) -> {
            if (von.contains(uuid)) {
                l.add(an);
            }
        });
        return l;
    }

    void automatisch(String uuid, Set<String> namen) {
        Set<String> klein = new HashSet<>();
        for (String n : namen) {
            klein.add(n.toLowerCase(Locale.ROOT));
        }
        d.automatisch.put(uuid, klein);
    }

    /** Beide haben sich gegenseitig über Family Link eingetragen. */
    boolean gegenseitigAutomatisch(String a, String b) {
        Benutzer ba = d.benutzer.get(a);
        Benutzer bb = d.benutzer.get(b);
        if (ba == null || bb == null || ba.name == null || bb.name == null) {
            return false;
        }
        return d.automatisch.getOrDefault(a, Set.of()).contains(bb.name.toLowerCase(Locale.ROOT))
                && d.automatisch.getOrDefault(b, Set.of()).contains(ba.name.toLowerCase(Locale.ROOT));
    }

    Set<String> automatischNamen(String uuid) {
        return d.automatisch.getOrDefault(uuid, Set.of());
    }

    // ------------------------------------------------------------------ Warteschlange

    private static long groesse(JsonObject n) {
        long g = 200;
        for (String k : new String[] {"bild", "audio", "text"}) {
            if (n.has(k) && n.get(k).isJsonPrimitive()) {
                g += n.get(k).getAsString().length();
            }
        }
        return g;
    }

    private static String feld(JsonObject n, String k) {
        return n.has(k) && n.get(k).isJsonPrimitive() ? n.get(k).getAsString() : null;
    }

    /** Merkt ein Ereignis für später; liefert false, wenn die Warteschlange voll ist. */
    boolean einreihen(String an, JsonObject nachricht) {
        List<JsonObject> l = d.warteschlange.computeIfAbsent(an, k -> new ArrayList<>());
        String t = feld(nachricht, "t");
        if ("nachricht".equals(t)) {
            String id = feld(nachricht, "id");
            for (JsonObject x : l) {
                if ("nachricht".equals(feld(x, "t")) && id != null && id.equals(feld(x, "id"))) {
                    return true; // nochmal geschickt, liegt schon da
                }
            }
        } else if ("spiel".equals(t)) {
            // Es zählt nur der neueste Stand eines Spiels
            String sid = feld(nachricht, "sid");
            l.removeIf(x -> "spiel".equals(feld(x, "t")) && sid != null && sid.equals(feld(x, "sid")));
        }
        long summe = groesse(nachricht);
        for (JsonObject x : l) {
            summe += groesse(x);
        }
        if (l.size() >= MAX_WARTESCHLANGE || summe > MAX_WARTE_ZEICHEN) {
            if (l.isEmpty()) {
                d.warteschlange.remove(an);
            }
            return false;
        }
        l.add(nachricht);
        return true;
    }

    /** Unbestätigte Ereignisse zurück an den Anfang der Warteschlange (ohne Grenze – sie waren schon einmal drin). */
    void zurueckreihen(String an, List<JsonObject> ereignisse) {
        if (!ereignisse.isEmpty()) {
            d.warteschlange.computeIfAbsent(an, k -> new ArrayList<>()).addAll(0, ereignisse);
        }
    }

    /** Wartet eine Nachricht noch beim Empfänger? Dann herausnehmen (Absender hat sie gelöscht). */
    boolean ausWarteschlange(String an, String von, String id) {
        List<JsonObject> l = d.warteschlange.get(an);
        if (l == null) {
            return false;
        }
        boolean weg = l.removeIf(x -> "nachricht".equals(feld(x, "t")) && id.equals(feld(x, "id"))
                && von.equalsIgnoreCase(String.valueOf(feld(x, "von"))));
        if (l.isEmpty()) {
            d.warteschlange.remove(an);
        }
        return weg;
    }

    /** Gab es von diesem Anrufer gerade eben schon einen verpassten Anruf? (nicht zehnmal dasselbe melden) */
    boolean geradeVerpasst(String an, String von, long seit) {
        for (JsonObject x : d.warteschlange.getOrDefault(an, List.of())) {
            if ("verpasst".equals(feld(x, "t")) && von.equalsIgnoreCase(String.valueOf(feld(x, "von"))) && x.has("zeit")
                    && x.get("zeit").getAsLong() >= seit) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ Quittungen

    /** „Zugestellt“/„Geöffnet“ für einen Absender, der gerade offline ist. */
    void quittungMerken(String absender, String id, String art) {
        Map<String, String> m = d.quittungen.computeIfAbsent(absender, k -> new java.util.LinkedHashMap<>());
        if ("geoeffnet".equals(m.get(id))) {
            return;
        }
        m.remove(id);
        m.put(id, art);
        while (m.size() > MAX_QUITTUNGEN) {
            m.remove(m.keySet().iterator().next());
        }
    }

    Map<String, String> quittungenAbholen(String absender) {
        Map<String, String> m = d.quittungen.remove(absender);
        return m == null ? Map.of() : m;
    }

    List<JsonObject> abholen(String an) {
        List<JsonObject> l = d.warteschlange.remove(an);
        return l == null ? List.of() : l;
    }

    // ------------------------------------------------------------------ Gruppen

    Gruppe gruppe(String id) {
        return id == null ? null : d.gruppen.get(id);
    }

    Gruppe gruppeNeu(String id, String name, String ersteller, Set<String> mitglieder) {
        Gruppe g = new Gruppe();
        g.id = id;
        g.name = name;
        g.ersteller = ersteller;
        g.mitglieder.add(ersteller);
        g.mitglieder.addAll(mitglieder);
        d.gruppen.put(id, g);
        return g;
    }

    void gruppeLoeschen(String id) {
        d.gruppen.remove(id);
        d.gruppenErwartet.remove(id);
    }

    List<Gruppe> gruppenVon(String uuid) {
        List<Gruppe> l = new ArrayList<>();
        for (Gruppe g : d.gruppen.values()) {
            if (g.mitglieder.contains(uuid)) {
                l.add(g);
            }
        }
        return l;
    }

    // ------------------------------------------------------------------ Storys

    Story storyNeu(String von, String id, String text, String bildBase64) throws IOException {
        Story s = new Story();
        s.id = id;
        s.von = von;
        s.zeit = System.currentTimeMillis();
        s.text = text;
        Files.writeString(storyDatei(id), bildBase64, StandardCharsets.US_ASCII);
        d.stories.add(s);
        return s;
    }

    private Path storyDatei(String id) {
        return ordner.resolve("stories").resolve(id.replaceAll("[^A-Za-z0-9_-]", "") + ".b64");
    }

    String storyBild(String id) throws IOException {
        Path p = storyDatei(id);
        return Files.exists(p) ? Files.readString(p, StandardCharsets.US_ASCII) : null;
    }

    Story story(String id) {
        for (Story s : d.stories) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    List<Story> stories() {
        return d.stories;
    }

    void storyLoeschen(Story s) {
        d.stories.remove(s);
        try {
            Files.deleteIfExists(storyDatei(s.id));
        } catch (IOException ignored) {
            // egal
        }
    }

    /** Storys älter als 24 Stunden entfernen; liefert true, wenn etwas gelöscht wurde. */
    boolean aufraeumen(long jetzt) {
        boolean geaendert = false;
        for (Story s : new ArrayList<>(d.stories)) {
            if (jetzt - s.zeit > STORY_DAUER) {
                storyLoeschen(s);
                geaendert = true;
            }
        }
        return geaendert;
    }
}
