package event.core.srmast3r.entity.handler;

import event.core.srmast3r.entity.NetherPortalEntity;
import event.core.srmast3r.entity.NetherPortalEntity.Phase;
import event.core.srmast3r.item.NetherPortalSequence; // activa tu coreografía del Nether
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

/**
 * Handler de interacción para la entidad NetherPortalEntity.
 * Flujo: IDLE -> (clic) ACTIVANDO -> (3s) efecto visual -> descartar entidad -> NetherPortalSequence.start(...)
 */
public final class NetherHandler {
    private NetherHandler() {}

    public static ActionResult onInteract(NetherPortalEntity entity, PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS; // sólo servidor maneja la lógica
        }

        if (entity.getPhase() == Phase.IDLE) {
            // Cambia de fase y feedback inmediato
            entity.beginActivate(); // -> ACTIVANDO -> (al terminar anim) ACTIVO
            AdventureUtil.sendChat(sp, "<gold>⏳ Activando portal del Nether...</gold>");
            // Clic “chispa” estilo encendedor/portal
            AdventureUtil.playSound(sp, "minecraft:item.flintandsteel.use", 1.0f, 1.0f);

            // Paisaje sonoro (0–3s) con ambiente del Nether
            if (entity.getWorld() instanceof ServerWorld sw) {
                final BlockPos basePos = entity.getBlockPos();

                // 0.5s: fuego ambiente
                ServerScheduler.runLater(entity.getServer(), () ->
                        sw.playSound(null, basePos, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.AMBIENT, 0.6f, 1.0f), 10);

                // 1.0s: “carga” arcana (respawn anchor charge suena netheresco)
                ServerScheduler.runLater(entity.getServer(), () ->
                        sw.playSound(null, basePos, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.BLOCKS, 0.7f, 1.1f), 20);

                // 1.6s: lava pop + blaze (sutil)
                ServerScheduler.runLater(entity.getServer(), () -> {
                    sw.playSound(null, basePos, SoundEvents.BLOCK_LAVA_POP, SoundCategory.AMBIENT, 0.5f, 0.9f);
                    sw.playSound(null, basePos, SoundEvents.ENTITY_BLAZE_AMBIENT, SoundCategory.AMBIENT, 0.45f, 1.0f);
                }, 32);

                // 2.3s: portal ambient para “abrirse”
                ServerScheduler.runLater(entity.getServer(), () ->
                        sw.playSound(null, basePos, SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.AMBIENT, 0.7f, 1.0f), 46);

                // 2.8s: pre-trigger (otro charge finito)
                ServerScheduler.runLater(entity.getServer(), () ->
                        sw.playSound(null, basePos, SoundEvents.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, SoundCategory.BLOCKS, 0.5f, 1.2f), 56);
            }

            // A los 3s: estallido visual + activar secuencia del Nether
            ServerScheduler.runLater(entity.getServer(), () -> {
                if (!(entity.getWorld() instanceof ServerWorld sw)) return;

                BlockPos center = entity.getBlockPos();
                double cx = entity.getX(), cy = entity.getY() + 0.5, cz = entity.getZ();

                // Partículas “nether”
                sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,   cx, cy + 0.2, cz, 80, 0.6, 0.4, 0.6, 0.01);
                sw.spawnParticles(ParticleTypes.ASH,               cx, cy + 0.2, cz, 60, 0.6, 0.4, 0.6, 0.01);
                sw.spawnParticles(ParticleTypes.PORTAL,            cx, cy + 0.1, cz, 120, 0.8, 0.5, 0.8, 0.02);

                // Sonido de “apertura” de portal
                sw.playSound(null, center, SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.AMBIENT, 0.9f, 1.0f);

                // Desaparecer entidad y arrancar la coreografía del Nether
                entity.discard();
                NetherPortalSequence.start(sp, sw, center); // tu clase de secuencia para armar el marco/portal

            }, 60); // 3s (60 ticks)

            // Anti doble-clic; reservada por si quieres flags
            ServerScheduler.runLater(entity.getServer(), () -> {}, 1);

            return ActionResult.SUCCESS;
        }

        // Si ya no está en IDLE, consume el clic para evitar re-entradas
        return ActionResult.CONSUME;
    }
}
