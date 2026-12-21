package com.hat.apbasesmod.dev;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.menu.ModMenu;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /refresh: aplica en el juego los cambios de código que se recargaron en caliente.
 *
 * Qué hace:
 *  1. Recarga los datapacks (igual que /reload): vuelve a registrar TODOS los comandos,
 *     así se ven los subcomandos nuevos o cambiados, y se los manda a los jugadores.
 *  2. Cierra y vuelve a abrir los menús del mod que estaban abiertos, para que se rearmen
 *     con el código nuevo.
 *
 * Lo pueden usar los operadores o el dueño de un mundo de un jugador.
 */
@EventBusSubscriber(modid = APBasesMod.MODID)
public class RefreshCommand {

    private static boolean canUse(CommandSourceStack source) {
        if (source.hasPermission(2)) {
            return true;
        }
        ServerPlayer player = source.getPlayer();
        return player != null && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("refresh")
                .requires(RefreshCommand::canUse)
                .executes(ctx -> {
                    refresh(ctx.getSource());
                    return 1;
                }));
    }

    private static void refresh(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        source.sendSuccess(() -> Component.literal("Refrescando el mod..."), false);

        // 1. Recordar y cerrar los menús del mod abiertos.
        Map<UUID, Consumer<ServerPlayer>> reopen = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Consumer<ServerPlayer> opener = openerFor(player.containerMenu);
            if (opener != null) {
                reopen.put(player.getUUID(), opener);
                player.closeContainer();
            }
        }

        // 2. Recargar datapacks y comandos; al terminar, reabrir los menús.
        server.reloadResources(server.getPackRepository().getSelectedIds())
                .whenComplete((ok, error) -> server.execute(() -> {
                    if (error != null) {
                        APBasesMod.LOGGER.error("Falló /refresh", error);
                        source.sendFailure(Component.literal("Error al refrescar: " + error.getMessage()));
                        return;
                    }
                    reopen.forEach((uuid, opener) -> {
                        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                        if (player != null) {
                            opener.accept(player);
                        }
                    });
                    source.sendSuccess(() -> Component.literal("Mod refrescado."), false);
                }));
    }

    private static Consumer<ServerPlayer> openerFor(AbstractContainerMenu menu) {
        // Todos los menús del mod son ModMenu y saben cómo volver a abrirse (en la misma página).
        return menu instanceof ModMenu modMenu ? modMenu.reopener() : null;
    }
}
