package de.ja45.handy.erweiterung.pixelgram;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pixelgram – Instagram im Handy. Zustand der App (Feed, Kommentare, Profile) und alles, was über den Relay läuft.
 * Posts sieht jeder, der mit demselben Relay verbunden ist – nicht nur Freunde.
 */
public final class Pixelgram {
    public static final String APP_ID = "pixelgram";
    public static final String SYMBOL = "app_pixelgram";
    public static final int MAX_TEXT = 300;
    public static final int MAX_BESCHREIBUNG = 150;

    public record Kommentar(String id, String von, UUID uuid, String skin, String text, long zeit) {
    }

    public record Post(String id, String von, UUID uuid, String skin, long zeit, String text, int likes, boolean geliked,
                       int kommentare, List<Kommentar> letzte, boolean versteckt) {
        public Post mitLike(boolean an) {
            return new Post(id, von, uuid, skin, zeit, text, Math.max(0, likes + (an == geliked ? 0 : an ? 1 : -1)), an,
                    kommentare, letzte, versteckt);
        }
    }

    public record Profil(String name, UUID uuid, String skin, String beschreibung, List<String> posts, int likes) {
    }

    private static final Map<String, Post> POSTS = new HashMap<>();
    private static final List<String> FEED = new ArrayList<>();
    private static final Map<String, List<Kommentar>> KOMMENTARE = new HashMap<>();
    private static final Map<String, Profil> PROFILE = new HashMap<>();
    private static final Set<String> GEMELDET = ConcurrentHashMap.newKeySet();
    /** Angefragte Bilder → wann. Kommt nichts an, wird nach 10 Sekunden nochmal gefragt. */
    private static final Map<String, Long> ANGEFORDERT = new ConcurrentHashMap<>();
    private static boolean feedGeladen;
    private static boolean feedLaedt;
    private static boolean feedMehr;
    private static String fehler;
    private static long fehlerZeit;
    /** Gerade hochgeladener eigener Post (Id) – bis der Relay ihn bestätigt. */
    private static String postetGerade;
    private static long postetSeit;
    /** Für Tests: zuletzt gesendet. */
    static JsonObject zuletztGesendet;

    private Pixelgram() {
    }

    // ------------------------------------------------------------------ Lesen

    public static synchronized List<Post> feed() {
        List<Post> l = new ArrayList<>();
        for (String id : FEED) {
            Post p = POSTS.get(id);
            if (p != null && !p.versteckt() && !GEMELDET.contains(id)) {
                l.add(p);
            }
        }
        return l;
    }

    public static synchronized Post post(String id) {
        return POSTS.get(id);
    }

    public static synchronized List<Kommentar> kommentare(String id) {
        return KOMMENTARE.get(id);
    }

    public static synchronized Profil profil(String name) {
        return name == null ? null : PROFILE.get(name.toLowerCase(Locale.ROOT));
    }

    public static synchronized boolean feedGeladen() {
        return feedGeladen;
    }

    public static synchronized boolean feedLaedt() {
        return feedLaedt;
    }

    public static synchronized boolean feedMehr() {
        return feedMehr;
    }

    /** Letzte Fehlermeldung des Relays (für ein paar Sekunden), sonst null. */
    public static synchronized String fehler() {
        return fehler != null && System.currentTimeMillis() - fehlerZeit < 6000 ? fehler : null;
    }

    /** Läuft gerade ein Upload? */
    public static synchronized boolean postetGerade() {
        if (postetGerade != null && System.currentTimeMillis() - postetSeit > 60_000) {
            postetGerade = null; // Relay hat nie geantwortet
        }
        return postetGerade != null;
    }

    /** Kann der verbundene Relay Pixelgram? */
    public static boolean verfuegbar() {
        return Relay.angemeldet() && Relay.serverPixelgram();
    }

    public static boolean eigener(Post p) {
        return p != null && Relay.ich() != null && p.von().equalsIgnoreCase(Relay.ich());
    }

