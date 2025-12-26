package event.core.srmast3r.disaster.tornado;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.particle.ParticleType;

public class TornadoDebrisParticleType extends ParticleType<TornadoDebrisParticleEffect> {
    public static final MapCodec<TornadoDebrisParticleEffect> CODEC = TornadoDebrisParticleEffect.CODEC;
    public static final PacketCodec<RegistryByteBuf, TornadoDebrisParticleEffect> PACKET_CODEC = TornadoDebrisParticleEffect.PACKET_CODEC;

    public TornadoDebrisParticleType() {
        super(false);
    }

    @Override
    public MapCodec<TornadoDebrisParticleEffect> getCodec() {
        return CODEC;
    }

    @Override
    public PacketCodec<? super RegistryByteBuf, TornadoDebrisParticleEffect> getPacketCodec() {
        return PACKET_CODEC;
    }
}