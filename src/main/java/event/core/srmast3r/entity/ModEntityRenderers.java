package event.core.srmast3r.entity;

import event.core.srmast3r.util.geo.EntityRendererUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Environment(EnvType.CLIENT)
public final class ModEntityRenderers {
    public static void register() {
        // Proyectil
        EntityRendererRegistry.register(ModEntities.END_THROWN, ctx -> new FlyingItemEntityRenderer<>(ctx));
// Proyectil Nether
        EntityRendererRegistry.register(ModEntities.NETHER_THROWN, ctx -> new FlyingItemEntityRenderer<>(ctx));

        // ===== PORTAL base =====
        EntityRendererRegistry.register(ModEntities.PORTAL, (EntityRendererFactory.Context ctx) ->
                new GeoEntityRenderer<>(ctx, new GeoModel<PortalEntity>() {
                    @Override
                    public Identifier getModelResource(PortalEntity entity) {
                        return Identifier.of("xoneblock", "geo/portal.geo.json");
                    }
                    @Override
                    public Identifier getTextureResource(PortalEntity entity) {
                        return Identifier.of("xoneblock", "textures/entity/portal.png");
                    }
                    @Override
                    public Identifier getAnimationResource(PortalEntity entity) {
                        return Identifier.of("xoneblock", "animations/portal.animation.json");
                    }
                }) {
                    @Override
                    public RenderLayer getRenderType(PortalEntity animatable,
                                                     Identifier texture,
                                                     VertexConsumerProvider bufferSource,
                                                     float partialTick) {
                        return RenderLayer.getEntityTranslucent(texture);
                    }
                }
        );

        // ===== END_PORTAL (existente) =====
        EntityRendererRegistry.register(ModEntities.END_PORTAL, (EntityRendererFactory.Context ctx) ->
                new GeoEntityRenderer<>(ctx, new GeoModel<EndPortalEntity>() {
                    @Override
                    public Identifier getModelResource(EndPortalEntity entity) {
                        return Identifier.of("xoneblock", "geo/end.geo.json");
                    }
                    @Override
                    public Identifier getTextureResource(EndPortalEntity entity) {
                        return Identifier.of("xoneblock", "textures/entity/end.png");
                    }
                    @Override
                    public Identifier getAnimationResource(EndPortalEntity entity) {
                        return Identifier.of("xoneblock", "animations/end.animation.json");
                    }
                }) {
                    @Override
                    public RenderLayer getRenderType(EndPortalEntity animatable,
                                                     Identifier texture,
                                                     VertexConsumerProvider bufferSource,
                                                     float partialTick) {
                        return RenderLayer.getEntityTranslucent(texture);
                    }
                }
        );

        // ===== NETHER_PORTAL (nuevo) =====
        EntityRendererRegistry.register(ModEntities.NETHER_PORTAL, (EntityRendererFactory.Context ctx) ->
                new GeoEntityRenderer<>(ctx, new GeoModel<NetherPortalEntity>() {
                    @Override
                    public Identifier getModelResource(NetherPortalEntity entity) {
                        return Identifier.of("xoneblock", "geo/nether.geo.json");
                    }
                    @Override
                    public Identifier getTextureResource(NetherPortalEntity entity) {
                        return Identifier.of("xoneblock", "textures/entity/nether.png");
                    }
                    @Override
                    public Identifier getAnimationResource(NetherPortalEntity entity) {
                        return Identifier.of("xoneblock", "animations/nether.animation.json");
                    }
                }) {
                    @Override
                    public RenderLayer getRenderType(NetherPortalEntity animatable,
                                                     Identifier texture,
                                                     VertexConsumerProvider bufferSource,
                                                     float partialTick) {
                        // Translucente para brillos/alpha del portal
                        return RenderLayer.getEntityTranslucent(texture);
                    }
                }
        );

        // Alternativa utilitaria:
        // EntityRendererRegistry.register(ModEntities.NETHER_PORTAL,
        //         EntityRendererUtil.defaultRenderer("xoneblock", "nether"));
    }

    private ModEntityRenderers() {}
}
