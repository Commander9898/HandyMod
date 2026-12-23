package de.ja45.handy.erweiterung.browser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Lädt eine Videodatei der Reihe nach, mit den Kopfzeilen, die Chromium auch schicken würde. Beim Vorladen holt sie erst
 * nur den Anfang und den Rest, wenn er gebraucht wird; nach einem Verbindungsabbruch macht sie an derselben Stelle weiter.
 * Cookies gehen immer nur an den Server, zu dem sie gehören – auch nach einer Umleitung.
 */
final class Quelle implements AutoCloseable {
    static final String AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Safari/537.36";
    private static final int VERSUCHE = 4;
    private static final Set<String> NICHT_WEITERGEBEN = Set.of("range", "host", "connection", "content-length", "expect", "upgrade",
            "accept-encoding", "cookie");
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(10)).build();

    private final String url;
    private final Map<String, String> kopf;
    private final UnaryOperator<String> cookies;
    private final long ersterHappen;
    private volatile InputStream strom;
    private long pos;
    private long gesamt = -1;
    private boolean bereiche;
    private int fehler;
    private volatile boolean zu;
    private String freigabe = "";

    /**
     * @param cookies      liefert die Cookies für eine Adresse („a=b; c=d“ oder leer)
     * @param ersterHappen so viele Bytes zuerst holen; 0 = gleich alles
     */
    Quelle(String url, Map<String, String> kopf, UnaryOperator<String> cookies, long ersterHappen) {
        this.url = url;
        this.kopf = kopf;
        this.cookies = cookies;
        this.ersterHappen = ersterHappen;
    }

    /** Größe der Datei, -1 solange unbekannt. */
    long gesamt() {
        return gesamt;
    }

    long gelesen() {
        return pos;
    }

    /**
     * Welche Webseite das Video laut Server verwenden darf (CORS): „https://seite“, „https://seite mit“ (auch mit
     * Anmeldung) oder leer. Gilt so auch für das umgewandelte Video.
     */
    String freigabe() {
        return freigabe;
    }

    /**
     * Wie {@link InputStream#read(byte[])}: -1 am Ende der Datei. Reißt die Leitung ab, geht es an derselben Stelle weiter –
     * auch oft hintereinander, solange zwischendurch etwas ankommt. Bei langen Videos ist das normal: Während die
     * Umwandlung Pause macht, legt der Server auf.
     */
    int lesen(byte[] ziel) throws IOException {
        while (true) {
            if (zu) {
                throw new IOException("abgebrochen");
            }
            if (gesamt >= 0 && pos >= gesamt) {
                schliessen();
                return -1;
            }
            try {
                if (strom == null) {
                    oeffnen();
                }
                InputStream s = strom;
                int n = s == null ? -1 : s.read(ziel); // null: gerade von außen geschlossen
                if (n > 0) {
                    pos += n;
                    fehler = 0;
                    return n;
                }
                schliessen();
                if (gesamt < 0 || pos >= gesamt) {
                    return -1;
                }
                if (bereiche && pos == ersterHappen) {
                    continue; // Ende des ersten Happens, jetzt den Rest
                }
                throw new IOException("Video unvollständig (" + pos + " von " + gesamt + " Bytes)");
            } catch (IOException e) {
                schliessen();
                // ganz am Anfang ist die Adresse falsch oder gesperrt, da hilft kein zweiter Versuch
                if (zu || !bereiche || ++fehler >= VERSUCHE) {
                    throw e;
                }
                warten(fehler);
            }
        }
    }

    /** Vor dem zweiten Neuversuch kurz Luft lassen: 0, 450, 1200 ms. */
    private void warten(int versuch) throws IOException {
        try {
            for (int ms = 300 * (versuch * versuch - 1) / 2; ms > 0 && !zu; ms -= 50) {
                Thread.sleep(50);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("abgebrochen", e);
        }
    }

    private void oeffnen() throws IOException {
        String bereich = "bytes=" + pos + "-" + (pos == 0 && ersterHappen > 0 ? ersterHappen - 1 : "");
        URI ziel = URI.create(url);
        for (int umleitungen = 0; umleitungen < 6; umleitungen++) {
            HttpRequest.Builder b = HttpRequest.newBuilder(ziel).timeout(Duration.ofSeconds(20)).GET();
            boolean agent = false;
            for (var e : kopf.entrySet()) {
                String n = e.getKey().toLowerCase(Locale.ROOT);
                if (NICHT_WEITERGEBEN.contains(n) || n.startsWith("sec-")) {
                    continue;
                }
                try {
                    b.setHeader(e.getKey(), e.getValue());
                    agent |= n.equals("user-agent");
                } catch (IllegalArgumentException ignored) {
                    // Kopfzeile, die Java nicht setzen darf
                }
            }
            if (!agent) {
                b.setHeader("User-Agent", AGENT);
            }
            b.setHeader("Range", bereich);
            String c = cookies.apply(ziel.toString());
            if (c != null && !c.isEmpty()) {
                b.setHeader("Cookie", c);
            }
            HttpResponse<InputStream> r;
            try {
                r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("abgebrochen", e);
            }
            int s = r.statusCode();
            if (s == 301 || s == 302 || s == 303 || s == 307 || s == 308) {
                r.body().close();
                String wohin = r.headers().firstValue("location").orElseThrow(() -> new IOException("HTTP " + s + " ohne Ziel"));
                URI neu = ziel.resolve(wohin);
                if (!"https".equalsIgnoreCase(neu.getScheme()) && "https".equalsIgnoreCase(ziel.getScheme())) {
                    throw new IOException("Umleitung auf unverschlüsselte Adresse");
                }
                ziel = neu;
                continue;
            }
            if (s != 200 && s != 206 || s == 200 && pos > 0) {
                r.body().close();
                throw new IOException("HTTP " + s);
            }
            bereiche = s == 206;
            freigabe = r.headers().firstValue("access-control-allow-origin").orElse("").trim()
                    + (r.headers().firstValue("access-control-allow-credentials").orElse("").trim().equals("true") ? " mit" : "");
            if (bereiche) {
                gesamt = r.headers().firstValue("content-range").map(Quelle::gesamtAus).orElse(-1L);
            } else {
                gesamt = r.headers().firstValueAsLong("content-length").orElse(-1);
            }
            strom = r.body();
            if (zu) {
                schliessen();
            }
            return;
        }
        throw new IOException("Zu viele Umleitungen");
    }

    /** „bytes 0-99/1234“ → 1234. */
    private static long gesamtAus(String bereich) {
        try {
            return Long.parseLong(bereich.substring(bereich.lastIndexOf('/') + 1).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void schliessen() {
        InputStream s = strom;
        strom = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
                // egal
            }
        }
    }

    @Override
    public void close() {
        zu = true;
        schliessen();
    }
}
