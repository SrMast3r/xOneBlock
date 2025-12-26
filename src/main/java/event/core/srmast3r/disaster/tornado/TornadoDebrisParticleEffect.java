package event.core.srmast3r.disaster.tornado;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;

public record TornadoDebrisParticleEffect(int blockColor) implements ParticleEffect {
    public static final MapCodec<TornadoDebrisParticleEffect> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.fieldOf("blockColor").forGetter(TornadoDebrisParticleEffect::blockColor)
            ).apply(instance, TornadoDebrisParticleEffect::new)
    );

    public static final PacketCodec<RegistryByteBuf, TornadoDebrisParticleEffect> PACKET_CODEC = PacketCodec.ofStatic(
            (buf, effect) -> buf.writeInt(effect.blockColor),
            buf -> new TornadoDebrisParticleEffect(buf.readInt())
    );

    @Override
    public ParticleType<?> getType() {
        return ModTornadoParticles.TORNADO_DEBRIS_PARTICLE;
    }
}