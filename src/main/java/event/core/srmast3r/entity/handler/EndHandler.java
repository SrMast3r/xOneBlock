package event.core.srmast3r.entity.handler;

import event.core.srmast3r.entity.EndPortalEntity;
import event.core.srmast3r.entity.EndPortalEntity.Phase;
import event.core.srmast3r.item.PortalSequence; // NUEVO
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;               // NUEVO
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;            // NUEVO
import net.minecraft.sound.SoundCategory;                 // NUEVO
import net.minecraft.sound.SoundEvents;                   // NUEVO
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;                  // NUEVO

public final class EndHandler {
    private EndHandler() {}

    /**
     * Click: si está en IDLE pasa a ACTIVANDO, reproduce sonidos,
     * espera 3s, hace explosión visual, desaparece la entidad y activa PortalSequence.
     */
    public static ActionResult onInteract(EndPortalEntity entity, PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS; // sólo servidor maneja lógica
        }

        if (entity.getPhase() == Phase.IDLE) {
            // === LO TUYO (se mantiene) ===
            entity.beginActivate(); // -> ACTIVANDO -> (cuando termine) ACTIVO
            AdventureUtil.sendChat(sp, "<green>⏳ Activando portal...</green>");
            AdventureUtil.playSound(sp, "minecraft:block.enchantment_table.use", 1.0f, 1.0f);

            // === NUEVO: sonido extra al clic (ender eye) ===
            AdventureUtil.playSound(sp, "minecraft:entity.ender_eye.death", 1.0f, 1.0f); // NUEVO

            // === NUEVO (cues): paisaje sonoro del End mientras “carga” (0-3s) ===
            if (entity.getWorld() instanceof ServerWorld sw) {
                final BlockPos basePos = entity.getBlockPos();
                final double sx = entity.getX(), sy = entity.getY() + 0.5, sz = entity.getZ();

                // 0.5s: un susurro de enderman
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.ENTITY_ENDERMAN_AMBIENT, SoundCategory.AMBIENT, 0.55f, 0.95f);
                }, 10);

                // 1.0s: un “tick” del frame fill (sutil, da sensación arcana)
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 0.6f, 1.0f);
                }, 20);

                // 1.5s: un “flare” de ender eye + unos portales suaves
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.ENTITY_ENDER_EYE_LAUNCH, SoundCategory.AMBIENT, 0.5f, 1.18f);
                }, 30);

                // 2.25s: mirada de enderman (tensión)
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.ENTITY_ENDERMAN_STARE, SoundCategory.AMBIENT, 0.6f, 1.05f);
                }, 45);

                // 2.75s: “pre-boom” (scream suave + otro “fill” agudo)
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.ENTITY_ENDERMAN_SCREAM, SoundCategory.AMBIENT, 0.45f, 0.88f);
                    sw.playSound(null, basePos, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 0.7f, 1.22f);
                }, 55);
            }
            // === FIN NUEVO (cues) ===

            // === NUEVO: esperar 3s (60 ticks) y luego explotar + activar secuencia ===
            ServerScheduler.runLater(entity.getServer(), () -> { // NUEVO
                if (!(entity.getWorld() instanceof ServerWorld sw)) return;

                // Centro donde quieres el portal (ajusta a .down() si lo prefieres sobre el bloque bajo la entidad)
                BlockPos center = entity.getBlockPos(); // NUEVO

                // Validar el área antes de desaparecer la entidad
                // Explosión visual (sin dañar terreno): partículas + sonidos
                double cx = entity.getX(), cy = entity.getY() + 0.5, cz = entity.getZ(); // NUEVO
                sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0.0, 0.0, 0.0, 0.0);
                sw.spawnParticles(ParticleTypes.REVERSE_PORTAL,   cx, cy + 0.2, cz, 80, 0.6, 0.4, 0.6, 0.0);
                sw.spawnParticles(ParticleTypes.PORTAL,           cx, cy + 0.1, cz, 120, 0.8, 0.5, 0.8, 0.02);

                sw.playSound(null, entity.getBlockPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.AMBIENT, 0.8f, 1.0f);

                // Desaparecer entidad y arrancar coreografía del portal
                entity.discard();                              // NUEVO
                PortalSequence.start(sp, sw, center);          // NUEVO

            }, 60); // 3 segundos (60 ticks) — NUEVO

            // (Tu anti-doble clic sigue igual)
            ServerScheduler.runLater(entity.getServer(), () -> {}, 1);

            return ActionResult.SUCCESS;
        }

        // Ya no está en IDLE → ignora clics siguientes
        return ActionResult.CONSUME; // evita que otros handlers lo capten
    }
}
