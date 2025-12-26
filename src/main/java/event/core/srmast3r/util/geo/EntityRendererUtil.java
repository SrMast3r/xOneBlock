package event.core.srmast3r.util.geo;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Utilidad para crear renderers GeckoLib (lado cliente).
 */
public final class EntityRendererUtil {

    public static <T extends MobEntity & GeoEntity> EntityRendererFactory<T> defaultRenderer(String modId, String id) {
        return ctx -> new GeoEntityRenderer<>(ctx, new GeoModel<T>() {
            @Override
            public Identifier getModelResource(T entity) {
                return Identifier.of(modId, "geo/" + id + ".geo.json");
            }

            @Override
            public Identifier getTextureResource(T entity) {
                return Identifier.of(modId, "textures/entity/" + id + ".png");
            }

            @Override
            public Identifier getAnimationResource(T entity) {
                return Identifier.of(modId, "animations/" + id + ".animation.json");
            }
        });
    }

    private EntityRendererUtil() {}
}
