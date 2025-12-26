package event.core.srmast3r.disaster.tornado;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.registry.tag.BlockTags;

import java.util.UUID;

public class TornadoDisaster {
    private final UUID id;
    private final Vec3d position;
    private int age;
    private final Random random;
    private final int duration;

    public TornadoDisaster(double x, double y, double z) {
        this.id = UUID.randomUUID();
        this.position = new Vec3d(x, y, z);
        this.age = 0;
        this.random = Random.create();
        this.duration = TornadoConfig.TORNADO_DURATION;
    }

    public TornadoDisaster(BlockPos pos) {
        this(pos.getX(), pos.getY(), pos.getZ());
    }

    public UUID getId() {
        return id;
    }

    public Vec3d getPosition() {
        return position;
    }

    public int getAge() {
        return age;
    }

    public boolean tick(ServerWorld world) {
        age++;

        if (age > duration) {
            return true; // Remover tornado
        }

        int radius = TornadoConfig.TORNADO_SIZE;
        double windStrength = TornadoConfig.TORNADO_WIND_STRENGTH;

        // Efectos en bloques
        affectBlocks(world, radius);

        // Efectos en entidades
        affectEntities(world, radius, windStrength);

        // Efectos de sonido
        if (age % 100 == 0) {
            world.playSound(null,
                    BlockPos.ofFloored(position),
                    SoundEvents.ENTITY_ENDER_DRAGON_FLAP,
                    SoundCategory.WEATHER,
                    TornadoConfig.TORNADO_SOUND_VOLUME,
                    0.5f + random.nextFloat() * 0.3f
            );
        }

        // Partículas (serverside - para sincronizar con clientes)
        if (age % 5 == 0) {
            spawnServerParticles(world, radius);
        }

        return false;
    }

