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

/** Handy-Einstellungen: nach „Töne“ eine Zeile „Audio & Mikrofon“. */
@Mixin(value = EinstellungenSeite.class, remap = false)
public abstract class EinstellungenSeiteMixin {
    @Shadow
    private static int zeile(Zeichner z, HandyAnzeige a, int y, String titel, String wert, Supplier<Seite> seite) {
        throw new AssertionError();
    }

    @Redirect(method = "zeichnen", at = @At(value = "INVOKE",
            target = "Lde/ja45/handy/mod/ui/seiten/EinstellungenSeite;zeile(Lde/ja45/handy/mod/ui/Zeichner;Lde/ja45/handy/mod/ui/HandyAnzeige;ILjava/lang/String;Ljava/lang/String;Ljava/util/function/Supplier;)I"))
    private int handyErweiterung$zeile(Zeichner z, HandyAnzeige a, int y, String titel, String wert, Supplier<Seite> seite) {
        int neu = zeile(z, a, y, titel, wert, seite);
        if ("Töne".equals(titel)) {
            String mikro = TonEinstellungen.daten().mikrofon;
            neu = zeile(z, a, neu, "Audio & Mikrofon", mikro.isEmpty() ? "" : z.gekuerzt(mikro, 70), AudioSeite::new);
        }
        return neu;
    }
}
