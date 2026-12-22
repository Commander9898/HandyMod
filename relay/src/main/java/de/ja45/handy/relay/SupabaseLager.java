package de.ja45.handy.relay;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;

/**
 * Pixelgram in Supabase: Tabellen {@code pg_posts}, {@code pg_likes}, {@code pg_kommentare}, {@code pg_profile},
 * {@code pg_meldungen} (siehe {@code supabase-pixelgram.sql}) und Bilder im privaten Bucket {@code pixelgram}.
 * Nur der Relay kennt den Secret-Key – die Mod spricht nie direkt mit Supabase.
 */
final class SupabaseLager implements PixelgramLager, Sicherung {
    static final String BUCKET = "pixelgram";
    private static final int SEITE = 1000;

    private final String url;
    private final String schluessel;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    SupabaseLager(String url, String schluessel) {
        // Beim Kopieren rutschen leicht Leerzeichen oder Zeilenumbrüche hinein; in Adresse und Schlüssel kommen nie welche vor.
        String u = url.replaceAll("\\s+", "");
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        this.url = u;
        this.schluessel = schluessel.replaceAll("\\s+", "");
    }

    @Override
    public String art() {
        return "Supabase (" + url + ")";
    }

    private HttpRequest.Builder anfrage(String pfad) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url + pfad)).timeout(Duration.ofSeconds(30));
        try {
            b.header("apikey", schluessel);
        } catch (IllegalArgumentException e) {
            // Die Meldung von Java enthält den ganzen Schlüssel – der darf nicht ins Log.
            throw new IllegalStateException("SUPABASE_KEY enthält ungültige Zeichen");
        }
        // Neue Schlüssel (sb_secret_…) sind keine JWTs und gehören nur in „apikey“; alte service_role-JWTs zusätzlich hierhin.
        if (!schluessel.startsWith("sb_")) {
            b.header("Authorization", "Bearer " + schluessel);
        }
        return b;
    }

    private static String q(String wert) {
        return URLEncoder.encode(wert, StandardCharsets.UTF_8);
    }

    /** Zählt, was zu Supabase hochgeladen wird – auch das sind ausgehende Daten des Servers. */
    private java.util.function.LongConsumer zaehler = n -> { };

    void zaehler(java.util.function.LongConsumer z) {
        zaehler = z;
    }

    private HttpResponse<byte[]> schicken(HttpRequest r) throws IOException {
        zaehler.accept(400 + r.bodyPublisher().map(b -> Math.max(0, b.contentLength())).orElse(0L));
        try {
            return http.send(r, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("unterbrochen", e);
        }
    }

    private HttpResponse<byte[]> ok(HttpRequest r) throws IOException {
        HttpResponse<byte[]> a = schicken(r);
        if (a.statusCode() / 100 != 2) {
            String text = new String(a.body(), StandardCharsets.UTF_8);
            throw new IOException("Supabase " + r.method() + " " + r.uri().getPath() + " → " + a.statusCode() + ": "
                    + (text.length() > 300 ? text.substring(0, 300) : text));
        }
        return a;
    }

    private void zeileEinfuegen(String tabelle, JsonObject zeile, String konflikt) throws IOException {
        ok(anfrage("/rest/v1/" + tabelle).header("Content-Type", "application/json")
                .header("Prefer", "return=minimal" + (konflikt == null ? "" : ",resolution=" + konflikt))
                .POST(HttpRequest.BodyPublishers.ofString(zeile.toString())).build());
    }

    private void loeschen(String tabelle, String filter) throws IOException {
        ok(anfrage("/rest/v1/" + tabelle + "?" + filter).DELETE().build());
    }

    /** Alle Zeilen einer Tabelle, seitenweise. */
    private JsonArray alle(String tabelle, String spalten, String ordnung) throws IOException {
        JsonArray alle = new JsonArray();
        for (int start = 0; ; start += SEITE) {
            HttpResponse<byte[]> a = ok(anfrage("/rest/v1/" + tabelle + "?select=" + spalten + "&order=" + ordnung
                    + "&limit=" + SEITE + "&offset=" + start).GET().build());
            JsonArray teil = JsonParser.parseString(new String(a.body(), StandardCharsets.UTF_8)).getAsJsonArray();
            alle.addAll(teil);
            if (teil.size() < SEITE) {
                return alle;
            }
        }
    }

    private static String s(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    /** Legt den privaten Bucket an, falls es ihn noch nicht gibt. */
    private void bucketAnlegen() throws IOException {
        HttpResponse<byte[]> a = schicken(anfrage("/storage/v1/bucket/" + BUCKET).GET().build());
        if (a.statusCode() == 200) {
            return;
        }
        JsonObject b = new JsonObject();
        b.addProperty("id", BUCKET);
        b.addProperty("name", BUCKET);
        b.addProperty("public", false);
        HttpResponse<byte[]> n = schicken(anfrage("/storage/v1/bucket").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(b.toString())).build());
        String text = new String(n.body(), StandardCharsets.UTF_8);
        if (n.statusCode() / 100 != 2 && !text.toLowerCase().contains("exist")) {
            throw new IOException("Bucket „" + BUCKET + "“ konnte nicht angelegt werden: " + n.statusCode() + " " + text);
        }
    }

    private static final String MESSENGER_PFAD = "/storage/v1/object/" + BUCKET + "/messenger/relay.json";
    private static final String VERBRAUCH_PFAD = "/storage/v1/object/" + BUCKET + "/messenger/verbrauch.json";

    @Override
    public String messengerLaden() throws IOException {
        return textLaden(MESSENGER_PFAD);
    }

    @Override
    public void messengerSpeichern(String json) throws IOException {
        textSpeichern(MESSENGER_PFAD, json);
    }

    @Override
    public String verbrauchLaden() throws IOException {
        return textLaden(VERBRAUCH_PFAD);
    }

    @Override
    public void verbrauchSpeichern(String json) throws IOException {
        textSpeichern(VERBRAUCH_PFAD, json);
    }

    private String textLaden(String pfad) throws IOException {
        HttpResponse<byte[]> a = schicken(anfrage(pfad).GET().build());
        if (a.statusCode() == 200) {
            return new String(a.body(), StandardCharsets.UTF_8);
        }
        if (a.statusCode() == 400 || a.statusCode() == 404) {
            return null; // noch nie gesichert (oder der Bucket fehlt noch)
        }
        throw new IOException("Messenger-Sicherung → " + a.statusCode());
    }

    private void textSpeichern(String pfad, String json) throws IOException {
        HttpRequest r = anfrage(pfad).header("Content-Type", "application/json").header("x-upsert", "true")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<byte[]> a = schicken(r);
        if (a.statusCode() == 400 || a.statusCode() == 404) {
            bucketAnlegen();
            ok(r);
        } else if (a.statusCode() / 100 != 2) {
            throw new IOException("Messenger-Sicherung → " + a.statusCode());
        }
    }

    @Override
    public Stand laden() throws IOException {
        bucketAnlegen();
        Stand s = new Stand();
        for (JsonElement e : alle("pg_posts", "id,uuid,name,zeit,text", "zeit.asc")) {
            JsonObject o = e.getAsJsonObject();
            Post p = new Post();
            p.id = s(o, "id");
            p.uuid = s(o, "uuid");
            p.name = s(o, "name");
            p.zeit = o.get("zeit").getAsLong();
            p.text = s(o, "text");
            s.posts.add(p);
        }
        for (JsonElement e : alle("pg_likes", "post,uuid", "post.asc")) {
            JsonObject o = e.getAsJsonObject();
            s.likes.computeIfAbsent(s(o, "post"), k -> new LinkedHashSet<>()).add(s(o, "uuid"));
        }
        for (JsonElement e : alle("pg_kommentare", "id,post,uuid,name,text,zeit", "zeit.asc")) {
            JsonObject o = e.getAsJsonObject();
            Kommentar k = new Kommentar();
            k.id = s(o, "id");
            k.post = s(o, "post");
            k.uuid = s(o, "uuid");
            k.name = s(o, "name");
            k.text = s(o, "text");
            k.zeit = o.get("zeit").getAsLong();
            s.kommentare.add(k);
        }
        for (JsonElement e : alle("pg_profile", "uuid,name,skin,beschreibung", "uuid.asc")) {
            JsonObject o = e.getAsJsonObject();
            Profil p = new Profil();
            p.uuid = s(o, "uuid");
            p.name = s(o, "name");
            p.skin = s(o, "skin");
            String b = s(o, "beschreibung");
            p.beschreibung = b == null ? "" : b;
            s.profile.add(p);
        }
        for (JsonElement e : alle("pg_meldungen", "post,uuid", "post.asc")) {
            JsonObject o = e.getAsJsonObject();
            s.meldungen.computeIfAbsent(s(o, "post"), k -> new LinkedHashSet<>()).add(s(o, "uuid"));
        }
        return s;
    }

    private String bildPfad(String id) {
        return "/storage/v1/object/" + BUCKET + "/" + q(id) + ".png";
    }

    @Override
    public void post(Post p, byte[] png) throws IOException {
        ok(anfrage(bildPfad(p.id)).header("Content-Type", "image/png").header("x-upsert", "true")
                .POST(HttpRequest.BodyPublishers.ofByteArray(png)).build());
        JsonObject z = new JsonObject();
        z.addProperty("id", p.id);
        z.addProperty("uuid", p.uuid);
        z.addProperty("name", p.name);
        z.addProperty("zeit", p.zeit);
        z.addProperty("text", p.text);
        try {
            zeileEinfuegen("pg_posts", z, null);
        } catch (IOException e) {
            schicken(anfrage(bildPfad(p.id)).DELETE().build()); // kein halber Post
            throw e;
        }
    }

    @Override
    public byte[] bild(String id) throws IOException {
        HttpResponse<byte[]> a = schicken(anfrage(bildPfad(id)).GET().build());
        if (a.statusCode() == 200) {
            return a.body();
        }
        if (a.statusCode() == 400 || a.statusCode() == 404) {
            return null;
        }
        throw new IOException("Supabase-Bild " + id + " → " + a.statusCode());
    }

    @Override
    public void postWeg(String id) throws IOException {
        // Likes, Kommentare und Meldungen hängen per „on delete cascade“ am Post
        loeschen("pg_posts", "id=eq." + q(id));
        schicken(anfrage(bildPfad(id)).DELETE().build());
    }

    @Override
    public void like(String post, String uuid, boolean an) throws IOException {
        if (an) {
            JsonObject z = new JsonObject();
            z.addProperty("post", post);
            z.addProperty("uuid", uuid);
            zeileEinfuegen("pg_likes", z, "ignore-duplicates");
        } else {
            loeschen("pg_likes", "post=eq." + q(post) + "&uuid=eq." + q(uuid));
        }
    }

    @Override
    public void kommentar(Kommentar k) throws IOException {
        JsonObject z = new JsonObject();
        z.addProperty("id", k.id);
        z.addProperty("post", k.post);
        z.addProperty("uuid", k.uuid);
        z.addProperty("name", k.name);
        z.addProperty("text", k.text);
        z.addProperty("zeit", k.zeit);
        zeileEinfuegen("pg_kommentare", z, null);
    }

    @Override
    public void kommentarWeg(String id) throws IOException {
        loeschen("pg_kommentare", "id=eq." + q(id));
    }

    @Override
    public void profil(Profil p) throws IOException {
        JsonObject z = new JsonObject();
        z.addProperty("uuid", p.uuid);
        z.addProperty("name", p.name);
        z.addProperty("skin", p.skin);
        z.addProperty("beschreibung", p.beschreibung == null ? "" : p.beschreibung);
        zeileEinfuegen("pg_profile", z, "merge-duplicates");
    }

    @Override
    public void melden(String post, String uuid, long zeit) throws IOException {
        JsonObject z = new JsonObject();
        z.addProperty("post", post);
        z.addProperty("uuid", uuid);
        z.addProperty("zeit", zeit);
        zeileEinfuegen("pg_meldungen", z, "ignore-duplicates");
    }
}