    // ------------------------------------------------------------------ Bilder

    private static Path bildOrdner() {
        Path o = Relay.ordner();
        return o == null ? null : o.resolve("pixelgram");
    }

    private static Path bildPfad(String id) {
        Path o = bildOrdner();
        return o == null ? null : o.resolve(id.replaceAll("[^A-Za-z0-9_-]", "") + ".png");
    }

    /** Bild eines Posts – lädt es beim ersten Mal vom Relay; bis dahin null. */
    public static Path bild(String id) {
        Path p = bildPfad(id);
        if (p == null) {
            return null;
        }
        if (Files.exists(p)) {
            return p;
        }
        long jetzt = System.currentTimeMillis();
        if (jetzt - ANGEFORDERT.getOrDefault(id, 0L) > 10_000) {
            ANGEFORDERT.put(id, jetzt);
            JsonObject o = obj("pg_bild");
            o.addProperty("id", id);
            senden(o);
        }
        return null;
    }

    /** Läuft im Netzwerk-Thread. */
    public static void bildEmpfangen(String id, String base64) {
        Path p = id == null || base64 == null ? null : bildPfad(id);
        if (p == null) {
            return;
        }
        try {
            byte[] b = Base64.getDecoder().decode(base64);
            if (b.length < 8 || b[0] != (byte) 0x89 || b[1] != 'P') {
                return;
            }
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
            Files.write(tmp, b);
            Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ANGEFORDERT.remove(id); // später nochmal versuchen
        }
    }

    // ------------------------------------------------------------------ Aktionen

    /** Feed neu laden (von oben). */
    public static synchronized void feedLaden() {
        if (!verfuegbar()) {
            return;
        }
        feedLaedt = true;
        senden(obj("pg_feed"));
    }

    /** Ältere Posts nachladen. */
    public static synchronized void mehrLaden() {
        if (feedLaedt || !feedMehr || FEED.isEmpty()) {
            return;
        }
        Post letzter = POSTS.get(FEED.get(FEED.size() - 1));
        if (letzter == null) {
            return;
        }
        feedLaedt = true;
        JsonObject o = obj("pg_feed");
        o.addProperty("vor", letzter.zeit());
        senden(o);
    }

