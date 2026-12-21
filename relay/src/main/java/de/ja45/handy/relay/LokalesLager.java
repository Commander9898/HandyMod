package de.ja45.handy.relay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;

/**
 * Pixelgram auf der Festplatte des Relays ({@code <daten>/pixelgram}). Für eigene Server und zum Testen – bei Render
 * ist die Festplatte nach jedem Neustart leer, dort gehört {@link SupabaseLager} hin.
 */
final class LokalesLager implements PixelgramLager {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private final Path ordner;
    private final Path datei;
    private Stand stand = new Stand();

    LokalesLager(Path ordner) throws IOException {
        this.ordner = ordner;
        this.datei = ordner.resolve("pixelgram.json");
        Files.createDirectories(ordner.resolve("bilder"));
    }

    @Override
    public String art() {
        return "lokal (" + ordner + ")";
    }

    @Override
    public synchronized Stand laden() throws IOException {
        if (Files.exists(datei)) {
            Stand s = GSON.fromJson(Files.readString(datei, StandardCharsets.UTF_8), Stand.class);
            stand = s == null ? new Stand() : s.pruefen();
        }
        // Kopie, damit der Relay nicht in unserem Stand herumschreibt
        return GSON.fromJson(GSON.toJson(stand), Stand.class).pruefen();
    }

    private void schreiben() throws IOException {
        Path tmp = ordner.resolve("pixelgram.json.tmp");
        Files.writeString(tmp, GSON.toJson(stand), StandardCharsets.UTF_8);
        Files.move(tmp, datei, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private Path bildPfad(String id) {
        return ordner.resolve("bilder").resolve(id.replaceAll("[^A-Za-z0-9_-]", "") + ".png");
    }

    @Override
    public synchronized void post(Post p, byte[] png) throws IOException {
        Files.write(bildPfad(p.id), png);
        stand.posts.add(p);
        schreiben();
    }

    @Override
    public synchronized byte[] bild(String id) throws IOException {
        Path p = bildPfad(id);
        return Files.exists(p) ? Files.readAllBytes(p) : null;
    }

    @Override
    public synchronized void postWeg(String id) throws IOException {
        stand.posts.removeIf(p -> p.id.equals(id));
        stand.likes.remove(id);
        stand.meldungen.remove(id);
        stand.kommentare.removeIf(k -> k.post.equals(id));
        schreiben();
        Files.deleteIfExists(bildPfad(id));
    }

    @Override
    public synchronized void like(String post, String uuid, boolean an) throws IOException {
        if (an) {
            stand.likes.computeIfAbsent(post, k -> new LinkedHashSet<>()).add(uuid);
        } else if (stand.likes.containsKey(post)) {
            stand.likes.get(post).remove(uuid);
        }
        schreiben();
    }

    @Override
    public synchronized void kommentar(Kommentar k) throws IOException {
        stand.kommentare.add(k);
        schreiben();
    }

    @Override
    public synchronized void kommentarWeg(String id) throws IOException {
        stand.kommentare.removeIf(k -> k.id.equals(id));
        schreiben();
    }

    @Override
    public synchronized void profil(Profil p) throws IOException {
        stand.profile.removeIf(x -> x.uuid.equals(p.uuid));
        stand.profile.add(p);
        schreiben();
    }

    @Override
    public synchronized void melden(String post, String uuid, long zeit) throws IOException {
        stand.meldungen.computeIfAbsent(post, k -> new LinkedHashSet<>()).add(uuid);
        schreiben();
    }
}
