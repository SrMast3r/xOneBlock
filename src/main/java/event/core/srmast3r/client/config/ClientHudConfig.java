package event.core.srmast3r.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.Expose;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Configuración del HUD del cliente (persistente y solo cliente). */
public final class ClientHudConfig {

    private static final Gson GSON = new GsonBuilder()
            .excludeFieldsWithoutExposeAnnotation()
            .setPrettyPrinting()
            .create();

    private static final Path PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("xoneblock-client.json");

    private static ClientHudConfig INSTANCE;

    @Expose public boolean showRotationHud = true;
    @Expose public boolean showProgressHud = true;

    /** Multiplicador de escala para RotationHud (se aplica a tu SCALE base) */
    @Expose public float rotationScale = 1.0f; // 0.5..2.0

    /** Multiplicador de escala para ProgressBarHud */
    @Expose public float progressScale = 1.0f; // 0.5..2.5

    private ClientHudConfig() {}

    public static ClientHudConfig get() {
        if (INSTANCE == null) INSTANCE = load();
        return INSTANCE;
    }

    public static void save() {
        try {
            Files.createDirectories(PATH.getParent());
            try (Writer w = Files.newBufferedWriter(PATH)) {
                GSON.toJson(get(), w);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static ClientHudConfig load() {
        if (Files.exists(PATH)) {
            try (Reader r = Files.newBufferedReader(PATH)) {
                ClientHudConfig cfg = GSON.fromJson(r, ClientHudConfig.class);
                return sanitize(cfg != null ? cfg : new ClientHudConfig());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        ClientHudConfig cfg = new ClientHudConfig();
        save();
        return cfg;
    }

    private static ClientHudConfig sanitize(ClientHudConfig cfg) {
        if (cfg.rotationScale < 0.5f) cfg.rotationScale = 0.5f;
        if (cfg.rotationScale > 2.0f) cfg.rotationScale = 2.0f;
        if (cfg.progressScale < 0.5f) cfg.progressScale = 0.5f;
        if (cfg.progressScale > 2.5f) cfg.progressScale = 2.5f;
        return cfg;
    }
}
