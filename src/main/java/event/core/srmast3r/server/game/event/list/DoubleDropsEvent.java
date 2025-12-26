// src/main/java/event/core/srmast3r/server/game/event/list/DoubleDropsEvent.java
package event.core.srmast3r.server.game.event.list;

import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import event.core.srmast3r.util.AdventureUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;

import java.time.Duration;

/**
 * Evento: Drop ×2
 * - Mientras esté activo, TODO lo minado se multiplica ×2 en PlayerPickaxeListener.
 * - Este evento solo se encarga de la parte visual/sonora + duración.
 * - La lógica de duplicar drops vive en PlayerPickaxeListener.
 */
public final class DoubleDropsEvent implements IEventFactory {

    private final Duration duration;

    /**
     * @param duration Duración total del evento (ej. Duration.ofMinutes(3))
     */
    public DoubleDropsEvent(Duration duration) {
        this.duration = (duration == null || duration.isNegative() || duration.isZero())
                ? Duration.ofMinutes(3)
                : duration;
    }

    @Override
    public OneBlockEvent create(MinecraftServer server, OneBlockEventManager manager) {
        return new OneBlockEvent(
                "double_drops",
                Text.literal("Drop ×2"),
                duration,

                // startAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    AdventureUtil.broadcast(
                            "\n"
                                    + "            <#F4EBDC><b>¡Drop ×2 activado!</b></#F4EBDC>\n"
                                    + "      <#E8D7FF>Todos los bloques minados dan</#E8D7FF>\n"
                                    + "          <#B8F5C7><b>×2</b></#B8F5C7><white> ítems.</white>\n"
                                    + "      <#E8D7FF>Aprovecha mientras dure el efecto.</#E8D7FF>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "block.note_block.pling", 0.8f, 1.15f);
                },

                // endAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    AdventureUtil.broadcast(
                            "\n"
                                    + "            <#F4EBDC><b>Drop ×2 finalizado</b></#F4EBDC>\n"
                                    + "      <#E8D7FF>Los bloques vuelven a su drop normal.</#E8D7FF>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "block.note_block.bass", 0.8f, 0.9f);
                }
        );
    }
}
