package event.core.srmast3r.server.game;

import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.client.util.HudOverlayUtil;
import event.core.srmast3r.client.util.network.HudMessagePayload;
import event.core.srmast3r.client.util.network.ProgressBarPayload;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.Optional;

// Delegación del AFTER al hook central que vive en el listener prioritario
import event.core.srmast3r.listener.PlayerPickaxeListener;

public final class OneBlockManager {

    /* =========================
     *        CONFIG (mutable)
     * ========================= */

    // Posiciones del OneBlock por dimensión
    private static BlockPos POS_OVERWORLD = new BlockPos(0, 64, 0);
    private static BlockPos POS_NETHER = new BlockPos(0, 64, 0);
    private static BlockPos POS_END = new BlockPos(0, 64, 0);

    // Progresión por dimensión - ACTUALIZADO: 10 niveles por dimensión
    private static final int NIVEL_MAX_OVERWORLD = 10;
    private static final int NIVEL_MAX_NETHER = 10;
    private static final int NIVEL_MAX_END = 10;

    private static boolean PROGRESION_SUAVE = true;
    private static int    BASE_ROMPER   = 120;
    private static double CRECIMIENTO   = 0.22;
    private static int    MULT_EXP      = 2;

    // Intervalos progresivos (min/max)
    private static int DROP_MIN = 16;
    private static int DROP_MAX = 32;
    private static int ENT_MIN  = 10;
    private static int ENT_MAX  = 50;

    // Cofres (probabilidad aleatoria + cooldown)
    private static double CHEST_BASE_CHANCE = 0.015;
    private static double CHEST_MAX_CHANCE  = 0.060;
    private static int    CHEST_COOLDOWN_BREAKS = 22;

    // Modos
    private static boolean MODO_BLOQUE_ALEATORIO = false;
    private static boolean DROP_RARO_ALEATORIO   = false;

    // Sonidos
    private static final String SND_SUBIR_NIVEL = "minecraft:ui.toast.challenge_complete";
    private static final String SND_DROP_RARO   = "minecraft:entity.item.pickup";
    private static final String SND_RESPAWN     = "minecraft:block.stone.place";
    private static final String SND_ENTIDAD     = "minecraft:entity.experience_orb.pickup";
    private static final String SND_CHEST       = "minecraft:block.chest.open";
    private static final String SND_CAMBIO_DIMENSION = "minecraft:entity.enderman.teleport";

    // HUD IDs
    private static final String HUD_NIVEL  = "oneblock_nivel";
    private static final String HUD_DROP   = "oneblock_drop";
    private static final String HUD_MOB    = "oneblock_mob";
    private static final String HUD_CHEST  = "oneblock_chest";
    private static final String HUD_DIMENSION = "oneblock_dimension";

    // Colores
    private static final String HEX_TEXT   = "#E6F1FF";
    private static final String HEX_LEVEL  = "#00FF95";
    private static final String HEX_INFO   = "#00E5FF";
    private static final String HEX_WARN   = "#FFC107";
    private static final String HEX_ALERT  = "#FF5252";
    private static final String HEX_GOLD   = "#FFD54F";
    private static final String HEX_DIMENSION = "#FF6BFF";

    // Watchdog de integridad
    private static final int INTEGRITY_CHECK_EVERY_TICKS = 10;

    /* =========================
     *        ESTADO
     * ========================= */
    private static MinecraftServer SERVER;
    private static final Random RND = Random.create();

    // Progresión por dimensión
    private static int roturasTotales = 0;
    private static int roturasOverworld = 0;
    private static int roturasNether = 0;
    private static int roturasEnd = 0;

    private static int nivelOverworld = 1;
    private static int nivelNether = 1;
    private static int nivelEnd = 1;

    // Contadores globales (compartidos entre dimensiones)
    private static int desdeUltDrop     = 0;
    private static int desdeUltEntidad  = 0;
    private static int desdeUltCofre    = CHEST_COOLDOWN_BREAKS;

    private static Block ultimoBloqueColocado = null;
    private static String ultimoDropId = null;
    private static EntityType<?> ultimaEntidad = null;

    private static int integrityTicker = 0;

    // Enum público para comandos y lógica externa
    public enum TipoDimension { OVERWORLD, NETHER, END }

    private OneBlockManager() {}

