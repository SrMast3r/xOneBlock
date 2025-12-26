package event.core.srmast3r.disaster.tornado;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;

public record TornadoParticleEffect(float size, float rotationSpeed, int color) implements ParticleEffect {
    public static final MapCodec<TornadoParticleEffect> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.FLOAT.fieldOf("size").forGetter(TornadoParticleEffect::size),
                    Codec.FLOAT.fieldOf("rotationSpeed").forGetter(TornadoParticleEffect::rotationSpeed),
                    Codec.INT.fieldOf("color").forGetter(TornadoParticleEffect::color)
            ).apply(instance, TornadoParticleEffect::new)
    );

    public static final PacketCodec<RegistryByteBuf, TornadoParticleEffect> PACKET_CODEC = PacketCodec.ofStatic(
            (buf, effect) -> {
                buf.writeFloat(effect.size);
                buf.writeFloat(effect.rotationSpeed);
                buf.writeInt(effect.color);
            },
            buf -> new TornadoParticleEffect(buf.readFloat(), buf.readFloat(), buf.readInt())
    );

    @Override
    public ParticleType<?> getType() {
        return ModTornadoParticles.TORNADO_PARTICLE;
    }
}