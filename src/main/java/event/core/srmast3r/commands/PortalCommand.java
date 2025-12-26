package event.core.srmast3r.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import event.core.srmast3r.item.PortalSequence;
import event.core.srmast3r.item.ModItems;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import event.core.srmast3r.util.AdventureUtil;

/**
 * Comando:
 *   /portal create               -> crea sobre el bloque que estés mirando (o bajo tus pies si no hay hit)
 *   /portal create <x y z>       -> crea sobre la pos indicada
 *   /portal createHere           -> crea encima del bloque bajo tus pies
 *   /portal give <target> <type> -> da item de portal a jugador (nether/end)
 *
 * El portal se centra 1 bloque ARRIBA del bloque base para no chocar con el suelo.
 */
public final class PortalCommand {

    private static final SimpleCommandExceptionType MUST_BE_PLAYER =
            new SimpleCommandExceptionType(Text.literal("Este comando requiere un jugador. Usa coordenadas desde consola."));

    private PortalCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(net.minecraft.server.command.CommandManager.literal("portal")
                .requires(src -> src.hasPermissionLevel(2)) // OP por defecto; ajusta si quieres
                .then(net.minecraft.server.command.CommandManager.literal("create")
                        .executes(ctx -> createAtLook(ctx)) // sin args: raycast
                        .then(net.minecraft.server.command.CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                .executes(ctx -> createAtPos(ctx, BlockPosArgumentType.getBlockPos(ctx, "pos")))
                        )
                )
                .then(net.minecraft.server.command.CommandManager.literal("createHere")
                        .executes(PortalCommand::createHere)
                )
                .then(net.minecraft.server.command.CommandManager.literal("give")
                        .then(net.minecraft.server.command.CommandManager.argument("target", EntityArgumentType.player())
                                .then(net.minecraft.server.command.CommandManager.literal("nether")
                                        .executes(ctx -> givePortalItem(ctx, "nether"))
                                )
                                .then(net.minecraft.server.command.CommandManager.literal("end")
                                        .executes(ctx -> givePortalItem(ctx, "end"))
                                )
                        )
                )
        );
    }

    // ============= NUEVO: Comando give =============

    private static int givePortalItem(CommandContext<ServerCommandSource> ctx, String type) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "target");

        boolean success = false;
        String itemName = "";
        String itemColor = "";
        String dimensionName = "";

        switch (type) {
            case "nether" -> {
                if (target.giveItemStack(ModItems.NETHER_ITEM.getDefaultStack())) {
                    success = true;
                    itemName = "Portal del Nether";
                    itemColor = "#FF6B35";
                    dimensionName = "Nether";
                }
            }
            case "end" -> {
                if (target.giveItemStack(ModItems.END_ITEM.getDefaultStack())) {
                    success = true;
                    itemName = "Portal del End";
                    itemColor = "#9D4EDD";
                    dimensionName = "End";
                }
            }
        }

        if (success) {
            // Título épico centrado para el jugador que recibe
            String title = "<gradient:#FFD700:#FFA500><b>Portal Obtenido</b></gradient>";
            String subtitle = "<" + itemColor + "><b>Has minado el Portal del " + dimensionName + "</b></" + itemColor + ">";

            AdventureUtil.sendTitle(target, title, subtitle, 10, 60, 10);

            // Action bar personalizada
            AdventureUtil.sendChat(target, "<#9BE7FF>¡Usa este portal para avanzar en la dimension</#9BE7FF>");

            // Sonido épico para el jugador
            AdventureUtil.playSound(target, "minecraft:entity.player.levelup", 1.0f, 0.8f);
            AdventureUtil.playSound(target, "minecraft:block.portal.trigger", 0.7f, 1.2f);

            // Anuncio global más discreto en chat
            String anuncio = String.format(
                    "\n" +
                            "              <#F4EBDC><b><u>¡Portal Descubierto!</u></b></#F4EBDC>\n" +
                            "          <dark_gray>──────────────────────────────</dark_gray>\n" +
                            "               <#E8D7FF><b>%s</b></#E8D7FF> <white>ha encontrado el</white>\n" +
                            "                   <%s><b>Portal del %s</b></%s>\n" +
                            "          <dark_gray>──────────────────────────────</dark_gray>\n",
                    target.getName().getString(),
                    itemColor, dimensionName, itemColor
            );


            AdventureUtil.broadcast(anuncio);

            // Sonido suave para todos los demás jugadores
            for (ServerPlayerEntity player : source.getServer().getPlayerManager().getPlayerList()) {
                if (player != target) {
                    AdventureUtil.playSound(player, "minecraft:block.note_block.chime", 0.5f, 1.1f);
                }
            }


            return 1;
        } else {
            source.sendError(Text.literal("❌ No se pudo entregar el item (inventario lleno?)"));
            return 0;
        }
    }
    // ============= Ejecutores existentes =============

    private static int createAtLook(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        ServerWorld world = source.getWorld();

        ServerPlayerEntity player = source.getPlayer();
        if (player == null) throw MUST_BE_PLAYER.create();

        BlockPos base = getTargetBlock(player, 12);
        if (base == null) {
            // Fallback: bloque bajo el jugador
            base = player.getBlockPos().down();
        }

        return runSequence(source, player, world, base);
    }

    private static int createAtPos(CommandContext<ServerCommandSource> ctx, BlockPos pos) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        ServerWorld world = source.getWorld();

        // Si hay jugador, usamos sus efectos de títulos/sonidos; si no, solo feedback en consola
        ServerPlayerEntity player = source.getPlayer();

        return runSequence(source, player, world, pos);
    }

    private static int createHere(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        ServerWorld world = source.getWorld();

        ServerPlayerEntity player = source.getPlayer();
        if (player == null) throw MUST_BE_PLAYER.create();

        BlockPos base = player.getBlockPos(); // bloque bajo los pies
        return runSequence(source, player, world, base);
    }

    // ============= Núcleo: lanzar secuencia =============

    /**
     * Lanza la secuencia centrando el portal 1 bloque arriba del bloque base.
     */
    private static int runSequence(ServerCommandSource source, ServerPlayerEntity player, ServerWorld world, BlockPos base) {
        BlockPos center = base.up();

        if (player != null) {
            AdventureUtil.sendActionBar(player, "<#9BE7FF>Invocando portal del End...</#9BE7FF>");
            PortalSequence.start(player, world, center);
        } else {
            // Consola: no hay jugador para título/sonido; aún así inicia (usa un 'player' nulo seguro)
            // Para mantener los efectos, es mejor ejecutar con un jugador online. Si no hay, sólo ejecutamos la coreografía sin título:
            PortalSequence.start(world.getPlayers().isEmpty() ? null : world.getPlayers().get(0), world, center);
        }

        source.sendFeedback(() -> Text.literal("Secuencia de portal iniciada en " + center.getX() + " " + center.getY() + " " + center.getZ()), false);
        return 1;
    }

    // ============= Utilidad: raycast de bloque mirado =============

    private static BlockPos getTargetBlock(ServerPlayerEntity player, int maxDistance) {
        Vec3d eyePos = player.getCameraPosVec(1.0f);
        Vec3d lookVec = player.getRotationVec(1.0f);
        Vec3d end = eyePos.add(lookVec.multiply(maxDistance));

        RaycastContext ctx = new RaycastContext(
                eyePos, end,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                player
        );

        BlockHitResult hit = player.getWorld().raycast(ctx);
        if (hit.getType() == HitResult.Type.MISS) return null;
        return hit.getBlockPos();
    }
}