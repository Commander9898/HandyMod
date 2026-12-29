package de.ja45.handy.erweiterung.mixin;

import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Ortungsleiste: Von einem Spieler weiter weg verrät der Server nur den Chunk. */
@Mixin(targets = "net.minecraft.world.waypoints.TrackedWaypoint$ChunkWaypoint")
public interface OrtungChunkZugriff {
    @Accessor("chunkPos")
    ChunkPos handyErweiterung$chunk();
}
