package de.ja45.handy.erweiterung.ui;

/**
 * Kleine Schrift ohne verschluckte Pixel.
 *
 * <p>Wird Text so stark verkleinert, dass ein Schrift-Pixel weniger als ein echtes Pixel breit ist, fallen ganze Spalten
 * weg: Aus „Wikipedia“ wurde „Wikiped a“, aus „Minecraft“ „linecraft“. Das passiert bei kleiner GUI-Größe (zum Beispiel 2).
 * Dann wird die Schrift genau ein Pixel pro Schrift-Pixel groß gezeichnet. Schon gekürzter Text bleibt in seiner Breite,
 * alles andere wird etwas breiter (siehe {@link #passend}).
 */
public final class KleineSchrift {
    private KleineSchrift() {
    }

    /** Skalierung, mit der kein Schrift-Pixel verloren geht ({@code nativ}: echte Pixel pro GUI-Einheit). */
    public static float skala(float gewuenscht, double nativ) {
        if (nativ <= 0 || gewuenscht * nativ >= 0.999) {
            return gewuenscht;
        }
        return (float) (1.0 / nativ);
    }

    /**
     * Text für die größere Skala. Nur was schon mit „…“ auf eine Breite gekürzt war, wird wieder auf diese Breite
     * gebracht; ganze Wörter und Uhrzeiten („Nele“, „16:41“) bleiben ganz und werden dafür ein wenig breiter.
     */
    public static String passend(String text, int breite, float gewuenscht, float neu,
            java.util.function.BiFunction<String, Integer, String> kuerzen) {
        if (neu == gewuenscht || !text.endsWith("…")) {
            return text;
        }
        return kuerzen.apply(text.substring(0, text.length() - 1) + "…", platz(breite, gewuenscht, neu));
    }

    /** Breite in Schrift-Pixeln, die bei Skala {@code neu} in die ursprünglich geplante Breite passt. */
    public static int platz(int breite, float gewuenscht, float neu) {
        return (int) Math.floor(breite * gewuenscht / neu + 0.01);
    }
}
