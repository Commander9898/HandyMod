package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.CompletableFuture;
import org.cef.callback.CefCallback;
import org.cef.handler.CefResourceHandlerAdapter;
import org.cef.misc.IntRef;
import org.cef.misc.StringRef;
import org.cef.network.CefPostData;
import org.cef.network.CefPostDataElement;
import org.cef.network.CefRequest;
import org.cef.network.CefResponse;

/**
 * Das Gespräch zwischen {@code mediensource.js} und {@link MedienStrom}: Stücke annehmen (POST) und Umgewandeltes liefern
 * (GET), beides über eine geheime Adresse der Seite, die Chromium nie ins Internet schickt.
 */
final class StromAntwort extends CefResourceHandlerAdapter {
    private static final String WEG = "/strom?";

    private MedienStrom.Sitzung sitzung;
    private byte[] text = new byte[0];
    private int textAb;
    private int status = 200;
    private String art = "application/json";
    private volatile boolean weg;

    /** Gehört diese Adresse hierher? */
    static boolean zustaendig(String url) {
        int i = url.indexOf("/.handymod-");
        int q = i < 0 ? -1 : url.indexOf(WEG, i);
        return q > 0 && SeitenLeitung.bekannt(url.substring(i, q));
    }

    @Override
    public boolean processRequest(CefRequest anfrage, CefCallback weiter) {
        String url = anfrage.getURL();
        Map<String, String> f = frage(url.substring(url.indexOf(WEG) + WEG.length()));
        String id = f.getOrDefault("i", "");
        if (f.containsKey("s")) {
            MedienStrom m = MedienStrom.vorhanden(id);
            sitzung = m == null ? null : m.sitzung(Integer.parseInt(f.get("s")));
            if (sitzung == null) {
                status = 410;
            } else {
                art = sitzung.mime;
            }
            weiter.Continue();
            return true;
        }
        if (f.containsKey("z")) {
            MedienStrom m = MedienStrom.vorhanden(id);
            if (m != null) {
                m.schliessen();
            }
            text = "{\"s\":[],\"b\":[]}".getBytes(StandardCharsets.UTF_8);
            weiter.Continue();
            return true;
        }
        MedienStrom m = MedienStrom.holen(id);
        CompletableFuture<String> antwort;
        if (m.kaputt()) {
            antwort = CompletableFuture.failedFuture(new IllegalStateException("ffmpeg schafft diesen Stream nicht"));
        } else if (f.containsKey("e")) {
            antwort = m.schluss();
        } else if (f.containsKey("r")) {
            antwort = m.rest();
        } else {
            antwort = m.anhaengen(koerper(anfrage), Double.parseDouble(f.getOrDefault("v", "0")), f.containsKey("n"), f.containsKey("w"));
        }
        antwort.whenComplete((s, fehler) -> {
            if (fehler != null) {
                status = 422;
                text = String.valueOf(fehler.getMessage()).getBytes(StandardCharsets.UTF_8);
                art = "text/plain";
            } else {
                text = s.getBytes(StandardCharsets.UTF_8);
            }
            if (!weg) {
                weiter.Continue();
            }
        });
        return true;
    }

    private static byte[] koerper(CefRequest anfrage) {
        CefPostData p = anfrage.getPostData();
        if (p == null) {
            return new byte[0];
        }
        Vector<CefPostDataElement> teile = new Vector<>();
        p.getElements(teile);
        byte[] alles = new byte[teile.stream().mapToInt(CefPostDataElement::getBytesCount).sum()];
        int n = 0;
        for (CefPostDataElement t : teile) {
            int k = t.getBytesCount();
            byte[] b = n == 0 && k == alles.length ? alles : new byte[k];
            t.getBytes(k, b);
            if (b != alles) {
                System.arraycopy(b, 0, alles, n, k);
            }
            n += k;
        }
        return alles;
    }

    static Map<String, String> frage(String q) {
        Map<String, String> m = new HashMap<>();
        for (String t : q.split("&")) {
            int i = t.indexOf('=');
            if (i > 0) {
                m.put(t.substring(0, i), java.net.URLDecoder.decode(t.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        return m;
    }

    @Override
    public void getResponseHeaders(CefResponse antwort, IntRef laenge, StringRef umleitung) {
        antwort.setStatus(status);
        antwort.setMimeType(art.split(";")[0]);
        antwort.setHeaderMap(Map.of("Cache-Control", "no-store", "X-Content-Type-Options", "nosniff"));
        laenge.set(sitzung != null ? -1 : text.length);
    }

    @Override
    public boolean readResponse(byte[] ziel, int anzahl, IntRef gelesen, CefCallback weiter) {
        if (sitzung != null) {
            int n = sitzung.lesen(ziel, anzahl, () -> {
                if (!weg) {
                    weiter.Continue();
                }
            });
            gelesen.set(Math.max(0, n));
            return n >= 0;
        }
        int n = Math.min(anzahl, text.length - textAb);
        System.arraycopy(text, textAb, ziel, 0, Math.max(0, n));
        textAb += n;
        gelesen.set(Math.max(0, n));
        return n > 0;
    }

    @Override
    public void cancel() {
        weg = true;
        if (sitzung != null) {
            sitzung.leserWeg();
            HandyErweiterung.LOG.debug("[HandyErweiterung] Stream-Sitzung {}: Seite liest nicht mehr", sitzung.nummer);
        }
    }
}