    private void affectBlocks(ServerWorld world, int radius) {
        BlockPos center = BlockPos.ofFloored(position);

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -2; y <= radius / 2; y++) {
                    BlockPos blockPos = center.add(x, y, z);
                    double distance = Math.sqrt(x*x + z*z);

                    if (distance <= radius && world.isChunkLoaded(blockPos)) {
                        BlockState state = world.getBlockState(blockPos);

                        if (!state.isAir() && distance < radius * 0.4) {
                            // Zona interior - destrucción fuerte
                            if (canDestroyBlock(state) && random.nextFloat() < 0.1f) {
                                world.breakBlock(blockPos, true);
                                spawnFallingBlock(world, blockPos, state);
                            }
                        } else if (distance < radius * 0.7) {
                            // Zona media - efectos moderados
                            if (canLiftBlock(state) && random.nextFloat() < 0.05f) {
                                spawnFallingBlock(world, blockPos, state);
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean canDestroyBlock(BlockState state) {
        return state.isIn(BlockTags.LEAVES) ||
                state.isIn(BlockTags.FLOWERS) ||
                state.getBlock() == Blocks.STONE ||
                state.getBlock() == Blocks.GRASS_BLOCK ||
                state.getBlock() == Blocks.TALL_GRASS ||
                state.getBlock() == Blocks.FERN ||
                state.isIn(BlockTags.SMALL_FLOWERS);
    }

    private boolean canLiftBlock(BlockState state) {
        return state.isIn(BlockTags.LEAVES) ||
                state.isIn(BlockTags.SMALL_FLOWERS) ||
                state.getBlock() == Blocks.GRASS_BLOCK;
    }

    private void spawnFallingBlock(ServerWorld world, BlockPos pos, BlockState state) {
        if (state.isAir()) return;

        FallingBlockEntity fallingBlock = FallingBlockEntity.spawnFromBlock(world, pos, state);
        if (fallingBlock != null) {
            double angle = random.nextDouble() * Math.PI * 2;
            double strength = 0.5 + random.nextDouble() * 0.5;

            fallingBlock.setVelocity(
                    Math.cos(angle) * strength,
                    1.0 + random.nextDouble(),
                    Math.sin(angle) * strength
            );
            fallingBlock.velocityModified = true;
        }
    }

    private void affectEntities(ServerWorld world, int radius, double windStrength) {
        Box affectedArea = new Box(
                position.getX() - radius - 10, position.getY() - 5, position.getZ() - radius - 10,
                position.getX() + radius + 10, position.getY() + radius + 15, position.getZ() + radius + 10
        );

        for (Entity entity : world.getEntitiesByClass(Entity.class, affectedArea, this::canAffectEntity)) {
            Vec3d entityPos = entity.getPos();
            Vec3d toCenter = position.subtract(entityPos);
            double horizontalDistance = Math.sqrt(toCenter.x * toCenter.x + toCenter.z * toCenter.z);

            if (horizontalDistance < radius + 8) {
                // Calcular fuerza del vortex
                double strength = calculateVortexStrength(horizontalDistance, radius, windStrength);

                if (strength > 0.01) {
                    // Fuerza vortex (movimiento circular)
                    Vec3d vortexForce = new Vec3d(
                            -toCenter.z * strength * 0.2,
                            strength * 0.3,
                            toCenter.x * strength * 0.2
                    );

                    // Fuerza de elevación
                    Vec3d liftForce = new Vec3d(0, strength * 0.4, 0);

                    // Fuerza total
                    Vec3d totalForce = vortexForce.add(liftForce);

                    entity.addVelocity(totalForce.x, totalForce.y, totalForce.z);
                    entity.velocityModified = true;

                    // Rotación adicional para items
                    if (entity instanceof ItemEntity) {
                        entity.addVelocity(
                                (random.nextDouble() - 0.5) * 0.1,
                                random.nextDouble() * 0.1,
                                (random.nextDouble() - 0.5) * 0.1
                        );
                    }
                }
            }
        }
    }

    private double calculateVortexStrength(double distance, int radius, double baseStrength) {
        if (distance < radius * 0.3) {
            return baseStrength * (1.0 - distance / (radius * 0.3));
        } else if (distance < radius) {
            return baseStrength * (1.0 - (distance - radius * 0.3) / (radius * 0.7));
        } else {
            return baseStrength * 0.1 * (1.0 - (distance - radius) / 8.0);
        }
    }

    private boolean canAffectEntity(Entity entity) {
        if (entity.isSpectator()) return false;
        if (entity instanceof PlayerEntity player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return true;
    }

    private void spawnServerParticles(ServerWorld world, int radius) {
        for (int i = 0; i < TornadoConfig.TORNADO_PARTICLE_COUNT; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double particleRadius = random.nextDouble() * radius;
            double height = random.nextDouble() * 15;

            double x = position.getX() + Math.cos(angle) * particleRadius;
            double y = position.getY() + height;
            double z = position.getZ() + Math.sin(angle) * particleRadius;

            world.spawnParticles(
                    ParticleTypes.CLOUD,
                    x, y, z,
                    1,
                    -Math.sin(angle) * 0.3, 0.2, Math.cos(angle) * 0.3,
                    0.1
            );
        }
    }

    public void spawnClientParticles(World world) {
        if (world.isClient()) {
            int radius = TornadoConfig.TORNADO_SIZE;
            Random rand = world.getRandom();

            for (int i = 0; i < 5; i++) {
                double angle = rand.nextDouble() * Math.PI * 2;
                double particleRadius = rand.nextDouble() * radius;
                double height = rand.nextDouble() * 12;

                double x = position.getX() + Math.cos(angle) * particleRadius;
                double y = position.getY() + height;
                double z = position.getZ() + Math.sin(angle) * particleRadius;

                world.addParticle(
                        ParticleTypes.CLOUD,
                        x, y, z,
                        -Math.sin(angle) * 0.4, 0.3, Math.cos(angle) * 0.4
                );
            }
        }
    }

    public boolean shouldRemove() {
        return age > duration;
    }

    public double getProgress() {
        return (double) age / duration;
    }
}