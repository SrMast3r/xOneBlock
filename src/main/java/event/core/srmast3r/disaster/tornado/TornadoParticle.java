package event.core.srmast3r.disaster.tornado;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;

@Environment(EnvType.CLIENT)
public class TornadoParticle extends SpriteBillboardParticle {
    private final float rotationSpeed;

    protected TornadoParticle(ClientWorld world, double x, double y, double z,
                              double velocityX, double velocityY, double velocityZ,
                              TornadoParticleEffect parameters) {
        super(world, x, y, z, velocityX, velocityY, velocityZ);

        this.rotationSpeed = parameters.rotationSpeed();
        this.maxAge = 100;
        this.scale = parameters.size();
        this.setColorForAge(parameters.color());

        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.velocityZ = velocityZ;
    }

    private void setColorForAge(int color) {
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;

        float ageFactor = (float) this.age / this.maxAge;
        this.red = r * (1.0f - ageFactor * 0.5f);
        this.green = g * (1.0f - ageFactor * 0.5f);
        this.blue = b * (1.0f - ageFactor * 0.5f);
        this.alpha = 1.0f - ageFactor;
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

        // Movimiento en espiral
        double time = this.age * 0.1;
        this.velocityX = Math.cos(time) * rotationSpeed;
        this.velocityZ = Math.sin(time) * rotationSpeed;
        this.velocityY = 0.2;

        this.move(this.velocityX, this.velocityY, this.velocityZ);

        // Reducir tamaño con el tiempo
        this.scale *= 0.98f;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Environment(EnvType.CLIENT)
    public static class Factory implements ParticleFactory<TornadoParticleEffect> {
        private final SpriteProvider spriteProvider;

        public Factory(SpriteProvider spriteProvider) {
            this.spriteProvider = spriteProvider;
        }

        @Override
        public Particle createParticle(TornadoParticleEffect parameters, ClientWorld world,
                                       double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ) {
            TornadoParticle particle = new TornadoParticle(world, x, y, z, velocityX, velocityY, velocityZ, parameters);
            particle.setSprite(this.spriteProvider);
            return particle;
        }
    }
}