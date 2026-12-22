package de.ja45.handy.relay;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * Pixelgram – Instagram im Handy: Posts, die jeder auf diesem Relay sieht, mit Likes, Kommentaren und Profilen.
 * Hält alles im Arbeitsspeicher; jede Änderung geht zuerst ins {@link PixelgramLager} und erst danach an die Handys.
 */
final class Pixelgram {
    interface Ausgang {
        void an(String uuid, JsonObject o);

        Iterable<String> online();
    }

    static final int MAX_TEXT = 300;
    static final int MAX_BESCHREIBUNG = 150;
    static final int MAX_PRO_TAG = 30;
    static final int SEITE = 20;
    static final int AUSBLENDEN_AB = 3;
    private static final long TAG = 24L * 3600 * 1000;
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{8,64}");
    private static final SecureRandom ZUFALL = new SecureRandom();

    private final PixelgramLager lager;
    private final Ausgang aus;
    private final int maxBild;
    private final Set<String> admins;
    private final LongSupplier uhr;

    private volatile boolean bereit;
    private final Map<String, PixelgramLager.Post> posts = new LinkedHashMap<>();
    private final Map<String, Set<String>> likes = new HashMap<>();
    private final Map<String, List<PixelgramLager.Kommentar>> kommentare = new HashMap<>();
    private final Map<String, PixelgramLager.Profil> profile = new HashMap<>();
    private final Map<String, Set<String>> meldungen = new HashMap<>();
    /** Skins aus der Anmeldung (auch solange noch nichts geladen ist). */
    private final Map<String, String> skins = new HashMap<>();
    /** Likes, über die der Besitzer schon eine Mitteilung bekam („post|uuid“, seit dem Serverstart). */
    private final Set<String> gemeldeteLikes = new java.util.HashSet<>();
    private final Map<String, byte[]> bildCache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> e) {
            return size() > 40;
        }
    };

    Pixelgram(PixelgramLager lager, Ausgang aus, int maxBild, Set<String> adminNamenKlein, LongSupplier uhr) {
        this.lager = lager;
        this.aus = aus;
        this.maxBild = maxBild;
        this.admins = adminNamenKlein;
        this.uhr = uhr;
    }

    String art() {
        return lager.art();
    }

    boolean bereit() {
        return bereit;
    }

    /** Lädt alles aus dem Lager. Wirft, wenn das Lager (noch) nicht erreichbar ist – dann später nochmal. */
    void laden() throws IOException {
        PixelgramLager.Stand s = lager.laden().pruefen();
        synchronized (this) {
            posts.clear();
            likes.clear();
            kommentare.clear();
            profile.clear();
            meldungen.clear();
            s.posts.sort(Comparator.comparingLong(p -> p.zeit));
            for (PixelgramLager.Post p : s.posts) {
                posts.put(p.id, p);
            }
            s.likes.forEach((k, v) -> {
                if (posts.containsKey(k)) {
                    likes.put(k, new LinkedHashSet<>(v));
                }
            });
            s.meldungen.forEach((k, v) -> {
                if (posts.containsKey(k)) {
                    meldungen.put(k, new LinkedHashSet<>(v));
                }
            });
            s.kommentare.sort(Comparator.comparingLong(k -> k.zeit));
            for (PixelgramLager.Kommentar k : s.kommentare) {
                if (posts.containsKey(k.post)) {
                    kommentare.computeIfAbsent(k.post, x -> new ArrayList<>()).add(k);
                }
            }
            for (PixelgramLager.Profil p : s.profile) {
                profile.put(p.uuid, p);
            }
            bereit = true;
        }
    }

    /** Beim Login: Name und Skin im Profil aktuell halten. */
    void anmelden(String uuid, String name, String skin) {
        synchronized (this) {
            if (skin != null) {
                skins.put(uuid, skin);
            }
        }
        if (bereit) {
            try {
                profilSicher(uuid, name);
            } catch (IOException e) {
                System.err.println("[Relay] Pixelgram-Profil von " + name + " nicht gespeichert: " + e.getMessage());
            }
        }
    }

    /** Legt das Profil an bzw. aktualisiert Name/Skin, falls sie sich geändert haben. */
    private synchronized PixelgramLager.Profil profilSicher(String uuid, String name) throws IOException {
        PixelgramLager.Profil alt = profile.get(uuid);
        String skin = skins.getOrDefault(uuid, alt == null ? null : alt.skin);
        if (alt != null && alt.name.equals(name) && java.util.Objects.equals(alt.skin, skin)) {
            return alt;
        }
        PixelgramLager.Profil p = new PixelgramLager.Profil();
        p.uuid = uuid;
        p.name = name;
        p.skin = skin;
        p.beschreibung = alt == null ? "" : alt.beschreibung;
        lager.profil(p);
        profile.put(uuid, p);
        return p;
    }

    // ------------------------------------------------------------------ Eingang

    void verarbeiten(String uuid, String name, JsonObject o) {
        String t = str(o, "t");
        if (t == null) {
            return;
        }
        if (!bereit) {
            fehler(uuid, "Pixelgram lädt noch – versuch es gleich nochmal.");
            return;
        }
        try {
            switch (t) {
                case "pg_feed" -> feed(uuid, o.has("vor") && !o.get("vor").isJsonNull() ? o.get("vor").getAsLong() : null);
                case "pg_post" -> post(uuid, name, str(o, "id"), str(o, "bild"), str(o, "text"));
                case "pg_bild" -> bild(uuid, str(o, "id"));
                case "pg_loeschen" -> loeschen(uuid, name, str(o, "id"));
                case "pg_like" -> like(uuid, name, str(o, "id"), !o.has("an") || o.get("an").getAsBoolean());
                case "pg_kommentar" -> kommentar(uuid, name, str(o, "id"), str(o, "text"));
                case "pg_kommentare" -> kommentareSchicken(uuid, str(o, "id"));
                case "pg_kommentar_loeschen" -> kommentarLoeschen(uuid, name, str(o, "id"), str(o, "kid"));
                case "pg_profil" -> profilSchicken(uuid, name, str(o, "name"));
                case "pg_profil_text" -> profilText(uuid, name, str(o, "text"));
                case "pg_melden" -> melden(uuid, str(o, "id"));
                default -> fehler(uuid, "Unbekannt: " + t);
            }
        } catch (IOException e) {
            System.err.println("[Relay] Pixelgram-Speicher: " + e.getMessage());
            fehler(uuid, "Pixelgram: Speichern hat nicht geklappt – versuch es gleich nochmal.");
        }
    }

    private void feed(String uuid, Long vor) {
        JsonArray l = new JsonArray();
        boolean mehr = false;
        synchronized (this) {
            List<PixelgramLager.Post> sichtbar = new ArrayList<>();
            for (PixelgramLager.Post p : posts.values()) {
                if (!versteckt(p.id) && !meldungen.getOrDefault(p.id, Set.of()).contains(uuid) && (vor == null || p.zeit < vor)) {
                    sichtbar.add(p);
                }
            }
            sichtbar.sort(Comparator.comparingLong((PixelgramLager.Post p) -> p.zeit).reversed());
            for (int i = 0; i < sichtbar.size(); i++) {
                if (i == SEITE) {
                    mehr = true;
                    break;
                }
                l.add(info(sichtbar.get(i), uuid));
            }
        }
        JsonObject a = obj("pg_feed");
        if (vor != null) {
            a.addProperty("vor", vor);
        }
        a.add("liste", l);
        a.addProperty("mehr", mehr);
        aus.an(uuid, a);
    }

    private void post(String uuid, String name, String id, String bild, String text) throws IOException {
        if (id == null || !ID.matcher(id).matches() || bild == null || bild.length() > maxBild) {
            fehler(uuid, "Post ungültig.");
            return;
        }
        byte[] png;
        try {
            png = Base64.getDecoder().decode(bild);
        } catch (IllegalArgumentException e) {
            fehler(uuid, "Post ungültig.");
            return;
        }
        if (png.length < 8 || png[0] != (byte) 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') {
            fehler(uuid, "Nur PNG-Bilder.");
            return;
        }
        PixelgramLager.Post p = new PixelgramLager.Post();
        synchronized (this) {
            if (posts.containsKey(id)) {
                return;
            }
            long jetzt = uhr.getAsLong();
            long heute = posts.values().stream().filter(x -> x.uuid.equals(uuid) && jetzt - x.zeit < TAG).count();
            if (heute >= MAX_PRO_TAG) {
                fehler(uuid, "Höchstens " + MAX_PRO_TAG + " Posts pro Tag.");
                return;
            }
            profilSicher(uuid, name);
            p.id = id;
            p.uuid = uuid;
            p.name = name;
            p.zeit = jetzt;
            p.text = kurz(text, MAX_TEXT);
            lager.post(p, png);
            posts.put(id, p);
            bildCache.put(id, png);
        }
        anAlle(p);
    }

    private void bild(String uuid, String id) throws IOException {
        byte[] b;
        synchronized (this) {
            PixelgramLager.Post p = id == null ? null : posts.get(id);
            if (p == null || (versteckt(id) && !p.uuid.equals(uuid))) {
                return;
            }
            b = bildCache.get(id);
        }
        if (b == null) {
            b = lager.bild(id); // außerhalb der Sperre – kann dauern
            if (b == null) {
                return;
            }
            synchronized (this) {
                bildCache.put(id, b);
            }
        }
        JsonObject a = obj("pg_bild");
        a.addProperty("id", id);
        a.addProperty("bild", Base64.getEncoder().encodeToString(b));
        aus.an(uuid, a);
    }

    private boolean admin(String name) {
        return name != null && admins.contains(name.toLowerCase(Locale.ROOT));
    }

    private void loeschen(String uuid, String name, String id) throws IOException {
        synchronized (this) {
            PixelgramLager.Post p = id == null ? null : posts.get(id);
            if (p == null || !(p.uuid.equals(uuid) || admin(name))) {
                return;
            }
            lager.postWeg(id);
            posts.remove(id);
            likes.remove(id);
            kommentare.remove(id);
            meldungen.remove(id);
            bildCache.remove(id);
        }
        JsonObject w = obj("pg_weg");
        w.addProperty("id", id);
        for (String u : aus.online()) {
            aus.an(u, w);
        }
    }

    private void like(String uuid, String name, String id, boolean an) throws IOException {
        PixelgramLager.Post p;
        boolean neu;
        synchronized (this) {
            p = id == null ? null : posts.get(id);
            if (p == null || versteckt(id)) {
                return;
            }
            Set<String> l = likes.getOrDefault(id, Set.of());
            if (l.contains(uuid) == an) {
                aus.an(uuid, postNachricht(p, uuid)); // nichts zu tun, aber Stand bestätigen
                return;
            }
            lager.like(id, uuid, an);
            if (an) {
                likes.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(uuid);
            } else {
                likes.get(id).remove(uuid);
            }
            neu = an;
        }
        anAlle(p);
        boolean erstesMal;
        synchronized (this) {
            // Herz an/aus/an/aus … meldet sich beim Besitzer nur einmal
            erstesMal = neu && gemeldeteLikes.add(id + "|" + uuid);
        }
        if (erstesMal && !p.uuid.equals(uuid)) {
            mitteilung(p, "like", name, null);
        }
    }

    private void kommentar(String uuid, String name, String id, String text) throws IOException {
        String t = kurz(text, MAX_TEXT);
        if (t == null) {
            return;
        }
        PixelgramLager.Post p;
        synchronized (this) {
            p = id == null ? null : posts.get(id);
            if (p == null || versteckt(id)) {
                return;
            }
            profilSicher(uuid, name);
            PixelgramLager.Kommentar k = new PixelgramLager.Kommentar();
            k.id = HexFormat.of().formatHex(ZUFALL.generateSeed(8));
            k.post = id;
            k.uuid = uuid;
            k.name = name;
            k.text = t;
            k.zeit = uhr.getAsLong();
            lager.kommentar(k);
            kommentare.computeIfAbsent(id, x -> new ArrayList<>()).add(k);
        }
        anAlle(p);
        kommentareSchicken(uuid, id);
        if (!p.uuid.equals(uuid)) {
            mitteilung(p, "kommentar", name, t);
        }
    }

    private void kommentareSchicken(String uuid, String id) {
        JsonArray l = new JsonArray();
        synchronized (this) {
            PixelgramLager.Post p = id == null ? null : posts.get(id);
            if (p == null) {
                return;
            }
            for (PixelgramLager.Kommentar k : kommentare.getOrDefault(id, List.of())) {
                l.add(kommentarInfo(k));
            }
        }
        JsonObject a = obj("pg_kommentare");
        a.addProperty("id", id);
        a.add("liste", l);
        aus.an(uuid, a);
        // den Beitrag selbst auch – z. B. wenn er aus einer Mitteilung heraus geöffnet wird
        PixelgramLager.Post p;
        synchronized (this) {
            p = posts.get(id);
        }
        if (p != null && (!versteckt(id) || p.uuid.equals(uuid))) {
            aus.an(uuid, postNachricht(p, uuid));
        }
    }

    private void kommentarLoeschen(String uuid, String name, String id, String kid) throws IOException {
        PixelgramLager.Post p;
        synchronized (this) {
            p = id == null ? null : posts.get(id);
            List<PixelgramLager.Kommentar> l = p == null ? null : kommentare.get(id);
            PixelgramLager.Kommentar k = null;
            if (l != null) {
                for (PixelgramLager.Kommentar x : l) {
                    if (x.id.equals(kid)) {
                        k = x;
                    }
                }
            }
            if (k == null || !(k.uuid.equals(uuid) || p.uuid.equals(uuid) || admin(name))) {
                return;
            }
            lager.kommentarWeg(kid);
            l.remove(k);
        }
        anAlle(p);
        kommentareSchicken(uuid, id);
    }

    private void profilSchicken(String uuid, String eigenerName, String name) throws IOException {
        JsonObject a = obj("pg_profil");
        synchronized (this) {
            if (name != null && name.equalsIgnoreCase(eigenerName)) {
                profilSicher(uuid, eigenerName); // das eigene Profil gibt es immer
            }
            PixelgramLager.Profil pr = null;
            if (name != null) {
                for (PixelgramLager.Profil x : profile.values()) {
                    if (x.name.equalsIgnoreCase(name)) {
                        pr = x;
                    }
                }
            }
            if (pr == null) {
                fehler(uuid, "Profil „" + name + "“ gibt es (noch) nicht.");
                return;
            }
            boolean eigenes = pr.uuid.equals(uuid);
            a.addProperty("name", pr.name);
            a.addProperty("uuid", pr.uuid);
            if (skin(pr.uuid) != null) {
                a.addProperty("skin", skin(pr.uuid));
            }
            a.addProperty("beschreibung", pr.beschreibung == null ? "" : pr.beschreibung);
            JsonArray l = new JsonArray();
            int erhalten = 0;
            List<PixelgramLager.Post> eigene = new ArrayList<>();
            for (PixelgramLager.Post p : posts.values()) {
                if (p.uuid.equals(pr.uuid) && (eigenes || !versteckt(p.id))) {
                    eigene.add(p);
                }
            }
            eigene.sort(Comparator.comparingLong((PixelgramLager.Post p) -> p.zeit).reversed());
            for (PixelgramLager.Post p : eigene) {
                l.add(info(p, uuid));
                erhalten += likes.getOrDefault(p.id, Set.of()).size();
            }
            a.add("posts", l);
            a.addProperty("likes", erhalten);
        }
        aus.an(uuid, a);
    }

    private void profilText(String uuid, String name, String text) throws IOException {
        synchronized (this) {
            PixelgramLager.Profil alt = profilSicher(uuid, name);
            PixelgramLager.Profil p = new PixelgramLager.Profil();
            p.uuid = uuid;
            p.name = alt.name;
            p.skin = alt.skin;
            String b = kurz(text, MAX_BESCHREIBUNG);
            p.beschreibung = b == null ? "" : b;
            lager.profil(p);
            profile.put(uuid, p);
        }
        profilSchicken(uuid, name, name);
    }

    private void melden(String uuid, String id) throws IOException {
        PixelgramLager.Post p;
        boolean jetztWeg;
        synchronized (this) {
            p = id == null ? null : posts.get(id);
            if (p == null || p.uuid.equals(uuid) || meldungen.getOrDefault(id, Set.of()).contains(uuid)) {
                return;
            }
            boolean vorher = versteckt(id);
            lager.melden(id, uuid, uhr.getAsLong());
            meldungen.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(uuid);
            jetztWeg = !vorher && versteckt(id);
        }
        if (jetztWeg) {
            JsonObject w = obj("pg_weg");
            w.addProperty("id", id);
            for (String u : aus.online()) {
                if (u.equals(p.uuid)) {
                    aus.an(u, postNachricht(p, u));
                } else {
                    aus.an(u, w);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Ausgang

    private synchronized boolean versteckt(String id) {
        return meldungen.getOrDefault(id, Set.of()).size() >= AUSBLENDEN_AB;
    }

    private String skin(String uuid) {
        String s = skins.get(uuid);
        if (s == null && profile.containsKey(uuid)) {
            s = profile.get(uuid).skin;
        }
        return s;
    }

    /** Post so, wie ihn {@code fuer} sieht (mit „gefällt mir“). */
    synchronized JsonObject info(PixelgramLager.Post p, String fuer) {
        JsonObject o = new JsonObject();
        PixelgramLager.Profil pr = profile.get(p.uuid);
        o.addProperty("id", p.id);
        o.addProperty("von", pr == null ? p.name : pr.name);
        o.addProperty("uuid", p.uuid);
        if (skin(p.uuid) != null) {
            o.addProperty("skin", skin(p.uuid));
        }
        o.addProperty("zeit", p.zeit);
        if (p.text != null) {
            o.addProperty("text", p.text);
        }
        Set<String> l = likes.getOrDefault(p.id, Set.of());
        o.addProperty("likes", l.size());
        o.addProperty("geliked", l.contains(fuer));
        List<PixelgramLager.Kommentar> k = kommentare.getOrDefault(p.id, List.of());
        o.addProperty("kommentare", k.size());
        JsonArray letzte = new JsonArray();
        for (PixelgramLager.Kommentar x : k.subList(Math.max(0, k.size() - 2), k.size())) {
            letzte.add(kommentarInfo(x));
        }
        o.add("letzte", letzte);
        if (versteckt(p.id)) {
            o.addProperty("versteckt", true);
        }
        return o;
    }

    private JsonObject kommentarInfo(PixelgramLager.Kommentar k) {
        JsonObject o = new JsonObject();
        o.addProperty("id", k.id);
        PixelgramLager.Profil pr = profile.get(k.uuid);
        o.addProperty("von", pr == null ? k.name : pr.name);
        o.addProperty("uuid", k.uuid);
        if (skin(k.uuid) != null) {
            o.addProperty("skin", skin(k.uuid));
        }
        o.addProperty("text", k.text);
        o.addProperty("zeit", k.zeit);
        return o;
    }

    private JsonObject postNachricht(PixelgramLager.Post p, String fuer) {
        JsonObject o = obj("pg_post");
        o.add("post", info(p, fuer));
        return o;
    }

    /** Neuer oder geänderter Post an alle, die gerade online sind – jeder mit seinem eigenen „gefällt mir“. */
    private void anAlle(PixelgramLager.Post p) {
        boolean weg = versteckt(p.id);
        for (String u : aus.online()) {
            if (!weg || u.equals(p.uuid)) {
                aus.an(u, postNachricht(p, u));
            }
        }
    }

    private void mitteilung(PixelgramLager.Post p, String art, String von, String text) {
        JsonObject m = obj("pg_mitteilung");
        m.addProperty("art", art);
        m.addProperty("von", von);
        m.addProperty("post", p.id);
        if (text != null) {
            m.addProperty("text", text);
        }
        aus.an(p.uuid, m);
    }

    private void fehler(String uuid, String text) {
        JsonObject o = obj("pg_fehler");
        o.addProperty("text", text);
        aus.an(uuid, o);
    }

    private static String kurz(String text, int max) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static JsonObject obj(String t) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t);
        return o;
    }

    private static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }
}
