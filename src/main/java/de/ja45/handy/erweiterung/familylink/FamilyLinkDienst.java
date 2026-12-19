package de.ja45.handy.erweiterung.familylink;

import de.ja45.handy.erweiterung.networking.Krypto;
import de.ja45.handy.erweiterung.networking.Nachricht;
import de.ja45.handy.erweiterung.networking.Postausgang;
import de.ja45.handy.erweiterung.networking.Protokoll;
import de.ja45.handy.erweiterung.networking.Transport;
import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import de.ja45.handy.erweiterung.storage.FamilyLinkDaten;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Die komplette Family-Link-Logik ohne Minecraft-Abhängigkeit.
 *
 * Ablauf einer Verbindung:
 * <ol>
 *   <li>A erstellt mit /fam einen Code (5 Minuten gültig, einmal verwendbar).</li>
 *   <li>A sagt B den Code. B gibt Name von A und Code ein – das ist B's Zustimmung.</li>
 *   <li>B schickt "j" an A, signiert mit einem aus dem Code abgeleiteten Schlüssel.</li>
 *   <li>A prüft die Signatur gegen seine gültigen Codes, markiert den Code als benutzt,
 *       erzeugt einen Verbindungsschlüssel und schickt ihn verschlüsselt mit "a" zurück.</li>
 *   <li>Ab jetzt sind beide verbunden: A ist VERWALTER, B ist MITGLIED.</li>
 * </ol>
 *
 * Sicherheit und Transparenz:
 * <ul>
 *   <li>Einschränkungen werden ausschließlich auf dem Client des Mitglieds angewendet, das zugestimmt hat.</li>
 *   <li>Das Mitglied sieht jederzeit, was gesperrt ist und von wem, und kann pausieren oder trennen.</li>
 *   <li>Jede Änderung wird dem Mitglied angezeigt.</li>
 * </ul>
 */
public final class FamilyLinkDienst {
    public static final long EINLADUNG_GUELTIG_MS = 5 * 60_000L;
    public static final long BEITRITT_TIMEOUT_MS = 20_000L;
    /** Erlaubte Uhrabweichung zwischen zwei Clients. */
    public static final long MAX_ABWEICHUNG_MS = 15 * 60_000L;
    public static final long SENDE_ABSTAND_MS = 1_200L;
    public static final long ONLINE_PRUEFUNG_MS = 2_000L;
    public static final long WIEDERHOLUNG_MS = 30_000L;
    /** Wie lange eine Trennungsnachricht an einen Offline-Spieler aufbewahrt wird (nur solange das Spiel läuft). */
    public static final long TRENNUNG_LEBENSDAUER_MS = 7L * 24 * 60 * 60_000L;

    private final Transport transport;
    private final LongSupplier uhr;
    private final FamilyLinkDaten daten;
    private final Runnable speichern;
    private final Consumer<Hinweis> hinweise;
    private final Einladungen einladungen = new Einladungen(EINLADUNG_GUELTIG_MS);
    private final Postausgang postausgang = new Postausgang(SENDE_ABSTAND_MS);
    private final Map<String, Boolean> online = new HashMap<>();
    private final Map<String, Long> letzteWiederholung = new HashMap<>();

    private Beitritt beitritt;
    private boolean aktiv = true;
    private long letztePruefung = Long.MIN_VALUE / 2;
    private int ungueltig;

    private record Beitritt(String name, byte[] schluessel, long frist) {
    }

    public FamilyLinkDienst(Transport transport, LongSupplier uhr, FamilyLinkDaten daten, Runnable speichern,
                            Consumer<Hinweis> hinweise) {
        this.transport = transport;
        this.uhr = uhr;
        this.daten = daten.pruefen();
        this.speichern = speichern;
        this.hinweise = hinweise;
    }

    // ------------------------------------------------------------------ Zustand

    public FamilyLinkDaten daten() {
        return daten;
    }

    public boolean aktiv() {
        return aktiv;
    }

