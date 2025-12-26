package event.core.srmast3r.disaster.tornado;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;

@Environment(EnvType.CLIENT)
public class TornadoDebrisParticle extends SpriteBillboardParticle {

    protected TornadoDebrisParticle(ClientWorld world, double x, double y, double z,
                                    double velocityX, double velocityY, double velocityZ,
                                    TornadoDebrisParticleEffect parameters) {
        super(world, x, y, z, velocityX, velocityY, velocityZ);

        this.maxAge = 200;
        this.scale = 0.2f + world.random.nextFloat() * 0.3f;
        this.setColorForAge(parameters.blockColor());

        this.velocityX = velocityX + (world.random.nextDouble() - 0.5) * 0.2;
        this.velocityY = velocityY + world.random.nextDouble() * 0.5;
        this.velocityZ = velocityZ + (world.random.nextDouble() - 0.5) * 0.2;
    }

    private void setColorForAge(int color) {
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;

        this.red = r;
        this.green = g;
        this.blue = b;
        this.alpha = 1.0f;
    }

    @Override
    public void tick() {
        this.prevPosX = this.x;
        this.prevPosY = this.y;
        this.prevPosZ = this.z;

        if (this.age++ >= this.maxAge) {
            this.markDead();
            return;
        }

        this.velocityY -= 0.02; // Gravedad
        this.move(this.velocityX, this.velocityY, this.velocityZ);

        // Rotación
        this.velocityX *= 0.99;
        this.velocityZ *= 0.99;

        // Desvanecer al final
        if (this.age > this.maxAge - 20) {
            this.alpha = (float)(this.maxAge - this.age) / 20.0f;
        }
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_OPAQUE;
    }

    @Environment(EnvType.CLIENT)
    public static class Factory implements ParticleFactory<TornadoDebrisParticleEffect> {
        private final SpriteProvider spriteProvider;

        public Factory(SpriteProvider spriteProvider) {
            this.spriteProvider = spriteProvider;
        }

        @Override
        public Particle createParticle(TornadoDebrisParticleEffect parameters, ClientWorld world,
                                       double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ) {
            TornadoDebrisParticle particle = new TornadoDebrisParticle(world, x, y, z, velocityX, velocityY, velocityZ, parameters);
            particle.setSprite(this.spriteProvider);
            return particle;
        }
    }
}