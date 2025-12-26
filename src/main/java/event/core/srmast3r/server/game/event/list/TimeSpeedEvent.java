package event.core.srmast3r.server.game.event.list;

import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import event.core.srmast3r.util.AdventureUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;

import java.time.Duration;

/**
 * Evento: Velocidad Aumentada — acelera el tick rate multiplicándolo.
 */
public final class TimeSpeedEvent implements IEventFactory {

    private final int multiplier;
    private final int seconds;

    public TimeSpeedEvent(int multiplier, int seconds) {
        this.multiplier = Math.max(1, multiplier);
        this.seconds = Math.max(1, seconds);
    }

    @Override
    public OneBlockEvent create(MinecraftServer server, OneBlockEventManager manager) {

        return new OneBlockEvent(
                "time_speed_x" + multiplier,
                Text.literal("Velocidad Aumentada ×" + multiplier),
                Duration.ofSeconds(seconds),

                // startAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    AdventureUtil.broadcast(
                            "\n"
                                    + "          <#F4EBDC><b>¡Velocidad Aumentada activada!</b></#F4EBDC>\n"
                                    + "     <#E8D7FF>El tiempo en el mundo ahora corre</#E8D7FF>\n"
                                    + "               <#B8F5C7><b>×" + multiplier + "</b></#B8F5C7>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "ui.toast.challenge_complete", 0.9f, 1.0f);
                    AdventureUtil.playSoundToAll(players, "block.note_block.pling", 0.8f, 1.15f);

                    server.getCommandManager().executeWithPrefix(
                            server.getCommandSource(),
                            "tick rate " + multiplier
                    );
                },

                // endAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    server.getCommandManager().executeWithPrefix(
                            server.getCommandSource(),
                            "tick rate 1"
                    );

                    AdventureUtil.broadcast(
                            "\n"
                                    + "         <#F4EBDC><b>Velocidad Aumentada finalizada</b></#F4EBDC>\n"
                                    + "     <#E8D7FF>El mundo vuelve a su velocidad normal.</#E8D7FF>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "block.note_block.bass", 0.8f, 0.9f);
                }
        );
    }
}