    /**
     * Aktiviert/deaktiviert Family Link (z. B. wenn die App deinstalliert wird).
     * Beim Deaktivieren erfahren die Verwalter, dass die Einschränkungen pausiert sind.
     */
    public void setAktiv(boolean neu) {
        if (aktiv == neu) {
            return;
        }
        if (!neu) {
            for (Verbindung v : daten.verbindungen) {
                if (v.istMitglied() && !v.beendet) {
                    statusEinreihen(v, true);
                }
            }
            beitritt = null;
            einladungen.alleZurueckziehen();
        }
        aktiv = neu;
        if (neu) {
            online.clear();
            for (Verbindung v : daten.verbindungen) {
                if (!v.beendet) {
                    abfrageEinreihen(v);
                    if (v.istMitglied()) {
                        statusEinreihen(v, v.pausiert);
                    }
                }
            }
        }
    }

    public List<Verbindung> verbindungen() {
        return Collections.unmodifiableList(daten.verbindungen);
    }

    /** Personen, die ich verwalte. */
    public List<Verbindung> mitglieder() {
        List<Verbindung> r = new ArrayList<>();
        for (Verbindung v : daten.verbindungen) {
            if (v.istVerwalter()) {
                r.add(v);
            }
        }
        return r;
    }

    /** Personen, die mich verwalten. */
    public List<Verbindung> verwalter() {
        List<Verbindung> r = new ArrayList<>();
        for (Verbindung v : daten.verbindungen) {
            if (v.istMitglied()) {
                r.add(v);
            }
        }
        return r;
    }

    public Optional<Verbindung> finden(String name, Rolle rolle) {
        for (Verbindung v : daten.verbindungen) {
            if (v.gleich(name, rolle)) {
                return Optional.of(v);
            }
        }
        return Optional.empty();
    }

    public boolean istOnline(String name) {
        return name != null && transport.istOnline(name);
    }

    public Optional<Einladung> aktuelleEinladung() {
        return einladungen.neueste(uhr.getAsLong());
    }

    public Optional<String> laufenderBeitritt() {
        return beitritt == null ? Optional.empty() : Optional.of(beitritt.name());
    }

    public int ausstehendeNachrichten() {
        return postausgang.groesse();
    }

    /** Anzahl verworfener (gefälschter, veralteter, kaputter) Nachrichten seit dem Start. */
    public int ungueltigeNachrichten() {
        return ungueltig;
    }

    /** Vereinigung aller Sperren, die MICH gerade wirklich betreffen. */
    public int wirksameSperren() {
        if (!aktiv) {
            return Sperrmaske.KEINE;
        }
        int m = 0;
        for (Verbindung v : daten.verbindungen) {
            if (v.schraenktMichEin()) {
                m |= Sperrmaske.bereinigen(v.gesperrt);
            }
        }
        return m;
    }

