package de.ja45.handy.erweiterung.mixin;

import net.minecraft.core.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Ortungsleiste: Ein Spieler in einem geladenen Chunk, auf den Block genau. */
@Mixin(targets = "net.minecraft.world.waypoints.TrackedWaypoint$Vec3iWaypoint")
public interface OrtungBlockZugriff {
    @Accessor("vector")
    Vec3i handyErweiterung$block();
}
