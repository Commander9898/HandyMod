package de.ja45.handy.erweiterung.browser;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.HandyErweiterung;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefDevToolsClient;

/**
 * Direkte Leitung zu einem Chromium-Tab: ein eigenes Skript vor dem Start jeder Seite einsetzen, Nachrichten der Seite
 * empfangen und Antworten des Servers mitlesen. Nachrichten schickt das Skript an eine geheime Adresse auf derselben
 * Seite; die fängt {@link #annehmen} ab, sie gehen also nie ins Internet.
 */
public final class SeitenLeitung {
    /** Im Skript steht dieser Platzhalter, wo der Pfad für Nachrichten hingehört. */
    public static final String POST = "__HANDY_POST__";
    /**
     * Und dieser für den Namen einer Funktion, die eine Nachricht direkt übergibt. Das geht auch auf Seiten, die Anfragen an
     * unbekannte Adressen verbieten (Anmeldeseiten), und die Reihenfolge bleibt erhalten.
     */
    public static final String RUF = "__HANDY_RUF__";
    private static final Map<String, Consumer<String>> EMPFAENGER = new ConcurrentHashMap<>();

    private final CefBrowser browser;
    private final String pfad = "/.handymod-" + java.util.UUID.randomUUID().toString().replace("-", "");
    private final String ruf = "h" + java.util.UUID.randomUUID().toString().replace("-", "");
    private final Consumer<String> nachricht;
    private final Predicate<String> mitlesen;
    private final Consumer<String> antwort;
    private final Map<String, Boolean> offen = new ConcurrentHashMap<>();
    private CefDevToolsClient dt;

    /**
     * @param nachricht bekommt jede Nachricht des Skripts
     * @param mitlesen  welche Adressen interessieren (z. B. Videolisten), oder null, wenn keine
     * @param antwort   bekommt den Text dieser Antworten
     */
    public SeitenLeitung(CefBrowser browser, Consumer<String> nachricht, Predicate<String> mitlesen, Consumer<String> antwort) {
        this.browser = browser;
        this.nachricht = nachricht;
        EMPFAENGER.put(pfad, nachricht);
        this.mitlesen = mitlesen;
        this.antwort = antwort;
    }

    /**
     * Stellt die Verbindung her und setzt das Skript ein. Ein frisch erzeugter Tab hört noch nicht zu, deshalb mehrere
     * Versuche. Nicht auf dem Spiel-Thread aufrufen.
     *
     * @return true, wenn alles sitzt; bei false läuft die Seite ohne Skript
     */
    public boolean verbinden(String skript) {
        return verbinden(skript, java.util.List.of());
    }

    /** Ein Befehl an Chromium, wie ihn auch dessen Entwickler-Werkzeuge schicken. */
    public record Befehl(String name, JsonObject werte) {
    }

