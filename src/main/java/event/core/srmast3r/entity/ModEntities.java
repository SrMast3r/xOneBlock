package event.core.srmast3r.entity;

import event.core.srmast3r.util.geo.EntityUtil;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import java.util.function.Supplier;

public final class ModEntities {

    public static final EntityType<PortalEntity> PORTAL =
            EntityUtil.registerEntity(
                    "xoneblock",
                    "portal",
                    PortalEntity::new,
                    (Supplier<DefaultAttributeContainer.Builder>) PortalEntity::createMobAttributes,
                    5.0f, 5.0f
            );

    public static final EntityType<EndThrownEntity> END_THROWN = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of("xoneblock", "end_thrown"),
            FabricEntityTypeBuilder.<EndThrownEntity>create(SpawnGroup.MISC, EndThrownEntity::new)
                    .dimensions(EntityDimensions.fixed(0.25f, 0.25f))
                    .trackRangeChunks(4)
                    .trackedUpdateRate(10)
                    .build()
    );

    public static final EntityType<NetherThrownEntity> NETHER_THROWN = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of("xoneblock", "nether_thrown"),
            FabricEntityTypeBuilder.<NetherThrownEntity>create(SpawnGroup.MISC, NetherThrownEntity::new)
                    .dimensions(EntityDimensions.fixed(0.25f, 0.25f))
                    .trackRangeChunks(4)
                    .trackedUpdateRate(10)
                    .build()
    );

    public static final EntityType<EndPortalEntity> END_PORTAL =
            EntityUtil.registerEntity(
                    "xoneblock",
                    "end",
                    EndPortalEntity::new,
                    (Supplier<DefaultAttributeContainer.Builder>) EndPortalEntity::createMobAttributes,
                    2.5f, 2.5f
            );

    // ===== NETHER_PORTAL (nuevo) =====
    public static final EntityType<NetherPortalEntity> NETHER_PORTAL =
            EntityUtil.registerEntity(
                    "xoneblock",
                    "nether",
                    NetherPortalEntity::new,
                    (Supplier<DefaultAttributeContainer.Builder>) NetherPortalEntity::createMobAttributes,
                    2.5f, 2.5f // ajusta al tamaño real de tu modelo nether.geo.json
            );

    private ModEntities() {}

    /** Llama esto desde tu mod principal para asegurar carga estática */
    public static void init() { /* no-op */ }
}
