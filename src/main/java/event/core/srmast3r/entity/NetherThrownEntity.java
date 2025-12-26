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

public class NetherThrownEntity extends ThrownItemEntity {

    public NetherThrownEntity(EntityType<? extends NetherThrownEntity> type, World world) {
        super(type, world);
    }

    public NetherThrownEntity(World world, LivingEntity owner) {
        super(ModEntities.NETHER_THROWN, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.NETHER_ITEM;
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

            // Centro del portal
            Vec3d basePos = Vec3d.ofCenter(bp).add(0.0, 0.01, 0.0);

            // 1) Spawnear la entidad del Nether
            NetherPortalEntity portal = ModEntities.NETHER_PORTAL.create(serverWorld);
            if (portal != null) {
                float yaw = this.getOwner() != null ? this.getOwner().getYaw() : this.getYaw();
                portal.refreshPositionAndAngles(basePos.x, basePos.y, basePos.z, yaw, 0.0f);
                serverWorld.spawnEntity(portal);
            }

            // 2) Holograma 2–5 bloques arriba (usa el API si está presente)
            try {
                HoloDisplaysAPI api = HoloDisplaysAPI.get("xoneblock");

                String idSuffix = bp.getX() + "_" + bp.getY() + "_" + bp.getZ() + "_" + serverWorld.getTime();
                String displayId = "netherportal_display_" + idSuffix;
                String hologramId = "netherportal_hologram_" + idSuffix;

                api.createTextDisplay(displayId, display -> {
                    display.text(
                            "<#ff6a00>Portal del Nether",
                            "<#ffdd55>‣ Clic para activar..."
                    );
                    display.billboardMode("center");
                    display.scale(1.5f, 1.5f, 1.5f);
                    display.shadow(false);
                    display.opacity(1.0f);
                });

                String worldId = serverWorld.getRegistryKey().getValue().toString();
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
            } catch (Throwable ignored) {
                // Silencio si no está HoloDisplays
            }
        }

        this.discard();
    }
}
