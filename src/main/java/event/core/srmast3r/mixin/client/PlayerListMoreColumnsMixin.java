package event.core.srmast3r.mixin.client;

import net.minecraft.client.gui.hud.PlayerListHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(PlayerListHud.class)
public class PlayerListMoreColumnsMixin {


    @ModifyConstant(method = "collectPlayerEntries", constant = @Constant(longValue = 80L))
    private long xcore$limitToTwenty(long original) {
        return 20L;
    }
}