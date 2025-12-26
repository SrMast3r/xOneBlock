package event.core.srmast3r.game;

import event.core.srmast3r.game.Timer.TimerManager;
import event.core.srmast3r.game.Timer.TimerSyncBroadcaster;
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;
import event.core.srmast3r.util.TeleportUtil;
import gravity_changer.api.GravityChangerAPI;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.time.Duration;
import java.util.*;

// Lock payload
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import event.core.srmast3r.network.payload.LockMovementPayload;

/**
 * Team "player":
 * - Cuenta regresiva con TITLE (5..1..GO), sonidos, freeze global.
 * - TP exacto en "GO"; la GRAVEDAD se aplica JUSTO en el TP (no antes).
 * - Unfreeze 1s después del TP.
 * - Timer en LOOP: swaps de gravedad+posición por ciclo.
 */
public final class GameManager {

    private static final GameManager INSTANCE = new GameManager();
    public static GameManager get() { return INSTANCE; }
    private GameManager() {}

    // ===== Config base =====
    private static final String PLAY_TEAM = "player";

    /** Centro del OneBlock (mantener en sync con OneBlockManager). */
    private static final BlockPos ONEBLOCK_POS = new BlockPos(0, 65, 0);

    /** Orden HUD: DOWN, UP, NORTH, SOUTH, EAST, WEST. */
    private static final Direction[] GRAVITY_ROTATION = {
            Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    // ===== Lock & timings =====
    private static final boolean LOCK_BLOCK_JUMP = true;
    private static final int UNLOCK_AFTER_TICKS = 20; // 1s después del TP

    // ===== NUEVO: asignaciones pendientes de gravedad (no se aplican hasta el TP) =====
    private final Map<UUID, Direction> pendingStartGravity = new HashMap<>();

    // ===== API =====

    public void start(MinecraftServer server, Duration gameDuration) {
        ServerScheduler.init();

        // Asegura ticker del TimerManager
        TimerManager.getInstance().attachTicker(server);

        List<ServerPlayerEntity> teamPlayers = getPlayersInTeam(server, PLAY_TEAM);
        if (teamPlayers.isEmpty()) {
            broadcast("<yellow>No hay jugadores en el equipo <white>\"" + PLAY_TEAM + "\"</white>. Nada que iniciar.</yellow>");
            TimerSyncBroadcaster.attach(server);
            return;
        }

        // 0) Freeze global al iniciar
        for (ServerPlayerEntity p : teamPlayers) {
            sendLock(p, true);
        }

        // 1) Dar kit de piedra
        giveStoneKit(teamPlayers);

        // 2) Timer en LOOP (si se pidió)
        if (gameDuration != null && !gameDuration.isNegative() && !gameDuration.isZero()) {
            startOrRestartTimer(server, "game", gameDuration, "<#56FF00><MM:SS></#56FF00>");
        } else {
            TimerSyncBroadcaster.attach(server);
        }

        // 3) NUEVO: Sortear gravedad INICIAL pero NO aplicarla aún (se aplicará en el TP)
        computeInitialGravityAssignments(teamPlayers);

        // 4) Cuenta regresiva + TP al “GO” + unfreeze 1s después
        startCountdownThenTeleport(server, teamPlayers);

        broadcast("<green>Inicio para equipo <white>\"" + PLAY_TEAM + "\"</white>: kit, freeze, countdown y gravedad diferida al TP.</green>");
    }

    public void start(MinecraftServer server) { start(server, null); }

    public void stop(MinecraftServer server) {
        boolean removed = TimerManager.getInstance().delete("game");
        broadcast(removed ? "<gold>Temporizador detenido.</gold>" : "<gray>No había temporizador activo.</gray>");
    }

    // ===== Internos =====

    private List<ServerPlayerEntity> getPlayersInTeam(MinecraftServer server, String teamName) {
        Team team = server.getScoreboard().getTeam(teamName);
        List<ServerPlayerEntity> list = new ArrayList<>();
        if (team == null) return list;

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Team pt = p.getScoreboardTeam();
            if (pt != null && pt.equals(team)) list.add(p);
        }
        return list;
    }

