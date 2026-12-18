package de.ja45.handy.erweiterung.familylink;

import de.ja45.handy.erweiterung.networking.Krypto;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Erzeugt und verwaltet Einladungscodes: zufällig, zeitlich begrenzt, nur einmal verwendbar. */
public final class Einladungen {
    /** Ohne leicht verwechselbare Zeichen (0/O, 1/I/L). 32 Zeichen = 5 Bit pro Zeichen. */
    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int LAENGE = 8;
    public static final int MAX_AKTIV = 3;

    private final List<Einladung> liste = new ArrayList<>();
    private final long gueltigkeitMs;

    public Einladungen(long gueltigkeitMs) {
        this.gueltigkeitMs = gueltigkeitMs;
    }

    public Einladung erstellen(long jetzt) {
        aufraeumen(jetzt);
        while (liste.size() >= MAX_AKTIV) {
            liste.remove(0);
        }
        StringBuilder sb = new StringBuilder(LAENGE);
        for (int i = 0; i < LAENGE; i++) {
            sb.append(ALPHABET.charAt(Krypto.ZUFALL.nextInt(ALPHABET.length())));
        }
        String norm = sb.toString();
        String anzeige = norm.substring(0, 4) + "-" + norm.substring(4);
        Einladung e = new Einladung(anzeige, norm, Krypto.einladungsSchluessel(norm), jetzt, jetzt + gueltigkeitMs);
        liste.add(e);
        return e;
    }

    /** Entfernt abgelaufene und benutzte Codes. */
    public void aufraeumen(long jetzt) {
        liste.removeIf(e -> !e.gueltig(jetzt));
    }

    public List<Einladung> gueltige(long jetzt) {
        List<Einladung> r = new ArrayList<>();
        for (Einladung e : liste) {
            if (e.gueltig(jetzt)) {
                r.add(e);
            }
        }
        return r;
    }

    public Optional<Einladung> neueste(long jetzt) {
        for (int i = liste.size() - 1; i >= 0; i--) {
            if (liste.get(i).gueltig(jetzt)) {
                return Optional.of(liste.get(i));
            }
        }
        return Optional.empty();
    }

    public void alleZurueckziehen() {
        liste.clear();
    }

    /**
     * Bringt eine Benutzereingabe in Normalform: Großbuchstaben, ohne Leerzeichen und Bindestriche.
     * Liefert null, wenn die Eingabe kein gültiger Code sein kann.
     */
    public static String normalisieren(String eingabe) {
        if (eingabe == null) {
            return null;
        }
        String s = eingabe.toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "").trim();
        if (s.length() != LAENGE) {
            return null;
        }
        for (int i = 0; i < s.length(); i++) {
            if (ALPHABET.indexOf(s.charAt(i)) < 0) {
                return null;
            }
        }
        return s;
    }
}
