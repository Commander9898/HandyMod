package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.messenger.ton.AudioSeite;
import de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.EinstellungenSeite;
import java.util.function.Supplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Handy-Einstellungen: nach „Töne“ die Zeilen „Mitteilungen“ und „Audio & Mikrofon“, Freunde und Server führen zum Messenger. */
@Mixin(value = EinstellungenSeite.class, remap = false)
public abstract class EinstellungenSeiteMixin {
    @Shadow
    private static int zeile(Zeichner z, HandyAnzeige a, int y, String titel, String wert, Supplier<Seite> seite) {
        throw new AssertionError();
    }

    @Redirect(method = "zeichnen", at = @At(value = "INVOKE",
            target = "Lde/ja45/handy/mod/ui/seiten/EinstellungenSeite;zeile(Lde/ja45/handy/mod/ui/Zeichner;Lde/ja45/handy/mod/ui/HandyAnzeige;ILjava/lang/String;Ljava/lang/String;Ljava/util/function/Supplier;)I"))
    private int handyErweiterung$zeile(Zeichner z, HandyAnzeige a, int y, String titel, String wert, Supplier<Seite> seite) {
        if ("Kontakte".equals(titel)) {
            // Der alte Kontakte-/Server-Bereich hat mit dem Messenger nichts mehr zu tun – hier gleich zum richtigen
            int n = de.ja45.handy.erweiterung.messenger.Relay.anfragen().size();
            return zeile(z, a, y, "Freunde", n > 0 ? n + " neu" : "", de.ja45.handy.erweiterung.messenger.FreundeSeite::new);
        }
        if ("Handy-Server".equals(titel)) {
            var st = de.ja45.handy.erweiterung.messenger.Relay.zustand();
            return zeile(z, a, y, "Messenger", switch (st) {
                case ANGEMELDET -> "Verbunden";
                case VERBINDET -> "Verbindet …";
                default -> "Nicht verbunden";
            }, de.ja45.handy.erweiterung.messenger.MessengerEinstellungenSeite::new);
        }
        int neu = zeile(z, a, y, titel, wert, seite);
        if ("Töne".equals(titel)) {
            neu = zeile(z, a, neu, "Mitteilungen", "", de.ja45.handy.erweiterung.mitteilungen.MitteilungenSeite::new);
            String mikro = TonEinstellungen.daten().mikrofon;
            neu = zeile(z, a, neu, "Audio & Mikrofon", mikro.isEmpty() ? "" : z.gekuerzt(mikro, 70), AudioSeite::new);
        }
        return neu;
    }
}