    /** Da un kit completo de piedra a todos los jugadores. */
    private void giveStoneKit(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            player.giveItemStack(new ItemStack(Items.STONE_SWORD));
            player.giveItemStack(new ItemStack(Items.STONE_PICKAXE));
            player.giveItemStack(new ItemStack(Items.STONE_AXE));
            player.giveItemStack(new ItemStack(Items.STONE_SHOVEL));
        }
    }

    // ===== NUEVO: sólo sortea y guarda la gravedad, NO la aplica =====
    private void computeInitialGravityAssignments(List<ServerPlayerEntity> players) {
        pendingStartGravity.clear();
        if (players.isEmpty()) return;

        int idx = 0;
        final int n = players.size();

        while (idx < n) {
            List<Direction> batch = new ArrayList<>(List.of(GRAVITY_ROTATION));
            Collections.shuffle(batch);
            for (int i = 0; i < batch.size() && idx < n; i++) {
                ServerPlayerEntity p = players.get(idx++);
                pendingStartGravity.put(p.getUuid(), batch.get(i));
            }
        }
    }

    // ======= Countdown 5..1..GO + TP + Unfreeze =======

    private void startCountdownThenTeleport(MinecraftServer server, List<ServerPlayerEntity> targets) {
        if (targets.isEmpty()) return;

        final String SUB = "<gray>Prepárate…</gray>";
        final int fadeIn  = 4;
        final int stay    = 12;
        final int fadeOut = 4;

        int t = 0;
        for (int n = 5; n >= 1; n--) {
            final int num = n;
            final int delay = t;
            ServerScheduler.runLater(server, () -> {
                AdventureUtil.sendTitleToAll(targets,
                        "<#FFD166><b>" + num + "</b></#FFD166>",
                        SUB, fadeIn, stay, fadeOut);
                AdventureUtil.playSoundToAll(targets, "minecraft:block.note_block.pling", 0.8f, 1.2f);
            }, delay);
            t += 20;
        }

        // “GO!” al final
        ServerScheduler.runLater(server, () -> {
            AdventureUtil.sendTitleToAll(targets,
                    "<#56FF00><b>GO!</b></#56FF00>",
                    "<white>¡Suerte!</white>", fadeIn, stay, fadeOut);
            AdventureUtil.playSoundToAll(targets, "minecraft:entity.player.levelup", 0.9f, 1.0f);

            // TP EXACTO EN GO + aplicar gravedad AHÍ MISMO (no antes)
            teleportTeamExactApplyingGravity(server, targets);

            // Unfreeze 1s después del TP
            ServerScheduler.runLater(server, () -> {
                for (ServerPlayerEntity p : targets) sendLock(p, false);
            }, UNLOCK_AFTER_TICKS);

        }, t); // t == 5 * 20
    }

    /**
     * TP exacto EN “GO”: para cada jugador:
     * - Obtener su gravedad sorteada (o fallback)
     * - Aplicar esa gravedad (dir + strength)
     * - Calcular pose por esa gravedad
     * - Teletransportar
     */
    private void teleportTeamExactApplyingGravity(MinecraftServer server, List<ServerPlayerEntity> targets) {
        final ServerWorld overworld = server.getOverworld();
        if (overworld == null) {
            broadcast("<red>No se encontró el Overworld para teletransportar.</red>");
            return;
        }

        // Asegura el chunk del OneBlock cargado
        overworld.getChunk(ONEBLOCK_POS);

        for (ServerPlayerEntity p : targets) {
            if (p.networkHandler == null || !p.isAlive()) continue;

            // 1) Dirección de gravedad a aplicar en el TP
            Direction assigned = pendingStartGravity.get(p.getUuid());
            if (assigned == null) {
                // fallback: usa la actual o DOWN
                try { assigned = GravityChangerAPI.getBaseGravityDirection(p); }
                catch (Throwable ignored) { assigned = Direction.DOWN; }
            }

            // 2) Aplicar gravedad AHORA (en el preciso momento del TP)
            try {
                GravityChangerAPI.setBaseGravityDirection(p, assigned);
                GravityChangerAPI.setBaseGravityStrength(p, 1.0d);
            } catch (Throwable ignored) {}

            // 3) Pose por esa gravedad
            Pose pose = getExactPoseForGravity(assigned);

            // 4) Teleport
            TeleportUtil.teleport(p, overworld, pose.x, pose.y, pose.z, pose.yaw, pose.pitch);

            // 5) Programar unfreeze individual por seguridad
            ServerScheduler.runLater(server, () -> sendLock(p, false), UNLOCK_AFTER_TICKS);
        }

        // Ya no necesitamos estas asignaciones
        pendingStartGravity.clear();
    }

    /** Poses EXACTAS por gravedad. */
    private static Pose getExactPoseForGravity(Direction dir) {
        return switch (dir) {
            case DOWN   -> new Pose( 0.53, 65.00, 0.49, -92.25f,  89.25f);
            case EAST   -> new Pose(-1.00, 64.5, 0.5, 178.80f,  90.00f);
            case NORTH  -> new Pose( 0.5, 64.5, 1.0, -91.05f,  89.10f);
            case SOUTH  -> new Pose( 0.5, 64.5, -1.00,  86.40f,  89.70f);
            case UP     -> new Pose( 0.5, 63.00, 0.5, 361.05f,  -5.70f);
            case WEST   -> new Pose( 2.00, 64.5, 0.5, 177.75f,  88.50f);
            default     -> new Pose( 0.53, 65.00, 0.49, -92.25f,  89.25f);
        };
    }

    // ===== Timer loop =====

    public void resumeGameTimer(MinecraftServer server, Duration duration, String mmFormat) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            duration = Duration.ofSeconds(60); // fallback seguro
        }
        TimerSyncBroadcaster.attach(server);
        TimerManager.getInstance().upsertLoopAndRestart(
                "game",
                duration,
                mmFormat,
                () -> cycleSwapGravityAndPosition(server)
        );
        AdventureUtil.broadcast("<gray>[</gray><aqua>Game</aqua><gray>]</gray> <white>Reanudado el temporizador del juego.</white>");
    }

    /** Acción de ciclo: intercambia gravedad y posición entre jugadores del team. */
    public void cycleSwapGravityAndPosition(MinecraftServer server) {
        List<ServerPlayerEntity> players = getPlayersInTeam(server, PLAY_TEAM);
        players.removeIf(p -> p == null || p.networkHandler == null || !p.isAlive());
        final int n = players.size();
        if (n < 2) return;

        final List<PlayerState> snapshot = new ArrayList<>(n);
        for (ServerPlayerEntity p : players) {
            Direction gdir;
            double gstr;
            try {
                gdir = GravityChangerAPI.getBaseGravityDirection(p);
                gstr = GravityChangerAPI.getBaseGravityStrength(p);
            } catch (Throwable t) {
                gdir = Direction.DOWN;
                gstr = 1.0;
            }
            snapshot.add(new PlayerState(p, p.getServerWorld(), p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch(), gdir, gstr));
        }

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        Collections.shuffle(order);

        if (n % 2 == 0) {
            for (int i = 0; i < n; i += 2) {
                int a = order.get(i);
                int b = order.get(i + 1);
                applySwap(snapshot.get(a), snapshot.get(b));
            }
        } else {
            for (int i = 0; i < n; i++) {
                int from = order.get((i + 1) % n);
                int to   = order.get(i);
                applyAssign(snapshot.get(from), snapshot.get(to));
            }
        }

        broadcast("<gray>[</gray><aqua>Swap</aqua><gray>]</gray> <white>Intercambio de gravedad y posición aplicado para "
                + n + " jugadores.</white>");
    }

    private void applySwap(PlayerState A, PlayerState B) {
        try {
            GravityChangerAPI.setBaseGravityDirection(A.player, B.gravity);
            GravityChangerAPI.setBaseGravityStrength(A.player, B.gravityStrength);
        } catch (Throwable ignored) {}
        try {
            GravityChangerAPI.setBaseGravityDirection(B.player, A.gravity);
            GravityChangerAPI.setBaseGravityStrength(B.player, A.gravityStrength);
        } catch (Throwable ignored) {}

        TeleportUtil.teleport(A.player, B.world, B.x, B.y, B.z, B.yaw, B.pitch);
        TeleportUtil.teleport(B.player, A.world, A.x, A.y, A.z, A.yaw, A.pitch);
    }

    private void applyAssign(PlayerState from, PlayerState to) {
        try {
            GravityChangerAPI.setBaseGravityDirection(to.player, from.gravity);
            GravityChangerAPI.setBaseGravityStrength(to.player, from.gravityStrength);
        } catch (Throwable ignored) {}
        TeleportUtil.teleport(to.player, from.world, from.x, from.y, from.z, from.yaw, from.pitch);
    }

    private void startOrRestartTimer(MinecraftServer server, String timerId, Duration duration, String mmFormat) {
        TimerSyncBroadcaster.attach(server);
        TimerManager.getInstance().upsertLoopAndRestart(
                timerId,
                duration,
                mmFormat,
                () -> cycleSwapGravityAndPosition(server)
        );
        broadcast("<green>Temporizador en bucle:</green> <white>" + TimerManager.formatMS(duration) + "</white>");
    }

    private void broadcast(String miniMessage) { AdventureUtil.broadcast(miniMessage); }

    // ===== Tipos internos =====

    private record Pose(double x, double y, double z, float yaw, float pitch) {}

    private static final class PlayerState {
        final ServerPlayerEntity player;
        final ServerWorld world;
        final double x, y, z;
        final float yaw, pitch;
        final Direction gravity;
        final double gravityStrength;

        PlayerState(ServerPlayerEntity player, ServerWorld world,
                    double x, double y, double z, float yaw, float pitch,
                    Direction gravity, double gravityStrength) {
            this.player = player;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.gravity = gravity;
            this.gravityStrength = gravityStrength;
        }
    }

    public void forceJoinPlayer(MinecraftServer server, ServerPlayerEntity p) {
        // 1) Verificar/forzar que esté en el team "player"
        Team playTeam = server.getScoreboard().getTeam(PLAY_TEAM);
        if (playTeam == null) {
            broadcast("<red>No existe el equipo \"" + PLAY_TEAM + "\". No se puede forzar la entrada.</red>");
            return;
        }

        Team current = p.getScoreboardTeam();
        if (current == null || !current.equals(playTeam)) {
            // NUEVO: usar addScoreHolderToTeam en vez de addPlayerToTeam
            server.getScoreboard().addScoreHolderToTeam(
                    p.getGameProfile().getName(),
                    playTeam
            );
        }

        // 2) Conseguir Overworld
        final ServerWorld overworld = server.getOverworld();
        if (overworld == null) {
            broadcast("<red>No se encontró el Overworld para teletransportar.</red>");
            return;
        }

        // Asegurar chunk cargado
        overworld.getChunk(ONEBLOCK_POS);

        // 3) Congelar al jugador antes del TP
        sendLock(p, true);

        // 4) Elegir una gravedad aleatoria de tu rotación
        int idx = overworld.random.nextInt(GRAVITY_ROTATION.length);
        Direction assigned = GRAVITY_ROTATION[idx];

        // Aplicar gravedad
        try {
            GravityChangerAPI.setBaseGravityDirection(p, assigned);
            GravityChangerAPI.setBaseGravityStrength(p, 1.0d);
        } catch (Throwable ignored) {}

        // 5) Calcular pose exacta según esa gravedad
        Pose pose = getExactPoseForGravity(assigned);

        // 6) Teletransportar al jugador a la pose del OneBlock
        TeleportUtil.teleport(p, overworld, pose.x, pose.y, pose.z, pose.yaw, pose.pitch);

        // 7) Descongelar después de UNLOCK_AFTER_TICKS (igual que el flujo normal)
        ServerScheduler.runLater(server, () -> sendLock(p, false), UNLOCK_AFTER_TICKS);

        // Mensaje al propio jugador
    }



    // ===== Lock/unlock helper =====
    private static void sendLock(ServerPlayerEntity p, boolean enable) {
        try {
            if (enable) ServerPlayNetworking.send(p, LockMovementPayload.enable(LOCK_BLOCK_JUMP));
            else ServerPlayNetworking.send(p, LockMovementPayload.disable());
        } catch (Throwable ignored) {}
    }
}