    /** @param vorher Befehle, die gelten müssen, bevor die erste Seite lädt (z. B. die Handy-Ansicht) */
    public boolean verbinden(String skript, java.util.List<Befehl> vorher) {
        for (int i = 0; i < 25; i++) {
            try {
                if (dt == null || dt.isClosed()) {
                    dt = browser.getDevToolsClient();
                    dt.addEventListener(this::ereignis);
                }
                dt.executeDevToolsMethod("Page.enable", "{}").get(400, TimeUnit.MILLISECONDS);
                if (skript.contains(RUF)) {
                    JsonObject r = new JsonObject();
                    r.addProperty("name", ruf);
                    erledigen("Runtime.addBinding", r.toString());
                }
                JsonObject s = new JsonObject();
                s.addProperty("source", skript.replace(POST, pfad).replace(RUF, ruf));
                erledigen("Page.addScriptToEvaluateOnNewDocument", text(s));
                for (Befehl b : vorher) {
                    erledigen(b.name(), text(b.werte()));
                }
                if (mitlesen != null) {
                    erledigen("Network.enable", "{\"maxTotalBufferSize\":30000000,\"maxResourceBufferSize\":6000000}");
                }
                return true;
            } catch (TimeoutException e) {
                // Tab ist noch nicht so weit
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (Exception | LinkageError e) {
                HandyErweiterung.LOG.debug("[HandyErweiterung] Leitung zum Tab, Versuch {}: {}", i, e.toString());
                try {
                    Thread.sleep(150);
                } catch (InterruptedException x) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        HandyErweiterung.LOG.warn("[HandyErweiterung] Keine Leitung zum Browser-Tab – die Seite läuft ohne Anpassungen");
        return false;
    }

    /**
     * Schickt einen Befehl und wartet, bis er ausgeführt ist. Selten verliert JCEF eine Antwort, nämlich wenn sie schneller da ist
     * als die Nummer des Befehls. Befehle laufen aber der Reihe nach: Kommt die Antwort auf einen späteren, ist auch dieser fertig.
     */
    private void erledigen(String name, String werte) throws InterruptedException, ExecutionException, TimeoutException {
        CompletableFuture<String> f = dt.executeDevToolsMethod(name, werte);
        for (int i = 0; ; i++) {
            try {
                f.get(300, TimeUnit.MILLISECONDS);
                return;
            } catch (TimeoutException e) {
                if (i > 8) {
                    throw e;
                }
                f = dt.executeDevToolsMethod("Page.enable", "{}");
            }
        }
    }

    public void trennen() {
        EMPFAENGER.remove(pfad);
    }

    /** Gehört dieser geheime Pfad zu einem offenen Tab? */
    static boolean bekannt(String pfad) {
        return EMPFAENGER.containsKey(pfad);
    }

    /** Das Skript für {@link MedienStrom}: Es muss vor allen Skripten der Seite laufen, siehe {@link #verbinden}. */
    public static String mediensource() {
        String s = datei("/assets/handymod_erweiterung/browser/mediensource.js");
        // Hintergrundprozesse der Seite bekommen dieselbe Auskunft, also dasselbe Skript als Text
        return s.replace("'__HANDY_ICH__'", new JsonPrimitive(s.replace("__HANDY_ICH__", "")).toString());
    }

    /**
     * Sperrt Mikrofon, Kamera und Bildschirm für die Seiten eines Tabs; gehört vor alle anderen Skripte.
     *
     * @param erlaubt Rechnername, der sie trotzdem bekommt (Discord in seiner eigenen App), sonst leer
     */
    public static String sperre(String erlaubt) {
        return datei("/assets/handymod_erweiterung/browser/sperre.js").replace("'__HANDY_ERLAUBT__'", new JsonPrimitive(erlaubt).toString()) + "\n";
    }

    /** Eine Textdatei aus der Mod. */
    public static String datei(String pfad) {
        try (java.io.InputStream ein = SeitenLeitung.class.getResourceAsStream(pfad)) {
            return ein == null ? "" : new String(ein.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** Ist das eine Nachricht eines eigenen Skripts? Dann ausliefern; die Anfrage darf nicht weiter ins Netz. */
    static boolean annehmen(String url) {
        int i = url.indexOf("/.handymod-");
        int q = url.indexOf('?', Math.max(0, i));
        if (i < 0 || q < 0) {
            return false;
        }
        Consumer<String> e = EMPFAENGER.get(url.substring(i, q));
        if (e == null) {
            return false;
        }
        try {
            e.accept(java.net.URLDecoder.decode(url.substring(q + 1).replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8));
        } catch (RuntimeException x) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Nachricht der Seite: {}", x.toString());
        }
        return true;
    }

    /**
     * Schickt einen Befehl; die Reihenfolge bleibt erhalten. Das Ergebnis meldet nur, dass er ausgeführt ist – auch ein
     * abgelehnter Befehl ist damit erledigt.
     */
    public CompletableFuture<Void> befehl(String name, JsonObject werte) {
        CefDevToolsClient d = dt;
        if (d == null || d.isClosed()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            return d.executeDevToolsMethod(name, text(werte)).handle((r, t) -> {
                if (t != null) {
                    HandyErweiterung.LOG.debug("[HandyErweiterung] {}: {}", name, t.toString());
                }
                return null;
            });
        } catch (RuntimeException | LinkageError e) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] {}: {}", name, e.toString());
            return CompletableFuture.completedFuture(null);
        }
    }

    /**
     * Schickt einen Befehl an irgendeinen Tab, auch ohne eigene Leitung. Er reiht sich hinter alles ein, was der Tab schon an Maus und
     * Tasten bekommen hat.
     *
     * @return false, wenn der Tab gerade nichts annimmt
     */
    static boolean senden(CefBrowser browser, String name, JsonObject werte) {
        try {
            CefDevToolsClient d = browser.getDevToolsClient();
            if (d == null || d.isClosed()) {
                return false;
            }
            d.executeDevToolsMethod(name, text(werte));
            return true;
        } catch (RuntimeException | LinkageError e) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] {}: {}", name, e.toString());
            return false;
        }
    }

    /**
     * Befehle nur mit ASCII, alles andere als {@code \\uXXXX}: JCEF gibt Text in Javas eigener Abart von UTF-8 weiter, und aus einem Emoji
     * würden sechs Fragezeichen.
     */
    static String text(JsonObject werte) {
        String s = werte.toString();
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 128) {
                b.append(c);
            } else {
                b.append(String.format("\\u%04x", (int) c));
            }
        }
        return b.toString();
    }

    /** Wertet einen Ausdruck in der Seite aus; der Text kommt später, oder null. */
    public CompletableFuture<String> auswerten(String ausdruck) {
        return auswerten(ausdruck, false);
    }

    /** @param geste so, als hätte der Nutzer gerade getippt – manche Seiten erlauben Vollbild und Ton nur dann */
    public CompletableFuture<String> auswerten(String ausdruck, boolean geste) {
        JsonObject o = new JsonObject();
        o.addProperty("expression", ausdruck);
        o.addProperty("returnByValue", true);
        if (geste) {
            o.addProperty("userGesture", true);
        }
        try {
            return dt.executeDevToolsMethod("Runtime.evaluate", text(o)).handle((r, t) -> {
                try {
                    return t != null ? null : ((JsonPrimitive) JsonParser.parseString(r).getAsJsonObject().getAsJsonObject("result").get("value")).getAsString();
                } catch (RuntimeException e) {
                    return null;
                }
            });
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(null);
        }
    }

    private void ereignis(String art, String json) {
        try {
            switch (art) {
                case "Runtime.bindingCalled" -> {
                    JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                    if (ruf.equals(o.get("name").getAsString()) && EMPFAENGER.containsKey(pfad)) {
                        nachricht.accept(o.get("payload").getAsString());
                    }
                }
                case "Network.responseReceived" -> {
                    if (mitlesen == null) {
                        return;
                    }
                    JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                    if (mitlesen.test(o.getAsJsonObject("response").get("url").getAsString())) {
                        offen.put(o.get("requestId").getAsString(), true);
                    }
                }
                case "Network.loadingFailed", "Network.loadingFinished" -> {
                    if (offen.isEmpty()) {
                        return;
                    }
                    String id = JsonParser.parseString(json).getAsJsonObject().get("requestId").getAsString();
                    if (offen.remove(id) != null && art.endsWith("Finished")) {
                        JsonObject o = new JsonObject();
                        o.addProperty("requestId", id);
                        dt.executeDevToolsMethod("Network.getResponseBody", o.toString()).thenAcceptAsync(r -> {
                            JsonObject b = JsonParser.parseString(r).getAsJsonObject();
                            if (!b.get("base64Encoded").getAsBoolean()) {
                                antwort.accept(b.get("body").getAsString());
                            }
                        });
                    }
                }
                default -> {
                    // uninteressant
                }
            }
        } catch (RuntimeException | LinkageError e) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Ereignis {}: {}", art, e.toString());
        }
    }
}
