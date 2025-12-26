package event.core.srmast3r.commands;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import event.core.srmast3r.server.game.OneBlockManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class OneBlockCommands {

    private OneBlockCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> {
            dispatcher.register(buildRoot());
        });
    }

    private static LiteralArgumentBuilder<ServerCommandSource> buildRoot() {
        return literal("oneblock")
                .requires(src -> src.hasPermissionLevel(2)) // OPs
                .then(literal("info").executes(ctx -> {
                    ServerCommandSource src = ctx.getSource();
                    src.sendFeedback(() -> Text.literal(OneBlockManager.infoString(src.getServer())), false);
                    return 1;
                }))
                // Comando tp general que detecta automáticamente la dimensión
                .then(literal("tp").executes(ctx -> {
                    ServerCommandSource src = ctx.getSource();
                    ServerPlayerEntity p = src.getPlayer();
                    if (p == null) return 0;

                    // Determinar la dimensión actual del jugador
                    OneBlockManager.TipoDimension dimensionActual = getDimensionType(p.getWorld());
                    BlockPos pos = OneBlockManager.getPos(dimensionActual);

                    p.teleport(p.getServerWorld(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, p.getYaw(), p.getPitch());
                    src.sendFeedback(() -> Text.literal("§aTeletransportado al OneBlock del " + getDimensionName(dimensionActual) + " en " + posToStr(pos)), false);
                    return 1;
                }))
                // Comando tp específico por dimensión
                .then(literal("tp")
                        .then(literal("overworld").executes(ctx -> {
                            ServerCommandSource src = ctx.getSource();
                            ServerPlayerEntity p = src.getPlayer();
                            if (p == null) return 0;

                            BlockPos pos = OneBlockManager.getPos(OneBlockManager.TipoDimension.OVERWORLD);
                            ServerWorld world = src.getServer().getWorld(net.minecraft.world.World.OVERWORLD);
                            p.teleport(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, p.getYaw(), p.getPitch());
                            src.sendFeedback(() -> Text.literal("§aTeletransportado al OneBlock del Overworld en " + posToStr(pos)), false);
                            return 1;
                        }))
                        .then(literal("nether").executes(ctx -> {
                            ServerCommandSource src = ctx.getSource();
                            ServerPlayerEntity p = src.getPlayer();
                            if (p == null) return 0;

                            BlockPos pos = OneBlockManager.getPos(OneBlockManager.TipoDimension.NETHER);
                            ServerWorld world = src.getServer().getWorld(net.minecraft.world.World.NETHER);
                            p.teleport(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, p.getYaw(), p.getPitch());
                            src.sendFeedback(() -> Text.literal("§aTeletransportado al OneBlock del Nether en " + posToStr(pos)), false);
                            return 1;
                        }))
                        .then(literal("end").executes(ctx -> {
                            ServerCommandSource src = ctx.getSource();
                            ServerPlayerEntity p = src.getPlayer();
                            if (p == null) return 0;

                            BlockPos pos = OneBlockManager.getPos(OneBlockManager.TipoDimension.END);
                            ServerWorld world = src.getServer().getWorld(net.minecraft.world.World.END);
                            p.teleport(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, p.getYaw(), p.getPitch());
                            src.sendFeedback(() -> Text.literal("§aTeletransportado al OneBlock del End en " + posToStr(pos)), false);
                            return 1;
                        }))
                )
                // Comando setpos por dimensión
                .then(literal("setpos")
                        .then(literal("overworld")
                                .then(literal("here").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    BlockPos pos = p.getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.OVERWORLD, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Overworld establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(literal("look").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    HitResult hr = p.raycast(5.0D, 0.0F, false);
                                    if (hr.getType() != HitResult.Type.BLOCK) {
                                        src.sendError(Text.literal("§cNo estás mirando a un bloque (rango 5)."));
                                        return 0;
                                    }
                                    BlockPos pos = ((BlockHitResult) hr).getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.OVERWORLD, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Overworld establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(argument("x", IntegerArgumentType.integer())
                                        .then(argument("y", IntegerArgumentType.integer())
                                                .then(argument("z", IntegerArgumentType.integer())
                                                        .executes(ctx -> {
                                                            ServerCommandSource src = ctx.getSource();
                                                            int x = IntegerArgumentType.getInteger(ctx, "x");
                                                            int y = IntegerArgumentType.getInteger(ctx, "y");
                                                            int z = IntegerArgumentType.getInteger(ctx, "z");
                                                            BlockPos pos = new BlockPos(x, y, z);
                                                            OneBlockManager.setPos(OneBlockManager.TipoDimension.OVERWORLD, pos);
                                                            src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Overworld establecida en: " + posToStr(pos)), true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                        )
                        .then(literal("nether")
                                .then(literal("here").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    BlockPos pos = p.getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.NETHER, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Nether establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(literal("look").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    HitResult hr = p.raycast(5.0D, 0.0F, false);
                                    if (hr.getType() != HitResult.Type.BLOCK) {
                                        src.sendError(Text.literal("§cNo estás mirando a un bloque (rango 5)."));
                                        return 0;
                                    }
                                    BlockPos pos = ((BlockHitResult) hr).getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.NETHER, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Nether establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(argument("x", IntegerArgumentType.integer())
                                        .then(argument("y", IntegerArgumentType.integer())
                                                .then(argument("z", IntegerArgumentType.integer())
                                                        .executes(ctx -> {
                                                            ServerCommandSource src = ctx.getSource();
                                                            int x = IntegerArgumentType.getInteger(ctx, "x");
                                                            int y = IntegerArgumentType.getInteger(ctx, "y");
                                                            int z = IntegerArgumentType.getInteger(ctx, "z");
                                                            BlockPos pos = new BlockPos(x, y, z);
                                                            OneBlockManager.setPos(OneBlockManager.TipoDimension.NETHER, pos);
                                                            src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del Nether establecida en: " + posToStr(pos)), true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                        )
                        .then(literal("end")
                                .then(literal("here").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    BlockPos pos = p.getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.END, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del End establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(literal("look").executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity p = src.getPlayer();
                                    if (p == null) return 0;
                                    HitResult hr = p.raycast(5.0D, 0.0F, false);
                                    if (hr.getType() != HitResult.Type.BLOCK) {
                                        src.sendError(Text.literal("§cNo estás mirando a un bloque (rango 5)."));
                                        return 0;
                                    }
                                    BlockPos pos = ((BlockHitResult) hr).getBlockPos();
                                    OneBlockManager.setPos(OneBlockManager.TipoDimension.END, pos);
                                    src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del End establecida en: " + posToStr(pos)), true);
                                    return 1;
                                }))
                                .then(argument("x", IntegerArgumentType.integer())
                                        .then(argument("y", IntegerArgumentType.integer())
                                                .then(argument("z", IntegerArgumentType.integer())
                                                        .executes(ctx -> {
                                                            ServerCommandSource src = ctx.getSource();
                                                            int x = IntegerArgumentType.getInteger(ctx, "x");
                                                            int y = IntegerArgumentType.getInteger(ctx, "y");
                                                            int z = IntegerArgumentType.getInteger(ctx, "z");
                                                            BlockPos pos = new BlockPos(x, y, z);
                                                            OneBlockManager.setPos(OneBlockManager.TipoDimension.END, pos);
                                                            src.sendFeedback(() -> Text.literal("§aPosición del OneBlock del End establecida en: " + posToStr(pos)), true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                        )
                )
                // Comandos de nivel por dimensión
                .then(literal("nivel")
                        .then(literal("overworld")
                                .then(literal("set").then(argument("valor", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            int n = IntegerArgumentType.getInteger(ctx, "valor");
                                            OneBlockManager.setNivel(OneBlockManager.TipoDimension.OVERWORLD, n);

                                            // Si se establece nivel 10, forzar anuncio
                                            if (n >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.OVERWORLD);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Overworld establecido en §e" + n), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("add").then(argument("delta", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(ctx -> {
                                            int d = IntegerArgumentType.getInteger(ctx, "delta");
                                            int nuevo = OneBlockManager.addNivel(OneBlockManager.TipoDimension.OVERWORLD, d);

                                            // Si se alcanza nivel 10, forzar anuncio
                                            if (nuevo >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.OVERWORLD);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Overworld modificado por " + d + ". Ahora: §e" + nuevo), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("get").executes(ctx -> {
                                    int nivel = OneBlockManager.getNivel(OneBlockManager.TipoDimension.OVERWORLD);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Overworld: §e" + nivel), false);
                                    return 1;
                                }))
                        )
                        .then(literal("nether")
                                .then(literal("set").then(argument("valor", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            int n = IntegerArgumentType.getInteger(ctx, "valor");
                                            OneBlockManager.setNivel(OneBlockManager.TipoDimension.NETHER, n);

                                            // Si se establece nivel 10, forzar anuncio
                                            if (n >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.NETHER);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Nether establecido en §e" + n), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("add").then(argument("delta", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(ctx -> {
                                            int d = IntegerArgumentType.getInteger(ctx, "delta");
                                            int nuevo = OneBlockManager.addNivel(OneBlockManager.TipoDimension.NETHER, d);

                                            // Si se alcanza nivel 10, forzar anuncio
                                            if (nuevo >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.NETHER);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Nether modificado por " + d + ". Ahora: §e" + nuevo), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("get").executes(ctx -> {
                                    int nivel = OneBlockManager.getNivel(OneBlockManager.TipoDimension.NETHER);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del Nether: §e" + nivel), false);
                                    return 1;
                                }))
                        )
                        .then(literal("end")
                                .then(literal("set").then(argument("valor", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            int n = IntegerArgumentType.getInteger(ctx, "valor");
                                            OneBlockManager.setNivel(OneBlockManager.TipoDimension.END, n);

                                            // Si se establece nivel 10, forzar anuncio
                                            if (n >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.END);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del End establecido en §e" + n), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("add").then(argument("delta", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(ctx -> {
                                            int d = IntegerArgumentType.getInteger(ctx, "delta");
                                            int nuevo = OneBlockManager.addNivel(OneBlockManager.TipoDimension.END, d);

                                            // Si se alcanza nivel 10, forzar anuncio
                                            if (nuevo >= 10) {
                                                ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                if (p != null) {
                                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.END);
                                                }
                                            }

                                            ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del End modificado por " + d + ". Ahora: §e" + nuevo), true);
                                            return 1;
                                        }))
                                )
                                .then(literal("get").executes(ctx -> {
                                    int nivel = OneBlockManager.getNivel(OneBlockManager.TipoDimension.END);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aNivel del End: §e" + nivel), false);
                                    return 1;
                                }))
                        )
                )
                // Comandos de progreso
                .then(literal("progreso")
                        .then(literal("get").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayer();
                            if (p == null) return 0;

                            OneBlockManager.TipoDimension dimension = getDimensionType(p.getWorld());
                            int progreso = OneBlockManager.getProgreso(dimension);
                            int necesarios = OneBlockManager.getNecesarios(dimension);

                            ctx.getSource().sendFeedback(() -> Text.literal("§aProgreso del " + getDimensionName(dimension) + ": §e" + progreso + "§7 / §e" + necesarios), false);
                            return 1;
                        }))
                )
                // Comandos para forzar anuncios de completación
                .then(literal("anuncio")
                        .then(literal("completar")
                                .then(literal("overworld").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    // Forzar nivel 10 y progreso máximo
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.OVERWORLD, 10);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.OVERWORLD,
                                            OneBlockManager.getNecesarios(OneBlockManager.TipoDimension.OVERWORLD));

                                    // Llamar al sistema de notificación
                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.OVERWORLD);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§a¡Anuncio de completación del Overworld forzado!"), true);
                                    return 1;
                                }))
                                .then(literal("nether").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.NETHER, 10);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.NETHER,
                                            OneBlockManager.getNecesarios(OneBlockManager.TipoDimension.NETHER));

                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.NETHER);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§a¡Anuncio de completación del Nether forzado!"), true);
                                    return 1;
                                }))
                                .then(literal("end").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.END, 10);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.END,
                                            OneBlockManager.getNecesarios(OneBlockManager.TipoDimension.END));

                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.END);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§a¡Anuncio de completación del End forzado!"), true);
                                    return 1;
                                }))
                        )
                        .then(literal("avanzar")
                                .then(literal("overworld").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    // Solo forzar el anuncio sin cambiar niveles
                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.OVERWORLD);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§aAnuncio de avance desde Overworld forzado"), true);
                                    return 1;
                                }))
                                .then(literal("nether").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.NETHER);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§aAnuncio de avance desde Nether forzado"), true);
                                    return 1;
                                }))
                                .then(literal("end").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                    if (p == null) return 0;

                                    forceAnnounceCompletion(p, OneBlockManager.TipoDimension.END);

                                    ctx.getSource().sendFeedback(() -> Text.literal("§aAnuncio de completación final forzado"), true);
                                    return 1;
                                }))
                        )
                )
                // Comandos de eventos de prueba
                .then(literal("eventos")
                        .then(literal("drop").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayer();
                            if (p == null) return 0;
                            OneBlockManager.testDrop(p);
                            ctx.getSource().sendFeedback(() -> Text.literal("§aDrop raro de prueba generado."), true);
                            return 1;
                        }))
                        .then(literal("entidad").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayer();
                            if (p == null) return 0;
                            OneBlockManager.testEntidad(p);
                            ctx.getSource().sendFeedback(() -> Text.literal("§aEntidad rara de prueba spawneada."), true);
                            return 1;
                        }))
                        .then(literal("cofre").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayer();
                            if (p == null) return 0;
                            OneBlockManager.testChest(p);
                            ctx.getSource().sendFeedback(() -> Text.literal("§aCofre de prueba generado."), true);
                            return 1;
                        }))
                        // Comando: dropear ítem exacto (vanilla + custom xoneblock)
                        .then(literal("item")
                                .then(argument("id", StringArgumentType.word())
                                        // Sin cantidad -> por defecto 1
                                        .executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayer();
                                            if (p == null) return 0;

                                            String rawId = StringArgumentType.getString(ctx, "id");

                                            Item item = resolveItem(rawId);
                                            if (item == null) {
                                                ctx.getSource().sendError(Text.literal("§cNo se encontró ningún ítem con id '" + rawId + "'."));
                                                return 0;
                                            }

                                            boolean ok = OneBlockManager.dropearItemExacto(p, item, 1);

                                            if (!ok) {
                                                ctx.getSource().sendError(Text.literal("§cNo se pudo dropear el ítem '" + rawId + "'."));
                                                return 0;
                                            }
                                            ctx.getSource().sendFeedback(
                                                    () -> Text.literal("§aÍtem '" + rawId + "' dropeado correctamente (x1)."),
                                                    true
                                            );
                                            return 1;
                                        })
                                        .then(argument("cantidad", IntegerArgumentType.integer(1))
                                                .executes(ctx -> {
                                                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                                                    if (p == null) return 0;

                                                    String rawId = StringArgumentType.getString(ctx, "id");
                                                    int cantidad = IntegerArgumentType.getInteger(ctx, "cantidad");

                                                    Item item = resolveItem(rawId);
                                                    if (item == null) {
                                                        ctx.getSource().sendError(Text.literal("§cNo se encontró ningún ítem con id '" + rawId + "'."));
                                                        return 0;
                                                    }

                                                    boolean ok = OneBlockManager.dropearItemExacto(p, item, cantidad);

                                                    if (!ok) {
                                                        ctx.getSource().sendError(Text.literal("§cNo se pudo dropear el ítem '" + rawId + "'."));
                                                        return 0;
                                                    }
                                                    ctx.getSource().sendFeedback(
                                                            () -> Text.literal("§aÍtem '" + rawId + "' dropeado correctamente (x" + cantidad + ")."),
                                                            true
                                                    );
                                                    return 1;
                                                })
                                        )
                                )
                        )
                )
                // Comandos de configuración
                .then(literal("intervalos")
                        .then(literal("set")
                                .then(literal("drop")
                                        .then(argument("min", IntegerArgumentType.integer(1))
                                                .then(argument("max", IntegerArgumentType.integer(1))
                                                        .executes(ctx -> {
                                                            int min = IntegerArgumentType.getInteger(ctx, "min");
                                                            int max = IntegerArgumentType.getInteger(ctx, "max");
                                                            OneBlockManager.setIntervalosDrop(min, max);
                                                            ctx.getSource().sendFeedback(() -> Text.literal("§aIntervalos de DROP: min=" + min + " max=" + max), true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                                .then(literal("entidad")
                                        .then(argument("min", IntegerArgumentType.integer(1))
                                                .then(argument("max", IntegerArgumentType.integer(1))
                                                        .executes(ctx -> {
                                                            int min = IntegerArgumentType.getInteger(ctx, "min");
                                                            int max = IntegerArgumentType.getInteger(ctx, "max");
                                                            OneBlockManager.setIntervalosEntidad(min, max);
                                                            ctx.getSource().sendFeedback(() -> Text.literal("§aIntervalos de ENTIDAD: min=" + min + " max=" + max), true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                        )
                        .then(literal("modo")
                                .then(literal("bloque_aleatorio")
                                        .then(argument("valor", BoolArgumentType.bool())
                                                .executes(ctx -> {
                                                    boolean v = BoolArgumentType.getBool(ctx, "valor");
                                                    OneBlockManager.setModoBloqueAleatorio(v);
                                                    ctx.getSource().sendFeedback(() -> Text.literal("§aModo bloque_aleatorio: §e" + v), true);
                                                    return 1;
                                                })
                                        )
                                )
                                .then(literal("drop_aleatorio")
                                        .then(argument("valor", BoolArgumentType.bool())
                                                .executes(ctx -> {
                                                    boolean v = BoolArgumentType.getBool(ctx, "valor");
                                                    OneBlockManager.setDropRaroAleatorio(v);
                                                    ctx.getSource().sendFeedback(() -> Text.literal("§aModo drop_aleatorio: §e" + v), true);
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        // Comando para resetear una dimensión
                        .then(literal("reset")
                                .then(literal("overworld").executes(ctx -> {
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.OVERWORLD, 1);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.OVERWORLD, 0);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aOverworld resetado al nivel 1"), true);
                                    return 1;
                                }))
                                .then(literal("nether").executes(ctx -> {
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.NETHER, 1);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.NETHER, 0);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aNether resetado al nivel 1"), true);
                                    return 1;
                                }))
                                .then(literal("end").executes(ctx -> {
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.END, 1);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.END, 0);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aEnd resetado al nivel 1"), true);
                                    return 1;
                                }))
                                .then(literal("all").executes(ctx -> {
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.OVERWORLD, 1);
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.NETHER, 1);
                                    OneBlockManager.setNivel(OneBlockManager.TipoDimension.END, 1);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.OVERWORLD, 0);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.NETHER, 0);
                                    OneBlockManager.setProgreso(OneBlockManager.TipoDimension.END, 0);
                                    ctx.getSource().sendFeedback(() -> Text.literal("§aTodas las dimensiones resetadas al nivel 1"), true);
                                    return 1;
                                }))
                        )
                );

    }

    // Helper methods
    private static OneBlockManager.TipoDimension getDimensionType(net.minecraft.world.World world) {
        if (world.getRegistryKey() == net.minecraft.world.World.NETHER) {
            return OneBlockManager.TipoDimension.NETHER;
        } else if (world.getRegistryKey() == net.minecraft.world.World.END) {
            return OneBlockManager.TipoDimension.END;
        } else {
            return OneBlockManager.TipoDimension.OVERWORLD;
        }
    }

    /**
     * Resuelve un Item a partir de un string:
     * - "xoneblock:end_item" -> ese item
     * - "end_item" -> intenta xoneblock:end_item, si no existe, minecraft:end_item
     * - "minecraft:diamond" o "diamond" -> diamond
     */
    private static Item resolveItem(String rawId) {
        Identifier identifier;

        try {
            if (rawId.contains(":")) {
                // Formato namespace:path
                String[] parts = rawId.split(":", 2);
                identifier = Identifier.of(parts[0], parts[1]);
            } else {
                // Sin namespace: intentamos primero tu mod, luego minecraft
                Identifier modId = Identifier.of("xoneblock", rawId);
                if (Registries.ITEM.containsId(modId)) {
                    identifier = modId;
                } else {
                    identifier = Identifier.of("minecraft", rawId);
                }
            }
        } catch (Exception e) {
            return null;
        }

        return Registries.ITEM.getOrEmpty(identifier).orElse(null);
    }

    /**
     * Fuerza el anuncio de completación de dimensión para un jugador
     */
    private static void forceAnnounceCompletion(ServerPlayerEntity player, OneBlockManager.TipoDimension dimension) {
        // Crear datos de dimensión simulados
        OneBlockManager.DimensionData dimData = new OneBlockManager.DimensionData(
                getWorldKeyForDimension(dimension),
                dimension,
                OneBlockManager.getPos(dimension),
                getMaxLevelForDimension(dimension)
        ) {
            // Sobrescribir métodos para simular nivel máximo
            @Override
            public int getNivel() { return 10; }

            @Override
            public boolean isCompletada() { return true; }
        };

        // Llamar al sistema de notificación
        OneBlockManager.notificarCompletacionDimension(player, dimData);
    }

    private static net.minecraft.registry.RegistryKey<net.minecraft.world.World> getWorldKeyForDimension(OneBlockManager.TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> net.minecraft.world.World.OVERWORLD;
            case NETHER -> net.minecraft.world.World.NETHER;
            case END -> net.minecraft.world.World.END;
        };
    }

    private static int getMaxLevelForDimension(OneBlockManager.TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> 10; // NIVEL_MAX_OVERWORLD
            case NETHER -> 10;    // NIVEL_MAX_NETHER
            case END -> 10;       // NIVEL_MAX_END
        };
    }

    private static String getDimensionName(OneBlockManager.TipoDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> "Overworld";
            case NETHER -> "Nether";
            case END -> "End";
        };
    }

    private static String posToStr(BlockPos p) {
        return "(" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")";
    }
}