    /** Foto (PNG) mit Bildtext posten. Liefert false, wenn das Bild nicht lesbar ist. */
    public static boolean posten(Path png, String text) {
        try {
            String id = UUID.randomUUID().toString().replace("-", "");
            JsonObject o = obj("pg_post");
            o.addProperty("id", id);
            o.addProperty("bild", Base64.getEncoder().encodeToString(Files.readAllBytes(png)));
            String t = kurz(text, MAX_TEXT);
            if (t != null) {
                o.addProperty("text", t);
            }
            // eigenes Bild gleich in den Zwischenspeicher – muss nicht nochmal geladen werden
            Path ziel = bildPfad(id);
            if (ziel != null) {
                Files.createDirectories(ziel.getParent());
                Files.copy(png, ziel, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            synchronized (Pixelgram.class) {
                postetGerade = id;
                postetSeit = System.currentTimeMillis();
            }
            senden(o);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized void liken(String id, boolean an) {
        Post p = POSTS.get(id);
        if (p == null || p.geliked() == an) {
            return;
        }
        POSTS.put(id, p.mitLike(an)); // sofort zeigen, der Relay bestätigt gleich
        JsonObject o = obj("pg_like");
        o.addProperty("id", id);
        o.addProperty("an", an);
        senden(o);
    }

    public static void kommentieren(String id, String text) {
        String t = kurz(text, MAX_TEXT);
        if (t == null) {
            return;
        }
        JsonObject o = obj("pg_kommentar");
        o.addProperty("id", id);
        o.addProperty("text", t);
        senden(o);
    }

    public static void kommentareLaden(String id) {
        JsonObject o = obj("pg_kommentare");
        o.addProperty("id", id);
        senden(o);
    }

    public static void kommentarLoeschen(String id, String kid) {
        JsonObject o = obj("pg_kommentar_loeschen");
        o.addProperty("id", id);
        o.addProperty("kid", kid);
        senden(o);
    }

    public static void loeschen(String id) {
        JsonObject o = obj("pg_loeschen");
        o.addProperty("id", id);
        senden(o);
    }

    /** Melden: verschwindet für mich sofort; ab drei Meldungen für alle. */
    public static void melden(String id) {
        GEMELDET.add(id);
        JsonObject o = obj("pg_melden");
        o.addProperty("id", id);
        senden(o);
    }

    public static boolean gemeldet(String id) {
        return GEMELDET.contains(id);
    }

    public static void profilLaden(String name) {
        JsonObject o = obj("pg_profil");
        o.addProperty("name", name);
        senden(o);
    }

    public static void beschreibungSetzen(String text) {
        JsonObject o = obj("pg_profil_text");
        String t = kurz(text, MAX_BESCHREIBUNG);
        o.addProperty("text", t == null ? "" : t);
        senden(o);
    }

    // ------------------------------------------------------------------ Eingang (Spiel-Thread)

    private static final Set<String> KOMMENTAR_NEU = ConcurrentHashMap.newKeySet();

    /** Von der Einzelansicht: gibt es neue Kommentare, die noch nicht geladen sind? (setzt die Merkung zurück) */
    static boolean kommentareVeraltet(String id) {
        return KOMMENTAR_NEU.remove(id);
    }

    /** Neu angemeldet (auch nach einem Verbindungsabbruch): Feed beim nächsten Öffnen frisch holen. */
    public static synchronized void verbunden() {
        feedGeladen = false;
        feedLaedt = false;
        ANGEFORDERT.clear();
    }

    public static void verarbeiten(String t, JsonObject o) {
        switch (t) {
            case "pg_feed" -> feedEmpfangen(o);
            case "pg_post" -> {
                Post p = post(o.getAsJsonObject("post"));
                synchronized (Pixelgram.class) {
                    boolean neu = !POSTS.containsKey(p.id());
                    POSTS.put(p.id(), p);
                    List<Kommentar> da = KOMMENTARE.get(p.id());
                    if (da != null && da.size() != p.kommentare()) {
                        KOMMENTAR_NEU.add(p.id()); // jemand anderes hat kommentiert: offene Ansicht nachladen
                    }
                    if (neu && feedGeladen && !FEED.contains(p.id())) {
                        FEED.add(0, p.id());
                    }
                    if (p.id().equals(postetGerade)) {
                        postetGerade = null;
                    }
                    for (Profil pr : PROFILE.values()) {
                        if (pr.name().equalsIgnoreCase(p.von()) && !pr.posts().contains(p.id())) {
                            List<String> ids = new ArrayList<>(pr.posts());
                            ids.add(0, p.id());
                            PROFILE.put(pr.name().toLowerCase(Locale.ROOT), new Profil(pr.name(), pr.uuid(), pr.skin(),
                                    pr.beschreibung(), Collections.unmodifiableList(ids), pr.likes()));
                        }
                    }
                }
            }
            case "pg_weg" -> {
                String id = str(o, "id");
                synchronized (Pixelgram.class) {
                    POSTS.remove(id);
                    FEED.remove(id);
                    KOMMENTARE.remove(id);
                    PROFILE.replaceAll((k, pr) -> {
                        if (!pr.posts().contains(id)) {
                            return pr;
                        }
                        List<String> ids = new ArrayList<>(pr.posts());
                        ids.remove(id);
                        return new Profil(pr.name(), pr.uuid(), pr.skin(), pr.beschreibung(), Collections.unmodifiableList(ids), pr.likes());
                    });
                }
            }
            case "pg_kommentare" -> {
                List<Kommentar> l = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("liste")) {
                    l.add(kommentar(e.getAsJsonObject()));
                }
                synchronized (Pixelgram.class) {
                    KOMMENTARE.put(str(o, "id"), Collections.unmodifiableList(l));
                }
            }
            case "pg_profil" -> {
                List<String> ids = new ArrayList<>();
                synchronized (Pixelgram.class) {
                    for (JsonElement e : o.getAsJsonArray("posts")) {
                        Post p = post(e.getAsJsonObject());
                        POSTS.put(p.id(), p);
                        ids.add(p.id());
                    }
                    String name = str(o, "name");
                    PROFILE.put(name.toLowerCase(Locale.ROOT), new Profil(name, uuid(str(o, "uuid")), str(o, "skin"),
                            str(o, "beschreibung") == null ? "" : str(o, "beschreibung"), Collections.unmodifiableList(ids),
                            o.has("likes") ? o.get("likes").getAsInt() : 0));
                }
            }
            case "pg_mitteilung" -> {
                String id = str(o, "post");
                String von = str(o, "von");
                String text = "like".equals(str(o, "art")) ? "gefällt dein Beitrag. ♥" : "hat kommentiert: " + str(o, "text");
                Mitteilungen.hinzufuegen("Pixelgram", SYMBOL, von, text, () -> HandyIntegration.oeffnen(new PostSeite(id)));
            }
            case "pg_fehler" -> {
                synchronized (Pixelgram.class) {
                    fehler = str(o, "text");
                    fehlerZeit = System.currentTimeMillis();
                    postetGerade = null;
                    feedLaedt = false;
                }
            }
            default -> {
                // unbekannt – neuere Relay-Version
            }
        }
    }

    private static void feedEmpfangen(JsonObject o) {
        List<Post> l = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("liste")) {
            l.add(post(e.getAsJsonObject()));
        }
        synchronized (Pixelgram.class) {
            if (!o.has("vor")) {
                FEED.clear();
            }
            for (Post p : l) {
                POSTS.put(p.id(), p);
                if (!FEED.contains(p.id())) {
                    FEED.add(p.id());
                }
            }
            feedMehr = o.has("mehr") && o.get("mehr").getAsBoolean();
            feedGeladen = true;
            feedLaedt = false;
        }
    }

    static Post post(JsonObject o) {
        List<Kommentar> letzte = new ArrayList<>();
        if (o.has("letzte")) {
            for (JsonElement e : o.getAsJsonArray("letzte")) {
                letzte.add(kommentar(e.getAsJsonObject()));
            }
        }
        return new Post(str(o, "id"), str(o, "von"), uuid(str(o, "uuid")), str(o, "skin"), o.get("zeit").getAsLong(), str(o, "text"),
                o.has("likes") ? o.get("likes").getAsInt() : 0, o.has("geliked") && o.get("geliked").getAsBoolean(),
                o.has("kommentare") ? o.get("kommentare").getAsInt() : 0, Collections.unmodifiableList(letzte),
                o.has("versteckt") && o.get("versteckt").getAsBoolean());
    }

    static Kommentar kommentar(JsonObject o) {
        return new Kommentar(str(o, "id"), str(o, "von"), uuid(str(o, "uuid")), str(o, "skin"), str(o, "text"),
                o.has("zeit") ? o.get("zeit").getAsLong() : 0);
    }

    private static UUID uuid(String s) {
        try {
            return s == null ? new UUID(0, 0) : UUID.fromString(s);
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }

    // ------------------------------------------------------------------ Hilfen

    private static void senden(JsonObject o) {
        zuletztGesendet = o;
        Relay.pixelgramSenden(o);
    }

    static JsonObject obj(String t) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t);
        return o;
    }

    static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    static String kurz(String text, int max) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > max ? t.substring(0, max) : t;
    }

    /** Für Tests: alles vergessen. */
    static synchronized void leeren() {
        POSTS.clear();
        FEED.clear();
        KOMMENTARE.clear();
        PROFILE.clear();
        GEMELDET.clear();
        feedGeladen = false;
        feedLaedt = false;
        feedMehr = false;
        fehler = null;
        postetGerade = null;
    }
}
