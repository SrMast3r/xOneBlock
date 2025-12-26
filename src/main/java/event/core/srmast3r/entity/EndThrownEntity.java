package event.core.srmast3r.entity;

import dev.furq.holodisplays.api.HoloDisplaysAPI;
import dev.furq.holodisplays.data.HologramData;
import event.core.srmast3r.item.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class EndThrownEntity extends ThrownItemEntity {

    public EndThrownEntity(EntityType<? extends EndThrownEntity> type, World world) {
        super(type, world);
    }

    public EndThrownEntity(World world, LivingEntity owner) {
        super(ModEntities.END_THROWN, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.END_ITEM;
    }

    @Override
    protected double getGravity() {
        return 0.03D;
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);

        if (this.getWorld().isClient) return;

        if (hit.getType() == HitResult.Type.BLOCK) {
            ServerWorld serverWorld = (ServerWorld) this.getWorld();
            BlockHitResult bhr = (BlockHitResult) hit;
            BlockPos bp = bhr.getBlockPos();

            // Posición base del portal (centrada)
            Vec3d basePos = Vec3d.ofCenter(bp).add(0.0, 0.01, 0.0);

            // === 1) Spawnear el END_PORTAL ===
            EndPortalEntity portal = ModEntities.END_PORTAL.create(serverWorld);
            if (portal != null) {
                float yaw = this.getOwner() != null ? this.getOwner().getYaw() : this.getYaw();
                portal.refreshPositionAndAngles(basePos.x, basePos.y, basePos.z, yaw, 0.0f);
                serverWorld.spawnEntity(portal);
            }

            // === 2) Crear holograma (MiniMessage) 2 bloques arriba ===
            try {
                HoloDisplaysAPI api = HoloDisplaysAPI.get("xoneblock");

                // ID único por proyección
                String idSuffix = bp.getX() + "_" + bp.getY() + "_" + bp.getZ() + "_" + serverWorld.getTime();
                String displayId = "endportal_display_" + idSuffix;
                String hologramId = "endportal_hologram_" + idSuffix;

                // Crea display con formato MiniMessage (sin <bold>)
                api.createTextDisplay(displayId, display -> {
                    display.text(
                            "<white>Portal del <#a300ff>End",
                            "<#FFC400>‣ Clic para activar..."
                    );
                    display.billboardMode("center");
                    display.scale(1.5f, 1.5f, 1.5f);
                    display.shadow(false);
                    display.opacity(1.0f);
                });

                // Construye holograma a +2 bloques
                String worldId = serverWorld.getRegistryKey().getValue().toString(); // "minecraft:overworld"
                HologramData hologram = api.createHologramBuilder()
                        .position((float) basePos.x, (float) (basePos.y + 5.0), (float) basePos.z)
                        .world(worldId)
                        .billboardMode("center")
                        .scale(1.0f, 1.0f, 1.0f)
                        .viewRange(48.0)
                        .updateRate(20)
                        .addDisplay(displayId)
                        .build();

                api.registerHologram(hologramId, hologram);

            } catch (Throwable t) {
                // Silencioso si no está HoloDisplays, para evitar crash en dev
            }
        }

        this.discard();
    }
}

