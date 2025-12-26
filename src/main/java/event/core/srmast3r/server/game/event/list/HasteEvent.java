package event.core.srmast3r.server.game.event.list;

import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import event.core.srmast3r.util.AdventureUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;

import java.time.Duration;

/**
 * Evento: Prisa minera ×multiplier durante 5 minutos.
 */
public final class HasteEvent implements IEventFactory {

    private final int multiplier; // 10, 20, etc.
    private final Duration duration = Duration.ofMinutes(5);

    public HasteEvent(int multiplier) {
        this.multiplier = Math.max(1, multiplier);
    }

    @Override
    public OneBlockEvent create(MinecraftServer server, OneBlockEventManager manager) {
        final int amplifier = Math.max(0, multiplier - 1);
        final int ticks = (int) (duration.toSeconds() * 20);

        return new OneBlockEvent(
                "haste_x" + multiplier,
                Text.literal("Prisa minera ×" + multiplier),
                duration,

                // startAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    AdventureUtil.broadcast(
                            "\n"
                                    + "              <#F4EBDC><b>¡Prisa minera activada!</b></#F4EBDC>\n"
                                    + "      <#E8D7FF>Todos los jugadores reciben prisa</#E8D7FF>\n"
                                    + "               <#B8F5C7><b>×" + multiplier + "</b></#B8F5C7>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "ui.toast.challenge_complete", 0.9f, 1.0f);
                    AdventureUtil.playSoundToAll(players, "block.note_block.pling", 0.8f, 1.15f);

                    players.forEach(p -> p.addStatusEffect(
                            new StatusEffectInstance(StatusEffects.HASTE, ticks, amplifier, true, true, true)
                    ));
                },

                // endAction
                () -> {
                    var players = server.getPlayerManager().getPlayerList();

                    players.forEach(p -> p.removeStatusEffect(StatusEffects.HASTE));

                    AdventureUtil.broadcast(
                            "\n"
                                    + "              <#F4EBDC><b>Prisa minera finalizada</b></#F4EBDC>\n"
                                    + "      <#E8D7FF>Los jugadores vuelven a velocidad normal.</#E8D7FF>\n"
                    );

                    AdventureUtil.playSoundToAll(players, "block.note_block.bass", 0.8f, 0.9f);
                }
        );
    }
}
