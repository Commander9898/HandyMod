package de.ja45.handy.erweiterung.browser;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.cef.callback.CefCallback;
import org.cef.callback.CefResourceSkipCallback;
import org.cef.handler.CefResourceHandlerAdapter;
import org.cef.misc.IntRef;
import org.cef.misc.LongRef;
import org.cef.misc.StringRef;
import org.cef.network.CefRequest;
import org.cef.network.CefResponse;

/**
 * Liefert ein umgewandeltes Video, auch wenn es noch erzeugt wird: Was fehlt, kommt, sobald ffmpeg es geschrieben hat.
 * Damit Chromium von Anfang an spulen kann, hat jedes Video gleich eine feste Größe ({@link VideoUmwandler#zusage}); hinter
 * dem echten Ende kommt dann ein leerer Block. Ist die Länge des Videos unbekannt, bleibt es ein Strom ohne Größe.
 */
final class VideoLieferung extends CefResourceHandlerAdapter {
    private final String url;
    private final Map<String, String> kopf;
    private VideoUmwandler.Auftrag auftrag;
    private RandomAccessFile datei;
    private long pos;
    private long ende = -1; // exklusiv; -1 = so weit es geht
    private long gesamt = -1; // -1 = noch unbekannt
    private long von;
    private boolean bereich;
    private boolean strom;
    /** Chromium hat den Anfang aus einer früheren Umwandlung; die neue Datei passt nicht dazu. */
    private boolean veraltet;
    private volatile boolean abgebrochen;
    private boolean gezaehlt;

    VideoLieferung(String url, Map<String, String> kopf) {
        this.url = url;
        this.kopf = kopf;
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        auftrag = VideoUmwandler.auftrag(url, kopf);
        auftrag.leser.incrementAndGet();
        gezaehlt = true;
        boolean warten = !auftrag.start.isDone();
        if (warten) {
            VideoUmwandler.LAUFEND.incrementAndGet();
            auftrag.start.whenComplete((v, t) -> VideoUmwandler.LAUFEND.decrementAndGet());
        }
        String range = kopf.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase("Range")).map(Map.Entry::getValue).findFirst().orElse(null);
        auftrag.start.whenComplete((v, t) -> {
            if (abgebrochen) {
                return;
            }
            try {
                if (!auftrag.fehler) {
                    datei = new RandomAccessFile(auftrag.datei.toFile(), "r");
                    strom = !auftrag.fertig;
                    gesamt = auftrag.gesamt > 0 ? auftrag.gesamt : strom ? -1 : datei.length();
                    long[] r = VideoUmwandler.bereich(range, gesamt < 0 ? 1L << 40 : gesamt);
                    if (r != null && (gesamt >= 0 || r[0] > 0)) {
                        bereich = true;
                        von = r[0];
                        pos = r[0];
                        ende = r[1] + 1;
                        veraltet = strom && pos > 0 && auftrag.abgeholt == 0;
                        if (strom && pos > auftrag.abgeholt) {
                            auftrag.abgeholt = pos; // sonst wartet die Umwandlung auf Chromium und Chromium auf sie
                        }
                    } else {
                        ende = gesamt;
                    }
                }
            } catch (IOException e) {
                auftrag.fehler = true;
            }
            callback.Continue();
        });
        return true;
    }

    @Override
    public void getResponseHeaders(CefResponse response, IntRef laenge, StringRef umleitung) {
        if (auftrag == null || auftrag.fehler || datei == null) {
            response.setStatus(502);
            response.setStatusText("Video konnte nicht umgewandelt werden");
            laenge.set(0);
            return;
        }
        if (veraltet) {
            response.setStatus(410);
            response.setStatusText("Video wird neu umgewandelt");
            laenge.set(0);
            return;
        }
        response.setMimeType(auftrag.mime);
        Map<String, String> h = new HashMap<>();
        String[] frei = auftrag.freigabe.split(" ");
        if (!frei[0].isEmpty()) {
            h.put("Access-Control-Allow-Origin", frei[0]);
            h.put("Vary", "Origin");
            if (frei.length > 1) {
                h.put("Access-Control-Allow-Credentials", "true");
            }
        }
        h.put("Cache-Control", "no-store");
        response.setStatus(bereich ? 206 : 200);
        if (bereich) {
            h.put("Content-Range", "bytes " + von + "-" + (ende - 1) + "/" + (gesamt < 0 ? "*" : gesamt));
        }
        h.put("Accept-Ranges", bereich || gesamt >= 0 ? "bytes" : "none");
        laenge.set(gesamt < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, ende - pos));
        response.setHeaderMap(h);
    }

    /**
     * Chromium fragt bei jedem Abruf ab einer Stelle mitten im Video hier nach, ob es bis dorthin überspringen darf. Wir
     * stehen durch den Range-Kopf schon dort. Ohne diese Zusage bricht es ab, und Spulen geht nicht.
     */
    @Override
    public boolean skip(long anzahl, LongRef uebersprungen, CefResourceSkipCallback callback) {
        uebersprungen.set(anzahl);
        return true;
    }

    @Override
    public boolean readResponse(byte[] ziel, int anzahl, IntRef gelesen, CefCallback callback) {
        try {
            if (datei == null || veraltet || ende >= 0 && pos >= ende) {
                gelesen.set(0);
                leserWeg();
                return false;
            }
            boolean waechst = strom && auftrag.wird; // vor der Länge lesen, sonst fehlt vielleicht das letzte Stück
            long da = datei.length();
            int n = (int) Math.min(anzahl, (ende < 0 ? da : Math.min(ende, da)) - pos);
            if (n > 0) {
                datei.seek(pos);
                n = datei.read(ziel, 0, n);
            } else if (waechst) {
                // ffmpeg schreibt noch: gleich wieder nachsehen
                gelesen.set(0);
                CompletableFuture.delayedExecutor(15, TimeUnit.MILLISECONDS, VideoUmwandler.ARBEIT).execute(callback::Continue);
                return true;
            } else if (auftrag.fertig && pos < ende) {
                // hinter dem echten Ende: ein leerer Block bis zur zugesagten Größe
                n = (int) Math.min(anzahl, ende - pos);
                byte[] kopfBlock = VideoUmwandler.fuellung(gesamt - da);
                for (int i = 0; i < n; i++) {
                    long stelle = pos - da + i;
                    ziel[i] = stelle < kopfBlock.length ? kopfBlock[(int) stelle] : 0;
                }
            }
            if (n <= 0) {
                gelesen.set(0);
                leserWeg();
                return false; // fertig
            }
            pos += n;
            if (pos <= da && pos > auftrag.abgeholt) {
                auftrag.abgeholt = pos;
            }
            auftrag.benutzt = System.currentTimeMillis();
            gelesen.set(n);
            return true;
        } catch (IOException e) {
            gelesen.set(0);
            return false;
        }
    }

    private synchronized void leserWeg() {
        if (gezaehlt) {
            gezaehlt = false;
            auftrag.leser.decrementAndGet();
            auftrag.benutzt = System.currentTimeMillis();
        }
    }

    @Override
    public void cancel() {
        abgebrochen = true;
        leserWeg();
        try {
            if (datei != null) {
                datei.close();
            }
        } catch (IOException ignored) {
            // egal
        }
    }
}
