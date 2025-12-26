package event.core.srmast3r.disaster.tornado;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.particle.ParticleType;

public class TornadoParticleType extends ParticleType<TornadoParticleEffect> {
    public static final MapCodec<TornadoParticleEffect> CODEC = TornadoParticleEffect.CODEC;
    public static final PacketCodec<RegistryByteBuf, TornadoParticleEffect> PACKET_CODEC = TornadoParticleEffect.PACKET_CODEC;

    public TornadoParticleType() {
        super(false);
    }

    @Override
    public MapCodec<TornadoParticleEffect> getCodec() {
        return CODEC;
    }

    @Override
    public PacketCodec<? super RegistryByteBuf, TornadoParticleEffect> getPacketCodec() {
        return PACKET_CODEC;
    }
}