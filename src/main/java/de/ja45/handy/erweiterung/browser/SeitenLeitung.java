package de.ja45.handy.erweiterung.browser;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.HandyErweiterung;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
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
    private static final Map<String, Consumer<String>> EMPFAENGER = new ConcurrentHashMap<>();

    private final CefBrowser browser;
    private final String pfad = "/.handymod-" + java.util.UUID.randomUUID().toString().replace("-", "");
    private final Predicate<String> mitlesen;
    private final Consumer<String> antwort;
    private final Map<String, Boolean> offen = new ConcurrentHashMap<>();
    private CefDevToolsClient dt;

    /**
     * @param nachricht bekommt jede Nachricht des Skripts
     * @param mitlesen  welche Adressen interessieren (z. B. Videolisten)
     * @param antwort   bekommt den Text dieser Antworten
     */
    public SeitenLeitung(CefBrowser browser, Consumer<String> nachricht, Predicate<String> mitlesen, Consumer<String> antwort) {
        this.browser = browser;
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
        for (int i = 0; i < 25; i++) {
            try {
                if (dt == null || dt.isClosed()) {
                    dt = browser.getDevToolsClient();
                    dt.addEventListener(this::ereignis);
                }
                dt.executeDevToolsMethod("Page.enable", "{}").get(400, TimeUnit.MILLISECONDS);
                JsonObject s = new JsonObject();
                s.addProperty("source", skript.replace(POST, pfad));
                dt.executeDevToolsMethod("Page.addScriptToEvaluateOnNewDocument", s.toString()).get(3, TimeUnit.SECONDS);
                dt.executeDevToolsMethod("Network.enable", "{\"maxTotalBufferSize\":30000000,\"maxResourceBufferSize\":6000000}")
                        .get(3, TimeUnit.SECONDS);
                return true;
            } catch (java.util.concurrent.TimeoutException e) {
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

    public void trennen() {
        EMPFAENGER.remove(pfad);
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

    /** Wertet einen Ausdruck in der Seite aus; der Text kommt später, oder null. */
    public CompletableFuture<String> auswerten(String ausdruck) {
        JsonObject o = new JsonObject();
        o.addProperty("expression", ausdruck);
        o.addProperty("returnByValue", true);
        try {
            return dt.executeDevToolsMethod("Runtime.evaluate", o.toString()).handle((r, t) -> {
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
                case "Network.responseReceived" -> {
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
