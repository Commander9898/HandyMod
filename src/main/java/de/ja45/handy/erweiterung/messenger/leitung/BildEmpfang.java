package de.ja45.handy.erweiterung.messenger.leitung;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Setzt Videobilder aus Paketen zusammen und gibt sie in der richtigen Reihenfolge weiter. Fehlt etwas, wird es
 * nachgefordert; kommt es zu lange nicht, hilft nur ein neues Vollbild.
 */
final class BildEmpfang {
    interface Ziel {
        void bild(byte[] daten, long zeit);

        /** Teile {@code fehlt} von Bild {@code nr} nochmal schicken; leer = das ganze Bild. */
        void nachfordern(int nr, int[] fehlt);

        void vollbildBitte();
    }

    private static final class Bild {
        byte[][] teile;
        int da;
        boolean voll;
        long zeit;
        long letztesTeil;
        long gefordert;
        int mal;
    }

    private static final int MAX_BILDER = 90;

    private final Ziel ziel;
    /** Geht auf diesem Weg nichts verloren (Server)? Dann wird nichts nachgefordert. */
    private final Map<Integer, Bild> offen = new HashMap<>();
    private int naechste = -1;
    private int hoechste = -1;
    private long lueckeSeit;
    private long gebeten;
    private boolean brauchtVoll = true;
    private int rtt = 60;
    long verlorenGesamt;

    BildEmpfang(Ziel ziel) {
        this.ziel = ziel;
    }

    void rtt(int ms) {
        rtt = Math.max(5, Math.min(400, ms));
    }

    /** Wie weit {@code a} vor {@code b} liegt (Nummern laufen nach 65535 wieder bei 0 los). */
    static int abstand(int a, int b) {
        return (short) (a - b);
    }

    synchronized void teil(int nr, int teil, int teile, boolean voll, long zeit, byte[] daten, long jetzt, boolean sicher) {
        if (teile < 1 || teile > 400 || teil < 0 || teil >= teile) {
            return;
        }
        if (naechste >= 0 && abstand(nr, naechste) < 0 && !(brauchtVoll && voll && abstand(nr, naechste) > -200)) {
            return; // schon vorbei
        }
        if (offen.size() > MAX_BILDER) {
            offen.clear();
            brauchtVoll = true;
        }
        Bild b = offen.computeIfAbsent(nr, k -> {
            Bild n = new Bild();
            n.teile = new byte[teile][];
            n.voll = voll;
            n.zeit = zeit;
            return n;
        });
        if (b.teile == null) { // bisher nur als „fehlt ganz“ bekannt
            b.teile = new byte[teile][];
            b.voll = voll;
            b.zeit = zeit;
        }
        if (b.teile.length != teile || b.teile[teil] != null) {
            return;
        }
        b.teile[teil] = daten;
        b.da++;
        b.letztesTeil = jetzt;
        if (hoechste < 0 || abstand(nr, hoechste) > 0) {
            hoechste = nr;
        }
        weitergeben(jetzt);
        if (sicher && !brauchtVoll && naechste >= 0 && abstand(hoechste, naechste) >= 0 && !offen.containsKey(naechste)) {
            brauchtVoll = true; // der Server hat ein Bild weggelassen
        }
        if (brauchtVoll) {
            bitten(jetzt);
        }
    }

    private void weitergeben(long jetzt) {
        while (true) {
            if (brauchtVoll) {
                int bestes = -1;
                for (Map.Entry<Integer, Bild> e : offen.entrySet()) {
                    Bild b = e.getValue();
                    if (b.voll && b.teile != null && b.da == b.teile.length && (bestes < 0 || abstand(e.getKey(), bestes) > 0)) {
                        bestes = e.getKey();
                    }
                }
                if (bestes < 0) {
                    return;
                }
                naechste = bestes;
                brauchtVoll = false;
                final int ab = bestes;
                offen.keySet().removeIf(k -> abstand(k, ab) < 0);
            }
            Bild b = offen.get(naechste);
            if (b == null || b.teile == null || b.da < b.teile.length) {
                if (hoechste >= 0 && abstand(hoechste, naechste) > 0 || b != null) {
                    if (lueckeSeit == 0) {
                        lueckeSeit = jetzt;
                    }
                } else {
                    lueckeSeit = 0;
                }
                return;
            }
            offen.remove(naechste);
            naechste = naechste + 1 & 0xFFFF;
            lueckeSeit = 0;
            int l = 0;
            for (byte[] t : b.teile) {
                l += t.length;
            }
            byte[] d = b.teile.length == 1 ? b.teile[0] : new byte[l];
            if (b.teile.length > 1) {
                int o = 0;
                for (byte[] t : b.teile) {
                    System.arraycopy(t, 0, d, o, t.length);
                    o += t.length;
                }
            }
            ziel.bild(d, b.zeit);
        }
    }

    private void bitten(long jetzt) {
        if (jetzt - gebeten > Math.max(300, rtt * 2L)) {
            gebeten = jetzt;
            ziel.vollbildBitte();
        }
    }

    /** Das Bild ließ sich nicht darstellen. */
    synchronized void kaputt(long jetzt) {
        brauchtVoll = true;
        bitten(jetzt);
    }

    /** Alle paar ms: Lücken nachfordern oder aufgeben. */
    synchronized void takt(long jetzt, boolean nachfordern) {
        if (brauchtVoll) {
            if (hoechste >= 0) {
                bitten(jetzt);
            }
            return;
        }
        if (naechste < 0 || lueckeSeit == 0) {
            return;
        }
        long warte = jetzt - lueckeSeit;
        if (warte > Math.max(180, rtt * 3L + 60)) {
            verlorenGesamt++;
            brauchtVoll = true;
            lueckeSeit = 0;
            bitten(jetzt);
            return;
        }
        if (!nachfordern) {
            return;
        }
        for (int nr = naechste; abstand(hoechste, nr) >= 0; nr = nr + 1 & 0xFFFF) {
            Bild b = offen.get(nr);
            if (b == null) {
                if (hoechste == nr) {
                    break;
                }
                b = new Bild();
                b.letztesTeil = jetzt;
                offen.put(nr, b);
            }
            if (b.teile != null && b.da == b.teile.length) {
                continue;
            }
            // Pakete überholen sich manchmal – erst kurz warten, ob der Rest noch kommt
            int geduld = nr == hoechste ? 18 : 6;
            if (jetzt - b.letztesTeil < geduld || b.mal > 0 && jetzt - b.gefordert < Math.max(25, rtt + 12L) || b.mal >= 6) {
                continue;
            }
            b.gefordert = jetzt;
            b.mal++;
            int[] fehlt = new int[0];
            if (b.teile != null) {
                fehlt = new int[b.teile.length - b.da];
                int n = 0;
                for (int i = 0; i < b.teile.length; i++) {
                    if (b.teile[i] == null) {
                        fehlt[n++] = i;
                    }
                }
            }
            ziel.nachfordern(nr, fehlt.length > 400 ? Arrays.copyOf(fehlt, 400) : fehlt);
        }
    }
}
