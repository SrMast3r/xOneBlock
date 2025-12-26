package event.core.srmast3r.util.geo;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animatable.GeoEntity;

import java.util.function.Supplier;

/**
 * Utilidad para registrar entidades (lado servidor).
 */
public final class EntityUtil {

    public static <T extends MobEntity & GeoEntity> EntityType<T> registerEntity(
            String modId,
            String id,
            EntityType.EntityFactory<T> factory,
            Supplier<DefaultAttributeContainer.Builder> attributes,
            float width, float height
    ) {
        EntityType<T> type = Registry.register(
                Registries.ENTITY_TYPE,
                Identifier.of(modId, id),
                FabricEntityTypeBuilder.create(SpawnGroup.MISC, factory)
                        .dimensions(EntityDimensions.fixed(width, height))
                        .trackRangeChunks(16)
                        .build()
        );

        FabricDefaultAttributeRegistry.register(type, attributes.get());
        return type;
    }

    private EntityUtil() {}
}
