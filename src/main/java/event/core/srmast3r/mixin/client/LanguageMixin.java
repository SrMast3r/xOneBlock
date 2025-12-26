package event.core.srmast3r.mixin.client;

import net.minecraft.client.resource.language.LanguageDefinition;
import net.minecraft.client.resource.language.LanguageManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.SortedMap;
import java.util.TreeMap;

@Mixin(LanguageManager.class)
public class LanguageMixin {

    @Inject(method = "getAllLanguages", at = @At("RETURN"), cancellable = true)
    private void filterLanguages(CallbackInfoReturnable<SortedMap<String, LanguageDefinition>> cir) {
        SortedMap<String, LanguageDefinition> original = cir.getReturnValue();
        SortedMap<String, LanguageDefinition> filtered = new TreeMap<>();

        // Mantener solo Inglés (US) y Español (México)
        if (original.containsKey("en_us")) {
            filtered.put("en_us", original.get("en_us"));
        }
        if (original.containsKey("es_mx")) { // Cambiar a es_es si prefieres España
            filtered.put("es_mx", original.get("es_mx"));
        }

        cir.setReturnValue(filtered);
    }
}
