package bingo;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class BingoMod implements ModInitializer {
    private static Game game;

    /** El anfitrion del mundo (aunque no tenga trucos) o un operador. */
    public static boolean puedeMandar(ServerPlayer p) {
        return p.level().getServer().isSingleplayerOwner(p.nameAndId())
                || Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    public static void iniciar(MinecraftServer server, ServerPlayer p) {
        if (!game.iniciar(server))
            p.sendSystemMessage(Component.literal(
                    "No se pudo empezar: ya hay una partida o no quedan retos suficientes (prueba otro tamaño o dificultad)."));
    }

    private static boolean admin(CommandSourceStack s) {
        ServerPlayer p = s.getPlayer();
        return p == null || puedeMandar(p);
    }

    @Override
    public void onInitialize() {
        game = new Game();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            game.tick(server);
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                if (server.getTickCount() % 10 == 0 && p.containerMenu instanceof Menus.Menu m) m.refrescar();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> game.entra(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            game.parar();
            game.eleccion.clear();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getEntity() instanceof ServerPlayer p)
                game.muerte(p, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            var root = Commands.literal("bingo").executes(ctx -> {
                Menus.cartilla(ctx.getSource().getPlayerOrException(), game);
                return 1;
            });
            root.then(Commands.literal("menu").requires(BingoMod::admin).executes(ctx -> {
                Menus.ajustes(ctx.getSource().getPlayerOrException(), game);
                return 1;
            }));
            root.then(Commands.literal("iniciar").requires(BingoMod::admin).executes(ctx -> {
                iniciar(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
                return 1;
            }));
            root.then(Commands.literal("parar").requires(BingoMod::admin).executes(ctx -> {
                game.parar();
                ctx.getSource().sendSystemMessage(Component.literal("Partida detenida."));
                return 1;
            }));
            root.then(Commands.literal("tiempo").requires(BingoMod::admin)
                    .then(Commands.argument("minutos", IntegerArgumentType.integer(0, 600)).executes(ctx -> {
                        game.config.tiempoMinutos = IntegerArgumentType.getInteger(ctx, "minutos");
                        game.config.save();
                        ctx.getSource().sendSystemMessage(Component.literal("Tiempo para la próxima partida guardado."));
                        return 1;
                    })));
            root.then(Commands.literal("recargar").requires(BingoMod::admin).executes(ctx -> {
                game.config = Config.load();
                ctx.getSource().sendSystemMessage(Component.literal("Configuración recargada."));
                return 1;
            }));
            var equipo = Commands.literal("equipo");
            for (int i = 0; i < Game.NOMBRES.length; i++) {
                int n = i;
                equipo.then(Commands.literal(Game.NOMBRES[i]).executes(ctx -> {
                    game.eleccion.put(ctx.getSource().getPlayerOrException().getUUID(), n);
                    ctx.getSource().sendSystemMessage(Component.literal(
                            "Equipo " + Game.NOMBRES[n] + " elegido para la próxima partida."));
                    return 1;
                }));
            }
            root.then(equipo);
            dispatcher.register(root);
        });
    }
}
