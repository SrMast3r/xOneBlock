package event.core.srmast3r.entity;

import event.core.srmast3r.entity.handler.NetherHandler; // crea un handler análogo si lo necesitas
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Entidad “NetherPortalEntity” con el mismo flujo de fases/animaciones
 * que EndPortalEntity, pensada para usarse con nether.geo.json y nether.animation.json.
 */
public class NetherPortalEntity extends MobEntity implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // === Clips definidos en tu nether.animation.json ===
    private static final RawAnimation IDLE_ANIM    = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ACTIVAR_ANIM = RawAnimation.begin().thenPlay("activar");
    private static final RawAnimation ACTIVO_ANIM  = RawAnimation.begin().thenLoop("activo");
    private static final RawAnimation CERRAR_ANIM  = RawAnimation.begin().thenPlay("cerrar");

    // === NBT keys (prefijo NETHER_) ===
    private static final String NBT_LOCKED_YAW   = "NetherLockedYaw";
    private static final String NBT_LOCKED_PITCH = "NetherLockedPitch";
    private static final String NBT_PHASE        = "NetherPortalPhase";

    // === Fases ===
    public enum Phase {
        IDLE(0), ACTIVANDO(1), ACTIVO(2), CERRANDO(3);
        final int id;
        Phase(int id){ this.id = id; }
        static Phase byId(int id){
            for (Phase p : values()) if (p.id == id) return p;
            return IDLE;
        }
    }

    private static final TrackedData<Integer> PHASE =
            DataTracker.registerData(NetherPortalEntity.class, TrackedDataHandlerRegistry.INTEGER);

    public NetherPortalEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        this.setAiDisabled(true);
        this.setPersistent();
        this.setInvulnerable(true);
        this.noClip = false;
    }

    // 1.21.1 signature
    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(PHASE, Phase.IDLE.id);
    }

    public static DefaultAttributeContainer.Builder createMobAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 1.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
                .add(EntityAttributes.GENERIC_SCALE, 2.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0);
    }

    public Phase getPhase() {
        return Phase.byId(this.dataTracker.get(PHASE));
    }

    public void setPhase(Phase p) {
        this.dataTracker.set(PHASE, p.id);
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, net.minecraft.util.Hand hand) {
        // Si aún no tienes handler, devuelve directamente PASS o replica el de EndHandler
        return NetherHandler.onInteract(this, player);
        // return ActionResult.PASS;
    }

    // API de control
    public void beginActivate() {
        Phase p = getPhase();
        if (p == Phase.IDLE || p == Phase.CERRANDO) setPhase(Phase.ACTIVANDO);
    }
    public void beginClose() {
        Phase p = getPhase();
        if (p == Phase.ACTIVO || p == Phase.IDLE) setPhase(Phase.CERRANDO);
    }

    // ===== Persistencia =====
    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat(NBT_LOCKED_YAW, this.getYaw());
        nbt.putFloat(NBT_LOCKED_PITCH, this.getPitch());
        nbt.putInt(NBT_PHASE, this.dataTracker.get(PHASE));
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
        if (nbt.contains(NBT_PHASE)) {
            setPhase(Phase.byId(nbt.getInt(NBT_PHASE)));
        }
    }

    @Override
    public void tick() {
        super.tick();
        float yaw = this.getYaw();
        this.setBodyYaw(yaw);
        this.setHeadYaw(yaw);
        this.prevYaw = yaw;
        this.prevPitch = this.getPitch();
    }

    // ===== NUNCA DESPAWNEAR =====
    @Override public boolean isPersistent() { return true; }
    @Override public boolean canImmediatelyDespawn(double distanceSquared) { return false; }
    @Override protected boolean isDisallowedInPeaceful() { return false; }

    // ===== Daño: solo creativo o /kill =====
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.isOf(DamageTypes.OUT_OF_WORLD)) return false; // /kill
        if (source.getAttacker() instanceof PlayerEntity player && player.isCreative()) return false;
        return true;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) return false;
        return super.damage(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        // cleanup opcional
    }

    // ===== GeckoLib =====
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<NetherPortalEntity>(this, "controller", 0, state -> {
            Phase phase = getPhase();

            switch (phase) {
                case IDLE -> {
                    state.setAnimation(IDLE_ANIM);
                    return PlayState.CONTINUE;
                }
                case ACTIVANDO -> {
                    state.setAnimation(ACTIVAR_ANIM);
                    if (state.getController().hasAnimationFinished()) {
                        setPhase(Phase.ACTIVO);
                    }
                    return PlayState.CONTINUE;
                }
                case ACTIVO -> {
                    state.setAnimation(ACTIVO_ANIM);
                    return PlayState.CONTINUE;
                }
                case CERRANDO -> {
                    state.setAnimation(CERRAR_ANIM);
                    if (state.getController().hasAnimationFinished()) {
                        this.discard(); // o setPhase(Phase.IDLE) si quieres reuso
                    }
                    return PlayState.CONTINUE;
                }
                default -> {
                    state.setAnimation(IDLE_ANIM);
                    return PlayState.CONTINUE;
                }
            }
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    // QoL
    @Override public boolean canFreeze() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushAway(Entity other) { /* no empujar */ }
}
