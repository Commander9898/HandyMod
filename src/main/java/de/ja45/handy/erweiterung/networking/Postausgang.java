package de.ja45.handy.erweiterung.networking;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Warteschlange für ausgehende Nachrichten.
 *
 * - Nachrichten an Offline-Spieler bleiben liegen, bis der Spieler online ist.
 * - Pro Empfänger und Schlüssel (z. B. Typ "p") wird nur die neueste Nachricht gehalten.
 * - Zwischen zwei gesendeten Nachrichten liegt ein Mindestabstand, damit der Server
 *   uns nicht wegen Chat-Spam kickt.
 * - Die Signatur wird erst beim tatsächlichen Senden erzeugt (frischer Zeitstempel).
 */
public final class Postausgang {
    /** Erzeugt beim Senden die fertige, signierte Zeile. Null = verwerfen. */
    @FunctionalInterface
    public interface Erzeuger {
        String erzeugen(long zeit);
    }

    private record Eintrag(String empfaenger, Erzeuger erzeuger, long angelegt, long verfaelltNach) {
    }

    private final Map<String, Eintrag> eintraege = new LinkedHashMap<>();
    private final long mindestAbstandMs;
    private long letztesSenden = Long.MIN_VALUE / 2;
    private long letzteZeit;

    public Postausgang(long mindestAbstandMs) {
        this.mindestAbstandMs = mindestAbstandMs;
    }

    public void einreihen(String empfaenger, String schluessel, Erzeuger erzeuger, long jetzt, long lebensdauerMs) {
        String k = empfaenger.toLowerCase(Locale.ROOT) + "|" + schluessel;
        eintraege.remove(k);
        eintraege.put(k, new Eintrag(empfaenger, erzeuger, jetzt, lebensdauerMs <= 0 ? Long.MAX_VALUE : jetzt + lebensdauerMs));
    }

    public void entfernenFuer(String empfaenger) {
        String p = empfaenger.toLowerCase(Locale.ROOT) + "|";
        eintraege.keySet().removeIf(k -> k.startsWith(p));
    }

    public void entfernen(String empfaenger, String schluessel) {
        eintraege.remove(empfaenger.toLowerCase(Locale.ROOT) + "|" + schluessel);
    }

    public int groesse() {
        return eintraege.size();
    }

    public boolean wartetAuf(String empfaenger, String schluessel) {
        return eintraege.containsKey(empfaenger.toLowerCase(Locale.ROOT) + "|" + schluessel);
    }

    /** Streng steigender Zeitstempel, damit der Empfänger Wiederholungen erkennen kann. */
    public long naechsteZeit(long jetzt) {
        letzteZeit = Math.max(jetzt, letzteZeit + 1);
        return letzteZeit;
    }

    /**
     * Versucht höchstens eine Nachricht zu senden.
     *
     * @return Liste der Empfänger, deren Nachricht in diesem Aufruf gesendet wurde (0 oder 1)
     */
    public List<String> abarbeiten(Transport transport, long jetzt) {
        List<String> gesendet = new ArrayList<>(1);
        Iterator<Map.Entry<String, Eintrag>> it = eintraege.entrySet().iterator();
        while (it.hasNext()) {
            Eintrag e = it.next().getValue();
            if (jetzt > e.verfaelltNach()) {
                it.remove();
            }
        }
        if (jetzt - letztesSenden < mindestAbstandMs) {
            return gesendet;
        }
        if (transport.meinName() == null) {
            return gesendet;
        }
        it = eintraege.entrySet().iterator();
        while (it.hasNext()) {
            Eintrag e = it.next().getValue();
            if (!transport.istOnline(e.empfaenger())) {
                continue;
            }
            String zeile = e.erzeuger().erzeugen(naechsteZeit(jetzt));
            if (zeile == null) {
                it.remove();
                continue;
            }
            if (transport.senden(e.empfaenger(), zeile)) {
                it.remove();
                letztesSenden = jetzt;
                gesendet.add(e.empfaenger());
            }
            // Bei Fehlschlag bleibt der Eintrag liegen und wird später erneut versucht.
            break;
        }
        return gesendet;
    }
}
