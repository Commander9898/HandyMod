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
    }

    static final int MAX_WARTESCHLANGE = 300;
    static final long STORY_DAUER = 24L * 3600 * 1000;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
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
                }
            } catch (Exception e) {
                Files.copy(datei, ordner.resolve("relay.json.kaputt"), StandardCopyOption.REPLACE_EXISTING);
                System.err.println("[Relay] relay.json war kaputt und wurde gesichert: " + e);
            }
        }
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
    }

    synchronized void speichern() {
        try {
            Path tmp = datei.resolveSibling("relay.json.tmp");
            Files.writeString(tmp, GSON.toJson(d), StandardCharsets.UTF_8);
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

    /** Merkt eine Nachricht für später; liefert false, wenn die Warteschlange voll ist. */
    boolean einreihen(String an, JsonObject nachricht) {
        List<JsonObject> l = d.warteschlange.computeIfAbsent(an, k -> new ArrayList<>());
        if (l.size() >= MAX_WARTESCHLANGE) {
            return false;
        }
        l.add(nachricht);
        return true;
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
