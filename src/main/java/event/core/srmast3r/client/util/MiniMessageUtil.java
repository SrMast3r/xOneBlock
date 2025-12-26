package event.core.srmast3r.client.util;

import net.kyori.adventure.platform.fabric.FabricClientAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minecraft.text.Text;

public final class MiniMessageUtil {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private MiniMessageUtil() {}

    public static Text miniMessageToText(String mini) {
        if (mini == null || mini.isEmpty()) return Text.empty();

        String sanitized = sanitizeLegacy(mini);

        Component component = MM.deserialize(sanitized);
        return FabricClientAudiences.of().toNative(component);
    }

    private static String sanitizeLegacy(String text) {
        return text.replace("§6", "<gold>")
                .replace("§c", "<red>")
                .replace("§a", "<green>")
                .replace("§f", "<white>")
                .replace("§e", "<yellow>")
                .replace("§b", "<aqua>")
                .replace("§d", "<light_purple>")
                .replace("§7", "<gray>")
                .replace("§0", "<black>");
    }
}
