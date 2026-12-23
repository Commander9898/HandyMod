package de.ja45.handy.erweiterung.tiktok;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Welche Videos kommen als Nächstes? TikTok schickt der Webseite Listen mit Videos (Feed, Profil, Suche). Daraus merkt
 * sich die App die Reihenfolge und kann die nächsten Videos schon vorbereiten, bevor man wischt.
 */
final class VideoListe {
    static final int MAX = 400;
    /** Nur Server von TikTok, keine Adressen, die jemand in eine Antwort schmuggelt. */
    private static final Pattern SERVER = Pattern.compile("(^|\\.)(tiktok(cdn|v|w)?(-[a-z]{2})?\\.(com|us|eu)|byteoversea\\.com|ibytedtos\\.com|muscdn\\.com)$");

    /**
     * @param url      diese Fassung wird vorgeladen: H.264, am liebsten 576 breit (schärfer zeigt es das Handy nicht)
     * @param adressen alle Fassungen desselben Videos – TikTok fordert am Ende irgendeine davon an
     */
    record Video(String id, String url, List<String> adressen, long bitrate) {
    }

    private final List<Video> liste = new ArrayList<>();
    private final Map<String, String> videoZuSchluessel = new HashMap<>();

    synchronized void dazu(List<Video> neu) {
        for (Video v : neu) {
            for (String a : v.adressen()) {
                videoZuSchluessel.put(VideoUmwandler.schluessel(a), v.id());
            }
            int da = stelle(v.id());
            if (da >= 0) {
                liste.set(da, v); // frischere Adressen
            } else {
                liste.add(v);
            }
        }
        while (liste.size() > MAX) {
            String weg = liste.remove(0).id();
            videoZuSchluessel.values().removeIf(weg::equals);
        }
    }

    synchronized int anzahl() {
        return liste.size();
    }

    /** Die nächsten Videos nach dem mit dieser Adresse. */
    synchronized List<Video> nach(String url, int anzahl) {
        String id = videoZuSchluessel.get(VideoUmwandler.schluessel(url));
        int i = id == null ? -1 : stelle(id);
        return i < 0 ? List.of() : List.copyOf(liste.subList(i + 1, Math.min(liste.size(), i + 1 + anzahl)));
    }

    synchronized List<Video> erste(int anzahl) {
        return List.copyOf(liste.subList(0, Math.min(anzahl, liste.size())));
    }

    private int stelle(String id) {
        for (int i = liste.size() - 1; i >= 0; i--) {
            if (liste.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ Antworten von TikTok lesen

    /** Alle Videos in einer Antwort, egal wie tief sie darin stecken. */
    static List<Video> lesen(String json) {
        List<Video> l = new ArrayList<>();
        try {
            if (json != null && !json.isBlank()) {
                suchen(JsonParser.parseString(json), l, 0);
            }
        } catch (RuntimeException e) {
            // kein JSON – dann gibt es nichts vorzuladen
        }
        return l;
    }

    private static void suchen(JsonElement e, List<Video> l, int tiefe) {
        if (tiefe > 12 || l.size() > 200) {
            return;
        }
        if (e instanceof JsonArray a) {
            a.forEach(k -> suchen(k, l, tiefe + 1));
        } else if (e instanceof JsonObject o) {
            if (o.get("video") instanceof JsonObject v && o.has("id") && (v.has("playAddr") || v.has("bitrateInfo"))) {
                Video video = video(text(o, "id"), v);
                if (video != null) {
                    l.add(video);
                }
                return;
            }
            o.entrySet().forEach(k -> suchen(k.getValue(), l, tiefe + 1));
        }
    }

    private static Video video(String id, JsonObject v) {
        Set<String> alle = new LinkedHashSet<>();
        String beste = null;
        long besteRate = -1;
        boolean besteKlein = false;
        if (v.get("bitrateInfo") instanceof JsonArray a) {
            for (JsonElement e : a) {
                if (!(e instanceof JsonObject o) || !(o.get("PlayAddr") instanceof JsonObject p) || !(p.get("UrlList") instanceof JsonArray urls)) {
                    continue;
                }
                String erste = null;
                for (JsonElement u : urls) {
                    String s = u instanceof JsonPrimitive ? u.getAsString() : "";
                    if (erlaubt(s)) {
                        alle.add(s);
                        erste = erste == null ? s : erste;
                    }
                }
                long rate = zahl(o, "Bitrate");
                boolean klein = Math.min(zahl(p, "Width"), zahl(p, "Height") > 0 ? zahl(p, "Height") : Long.MAX_VALUE) <= 600;
                boolean passt = text(o, "CodecType").toLowerCase(Locale.ROOT).startsWith("h264");
                if (erste != null && passt && (klein && !besteKlein || klein == besteKlein && rate > besteRate)) {
                    beste = erste;
                    besteRate = rate;
                    besteKlein = klein;
                }
            }
        }
        String spielen = text(v, "playAddr");
        if (erlaubt(spielen)) {
            alle.add(spielen);
            beste = beste == null ? spielen : beste;
        }
        if (erlaubt(text(v, "downloadAddr"))) {
            alle.add(text(v, "downloadAddr"));
        }
        return beste == null || id.isEmpty() ? null : new Video(id, beste, List.copyOf(alle), besteRate > 0 ? besteRate : zahl(v, "bitrate"));
    }

    static boolean erlaubt(String url) {
        if (!url.startsWith("https://")) {
            return !TikTokTab.basis().startsWith("https://") && url.matches("http://(127\\.0\\.0\\.1|localhost):.*"); // nur im Test
        }
        try {
            String host = URI.create(url).getHost();
            return host != null && SERVER.matcher(host.toLowerCase(Locale.ROOT)).find();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String text(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p ? p.getAsString() : "";
    }

    private static long zahl(JsonObject o, String feld) {
        try {
            return o.get(feld) instanceof JsonPrimitive p ? (long) Double.parseDouble(p.getAsString()) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
