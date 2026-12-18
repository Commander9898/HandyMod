package de.ja45.handy.erweiterung.networking;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Textformat der Family-Link-Nachrichten. Sie werden als private Nachricht (/msg) verschickt:
 *
 * <pre>FL1 &lt;absender&gt; &lt;zeit-base36&gt; &lt;typ+daten&gt; &lt;signatur&gt;</pre>
 *
 * Die Signatur ist HMAC-SHA256 über "FL1|absender|empfänger|zeit|inhalt".
 * Weil der Empfänger in der Signatur steckt, kann eine abgefangene Nachricht nicht an
 * einen anderen Spieler umgeleitet werden.
 *
 * Nachrichtentypen:
 * <ul>
 *   <li>j – Beitrittsanfrage (signiert mit dem Einladungscode)</li>
 *   <li>a – Beitritt angenommen, enthält verschlüsselten Verbindungsschlüssel (signiert mit Code)</li>
 *   <li>p – Verwalter sendet Sperrmaske an Mitglied</li>
 *   <li>s – Mitglied meldet angewendete Maske und Pause-Status</li>
 *   <li>q – Statusabfrage (Daten: Rolle des Absenders, v oder m)</li>
 *   <li>x – Verbindung beendet (Daten: Rolle des Absenders, v oder m)</li>
 * </ul>
 */
public final class Protokoll {
    public static final String KENNUNG = "FL1";
    public static final int MAX_INHALT = 64;

    /** Sucht eine Family-Link-Nachricht irgendwo in einem Chattext (Server formatieren /msg unterschiedlich). */
    private static final Pattern MUSTER = Pattern.compile(
            "FL1 ([A-Za-z0-9_]{1,16}) ([0-9a-z]{1,13}) ([a-z][a-z0-9.]{0," + (MAX_INHALT - 1) + "}) ([A-Za-z0-9_-]{22})(?![A-Za-z0-9_-])");

    /** Grober Vorfilter: enthält der Text überhaupt etwas, das wie Family Link aussieht? */
    private static final Pattern KANDIDAT = Pattern.compile("FL1 [A-Za-z0-9_]{1,16} [0-9a-z]{1,13} [a-z]");

    private Protokoll() {
    }

    public static boolean siehtAusWieFamilyLink(String text) {
        return text != null && KANDIDAT.matcher(text).find();
    }

    public static Optional<Nachricht> finden(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher m = MUSTER.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        long zeit;
        try {
            zeit = Long.parseLong(m.group(2), 36);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return Optional.of(new Nachricht(m.group(1), zeit, m.group(3), m.group(4)));
    }

    public static String signaturDaten(String absender, String empfaenger, long zeit, String inhalt) {
        return KENNUNG + "|" + absender.toLowerCase(Locale.ROOT) + "|" + empfaenger.toLowerCase(Locale.ROOT)
                + "|" + Long.toString(zeit, 36) + "|" + inhalt;
    }

    public static String bauen(byte[] schluessel, String absender, String empfaenger, long zeit, String inhalt) {
        if (!gueltigerInhalt(inhalt)) {
            throw new IllegalArgumentException("Ungültiger Inhalt: " + inhalt);
        }
        if (!gueltigerName(absender) || !gueltigerName(empfaenger)) {
            throw new IllegalArgumentException("Ungültiger Spielername");
        }
        String sig = Krypto.signatur(schluessel, signaturDaten(absender, empfaenger, zeit, inhalt));
        return KENNUNG + " " + absender + " " + Long.toString(zeit, 36) + " " + inhalt + " " + sig;
    }

    public static boolean pruefen(byte[] schluessel, Nachricht n, String empfaenger) {
        return Krypto.signaturPasst(schluessel, signaturDaten(n.absender(), empfaenger, n.zeit(), n.inhalt()), n.signatur());
    }

    public static boolean gueltigerName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    public static boolean gueltigerInhalt(String inhalt) {
        return inhalt != null && inhalt.matches("[a-z][a-z0-9.]{0," + (MAX_INHALT - 1) + "}");
    }

    public static String maskeKodieren(int maske) {
        return Integer.toString(maske, 36);
    }

    /** Liefert -1 bei ungültiger Eingabe. */
    public static int maskeDekodieren(String s) {
        if (s == null || s.isEmpty() || s.length() > 6) {
            return -1;
        }
        try {
            int v = Integer.parseInt(s, 36);
            return v < 0 ? -1 : v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
