package de.ja45.handy.erweiterung;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.familylink.Einladung;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.networking.Krypto;
import de.ja45.handy.erweiterung.networking.Protokoll;
import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FamilyLinkDienstTest {
    @TempDir
    Path ordner;

    SimNetz netz;
    SimNetz.Client anna;
    SimNetz.Client ben;

    @BeforeEach
    void aufbauen() {
        netz = new SimNetz();
        anna = netz.client("Anna", ordner);
        ben = netz.client("Ben_2", ordner);
    }

    /** Anna erstellt einen Code, Ben tritt bei. */
    private void verbinden() {
        Einladung e = anna.dienst.einladungErstellen();
        assertNull(ben.dienst.beitreten("Anna", e.code()));
        netz.laufen(5_000);
    }

    @Test
    void einladungscodeHatFormatUndIstBegrenzt() {
        Einladung e = anna.dienst.einladungErstellen();
        assertTrue(e.code().matches("[A-Z2-9]{4}-[A-Z2-9]{4}"), e.code());
        assertEquals(FamilyLinkDienst.EINLADUNG_GUELTIG_MS, e.ablauf() - e.erstellt());
        assertTrue(e.gueltig(netz.zeit));
        assertFalse(e.gueltig(e.ablauf()));
    }

    @Test
    void beitrittVerbindetBeideOhneZweiteBestaetigung() {
        verbinden();
        Verbindung beiAnna = anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow();
        Verbindung beiBen = ben.dienst.finden("Anna", Rolle.MITGLIED).orElseThrow();
        assertEquals(beiAnna.schluessel, beiBen.schluessel, "gemeinsamer Schlüssel");
        assertFalse(beiAnna.beendet);
        assertEquals(0, beiAnna.bestaetigt, "Ben hat seinen Stand gemeldet");
        assertTrue(anna.letzterHinweis().contains("Ben_2"));
        assertTrue(ben.letzterHinweis().startsWith("Verbunden"));
        assertTrue(netz.sichtbarerChat.isEmpty(), "keine Protokollzeilen im sichtbaren Chat: " + netz.sichtbarerChat);
    }

    @Test
    void codeWirdKleinUndOhneBindestrichAkzeptiert() {
        Einladung e = anna.dienst.einladungErstellen();
        String eingabe = e.normalisiert().toLowerCase();
        assertNull(ben.dienst.beitreten("anna", eingabe));
        netz.laufen(5_000);
        assertTrue(ben.dienst.finden("Anna", Rolle.MITGLIED).isPresent());
    }

    @Test
    void falscherCodeFuehrtZuTimeout() {
        anna.dienst.einladungErstellen();
        assertNull(ben.dienst.beitreten("Anna", "AAAA-AAAA"));
        netz.laufen(FamilyLinkDienst.BEITRITT_TIMEOUT_MS + 2_000);
        assertTrue(ben.dienst.verbindungen().isEmpty());
        assertTrue(anna.dienst.verbindungen().isEmpty());
        assertTrue(ben.letzterHinweis().startsWith("Keine Antwort"));
        assertEquals(1, anna.dienst.ungueltigeNachrichten());
    }

    @Test
    void codeIstNurEinmalVerwendbar() {
        Einladung e = anna.dienst.einladungErstellen();
        assertNull(ben.dienst.beitreten("Anna", e.code()));
        netz.laufen(5_000);
        SimNetz.Client carl = netz.client("Carl", ordner);
        assertNull(carl.dienst.beitreten("Anna", e.code()));
        netz.laufen(FamilyLinkDienst.BEITRITT_TIMEOUT_MS + 2_000);
        assertTrue(carl.dienst.verbindungen().isEmpty());
        assertEquals(1, anna.dienst.mitglieder().size());
    }

    @Test
    void abgelaufenerCodeFunktioniertNicht() {
        Einladung e = anna.dienst.einladungErstellen();
        netz.laufen(FamilyLinkDienst.EINLADUNG_GUELTIG_MS + 1_000);
        assertNull(ben.dienst.beitreten("Anna", e.code()));
        netz.laufen(FamilyLinkDienst.BEITRITT_TIMEOUT_MS + 2_000);
        assertTrue(ben.dienst.verbindungen().isEmpty());
    }

    @Test
    void ungueltigeEingabenWerdenAbgelehnt() {
        assertNotNull(ben.dienst.beitreten("Anna", "zu-kurz"));
        assertNotNull(ben.dienst.beitreten("Ben_2", "AAAA-AAAA"));
        assertNotNull(ben.dienst.beitreten("Name mit Leerzeichen", "AAAA-AAAA"));
        assertNotNull(ben.dienst.beitreten("Niemand", "AAAA-AAAA"), "offline");
        assertNotNull(ben.dienst.beitreten("Anna", "AAAA-AAA0"), "0 ist nicht im Alphabet");
    }

    @Test
    void berechtigungWirdSynchronisiertUndBestaetigt() {
        verbinden();
        assertTrue(anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, false));
        assertTrue(anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.RENNEN, false));
        Verbindung beiAnna = anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow();
        assertFalse(beiAnna.synchronisiert());
        netz.laufen(5_000);
        int erwartet = Berechtigung.BAUEN.maske() | Berechtigung.RENNEN.maske();
        assertEquals(erwartet, ben.dienst.wirksameSperren());
        assertTrue(beiAnna.synchronisiert());
        assertEquals(java.util.List.of("Anna"), ben.dienst.sperrQuellen(Berechtigung.BAUEN));
        assertTrue(ben.dienst.sperrQuellen(Berechtigung.ESSEN).isEmpty());
        assertTrue(ben.letzterHinweis().contains("Bauen"), "Mitglied wird über Änderungen informiert");

        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, true);
        netz.laufen(5_000);
        assertEquals(Berechtigung.RENNEN.maske(), ben.dienst.wirksameSperren());
    }

    @Test
    void mitgliedKannPausierenUndVerwalterSiehtEs() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.ABBAUEN, false);
        netz.laufen(5_000);
        assertNotEquals(0, ben.dienst.wirksameSperren());
        assertTrue(ben.dienst.pausieren("Anna", true));
        assertEquals(0, ben.dienst.wirksameSperren(), "pausiert = sofort keine Sperren");
        netz.laufen(5_000);
        assertTrue(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().pausiert);
        assertTrue(anna.letzterHinweis().contains("pausiert"));
        ben.dienst.pausieren("Anna", false);
        netz.laufen(5_000);
        assertFalse(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().pausiert);
        assertEquals(Berechtigung.ABBAUEN.maske(), ben.dienst.wirksameSperren());
    }

    @Test
    void mehrereVerwalterWerdenVereinigt() {
        verbinden();
        SimNetz.Client carl = netz.client("Carl", ordner);
        Einladung e = carl.dienst.einladungErstellen();
        assertNull(ben.dienst.beitreten("Carl", e.code()));
        netz.laufen(5_000);
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, false);
        carl.dienst.berechtigungSetzen("Ben_2", Berechtigung.ESSEN, false);
        netz.laufen(8_000);
        assertEquals(Berechtigung.BAUEN.maske() | Berechtigung.ESSEN.maske(), ben.dienst.wirksameSperren());
        assertEquals(2, ben.dienst.allePausieren(true));
        assertEquals(0, ben.dienst.wirksameSperren());
    }

    @Test
    void aenderungAnOfflineMitgliedWirdSpaeterZugestellt() {
        verbinden();
        netz.offline("Ben_2");
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.KAEMPFEN, false);
        netz.laufen(10_000);
        assertEquals(0, ben.dienst.wirksameSperren(), "Ben war offline");
        assertFalse(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().synchronisiert());
        netz.onlineGehen("Ben_2");
        netz.laufen(10_000);
        assertEquals(Berechtigung.KAEMPFEN.maske(), ben.dienst.wirksameSperren());
        assertTrue(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().synchronisiert());
    }

    @Test
    void verbindungsabbruchMittenImAbgleich() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.INTERAGIEREN, false);
        // Anna geht offline, bevor die Nachricht raus ist.
        netz.offline("Anna");
        netz.laufen(10_000);
        assertEquals(0, ben.dienst.wirksameSperren());
        netz.onlineGehen("Anna");
        netz.laufen(10_000);
        assertEquals(Berechtigung.INTERAGIEREN.maske(), ben.dienst.wirksameSperren());
    }

    @Test
    void speicherungUndWiederherstellungNachNeustart() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.ESSEN, false);
        netz.laufen(5_000);
        ben.dienst.pausieren("Anna", true);
        netz.laufen(5_000);

        // Beide Spiele neu starten.
        anna.starten();
        ben.starten();
        netz.onlineGehen("Anna");
        netz.onlineGehen("Ben_2");

        Verbindung beiBen = ben.dienst.finden("Anna", Rolle.MITGLIED).orElseThrow();
        assertEquals(Berechtigung.ESSEN.maske(), beiBen.gesperrt);
        assertTrue(beiBen.pausiert);
        assertEquals(0, ben.dienst.wirksameSperren());

        // Nach dem Neustart funktioniert die Synchronisierung weiter (Schlüssel und Zähler sind gespeichert).
        ben.dienst.pausieren("Anna", false);
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.RENNEN, false);
        netz.laufen(8_000);
        assertEquals(Berechtigung.ESSEN.maske() | Berechtigung.RENNEN.maske(), ben.dienst.wirksameSperren());
        assertFalse(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().pausiert);
        assertTrue(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().synchronisiert());
    }

    @Test
    void trennenHebtEinschraenkungenAufUndEntfernenLoeschtEintrag() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, false);
        netz.laufen(5_000);
        assertTrue(ben.dienst.trennen("Anna", Rolle.MITGLIED));
        assertEquals(0, ben.dienst.wirksameSperren());
        netz.laufen(5_000);
        Verbindung beiAnna = anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow();
        assertTrue(beiAnna.beendet);
        assertFalse(anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.ESSEN, false), "beendet = keine Änderungen");
        assertTrue(anna.dienst.entfernen("Ben_2", Rolle.VERWALTER));
        assertTrue(anna.dienst.verbindungen().isEmpty());
    }

    @Test
    void verwalterKannTrennen() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, false);
        netz.laufen(5_000);
        anna.dienst.entfernen("Ben_2", Rolle.VERWALTER);
        netz.laufen(5_000);
        assertTrue(ben.dienst.finden("Anna", Rolle.MITGLIED).orElseThrow().beendet);
        assertEquals(0, ben.dienst.wirksameSperren());
    }

    @Test
    void gefaelschteUndWiederholteNachrichtenWerdenVerworfen() {
        verbinden();
        // Ein Dritter ohne Schlüssel versucht, Ben alles zu sperren.
        String falsch = Protokoll.bauen(Krypto.zufallsBytes(16), "Anna", "Ben_2", netz.zeit, "p" + Protokoll.maskeKodieren(63));
        assertTrue(ben.dienst.verarbeiten("[Anna -> mir] " + falsch, null));
        assertEquals(0, ben.dienst.wirksameSperren());

        // Eine echte Nachricht wird abgefangen und später erneut eingespielt.
        Verbindung v = ben.dienst.finden("Anna", Rolle.MITGLIED).orElseThrow();
        byte[] key = Krypto.ausHex(v.schluessel);
        String echt = Protokoll.bauen(key, "Anna", "Ben_2", netz.zeit + 10, "p" + Protokoll.maskeKodieren(Berechtigung.BAUEN.maske()));
        assertTrue(ben.dienst.verarbeiten("[Anna -> mir] " + echt, null));
        assertEquals(Berechtigung.BAUEN.maske(), ben.dienst.wirksameSperren());
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, true);
        netz.laufen(5_000);
        assertEquals(0, ben.dienst.wirksameSperren());
        assertTrue(ben.dienst.verarbeiten("[Anna -> mir] " + echt, null));
        assertEquals(0, ben.dienst.wirksameSperren(), "Wiederholung wird ignoriert");

        // An Carl adressierte Nachricht darf bei Ben nicht wirken.
        String umgeleitet = Protokoll.bauen(key, "Anna", "Carl", netz.zeit + 100_000, "p" + Protokoll.maskeKodieren(63));
        ben.dienst.verarbeiten("[Anna -> mir] " + umgeleitet, null);
        assertEquals(0, ben.dienst.wirksameSperren());

        // Vom Server bestätigter Absender passt nicht zum Namen in der Nachricht.
        String fremd = Protokoll.bauen(key, "Anna", "Ben_2", netz.zeit + 200_000, "p" + Protokoll.maskeKodieren(63));
        assertTrue(ben.dienst.verarbeiten("Mallory whispers to you: " + fremd, "Mallory"));
        assertEquals(0, ben.dienst.wirksameSperren());
        assertTrue(ben.dienst.ungueltigeNachrichten() >= 4);
    }

    @Test
    void kaputteNachrichtenWerdenVerstecktAberNichtVerarbeitet() {
        assertTrue(ben.dienst.verarbeiten("[Anna -> mir] FL1 Anna zzzz p?? kaputt", null));
        assertFalse(ben.dienst.verarbeiten("Anna: hallo wie gehts", null));
        assertFalse(ben.dienst.verarbeiten("FL1 ist ein Fußballverein", null), "kein Muster → normaler Chat");
    }

    @Test
    void vanillaFormatFunktioniertAuch() {
        netz.vanillaFormat = true;
        verbinden();
        assertTrue(ben.dienst.finden("Anna", Rolle.MITGLIED).isPresent());
        assertTrue(netz.sichtbarerChat.isEmpty());
    }

    @Test
    void sendetNichtSchnellerAlsErlaubt() {
        verbinden();
        int vorher = netz.gesendetVon.getOrDefault("Anna", 0);
        for (Berechtigung b : Berechtigung.values()) {
            anna.dienst.berechtigungSetzen("Ben_2", b, false);
        }
        netz.laufen(1_000);
        assertTrue(netz.gesendetVon.get("Anna") - vorher <= 1, "höchstens eine Nachricht pro Sekunde");
        netz.laufen(10_000);
        assertEquals(Sperrmaske.bereinigen(63), ben.dienst.wirksameSperren(), "nur die neueste Maske wird gesendet");
        int anzahl = netz.gesendetVon.get("Anna") - vorher;
        assertTrue(anzahl <= 2, "zusammengefasst statt sechs Einzelnachrichten: " + anzahl);
    }

    @Test
    void deinstallierenPausiertUndMeldetDas() {
        verbinden();
        anna.dienst.berechtigungSetzen("Ben_2", Berechtigung.BAUEN, false);
        netz.laufen(5_000);
        ben.dienst.setAktiv(false);
        assertEquals(0, ben.dienst.wirksameSperren());
        netz.laufen(5_000);
        assertTrue(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().pausiert);
        ben.dienst.setAktiv(true);
        netz.laufen(5_000);
        assertFalse(anna.dienst.finden("Ben_2", Rolle.VERWALTER).orElseThrow().pausiert);
        assertEquals(Berechtigung.BAUEN.maske(), ben.dienst.wirksameSperren());
    }
}
