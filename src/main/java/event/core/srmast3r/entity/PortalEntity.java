package event.core.srmast3r.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class PortalEntity extends MobEntity implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final RawAnimation IDLE  = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation OPEN  = RawAnimation.begin().thenPlay("open");   // opcional
    private static final RawAnimation CLOSE = RawAnimation.begin().thenPlay("close");  // opcional

    // NBT rotación persistente
    private static final String NBT_LOCKED_YAW   = "LockedYaw";
    private static final String NBT_LOCKED_PITCH = "LockedPitch";

    public PortalEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        this.setAiDisabled(true);
        this.setPersistent();        // marca persistente
        this.setInvulnerable(true);  // invulnerable por defecto; excepciones abajo
        this.noClip = false;
    }

    public static DefaultAttributeContainer.Builder createMobAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 1.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
                .add(EntityAttributes.GENERIC_SCALE, 1.2)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0);
    }

    // ===== Persistencia de rotación =====
    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat(NBT_LOCKED_YAW, this.getYaw());
        nbt.putFloat(NBT_LOCKED_PITCH, this.getPitch());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);

        if (nbt.contains(NBT_LOCKED_YAW)) {
            float yaw = nbt.getFloat(NBT_LOCKED_YAW);
            this.setYaw(yaw);
            this.setBodyYaw(yaw);
            this.setHeadYaw(yaw);
            this.prevYaw = yaw;
        }
        if (nbt.contains(NBT_LOCKED_PITCH)) {
            float pitch = nbt.getFloat(NBT_LOCKED_PITCH);
            this.setPitch(pitch);
            this.prevPitch = pitch;
        }
    }

    // Mantener body/head yaw sincronizados con yaw
    @Override
    public void tick() {
        super.tick();
        float yaw = this.getYaw();
        this.setBodyYaw(yaw);
        this.setHeadYaw(yaw);
        this.prevYaw = yaw;
        this.prevPitch = this.getPitch();

        // (Opcional) mantener el chunk cargado si el portal debe estar siempre activo:
        // this.forceChunkLoaded(true);
    }

    // ===== NUNCA DESPAWNEAR =====
    @Override
    public boolean isPersistent() {
        // reporta siempre persistente
        return true;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    protected boolean isDisallowedInPeaceful() {
        return false;
    }

    // ===== Daño: solo creativo o /kill =====
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.isOf(DamageTypes.OUT_OF_WORLD)) { // /kill
            return false;
        }
        if (source.getAttacker() instanceof PlayerEntity player && player.isCreative()) {
            return false;
        }
        return true;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        return super.damage(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        // hook opcional al morir
    }

    // ===== GeckoLib =====
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<PortalEntity> ctrl =
                new AnimationController<>(this, "controller", 0, state -> {
                    if (!state.getController().isPlayingTriggeredAnimation()) {
                        state.setAndContinue(IDLE);
                    }
                    return PlayState.CONTINUE;
                });

        ctrl.triggerableAnim("idle", IDLE);
        ctrl.triggerableAnim("open", OPEN);
        ctrl.triggerableAnim("close", CLOSE);

        controllers.add(ctrl);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ——— QoL / colisiones / visibilidad ———
    @Override public boolean canFreeze() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushAway(Entity other) { /* no empujar */ }
}
