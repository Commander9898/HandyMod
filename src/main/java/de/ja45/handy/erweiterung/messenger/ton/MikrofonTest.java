package de.ja45.handy.erweiterung.messenger.ton;

/** „Mikrofon testen“ in den Audio-Einstellungen: Pegel anzeigen, solange die Seite offen ist. */
public final class MikrofonTest {
    private static Ton.Aufnahme aufnahme;
    private static volatile float pegel;
    private static long zuletztGesehen;

    private MikrofonTest() {
    }

    public static boolean laeuft() {
        return aufnahme != null;
    }

    public static void umschalten() {
        if (aufnahme != null) {
            stopp();
        } else {
            zuletztGesehen = System.currentTimeMillis();
            aufnahme = Ton.aufnehmen(b -> pegel = Ton.pegel(b));
        }
    }

    public static void stopp() {
        if (aufnahme != null) {
            aufnahme.stopp();
            aufnahme = null;
        }
        pegel = 0;
    }

    /** Von der Seite bei jedem Bild: Test läuft nur, solange sie zu sehen ist. */
    public static void gesehen() {
        zuletztGesehen = System.currentTimeMillis();
    }

    public static float pegel() {
        return pegel;
    }

    public static String fehler() {
        return aufnahme == null ? null : aufnahme.fehler();
    }

    /** Jeden Tick: Seite zu → Mikrofon aus. */
    public static void tick() {
        if (aufnahme != null && System.currentTimeMillis() - zuletztGesehen > 600) {
            stopp();
        }
    }
}
