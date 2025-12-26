package event.core.srmast3r.util;

import net.kyori.adventure.platform.fabric.FabricServerAudiences;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.time.Duration;

public class AdventureUtil {

    private static FabricServerAudiences serverAudience;

    public static void init(MinecraftServer server) {
        serverAudience = FabricServerAudiences.of(server);
    }

    public static void sendChat(ServerPlayerEntity player, String miniMessage) {
        serverAudience.audience(player).sendMessage(parse(miniMessage));
    }

    public static void broadcast(String miniMessage) {
        serverAudience.all().sendMessage(parse(miniMessage));
    }

    public static void sendChatToAll(Iterable<ServerPlayerEntity> players, String miniMessage) {
        Component component = parse(miniMessage);
        for (ServerPlayerEntity player : players) {
            serverAudience.audience(player).sendMessage(component);
        }
    }
    public static void playSound(ServerPlayerEntity player, String namespacedSound, float volume, float pitch) {
        Sound sound = Sound.sound(org.spongepowered.include.com.google.common.base.Preconditions.checkNotNull(
                        net.kyori.adventure.key.Key.key(namespacedSound)),
                Sound.Source.MASTER, volume, pitch);
        serverAudience.audience(player).playSound(sound);
    }

    public static void playSoundToAll(Iterable<ServerPlayerEntity> players, String namespacedSound, float volume, float pitch) {
        Sound sound = Sound.sound(net.kyori.adventure.key.Key.key(namespacedSound), Sound.Source.MASTER, volume, pitch);
        for (ServerPlayerEntity player : players) {
            serverAudience.audience(player).playSound(sound);
        }
    }

    public static void sendActionBar(ServerPlayerEntity player, String miniMessage) {
        serverAudience.audience(player).sendActionBar(parse(miniMessage));
    }

    public static void sendActionBarToAll(Iterable<ServerPlayerEntity> players, String miniMessage) {
        Component component = parse(miniMessage);
        for (ServerPlayerEntity player : players) {
            serverAudience.audience(player).sendActionBar(component);
        }
    }


    public static void sendTitle(ServerPlayerEntity player, String title, String subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        Title titleObj = Title.title(
                parse(title),
                parse(subtitle),
                Title.Times.times(Duration.ofMillis(ticksToMillis(fadeInTicks)),
                        Duration.ofMillis(ticksToMillis(stayTicks)),
                        Duration.ofMillis(ticksToMillis(fadeOutTicks)))
        );
        serverAudience.audience(player).showTitle(titleObj);
    }

    public static void sendTitleToAll(Iterable<ServerPlayerEntity> players, String title, String subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        Title titleObj = Title.title(
                parse(title),
                parse(subtitle),
                Title.Times.times(Duration.ofMillis(ticksToMillis(fadeInTicks)),
                        Duration.ofMillis(ticksToMillis(stayTicks)),
                        Duration.ofMillis(ticksToMillis(fadeOutTicks)))
        );
        for (ServerPlayerEntity player : players) {
            serverAudience.audience(player).showTitle(titleObj);
        }
    }

    public static void clearTitle(ServerPlayerEntity player) {
        serverAudience.audience(player).clearTitle();
    }


    private static Component parse(String miniMessage) {
        return MiniMessage.miniMessage().deserialize(miniMessage);
    }

    private static long ticksToMillis(int ticks) {
        return ticks * 50L;
    }
}
