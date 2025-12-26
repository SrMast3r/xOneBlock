package event.core.srmast3r.disaster.tornado;

import event.core.srmast3r.XOneBlock;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModTornadoParticles {
    public static final ParticleType<TornadoParticleEffect> TORNADO_PARTICLE =
            new TornadoParticleType();
    public static final ParticleType<TornadoDebrisParticleEffect> TORNADO_DEBRIS_PARTICLE =
            new TornadoDebrisParticleType();

    public static void register() {
        Registry.register(Registries.PARTICLE_TYPE, Identifier.of(XOneBlock.MOD_ID, "tornado"), TORNADO_PARTICLE);
        Registry.register(Registries.PARTICLE_TYPE, Identifier.of(XOneBlock.MOD_ID, "tornado_debris"), TORNADO_DEBRIS_PARTICLE);
    }
}