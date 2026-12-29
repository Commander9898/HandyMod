package de.ja45.handy.erweiterung.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Ortungsleiste: Von einem Spieler sehr weit weg verrät der Server nur die Richtung (Yaw im Bogenmaß). */
@Mixin(targets = "net.minecraft.world.waypoints.TrackedWaypoint$AzimuthWaypoint")
public interface OrtungRichtungZugriff {
    @Accessor("angle")
    float handyErweiterung$winkel();
}
