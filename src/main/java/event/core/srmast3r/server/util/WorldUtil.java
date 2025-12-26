package event.core.srmast3r.server.util;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.World;

public final class WorldUtil {
    private WorldUtil() {}

    public static ServerWorld worldByKey(MinecraftServer server, String key) {
        if (server == null || key == null) return null;
        Identifier id = Identifier.tryParse(key);
        if (id == null) return null;

        RegistryKey<World> dimKey = RegistryKey.of(RegistryKeys.WORLD, id);

        return server.getWorld(dimKey); // devuelve ServerWorld
    }

    public static String keyOverworld() { return "minecraft:overworld"; }
    public static String keyNether()    { return "minecraft:the_nether"; }
    public static String keyEnd()       { return "minecraft:the_end"; }
}