    /** Wer sperrt diese Aktion gerade bei mir? */
    public List<String> sperrQuellen(Berechtigung b) {
        List<String> r = new ArrayList<>();
        if (!aktiv) {
            return r;
        }
        for (Verbindung v : daten.verbindungen) {
            if (v.schraenktMichEin() && Sperrmaske.gesperrt(v.gesperrt, b)) {
                r.add(v.name);
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ Aktionen

    /** Erstellt einen neuen Einladungscode (/fam). */
    public Einladung einladungErstellen() {
        if (!aktiv) {
            throw new IllegalStateException("Family Link ist nicht installiert.");
        }
        if (transport.meinName() == null) {
            throw new IllegalStateException("Verbinde zuerst den Messenger-Server (Messenger → oben links auf dein Bitmoji).");
        }
        return einladungen.erstellen(uhr.getAsLong());
    }

    /**
     * Tritt mit einem Code bei. Die Eingabe des Codes ist die ausdrückliche Zustimmung.
     *
     * @return null bei Erfolg (Anfrage verschickt), sonst eine Fehlermeldung
     */
    public String beitreten(String verwalterName, String codeEingabe) {
        if (!aktiv) {
            return "Family Link ist nicht installiert.";
        }
        String ich = transport.meinName();
        if (ich == null) {
            return "Nicht mit dem Messenger-Server verbunden.";
        }
        if (verwalterName == null || !Protokoll.gueltigerName(verwalterName.trim())) {
            return "Ungültiger Spielername.";
        }
        String name = verwalterName.trim();
        if (name.equalsIgnoreCase(ich)) {
            return "Du kannst nicht deinen eigenen Code verwenden.";
        }
        String norm = Einladungen.normalisieren(codeEingabe);
        if (norm == null) {
            return "Der Code muss " + Einladungen.LAENGE + " Zeichen haben (z. B. K7M2-QX9P).";
        }
        if (!transport.istOnline(name)) {
            return name + " ist gerade nicht online.";
        }
        long jetzt = uhr.getAsLong();
        byte[] schluessel = Krypto.einladungsSchluessel(norm);
        beitritt = new Beitritt(name, schluessel, jetzt + BEITRITT_TIMEOUT_MS);
        final String empfaenger = name;
        postausgang.einreihen(empfaenger, "j", zeit -> {
            String me = transport.meinName();
            return me == null ? null : Protokoll.bauen(schluessel, me, empfaenger, zeit, "j");
        }, jetzt, BEITRITT_TIMEOUT_MS);
        return null;
    }

    public void beitrittAbbrechen() {
        if (beitritt != null) {
            postausgang.entfernenFuer(beitritt.name());
            beitritt = null;
        }
    }

    /** Verwalter: eine Berechtigung für ein Mitglied umschalten. */
    public boolean berechtigungSetzen(String name, Berechtigung b, boolean erlaubt) {
        Optional<Verbindung> o = finden(name, Rolle.VERWALTER);
        if (o.isEmpty() || o.get().beendet || !aktiv) {
            return false;
        }
        Verbindung v = o.get();
        int neu = Sperrmaske.setzen(v.gesperrt, b, erlaubt);
        if (neu == v.gesperrt) {
            return true;
        }
        v.gesperrt = neu;
        speichern.run();
        maskeEinreihen(v);
        return true;
    }

    /** Verwalter: komplette Maske setzen. */
    public boolean maskeSetzen(String name, int maske) {
        Optional<Verbindung> o = finden(name, Rolle.VERWALTER);
        if (o.isEmpty() || o.get().beendet || !aktiv) {
            return false;
        }
        Verbindung v = o.get();
        int neu = Sperrmaske.bereinigen(maske);
        if (neu != v.gesperrt) {
            v.gesperrt = neu;
            speichern.run();
            maskeEinreihen(v);
        }
        return true;
    }

    /** Mitglied: Einschränkungen einer Person pausieren oder wieder befolgen. */
    public boolean pausieren(String verwalterName, boolean pause) {
        Optional<Verbindung> o = finden(verwalterName, Rolle.MITGLIED);
        if (o.isEmpty() || o.get().beendet) {
            return false;
        }
        Verbindung v = o.get();
        if (v.pausiert != pause) {
            v.pausiert = pause;
            speichern.run();
            if (aktiv) {
                statusEinreihen(v, pause);
            }
        }
        return true;
    }

    /** Mitglied: alle Einschränkungen auf einmal pausieren oder wieder befolgen. */
    public int allePausieren(boolean pause) {
        int n = 0;
        for (Verbindung v : daten.verbindungen) {
            if (v.istMitglied() && !v.beendet && v.pausiert != pause) {
                v.pausiert = pause;
                if (aktiv) {
                    statusEinreihen(v, pause);
                }
                n++;
            }
        }
        if (n > 0) {
            speichern.run();
        }
        return n;
    }

    /** Beendet eine Verbindung. Sie bleibt als "beendet" in der Liste, bis sie entfernt wird. */
    public boolean trennen(String name, Rolle rolle) {
        Optional<Verbindung> o = finden(name, rolle);
        if (o.isEmpty()) {
            return false;
        }
        Verbindung v = o.get();
        if (!v.beendet) {
            trennungEinreihen(v);
            v.beendet = true;
            v.beendetGrund = "Von dir beendet";
            speichern.run();
        }
        return true;
    }

    /** Entfernt eine Person aus der Liste. Eine noch aktive Verbindung wird dabei beendet. */
    public boolean entfernen(String name, Rolle rolle) {
        Optional<Verbindung> o = finden(name, rolle);
        if (o.isEmpty()) {
            return false;
        }
        Verbindung v = o.get();
        if (!v.beendet) {
            trennungEinreihen(v);
        }
        daten.verbindungen.remove(v);
        if (v.name.equalsIgnoreCase(daten.ausgewaehlt)) {
            daten.ausgewaehlt = null;
        }
        speichern.run();
        return true;
    }

    public void auswaehlen(String name) {
        daten.ausgewaehlt = name;
        speichern.run();
    }

    public void flusterBefehlSetzen(String befehl) {
        String b = befehl == null ? "" : befehl.trim();
        if (b.startsWith("/")) {
            b = b.substring(1);
        }
        if (!b.matches("[a-zA-Z0-9_:]{1,32}")) {
            throw new IllegalArgumentException("Ungültiger Befehl: " + befehl);
        }
        daten.flusterBefehl = b;
        speichern.run();
    }

    /** Fragt bei allen verbundenen Personen den aktuellen Stand ab. */
    public void synchronisieren() {
        for (Verbindung v : daten.verbindungen) {
            if (!v.beendet) {
                abfrageEinreihen(v);
                if (v.istVerwalter()) {
                    maskeEinreihen(v);
                } else {
                    statusEinreihen(v, v.pausiert);
                }
            }
        }
    }

    /** Beim Betreten eines Servers aufrufen. */
    public void beimBetreten() {
        online.clear();
        letztePruefung = Long.MIN_VALUE / 2;
    }

    /** Beim Verlassen eines Servers aufrufen. */
    public void beimVerlassen() {
        beitritt = null;
        online.clear();
    }

    // ------------------------------------------------------------------ Takt

    /** Etwa einmal pro Client-Tick aufrufen. */
    public void tick() {
        long jetzt = uhr.getAsLong();
        if (beitritt != null && jetzt > beitritt.frist()) {
            String n = beitritt.name();
            beitritt = null;
            postausgang.entfernenFuer(n);
            hinweise.accept(Hinweis.fehler("Keine Antwort von " + n + ". Code falsch oder abgelaufen, oder "
                    + n + " hat die Mod nicht."));
        }
        if (transport.meinName() == null) {
            return;
        }
        if (jetzt - letztePruefung >= ONLINE_PRUEFUNG_MS) {
            letztePruefung = jetzt;
            onlinePruefen(jetzt);
        }
        postausgang.abarbeiten(transport, jetzt);
    }

    private void onlinePruefen(long jetzt) {
        if (!aktiv) {
            return;
        }
        for (Verbindung v : daten.verbindungen) {
            if (v.beendet) {
                continue;
            }
            String k = schluessel(v);
            boolean jetztOnline = transport.istOnline(v.name);
            Boolean vorher = online.put(k, jetztOnline);
            if (jetztOnline && (vorher == null || !vorher)) {
                // Person ist (wieder) da: Stand abgleichen.
                abfrageEinreihen(v);
                if (v.istVerwalter() && !v.synchronisiert()) {
                    maskeEinreihen(v);
                } else if (v.istMitglied()) {
                    statusEinreihen(v, v.pausiert);
                }
                letzteWiederholung.put(k, jetzt);
            } else if (jetztOnline && v.istVerwalter() && !v.synchronisiert()) {
                long zuletzt = letzteWiederholung.getOrDefault(k, 0L);
                if (jetzt - zuletzt >= WIEDERHOLUNG_MS && !postausgang.wartetAuf(v.name, "p")) {
                    maskeEinreihen(v);
                    letzteWiederholung.put(k, jetzt);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Empfang

    /**
     * Verarbeitet einen empfangenen Chattext.
     *
     * @param text               der komplette angezeigte Text der Nachricht
     * @param gepruefterAbsender vom Server bestätigter Absendername (Vanilla-/msg), sonst null
     * @return true, wenn es eine Family-Link-Nachricht war und sie im Chat versteckt werden soll
     */
    public boolean verarbeiten(String text, String gepruefterAbsender) {
        if (!Protokoll.siehtAusWieFamilyLink(text)) {
            return false;
        }
        Optional<Nachricht> on = Protokoll.finden(text);
        if (on.isEmpty()) {
            ungueltig++;
            return true;
        }
        Nachricht n = on.get();
        String ich = transport.meinName();
        if (ich == null) {
            return true;
        }
        if (n.absender().equalsIgnoreCase(ich)) {
            return true; // Echo unserer eigenen /msg ("Du flüsterst …")
        }
        if (gepruefterAbsender != null && !gepruefterAbsender.equalsIgnoreCase(n.absender())) {
            ungueltig++;
            return true;
        }
        long jetzt = uhr.getAsLong();
        if (Math.abs(jetzt - n.zeit()) > MAX_ABWEICHUNG_MS) {
            ungueltig++;
            return true;
        }
        if (!aktiv && n.typ() != 'x') {
            return true;
        }
        try {
            switch (n.typ()) {
                case 'j' -> beitrittEmpfangen(n, ich, jetzt);
                case 'a' -> annahmeEmpfangen(n, ich, jetzt);
                case 'p' -> maskeEmpfangen(n, ich, jetzt);
                case 's' -> statusEmpfangen(n, ich, jetzt);
                case 'q' -> abfrageEmpfangen(n, ich, jetzt);
                case 'x' -> trennungEmpfangen(n, ich, jetzt);
                default -> ungueltig++;
            }
        } catch (RuntimeException e) {
            ungueltig++;
        }
        return true;
    }

    private void beitrittEmpfangen(Nachricht n, String ich, long jetzt) {
        if (!n.daten().isEmpty()) {
            ungueltig++;
            return;
        }
        Einladung treffer = null;
        for (Einladung e : einladungen.gueltige(jetzt)) {
            if (Protokoll.pruefen(e.schluessel(), n, ich)) {
                treffer = e;
                break;
            }
        }
        if (treffer == null) {
            ungueltig++;
            return;
        }
        treffer.benutzen(n.absender());
        einladungen.aufraeumen(jetzt);

        Optional<Verbindung> alt = finden(n.absender(), Rolle.VERWALTER);
        alt.ifPresent(daten.verbindungen::remove);
        String schluesselHex = Krypto.neuerSchluessel();
        Verbindung v = new Verbindung(n.absender(), Rolle.VERWALTER, schluesselHex, jetzt);
        v.gesperrt = alt.map(a -> a.gesperrt).orElse(Sperrmaske.KEINE);
        v.letzterEingang = 0;
        daten.verbindungen.add(v);
        online.put(schluessel(v), true);
        speichern.run();

        final byte[] codeSchluessel = treffer.schluessel();
        final String mitglied = n.absender();
        final byte[] verbindungsSchluessel = Krypto.ausHex(schluesselHex);
        postausgang.einreihen(mitglied, "a", zeit -> {
            String me = transport.meinName();
            if (me == null) {
                return null;
            }
            byte[] verschluesselt = Krypto.xorBlock(codeSchluessel, mitglied.toLowerCase(Locale.ROOT) + "|" + zeit,
                    verbindungsSchluessel);
            return Protokoll.bauen(codeSchluessel, me, mitglied, zeit, "a" + Krypto.zuHex(verschluesselt));
        }, jetzt, 60_000L);
        if (v.gesperrt != 0) {
            maskeEinreihen(v);
        }
        hinweise.accept(Hinweis.erfolg(mitglied + " ist jetzt mit dir per Family Link verbunden."));
    }

    private void annahmeEmpfangen(Nachricht n, String ich, long jetzt) {
        Beitritt b = beitritt;
        if (b == null || !b.name().equalsIgnoreCase(n.absender())) {
            ungueltig++;
            return;
        }
        if (!Protokoll.pruefen(b.schluessel(), n, ich)) {
            ungueltig++;
            return;
        }
        String hex = n.daten();
        if (!Krypto.istSchluessel(hex)) {
            ungueltig++;
            return;
        }
        byte[] klar = Krypto.xorBlock(b.schluessel(), ich.toLowerCase(Locale.ROOT) + "|" + n.zeit(), Krypto.ausHex(hex));
        beitritt = null;

        finden(n.absender(), Rolle.MITGLIED).ifPresent(daten.verbindungen::remove);
        Verbindung v = new Verbindung(n.absender(), Rolle.MITGLIED, Krypto.zuHex(klar), jetzt);
        v.letzterEingang = n.zeit();
        daten.verbindungen.add(v);
        online.put(schluessel(v), true);
        speichern.run();
        statusEinreihen(v, false);
        hinweise.accept(Hinweis.erfolg("Verbunden! " + n.absender()
                + " kann jetzt deine Berechtigungen einstellen. Du siehst sie in der Family-Link-App und kannst sie jederzeit pausieren."));
    }

    /** Prüft Signatur und Reihenfolge einer Nachricht innerhalb einer bestehenden Verbindung. */
    private Verbindung pruefenFuer(Nachricht n, String ich, Rolle meineRolle) {
        Optional<Verbindung> o = finden(n.absender(), meineRolle);
        if (o.isEmpty()) {
            ungueltig++;
            return null;
        }
        Verbindung v = o.get();
        if (v.beendet) {
            return null;
        }
        if (!Protokoll.pruefen(Krypto.ausHex(v.schluessel), n, ich)) {
            ungueltig++;
            return null;
        }
        if (n.zeit() <= v.letzterEingang) {
            ungueltig++; // Wiederholung oder veraltet
            return null;
        }
        v.letzterEingang = n.zeit();
        v.letzterKontakt = uhr.getAsLong();
        return v;
    }

    private void maskeEmpfangen(Nachricht n, String ich, long jetzt) {
        int maske = Protokoll.maskeDekodieren(n.daten());
        if (maske < 0) {
            ungueltig++;
            return;
        }
        Verbindung v = pruefenFuer(n, ich, Rolle.MITGLIED);
        if (v == null) {
            return;
        }
        int neu = Sperrmaske.bereinigen(maske);
        int alt = v.gesperrt;
        v.gesperrt = neu;
        speichern.run();
        statusEinreihen(v, v.pausiert);
        if (alt != neu) {
            String gesperrt = Sperrmaske.beschreiben(neu);
            hinweise.accept(Hinweis.info(v.name + " hat deine Berechtigungen geändert. Gesperrt: " + gesperrt
                    + (v.pausiert ? " (pausiert – gilt gerade nicht)" : "")));
        }
    }

    private void statusEmpfangen(Nachricht n, String ich, long jetzt) {
        String[] teile = n.daten().split("\\.", -1);
        if (teile.length != 2 || !(teile[1].equals("0") || teile[1].equals("1"))) {
            ungueltig++;
            return;
        }
        int maske = Protokoll.maskeDekodieren(teile[0]);
        if (maske < 0) {
            ungueltig++;
            return;
        }
        Verbindung v = pruefenFuer(n, ich, Rolle.VERWALTER);
        if (v == null) {
            return;
        }
        boolean pause = teile[1].equals("1");
        boolean pauseGeaendert = v.pausiert != pause;
        v.bestaetigt = Sperrmaske.bereinigen(maske);
        v.pausiert = pause;
        speichern.run();
        if (pauseGeaendert) {
            hinweise.accept(pause
                    ? Hinweis.warnung(v.name + " hat deine Einschränkungen pausiert.")
                    : Hinweis.info(v.name + " befolgt deine Einschränkungen wieder."));
        }
        if (!v.synchronisiert()) {
            maskeEinreihen(v);
        }
    }

    private void abfrageEmpfangen(Nachricht n, String ich, long jetzt) {
        Rolle absenderRolle = n.daten().length() == 1 ? Rolle.vonKuerzel(n.daten().charAt(0)) : null;
        if (absenderRolle == null) {
            ungueltig++;
            return;
        }
        Verbindung v = pruefenFuer(n, ich, absenderRolle.gegenteil());
        if (v == null) {
            return;
        }
        speichern.run();
        if (v.istVerwalter()) {
            maskeEinreihen(v);
        } else {
            statusEinreihen(v, v.pausiert);
        }
    }

    private void trennungEmpfangen(Nachricht n, String ich, long jetzt) {
        Rolle absenderRolle = n.daten().length() == 1 ? Rolle.vonKuerzel(n.daten().charAt(0)) : null;
        if (absenderRolle == null) {
            ungueltig++;
            return;
        }
        Verbindung v = pruefenFuer(n, ich, absenderRolle.gegenteil());
        if (v == null) {
            return;
        }
        v.beendet = true;
        v.beendetGrund = "Von " + v.name + " beendet";
        postausgang.entfernen(v.name, v.istVerwalter() ? "p" : "s");
        postausgang.entfernen(v.name, "q" + v.rolle.kuerzel());
        speichern.run();
        hinweise.accept(v.istMitglied()
                ? Hinweis.info(v.name + " hat die Family-Link-Verbindung beendet. Deine Einschränkungen sind aufgehoben.")
                : Hinweis.info(v.name + " hat die Family-Link-Verbindung beendet."));
    }

    // ------------------------------------------------------------------ Senden

    private void maskeEinreihen(Verbindung v) {
        final String name = v.name;
        postausgang.einreihen(name, "p", zeit -> {
            Optional<Verbindung> o = finden(name, Rolle.VERWALTER);
            String me = transport.meinName();
            if (o.isEmpty() || o.get().beendet || me == null) {
                return null;
            }
            Verbindung akt = o.get();
            return Protokoll.bauen(Krypto.ausHex(akt.schluessel), me, name, zeit, "p" + Protokoll.maskeKodieren(akt.gesperrt));
        }, uhr.getAsLong(), 0);
    }

    private void statusEinreihen(Verbindung v, boolean pause) {
        final String name = v.name;
        final String hex = v.schluessel;
        postausgang.einreihen(name, "s", zeit -> {
            Optional<Verbindung> o = finden(name, Rolle.MITGLIED);
            String me = transport.meinName();
            if (o.isEmpty() || o.get().beendet || me == null) {
                return null;
            }
            Verbindung akt = o.get();
            boolean p = pause || akt.pausiert || !aktiv;
            return Protokoll.bauen(Krypto.ausHex(hex), me, name, zeit,
                    "s" + Protokoll.maskeKodieren(akt.gesperrt) + "." + (p ? "1" : "0"));
        }, uhr.getAsLong(), 0);
    }

    private void abfrageEinreihen(Verbindung v) {
        final String name = v.name;
        final Rolle rolle = v.rolle;
        postausgang.einreihen(name, "q" + rolle.kuerzel(), zeit -> {
            Optional<Verbindung> o = finden(name, rolle);
            String me = transport.meinName();
            if (o.isEmpty() || o.get().beendet || me == null) {
                return null;
            }
            return Protokoll.bauen(Krypto.ausHex(o.get().schluessel), me, name, zeit, "q" + rolle.kuerzel());
        }, uhr.getAsLong(), 10 * 60_000L);
    }

    private void trennungEinreihen(Verbindung v) {
        final String name = v.name;
        final byte[] key = Krypto.ausHex(v.schluessel);
        final char r = v.rolle.kuerzel();
        // Andere ausstehende Nachrichten dieser Verbindung sind jetzt sinnlos.
        if (v.istVerwalter()) {
            postausgang.entfernen(name, "p");
        } else {
            postausgang.entfernen(name, "s");
        }
        postausgang.entfernen(name, "q" + r);
        postausgang.einreihen(name, "x" + r, zeit -> {
            String me = transport.meinName();
            return me == null ? null : Protokoll.bauen(key, me, name, zeit, "x" + r);
        }, uhr.getAsLong(), TRENNUNG_LEBENSDAUER_MS);
    }

    private static String schluessel(Verbindung v) {
        return v.name.toLowerCase(Locale.ROOT) + "|" + v.rolle.kuerzel();
    }
}
