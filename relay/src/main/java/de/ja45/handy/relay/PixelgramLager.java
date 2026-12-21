package de.ja45.handy.relay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dauerhafter Speicher für Pixelgram (Posts, Likes, Kommentare, Profile, Meldungen). Jede Methode schreibt sofort;
 * schlägt sie fehl, wirft sie eine {@link IOException} und der Relay ändert nichts.
 */
interface PixelgramLager {
    final class Post {
        String id;
        String uuid;
        String name;
        long zeit;
        String text;
    }

    final class Kommentar {
        String id;
        String post;
        String uuid;
        String name;
        String text;
        long zeit;
    }

    final class Profil {
        String uuid;
        String name;
        String skin;
        String beschreibung = "";
    }

    /** Alles auf einmal, wie es beim Start geladen wird. */
    final class Stand {
        List<Post> posts = new ArrayList<>();
        /** Post-Id → UUIDs, die ihn mögen. */
        Map<String, Set<String>> likes = new HashMap<>();
        List<Kommentar> kommentare = new ArrayList<>();
        List<Profil> profile = new ArrayList<>();
        /** Post-Id → UUIDs, die ihn gemeldet haben. */
        Map<String, Set<String>> meldungen = new HashMap<>();

        Stand pruefen() {
            if (posts == null) {
                posts = new ArrayList<>();
            }
            if (likes == null) {
                likes = new HashMap<>();
            }
            if (kommentare == null) {
                kommentare = new ArrayList<>();
            }
            if (profile == null) {
                profile = new ArrayList<>();
            }
            if (meldungen == null) {
                meldungen = new HashMap<>();
            }
            likes.replaceAll((k, v) -> v == null ? new LinkedHashSet<>() : new LinkedHashSet<>(v));
            meldungen.replaceAll((k, v) -> v == null ? new LinkedHashSet<>() : new LinkedHashSet<>(v));
            return this;
        }
    }

    /** Kurzer Name für die Konsole, z. B. „Supabase“. */
    String art();

    Stand laden() throws IOException;

    void post(Post p, byte[] png) throws IOException;

    /** PNG des Posts oder null, wenn es fehlt. */
    byte[] bild(String id) throws IOException;

    /** Löscht den Post samt Bild, Likes, Kommentaren und Meldungen. */
    void postWeg(String id) throws IOException;

    void like(String post, String uuid, boolean an) throws IOException;

    void kommentar(Kommentar k) throws IOException;

    void kommentarWeg(String id) throws IOException;

    void profil(Profil p) throws IOException;

    void melden(String post, String uuid, long zeit) throws IOException;
}