    /* =========================
     *        BOOTSTRAP
     * ========================= */
    public static void bootstrap() {
        // Compatibilidad: si la rotura pasó por vanilla/otros, AFTER delega al hook central del listener prioritario
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            if (!(world instanceof ServerWorld sw)) return;
            ServerPlayerEntity sp = (player instanceof ServerPlayerEntity) ? (ServerPlayerEntity) player : null;
            PlayerPickaxeListener.handlePlayerBrokeBlock(sw, sp, pos, state);
        });
    }

    public static void onServerStart(MinecraftServer server) {
        SERVER = server;

        // Inicializar OneBlocks en todas las dimensiones
        for (DimensionData dimData : getAllDimensionData()) {
            ServerWorld world = server.getWorld(dimData.getWorldKey());
            if (world != null) {
                world.getChunk(dimData.getPos());
                if (world.isAir(dimData.getPos())) {
                    world.setBlockState(dimData.getPos(), getBloqueInicial(dimData.getTipo()), 3);
                }
            }
        }

// ANTES:
// DESPUÉS:
        OneBlockParticles.setTargetPos(World.OVERWORLD, POS_OVERWORLD);
        OneBlockParticles.bootstrap(server);

        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (++integrityTicker % INTEGRITY_CHECK_EVERY_TICKS == 0) {
                for (DimensionData dimData : getAllDimensionData()) {
                    ServerWorld w = s.getWorld(dimData.getWorldKey());
                    if (w != null) healIfAir(w, dimData);
                }
            }
        });
    }

    public static void onServerStopping() { OneBlockParticles.disable(); }

    /* =========================
     *      GESTIÓN DIMENSIONES
     * ========================= */

    public static class DimensionData {
        private final RegistryKey<World> worldKey;
        private final TipoDimension tipo;
        private BlockPos pos;
        private int roturas;
        private int nivel;
        private final int nivelMax;

        public DimensionData(RegistryKey<World> worldKey, TipoDimension tipo, BlockPos pos, int nivelMax) {
            this.worldKey = worldKey;
            this.tipo = tipo;
            this.pos = pos;
            this.nivelMax = nivelMax;
            this.roturas = getRoturasFromGlobal(tipo);
            this.nivel = getNivelFromGlobal(tipo);
        }

        public RegistryKey<World> getWorldKey() { return worldKey; }
        public TipoDimension getTipo() { return tipo; }
        public BlockPos getPos() { return pos; }
        public void setPos(BlockPos pos) { this.pos = pos; }
        public int getRoturas() { return roturas; }
        public void incrementarRoturas() {
            this.roturas++;
            updateGlobalRoturas(tipo, roturas);
        }
        public int getNivel() { return nivel; }
        public void setNivel(int nivel) {
            this.nivel = Math.max(1, Math.min(nivelMax, nivel));
            updateGlobalNivel(tipo, nivel);
        }
        public void incrementarNivel() {
            if (nivel < nivelMax) {
                nivel++;
                updateGlobalNivel(tipo, nivel);
            }
        }
        public int getNivelMax() { return nivelMax; }
        public boolean isCompletada() { return nivel >= nivelMax; }

        private int getRoturasFromGlobal(TipoDimension tipo) {
            return switch (tipo) {
                case OVERWORLD -> roturasOverworld;
                case NETHER -> roturasNether;
                case END -> roturasEnd;
            };
        }
        private int getNivelFromGlobal(TipoDimension tipo) {
            return switch (tipo) {
                case OVERWORLD -> nivelOverworld;
                case NETHER -> nivelNether;
                case END -> nivelEnd;
            };
        }
        private void updateGlobalRoturas(TipoDimension tipo, int valor) {
            switch (tipo) {
                case OVERWORLD -> roturasOverworld = valor;
                case NETHER -> roturasNether = valor;
                case END -> roturasEnd = valor;
            }
        }
        private void updateGlobalNivel(TipoDimension tipo, int valor) {
            switch (tipo) {
                case OVERWORLD -> nivelOverworld = valor;
                case NETHER -> nivelNether = valor;
                case END -> nivelEnd = valor;
            }
        }
    }

    private static DimensionData getDimensionData(ServerWorld world, BlockPos pos) {
        RegistryKey<World> dimKey = world.getRegistryKey();
        if (dimKey == World.OVERWORLD && pos.equals(POS_OVERWORLD)) {
            return new DimensionData(dimKey, TipoDimension.OVERWORLD, POS_OVERWORLD, NIVEL_MAX_OVERWORLD);
        } else if (dimKey == World.NETHER && pos.equals(POS_NETHER)) {
            return new DimensionData(dimKey, TipoDimension.NETHER, POS_NETHER, NIVEL_MAX_NETHER);
        } else if (dimKey == World.END && pos.equals(POS_END)) {
            return new DimensionData(dimKey, TipoDimension.END, POS_END, NIVEL_MAX_END);
        }
        return null;
    }

    private static DimensionData[] getAllDimensionData() {
        return new DimensionData[] {
                new DimensionData(World.OVERWORLD, TipoDimension.OVERWORLD, POS_OVERWORLD, NIVEL_MAX_OVERWORLD),
                new DimensionData(World.NETHER, TipoDimension.NETHER, POS_NETHER, NIVEL_MAX_NETHER),
                new DimensionData(World.END, TipoDimension.END, POS_END, NIVEL_MAX_END)
        };
    }

    private static BlockState getBloqueInicial(TipoDimension tipo) {
        return switch (tipo) {
            case OVERWORLD -> Blocks.GRASS_BLOCK.getDefaultState();
            case NETHER -> Blocks.NETHERRACK.getDefaultState();
            case END -> Blocks.END_STONE.getDefaultState();
        };
    }

    private static void checkAvanceDimension(ServerPlayerEntity player, DimensionData dimData) {
        if (!dimData.isCompletada()) return;

        TipoDimension siguiente = getSiguienteDimension(dimData.getTipo());
        if (siguiente == null) {
            enviarHud(player, HUD_DIMENSION,
                    fmtHud(HEX_DIMENSION, "¡Felicidades!", HEX_TEXT, "Has completado todas las dimensiones"),
                    3000, HudOverlayUtil.Position.MIDDLE_CENTER, false, 1.0f, true);
            return;
        }

        String mensaje = switch (dimData.getTipo()) {
            case OVERWORLD -> "¡Has completado el Overworld! Viaja al Nether para continuar.";
            case NETHER -> "¡Has completado el Nether! Viaja al End para continuar.";
            case END -> "¡Has completado el End! No hay más dimensiones por explorar.";
        };

        enviarHud(player, HUD_DIMENSION,
                fmtHud(HEX_DIMENSION, "Dimensión Completada", HEX_TEXT, mensaje),
                1000, HudOverlayUtil.Position.ACTION_BAR, false, 1.0f, true);

        AdventureUtil.playSound(player, SND_CAMBIO_DIMENSION, 1.0f, 1.0f);
    }

    private static TipoDimension getSiguienteDimension(TipoDimension actual) {
        return switch (actual) {
            case OVERWORLD -> TipoDimension.NETHER;
            case NETHER -> TipoDimension.END;
            case END -> null;
        };
    }

    /* =========================
     *         API PÚBLICA
     * ========================= */

    /**
     * Notifica al jugador sobre el avance de dimensión (para uso desde comandos)
     */
    public static void notificarCompletacionDimension(ServerPlayerEntity player, DimensionData dimData) {
        if (player == null || dimData == null) return;

        TipoDimension siguiente = getSiguienteDimension(dimData.getTipo());

        if (siguiente == null) {
            // Todas las dimensiones completadas
            enviarHud(player, HUD_DIMENSION,
                    fmtHud(HEX_DIMENSION, "¡Felicidades!", HEX_TEXT,
                            "¡Has completado todas las dimensiones del OneBlock!"),
                    5000, HudOverlayUtil.Position.MIDDLE_CENTER, false, 1.0f, true);

            // Broadcast opcional a todos los jugadores
            String mensajeBroadcast = String.format(
                    " \n <%s>¡%s ha completado TODAS las dimensiones del OneBlock!</%s> \n <%s>¡Felicidades!</%s> \n ",
                    HEX_DIMENSION, player.getName().getString(), HEX_DIMENSION,
                    HEX_GOLD, HEX_GOLD
            );
            AdventureUtil.broadcast(mensajeBroadcast);

        } else {
            // Anunciar avance a siguiente dimensión
            String nombreActual = getNombreDimension(dimData.getTipo());
            String nombreSiguiente = getNombreDimension(siguiente);

            String mensajeSiguiente = switch (dimData.getTipo()) {
                case OVERWORLD -> "¡Has completado el Overworld! Viaja al Nether para continuar.";
                case NETHER -> "¡Has completado el Nether! Viaja al End para continuar.";
                case END -> "¡Has completado el End! No hay más dimensiones disponibles.";
            };

            // Mensaje principal en el centro de la pantalla
            enviarHud(player, HUD_DIMENSION,
                    fmtHud(HEX_DIMENSION, "¡Dimensión Completada!", HEX_TEXT,
                            "Nivel máximo alcanzado - Viaja al " + nombreSiguiente),
                    4000, HudOverlayUtil.Position.MIDDLE_CENTER, false, 1.2f, true);

            // Mensaje adicional en la action bar
            enviarHud(player, HUD_DIMENSION + "_info",
                    fmtHud(HEX_INFO, "Próxima Dimensión", HEX_TEXT, mensajeSiguiente),
                    6000, HudOverlayUtil.Position.ACTION_BAR, false, 1.0f, false);

            // Broadcast a todos los jugadores
            String mensajeBroadcast = String.format(
                    " \n <%s>¡%s ha completado el %s!</%s> \n <%s>Ahora puede avanzar al %s</%s> \n ",
                    HEX_DIMENSION, player.getName().getString(), nombreActual, HEX_DIMENSION,
                    HEX_INFO, nombreSiguiente, HEX_INFO
            );
            AdventureUtil.broadcast(mensajeBroadcast);

            AdventureUtil.playSound(player, SND_CAMBIO_DIMENSION, 1.0f, 1.0f);
            AdventureUtil.playSoundToAll(SERVER.getPlayerManager().getPlayerList(), SND_CAMBIO_DIMENSION, 0.8f, 1.0f);
        }
    }

    /**
     * Versión simplificada para uso desde comandos
     */
    public static void notificarCompletacionDimension(ServerPlayerEntity player, TipoDimension dimension) {
        if (player == null) return;

        DimensionData dimData = new DimensionData(
                getWorldKeyForDimension(dimension),
                dimension,
                getPos(dimension),
                getNivelMaxForDimension(dimension)
        ) {
            @Override
            public int getNivel() { return 10; }

            @Override
            public boolean isCompletada() { return true; }
        };

        notificarCompletacionDimension(player, dimData);
    }

    private static RegistryKey<World> getWorldKeyForDimension(TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> World.OVERWORLD;
            case NETHER -> World.NETHER;
            case END -> World.END;
        };
    }

    /* =========================
     *         API ADMIN
     * ========================= */

    public static String infoString(MinecraftServer server) {
        StringBuilder sb = new StringBuilder();
        sb.append("§6[OneBlock - Sistema por Dimensiones]\n");

        for (DimensionData dimData : getAllDimensionData()) {
            int nec = roturasNecesarias(dimData.getNivel());
            BlockPos p = dimData.getPos();
            String estado = dimData.isCompletada() ? "§aCOMPLETADA" : "§eEN PROGRESO";

            sb.append(String.format("§7- %s: %s §7| Nivel: §e%d§7/§e%d §7| Progreso: §e%d§7/§e%d §7| Pos: §e(%d,%d,%d)\n",
                    dimData.getTipo(), estado, dimData.getNivel(), dimData.getNivelMax(),
                    dimData.getRoturas(), nec, p.getX(), p.getY(), p.getZ()));
        }

        sb.append("§7- Roturas totales: §e").append(roturasTotales).append("\n");
        return sb.toString();
    }

    public static BlockPos getPos(TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> POS_OVERWORLD;
            case NETHER -> POS_NETHER;
            case END -> POS_END;
        };
    }

    public static void setPos(TipoDimension dimension, BlockPos pos) {
        switch (dimension) {
            case OVERWORLD -> POS_OVERWORLD = pos;
            case NETHER -> POS_NETHER = pos;
            case END -> POS_END = pos;
        }

        ServerWorld world = SERVER.getWorld(switch(dimension) {
            case OVERWORLD -> World.OVERWORLD;
            case NETHER -> World.NETHER;
            case END -> World.END;
        });

        if (world != null) {
            world.getChunk(pos);
            if (world.isAir(pos)) {
                world.setBlockState(pos, getBloqueInicial(dimension), 3);
            }
        }

        if (dimension == TipoDimension.OVERWORLD) {
            OneBlockParticles.setTargetPos(World.OVERWORLD, pos);
        }
    }

    public static int getNivel(TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> nivelOverworld;
            case NETHER -> nivelNether;
            case END -> nivelEnd;
        };
    }

    public static void setNivel(TipoDimension dimension, int n) {
        switch (dimension) {
            case OVERWORLD -> nivelOverworld = Math.max(1, Math.min(NIVEL_MAX_OVERWORLD, n));
            case NETHER -> nivelNether = Math.max(1, Math.min(NIVEL_MAX_NETHER, n));
            case END -> nivelEnd = Math.max(1, Math.min(NIVEL_MAX_END, n));
        }
    }

    public static int addNivel(TipoDimension dimension, int delta) {
        int nuevoNivel = getNivel(dimension) + delta;
        setNivel(dimension, nuevoNivel);
        return nuevoNivel;
    }

    public static int getProgreso(TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> roturasOverworld;
            case NETHER -> roturasNether;
            case END -> roturasEnd;
        };
    }

    public static int getNecesarios(TipoDimension dimension) {
        int nivel = getNivel(dimension);
        return roturasNecesarias(nivel);
    }

    public static void setProgreso(TipoDimension dimension, int v) {
        switch (dimension) {
            case OVERWORLD -> roturasOverworld = Math.max(0, v);
            case NETHER -> roturasNether = Math.max(0, v);
            case END -> roturasEnd = Math.max(0, v);
        }
    }

    public static int addProgreso(TipoDimension dimension, int delta) {
        int nuevoProgreso = getProgreso(dimension) + delta;
        setProgreso(dimension, nuevoProgreso);
        return nuevoProgreso;
    }

    public static void setIntervalosDrop(int min, int max) {
        if (max < min) { int t = min; min = max; max = t; }
        DROP_MIN = Math.max(1, min);
        DROP_MAX = Math.max(DROP_MIN, max);
    }

    public static void setIntervalosEntidad(int min, int max) {
        if (max < min) { int t = min; min = max; max = t; }
        ENT_MIN = Math.max(1, min);
        ENT_MAX = Math.max(ENT_MIN, max);
    }

    public static void setModoBloqueAleatorio(boolean v) { MODO_BLOQUE_ALEATORIO = v; }
    public static void setDropRaroAleatorio(boolean v)   { DROP_RARO_ALEATORIO = v;  }

    // Métodos para gestionar cantidades de items
    public static void setCantidadItem(String itemId, int min, int max) {
        OneBlockData.configurarCantidad(itemId, min, max);
    }

    public static String getInfoCantidades() {
        return OneBlockData.getInfoCantidades();
    }

    // Eventos de prueba
    public static void testDrop(ServerPlayerEntity p) {
        if (p == null || !(p.getWorld() instanceof ServerWorld sw)) return;
        TipoDimension dimension = getDimensionType(p.getWorld());
        DimensionData dimData = new DimensionData(
                p.getWorld().getRegistryKey(),
                dimension,
                getPos(dimension),
                getNivelMaxForDimension(dimension)
        );
        soltarDropRaro(sw, p, dimData);
    }
    public static void testEntidad(ServerPlayerEntity p) {
        if (p == null || !(p.getWorld() instanceof ServerWorld sw)) return;
        TipoDimension dimension = getDimensionType(p.getWorld());
        DimensionData dimData = new DimensionData(
                p.getWorld().getRegistryKey(),
                dimension,
                getPos(dimension),
                getNivelMaxForDimension(dimension)
        );
        spawnearEntidadRara(sw, p, dimData);
    }
    public static void testChest(ServerPlayerEntity p) {
        if (p == null || !(p.getWorld() instanceof ServerWorld sw)) return;
        TipoDimension dimension = getDimensionType(p.getWorld());
        DimensionData dimData = new DimensionData(
                p.getWorld().getRegistryKey(),
                dimension,
                getPos(dimension),
                getNivelMaxForDimension(dimension)
        );
        spawnearCofreVanilla(sw, p, dimData);
    }

    private static TipoDimension getDimensionType(net.minecraft.world.World world) {
        if (world.getRegistryKey() == World.NETHER) return TipoDimension.NETHER;
        if (world.getRegistryKey() == World.END)    return TipoDimension.END;
        return TipoDimension.OVERWORLD;
    }

    // ACTUALIZADO: Método corregido para obtener nivel máximo por dimensión
    private static int getNivelMaxForDimension(TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> NIVEL_MAX_OVERWORLD;
            case NETHER -> NIVEL_MAX_NETHER;
            case END -> NIVEL_MAX_END;
        };
    }

    /* =========================
     *         LÓGICA (pública para el listener)
     * ========================= */

    // ——— API pública para que el PlayerPickaxeListener pueda trabajar desde otro paquete ———

    public static MinecraftServer server() { return SERVER; }
    public static Random rng() { return RND; }

    public static int  getDesdeUltDrop()    { return desdeUltDrop; }
    public static int  getDesdeUltEntidad() { return desdeUltEntidad; }
    public static int  getDesdeUltCofre()   { return desdeUltCofre; }
    public static void setDesdeUltDrop(int v)    { desdeUltDrop = v; }
    public static void setDesdeUltEntidad(int v) { desdeUltEntidad = v; }
    public static void setDesdeUltCofre(int v)   { desdeUltCofre = v; }

    public static void addRoturaTotal() { roturasTotales++; }

    public static DimensionData[] apiAllDimensions() { return getAllDimensionData(); }
    public static DimensionData getDimData(ServerWorld sw, BlockPos pos) { return getDimensionData(sw, pos); }

    public static boolean hayContenedorEnPos(ServerWorld sw, BlockPos pos) {
        BlockEntity be = sw.getBlockEntity(pos);
        return be instanceof LootableContainerBlockEntity;
    }

    public static boolean esBloqueSeguro(ServerWorld sw, BlockState st) {
        if (st.isAir()) return false;
        if (st.getHardness(sw, sw.getSpawnPos()) < 0) return false;
        if (!(st.isOpaque() && st.isSolid())) return false;
        if (st.getBlock() instanceof FallingBlock) return false;
        return true;
    }

    public static void respawnOneBlock(ServerWorld sw, DimensionData dimData) {
        if (hayContenedorEnPos(sw, dimData.getPos())) return;

        BlockState elegido;

        if (MODO_BLOQUE_ALEATORIO) {
            Block candidato = ultimoBloqueColocado != null ? ultimoBloqueColocado : getBloqueInicial(dimData.getTipo()).getBlock();
            for (int intentos = 0; intentos < 256; intentos++) {
                Optional<Block> opt = Registries.BLOCK.getRandom(RND).map(ref -> ref.value());
                if (opt.isEmpty()) break;
                Block b = opt.get();
                if (b == ultimoBloqueColocado) continue;
                BlockState st = b.getDefaultState();
                if (!esBloqueSeguro(sw, st)) continue;
                candidato = b; break;
            }
            elegido = candidato.getDefaultState();
        } else {
            // USAR EL NUEVO SISTEMA DE OneBlockData - simplificado ya que ahora tiene pools por nivel
            BlockState finalPick = OneBlockData.elegirBloquePorDimension(sw, dimData.getTipo(), dimData.getNivel(), RND, getBloqueInicial(dimData.getTipo()));

            // Verificar que el bloque sea seguro
            if (!esBloqueSeguro(sw, finalPick)) {
                finalPick = getBloqueInicial(dimData.getTipo());
            }

            elegido = finalPick;
        }

        sw.setBlockState(dimData.getPos(), elegido, 3);
        ultimoBloqueColocado = elegido.getBlock();
    }

    public static void healIfAir(ServerWorld sw, DimensionData dimData) {
        if (hayContenedorEnPos(sw, dimData.getPos())) return;
        if (!sw.getBlockState(dimData.getPos()).isAir()) return;

        BlockState pick = getBloqueInicial(dimData.getTipo());
        try {
            BlockState cand = OneBlockData.elegirBloquePorDimension(sw, dimData.getTipo(), dimData.getNivel(), RND, pick);
            if (esBloqueSeguro(sw, cand)) pick = cand;
        } catch (Exception ignored) {}
        sw.setBlockState(dimData.getPos(), pick, 3);
        ultimoBloqueColocado = pick.getBlock();
    }

    public static void soltarDropRaro(ServerWorld sw, ServerPlayerEntity rompe, DimensionData dimData) {
        ItemStack stack;
        String itemId = null;

        if (DROP_RARO_ALEATORIO) {
            var item = Registries.ITEM.getRandom(RND).map(ref -> ref.value()).orElse(Items.DIRT);
            stack = new ItemStack(item);
            itemId = Registries.ITEM.getId(item).toString();
        } else {
            // USAR EL NUEVO SISTEMA DE DROPS POR NIVEL
            ItemStack pick = OneBlockData.elegirDropRaroPorDimension(sw, dimData.getTipo(), dimData.getNivel(), RND, new ItemStack(Items.DIRT));
            itemId = Registries.ITEM.getId(pick.getItem()).toString();
            stack = pick;
        }

        // Obtener cantidad variable según el item
        if (itemId != null) {
            int cantidad = OneBlockData.getCantidadParaItem(itemId, RND);
            stack.setCount(cantidad);
        } else {
            // Fallback: cantidad aleatoria entre 1-3
            stack.setCount(1 + RND.nextInt(3));
        }

        sw.spawnEntity(new ItemEntity(
                sw,
                dimData.getPos().getX() + 0.5,
                dimData.getPos().getY() + 1.0,
                dimData.getPos().getZ() + 0.5,
                stack
        ));

        if (rompe != null) {
            String nice = fmtHud(HEX_INFO, "¡Objeto raro!", HEX_TEXT,
                    "x" + stack.getCount() + " " + stack.getItem().getName().getString());

            enviarHud(rompe, HUD_DROP, nice, 1000,
                    HudOverlayUtil.Position.TOP_CENTER,
                    false, 1.0f, true);
            AdventureUtil.playSound(rompe, SND_DROP_RARO, 0.9f, 1.15f);
        }
    }

    public static boolean dropearItemExacto(ServerPlayerEntity p, Item item, int cantidad) {
        if (p == null || !(p.getWorld() instanceof ServerWorld sw)) return false;
        if (item == null || item == Items.AIR) return false;

        cantidad = Math.max(1, cantidad);
        ItemStack stack = new ItemStack(item, cantidad);

        TipoDimension dim = getDimensionType(sw);
        BlockPos pos = getPos(dim);

        sw.spawnEntity(new ItemEntity(
                sw,
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                stack
        ));

        String nice = fmtHud(
                HEX_INFO,
                "Item dropeado",
                HEX_TEXT,
                "x" + cantidad + " " + stack.getItem().getName().getString()
        );

        enviarHud(
                p,
                HUD_DROP,
                nice,
                1000,
                HudOverlayUtil.Position.TOP_CENTER,
                false,
                1.0f,
                true
        );
        AdventureUtil.playSound(p, SND_DROP_RARO, 0.9f, 1.15f);

        return true;
    }




    public static void spawnearEntidadRara(ServerWorld sw, ServerPlayerEntity rompe, DimensionData dimData) {
        // USAR EL NUEVO SISTEMA DE ENTIDADES POR NIVEL
        EntityType<?> tipo = OneBlockData.elegirEntidadRaraPorDimension(sw, dimData.getTipo(), dimData.getNivel(), RND, EntityType.ZOMBIE);

        BlockPos arriba = dimData.getPos().up();
        if (!sw.getBlockState(arriba).isAir()) {
            sw.setBlockState(arriba, Blocks.AIR.getDefaultState(), 3);
        }

        var e = tipo.create(sw);
        if (e instanceof MobEntity mob) {
            mob.refreshPositionAndAngles(
                    dimData.getPos().getX() + 0.5,
                    dimData.getPos().getY() + 1.0,
                    dimData.getPos().getZ() + 0.5,
                    sw.random.nextFloat() * 360f, 0f
            );
            mob.setPersistent();
            sw.spawnEntity(mob);

            if (rompe != null) {
                String nice = fmtHud(HEX_INFO, "Han encontrado un", HEX_TEXT, "" + tipo.getName().getString());
                enviarHud(rompe, HUD_MOB, nice, 1000,
                        HudOverlayUtil.Position.TOP_CENTER,
                        false, 1.0f, true);
                AdventureUtil.playSound(rompe, SND_ENTIDAD, 0.95f, 1.0f);
            }
        }
    }

    private enum ContainerKind { CHEST, BARREL, TRAPPED }

    public static void spawnearCofreVanilla(ServerWorld sw, ServerPlayerEntity rompe, DimensionData dimData) {
        OneBlockData.VanillaChest table = OneBlockData.pickVanillaChestForDimension(dimData.getTipo(), dimData.getNivel(), RND);

        float f = RND.nextFloat();
        ContainerKind kind = (f < 0.80f) ? ContainerKind.CHEST : (f < 0.95f ? ContainerKind.BARREL : ContainerKind.TRAPPED);

        if (!sw.getBlockState(dimData.getPos()).isAir()) {
            sw.setBlockState(dimData.getPos(), Blocks.AIR.getDefaultState(), 3);
        }
        // Asegura aire arriba para abrirlo
        BlockPos arriba = dimData.getPos().up();
        if (!sw.getBlockState(arriba).isAir()) {
            sw.setBlockState(arriba, Blocks.AIR.getDefaultState(), 3);
        }

        switch (kind) {
            case CHEST -> OneBlockData.spawnVanillaLootChest(sw, dimData.getPos(), table, RND);
            case BARREL -> OneBlockData.spawnVanillaLootBarrel(sw, dimData.getPos(), table, RND);
            case TRAPPED -> OneBlockData.spawnVanillaLootTrapped(sw, dimData.getPos(), table, RND);
        }

        if (rompe != null) {
            String nice = fmtHud(HEX_GOLD, "¡Cofre aparecido!", HEX_TEXT, "");
            enviarHud(rompe, HUD_CHEST, nice, 1000,
                    HudOverlayUtil.Position.TOP_CENTER,
                    false, 1.1f, true);
            AdventureUtil.playSound(rompe, SND_CHEST, 0.9f, 1.0f);
        }
    }

    public static void comprobarSubidaNivel(DimensionData dimData) {
        int necesarios = roturasNecesarias(dimData.getNivel());
        if (dimData.getRoturas() >= necesarios && !dimData.isCompletada()) {
            dimData.incrementarNivel();

            String tema = OneBlockData.nombreTemaPorDimension(dimData.getTipo(), dimData.getNivel());
            String nombreDim = getNombreDimension(dimData.getTipo());
            String mensaje = " \n <" + HEX_LEVEL + "> Has alcanzado el nivel " + dimData.getNivel()
                    + " en el " + nombreDim + ". (Tema: " + tema + ") \n ";

            AdventureUtil.broadcast(mensaje);
            AdventureUtil.playSoundToAll(SERVER.getPlayerManager().getPlayerList(), SND_SUBIR_NIVEL, 0.95f, 1.0f);

            try {
                spawnearCofreVanilla(SERVER.getOverworld(), null, dimData);
                desdeUltCofre = 0;
            } catch (Exception ignored) {}

            final int hudDurationTicks = 1000;
            String hudMsg = fmtHud(HEX_LEVEL, "Nivel " + dimData.getNivel() + " - " + nombreDim, HEX_INFO, "" + tema);

            for (ServerPlayerEntity p : SERVER.getPlayerManager().getPlayerList()) {
                ServerPlayNetworking.send(p,
                        HudMessagePayload.createWithId(
                                HUD_NIVEL,
                                hudMsg,
                                hudDurationTicks,
                                HudOverlayUtil.Position.TOP_CENTER,
                                false,
                                1.0f,
                                true
                        )
                );
            }
        }
    }

    private static String getNombreDimension(TipoDimension tipo) {
        return switch (tipo) {
            case OVERWORLD -> "Overworld";
            case NETHER -> "Nether";
            case END -> "End";
        };
    }

    /* =========================
     *         UI Helpers
     * ========================= */

    private static void enviarBarraProgreso(ServerPlayerEntity p, DimensionData dimData) {
        int necesarios = roturasNecesarias(dimData.getNivel());
        String label = getNombreDimension(dimData.getTipo()) + " Nvl " + dimData.getNivel();
        String team = "blue";
        ServerPlayNetworking.send(p, ProgressBarPayload.update(dimData.getRoturas(), necesarios, label, team));
    }

    private static String fmtHud(String hexTitle, String title, String hexSub, String subtitle) {
        StringBuilder sb = new StringBuilder();
        if (title != null && !title.isEmpty()) {
            sb.append("<scale:1.3><").append(hexTitle).append(">").append(title);
        }
        if (subtitle != null && !subtitle.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("<scale:1.0><").append(hexSub).append(">").append(subtitle);
        }
        return sb.toString();
    }

    private static void enviarHud(ServerPlayerEntity p,
                                  String id,
                                  String msg,
                                  int durationTicks,
                                  HudOverlayUtil.Position pos,
                                  boolean fondo,
                                  float escala,
                                  boolean anim) {
        boolean sinFondo = false;
        float escalaGlobal = 1.0f;
        String finalMsg = (msg.contains("<#")) ? msg : "<" + HEX_TEXT + ">" + msg;

        ServerPlayNetworking.send(p, HudMessagePayload.createWithId(
                id, finalMsg, durationTicks, pos, sinFondo, escalaGlobal, anim
        ));
    }

    // Expuesto para el listener (wrapper de progreso HUD)
    public static void enviarBarra(ServerPlayerEntity p, DimensionData d) { enviarBarraProgreso(p, d); }

    /* =========================
     *         Matemáticas
     * ========================= */

    private static int roturasNecesarias(int nivel) {
        if (PROGRESION_SUAVE) {
            double needed = BASE_ROMPER * Math.pow(1.0 + CRECIMIENTO, Math.max(0, nivel - 1));
            return (int)Math.max(20, Math.round(needed));
        }
        int n = BASE_ROMPER;
        for (int i = 1; i < nivel; i++) n *= MULT_EXP;
        return n;
    }

    private static int intervaloProgresivo(int nivel, int min, int max) {
        if (max <= min) return min;
        double k = Math.log10(Math.max(10, 9 + nivel)) / Math.log10(100.0);
        k = Math.min(1.0, k);
        double valor = max - (max - min) * k;
        return (int)Math.max(min, Math.round(valor));
    }

    private static double chestChance(int nivel) {
        double k = Math.log10(Math.max(10, 9 + nivel)) / Math.log10(100.0);
        k = Math.min(1.0, Math.max(0.0, k));
        return CHEST_BASE_CHANCE + (CHEST_MAX_CHANCE - CHEST_BASE_CHANCE) * k;
    }

    // Exposición para que el listener pueda usar constantes si lo requiere
    public static String sndRespawn() { return SND_RESPAWN; }
    public static String hexText() { return HEX_TEXT; }
    public static String hexInfo() { return HEX_INFO; }
    public static String hexLevel() { return HEX_LEVEL; }
    public static String hexGold() { return HEX_GOLD; }
}
