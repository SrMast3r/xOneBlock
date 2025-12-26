package event.core.srmast3r.util;

import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.representer.Representer;

import java.io.*;
import java.nio.file.Path;

public class ServerConfigUtil<T> {

    private static final Logger LOGGER = LoggerFactory.getLogger("ServerConfigUtil");

    private final Class<T> configClass;
    private final String fileName;
    private File configFile;
    private T config;

    private final Yaml yaml;

    private static final String MOD_ID = "undeadrush";

    public ServerConfigUtil(Class<T> configClass, String fileName) {
        this.configClass = configClass;
        this.fileName = fileName;

        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        options.setIndent(2);

        Representer representer = new Representer(options);
        representer.addClassTag(configClass, org.yaml.snakeyaml.nodes.Tag.MAP);
        representer.getPropertyUtils().setSkipMissingProperties(true);

        LoaderOptions loaderOptions = new LoaderOptions();

        this.yaml = new Yaml(new Constructor(configClass, loaderOptions), representer, options);
    }

    public void init(MinecraftServer server) {
        Path configDir = server.getRunDirectory().resolve("config").resolve(MOD_ID);
        if (!configDir.toFile().exists()) configDir.toFile().mkdirs();

        configFile = configDir.resolve(fileName).toFile();

        if (configFile.exists()) {
            config = load();
        } else {
            config = createDefault();
            save();
        }
    }

    public T getConfig() {
        return config;
    }

    public void save() {
        try (Writer writer = new FileWriter(configFile)) {
            yaml.dump(config, writer);
        } catch (IOException e) {
            LOGGER.error("Error guardando configuración en {}: {}", fileName, e.getMessage());
            e.printStackTrace();
        }
    }

    private T load() {
        try (InputStream input = new FileInputStream(configFile)) {
            T loaded = yaml.load(input);
            return loaded != null ? loaded : createDefault();
        } catch (MarkedYAMLException e) {
            LOGGER.error("[Config Error] Archivo: {} | Línea: {} | Error: {}",
                    fileName,
                    e.getProblemMark().getLine() + 1,
                    e.getProblem());
            return createDefault();
        } catch (IOException e) {
            LOGGER.error("Error leyendo configuración {}: {}", fileName, e.getMessage());
            return createDefault();
        }
    }

    private T createDefault() {
        try {
            return configClass.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("No se pudo instanciar la configuración: " + configClass.getName(), e);
        }
    }

    public void setConfig(T newConfig) {
        this.config = newConfig;
        save();
    }
}
