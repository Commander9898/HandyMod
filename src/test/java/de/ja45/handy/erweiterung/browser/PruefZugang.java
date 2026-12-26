package de.ja45.handy.erweiterung.browser;

/** Öffnet für den Browser-Prüfstand, was sonst nur in diesem Paket sichtbar ist. */
public final class PruefZugang {
    private PruefZugang() {
    }

    public static void installieren(org.cef.CefClient c) {
        VideoUmwandler.installieren(c);
    }
}
