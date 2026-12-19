package de.ja45.handy.relay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Prüft wie ein echter Minecraft-Server, ob ein Spieler wirklich der ist, der er vorgibt: Der Client meldet sich mit
 * seinem Zugangsschlüssel bei Mojang für unsere zufällige Server-ID an (das Passwort/Token sieht der Relay nie), und
 * der Relay fragt Mojang, ob das passiert ist.
 */
final class Mojang {
    record Profil(String uuid, String name, String skin) {
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private Mojang() {
    }

    static Profil hasJoined(String name, String serverId) {
        try {
            String url = "https://sessionserver.mojang.com/session/minecraft/hasJoined?username="
                    + URLEncoder.encode(name, StandardCharsets.UTF_8) + "&serverId=" + URLEncoder.encode(serverId, StandardCharsets.UTF_8);
            HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200 || r.body().isBlank()) {
                return null;
            }
            JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
            return new Profil(mitStrichen(o.get("id").getAsString()), o.get("name").getAsString(), skinAus(o));
        } catch (Exception e) {
            System.err.println("[Relay] Mojang-Prüfung fehlgeschlagen: " + e);
            return null;
        }
    }

    static String skinAus(JsonObject profil) {
        try {
            for (var p : profil.getAsJsonArray("properties")) {
                JsonObject e = p.getAsJsonObject();
                if ("textures".equals(e.get("name").getAsString())) {
                    JsonObject t = JsonParser.parseString(new String(Base64.getDecoder().decode(e.get("value").getAsString()),
                            StandardCharsets.UTF_8)).getAsJsonObject();
                    return t.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString().replace("http://", "https://");
                }
            }
        } catch (Exception ignored) {
            // ohne Skin
        }
        return null;
    }

    static String mitStrichen(String id) {
        if (id.contains("-") || id.length() != 32) {
            return id;
        }
        return id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16) + "-" + id.substring(16, 20) + "-"
                + id.substring(20);
    }

    /** Offline-UUID wie bei Minecraft-Servern ohne Anmeldung (nur Testmodus). */
    static String offlineUuid(String name) {
        return java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
