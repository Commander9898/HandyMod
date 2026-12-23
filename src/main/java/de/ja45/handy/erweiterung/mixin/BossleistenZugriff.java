package de.ja45.handy.erweiterung.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Wie viele Bossleisten gerade oben stehen (der Ziel-Pfeil rutscht darunter). */
@Mixin(BossHealthOverlay.class)
public interface BossleistenZugriff {
    @Accessor("events")
    Map<UUID, LerpingBossEvent> handyErweiterung$leisten();
}
