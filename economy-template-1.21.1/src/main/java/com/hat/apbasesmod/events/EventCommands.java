package com.hat.apbasesmod.events;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.economy.EconomyData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Comandos de eventos.
 * Cualquiera puede usar /event list e /event info; el resto es solo para operadores.
 */
@EventBusSubscriber(modid = APBasesMod.MODID)
public class EventCommands {
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,24}");
    private static final int MAX_DESCRIPTION = 200;
    private static final int MAX_TITLE = 32;

    // Sugiere los nombres de eventos existentes al apretar Tab.
    private static final SuggestionProvider<CommandSourceStack> EVENT_NAMES = (ctx, builder) ->
            SharedSuggestionProvider.suggest(
                    EventsData.get(ctx.getSource().getServer()).all().stream().map(ServerEvent::getName),
                    builder);

    private static boolean isOp(CommandSourceStack source) {
        return source.hasPermission(2);
    }

    // Se crea uno nuevo en cada llamada porque los "builders" de Brigadier son mutables
    // y cada rama del comando necesita el suyo.
    private static RequiredArgumentBuilder<CommandSourceStack, String> nameArg() {
        return Commands.argument("name", StringArgumentType.word()).suggests(EVENT_NAMES);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("event")
                // --- Para todos ---
                .then(Commands.literal("list").executes(EventCommands::list))
                .then(Commands.literal("info").then(nameArg().executes(EventCommands::info)))
                .then(Commands.literal("join").then(nameArg().executes(ctx -> join(
                        ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")) ? 1 : 0)))
                .then(Commands.literal("leave").then(nameArg().executes(ctx -> leave(
                        ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")) ? 1 : 0)))

                // --- Solo operadores ---
                .then(Commands.literal("create").requires(EventCommands::isOp)
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(EventCommands::create)))
                .then(Commands.literal("delete").requires(EventCommands::isOp)
                        .then(nameArg().executes(EventCommands::delete)))
                .then(Commands.literal("title").requires(EventCommands::isOp)
                        .then(nameArg().then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(EventCommands::title))))
                .then(Commands.literal("describe").requires(EventCommands::isOp)
                        .then(nameArg().then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(EventCommands::describe))))
                .then(Commands.literal("icon").requires(EventCommands::isOp)
                        .then(nameArg()
                                .executes(ctx -> {
                                    setIconFromHand(ctx.getSource().getPlayerOrException(),
                                            StringArgumentType.getString(ctx, "name"));
                                    return 1;
                                })
                                .then(Commands.literal("reset").executes(EventCommands::iconReset))))
                .then(Commands.literal("start").requires(EventCommands::isOp)
                        .then(nameArg().executes(ctx -> setActive(ctx, true))))
                .then(Commands.literal("stop").requires(EventCommands::isOp)
                        .then(nameArg().executes(ctx -> setActive(ctx, false))))
                .then(Commands.literal("prize").requires(EventCommands::isOp)
                        .then(Commands.literal("coins").then(nameArg()
                                .then(Commands.argument("amount", LongArgumentType.longArg(1))
                                        .executes(EventCommands::prizeCoins))))
                        .then(Commands.literal("item").then(nameArg().executes(EventCommands::prizeItem)))
                        .then(Commands.literal("clear").then(nameArg().executes(EventCommands::prizeClear))))
                .then(Commands.literal("award").requires(EventCommands::isOp)
                        .then(nameArg().then(Commands.argument("target", EntityArgument.player())
                                .executes(EventCommands::award)))));
    }

    /** Busca el evento del argumento "name". Si no existe, avisa y devuelve null. */
    private static ServerEvent findOrFail(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        ServerEvent event = EventsData.get(ctx.getSource().getServer()).find(name);
        if (event == null) {
            ctx.getSource().sendFailure(Component.literal("No existe el evento " + name + "."));
        }
        return event;
    }

    // --- Para todos ---

    private static int list(CommandContext<CommandSourceStack> ctx) {
        boolean op = isOp(ctx.getSource());
        List<String> names = new ArrayList<>();
        for (ServerEvent e : EventsData.get(ctx.getSource().getServer()).all()) {
            if (e.isPublic() || op) { // los inactivos sin fecha solo los ven los operadores
                names.add(e.getName() + (e.isActive() ? " (activo)" : " (inactivo)"));
            }
        }
        String message = names.isEmpty() ? "No hay eventos." : "Eventos: " + String.join(", ", names);
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return names.size();
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        if (!event.isPublic() && !isOp(ctx.getSource())) {
            ctx.getSource().sendFailure(Component.literal("No existe el evento " + event.getName() + "."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("== " + event.getTitle() + " =="), false);
        for (String line : event.infoLines()) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    /** Inscribe al jugador en el evento. Público porque lo usa el menú. */
    public static boolean join(ServerPlayer player, String eventName) {
        EventsData data = EventsData.get(player.getServer());
        ServerEvent event = data.find(eventName);
        if (event == null || (!event.isPublic() && !player.hasPermissions(2))) {
            error(player, "No existe el evento " + eventName + ".");
            return false;
        }
        if (event.hasEnded(System.currentTimeMillis())) {
            error(player, "Ese evento ya terminó.");
            return false;
        }
        if (!event.join(player.getUUID())) {
            error(player, "Ya estás inscripto en " + event.getTitle() + ".");
            return false;
        }
        data.setDirty();
        player.sendSystemMessage(Component.literal("Te inscribiste en " + event.getTitle() + ".")
                .withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** Anula la inscripción del jugador. Público porque lo usa el menú. */
    public static boolean leave(ServerPlayer player, String eventName) {
        EventsData data = EventsData.get(player.getServer());
        ServerEvent event = data.find(eventName);
        if (event == null || !event.leave(player.getUUID())) {
            error(player, "No estás inscripto en ese evento.");
            return false;
        }
        data.setDirty();
        player.sendSystemMessage(Component.literal("Anulaste tu inscripción en " + event.getTitle() + "."));
        return true;
    }

    private static void error(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
    }

    // --- Solo operadores ---

    private static int title(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        String text = StringArgumentType.getString(ctx, "text").trim();
        if (text.length() > MAX_TITLE) {
            text = text.substring(0, MAX_TITLE);
        }
        event.setTitle(text);
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Título actualizado: " + event.getTitle()), true);
        return 1;
    }

    private static int create(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        if (!NAME_PATTERN.matcher(name).matches()) {
            ctx.getSource().sendFailure(Component.literal(
                    "El nombre debe tener entre 3 y 24 caracteres (letras, números o _)."));
            return 0;
        }
        if (EventsData.get(ctx.getSource().getServer()).create(name) == null) {
            ctx.getSource().sendFailure(Component.literal("Ya existe un evento con ese nombre."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Evento " + name + " creado (inactivo). Agregale premios y activalo con /event start."), true);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        if (!EventsData.get(ctx.getSource().getServer()).delete(name)) {
            ctx.getSource().sendFailure(Component.literal("No existe el evento " + name + "."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Evento " + name + " eliminado."), true);
        return 1;
    }

    private static int describe(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        String text = StringArgumentType.getString(ctx, "text");
        if (text.length() > MAX_DESCRIPTION) {
            text = text.substring(0, MAX_DESCRIPTION);
        }
        event.setDescription(text);
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Descripción actualizada."), true);
        return 1;
    }

    /**
     * Cambia el ícono del evento por el ítem que el operador tiene en la mano principal.
     * Es público porque lo usan tanto el comando como el menú de eventos.
     */
    public static void setIconFromHand(ServerPlayer player, String eventName) {
        // Se vuelve a comprobar el permiso acá: el menú no es una barrera de seguridad.
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("No tenés permiso para cambiar el ícono."));
            return;
        }
        EventsData data = EventsData.get(player.getServer());
        ServerEvent event = data.find(eventName);
        if (event == null) {
            player.sendSystemMessage(Component.literal("No existe el evento " + eventName + "."));
            return;
        }
        ItemStack icon = ServerEvent.cleanIcon(player.getMainHandItem());
        if (icon.isEmpty()) {
            player.sendSystemMessage(Component.literal("Sostené en la mano el ítem que será el ícono."));
            return;
        }
        event.setIcon(icon);
        data.setDirty();
        player.sendSystemMessage(Component.literal("Ícono del evento " + event.getName() + " actualizado."));
    }

    private static int iconReset(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        event.clearIcon();
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Ícono restablecido."), true);
        return 1;
    }

    private static int setActive(CommandContext<CommandSourceStack> ctx, boolean active) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        event.setActive(active);
        EventsData.get(ctx.getSource().getServer()).setDirty();
        if (active) {
            ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("¡Comenzó el evento " + event.getName() + "! Mirá los premios en /infomenu."),
                    false);
        } else {
            ctx.getSource().sendSuccess(() -> Component.literal("Evento " + event.getName() + " detenido."), true);
        }
        return 1;
    }

    private static int prizeCoins(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        long amount = LongArgumentType.getLong(ctx, "amount");
        event.addPrize(EventPrize.ofCoins(amount));
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Premio agregado: " + amount + " monedas."), true);
        return 1;
    }

    /** Agrega como premio el ítem (con su cantidad) que el operador tiene en la mano. */
    private static int prizeItem(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Sostené en la mano el ítem que será el premio."));
            return 0;
        }
        EventPrize prize = EventPrize.ofItem(held);
        event.addPrize(prize);
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Premio agregado: " + prize.describe() + "."), true);
        return 1;
    }

    private static int prizeClear(CommandContext<CommandSourceStack> ctx) {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        event.clearPrizes();
        EventsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("Premios borrados."), true);
        return 1;
    }

    /** Entrega todos los premios del evento a un jugador: monedas al banco, ítems al inventario. */
    private static int award(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerEvent event = findOrFail(ctx);
        if (event == null) {
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String error = giveAwards(event, target);
        if (error != null) {
            ctx.getSource().sendFailure(Component.literal(error));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Premios de " + event.getTitle() + " entregados a " + target.getName().getString() + "."), true);
        return 1;
    }

    /**
     * Entrega los premios del evento a un jugador conectado: monedas al banco, ítems al inventario.
     * Devuelve null si salió bien, o el motivo por el que no se entregó.
     */
    public static String giveAwards(ServerEvent event, ServerPlayer target) {
        if (event.getPrizes().isEmpty()) {
            return "Ese evento no tiene premios.";
        }
        // Premio de un solo uso: cada jugador lo recibe una única vez por evento.
        if (event.wasAwardedTo(target.getUUID())) {
            return target.getName().getString() + " ya recibió los premios de " + event.getTitle() + ".";
        }

        // Se marca antes de entregar y se guarda, así no hay forma de cobrarlo dos veces.
        event.markAwarded(target.getUUID());
        EventsData.get(target.getServer()).setDirty();

        EconomyData economy = EconomyData.get(target.getServer());
        for (EventPrize prize : event.getPrizes()) {
            if (prize.isCoins()) {
                economy.add(target.getUUID(), prize.getCoins());
            } else {
                // Si el inventario está lleno, el ítem cae al suelo junto al jugador.
                ItemHandlerHelper.giveItemToPlayer(target, prize.getItem());
            }
        }
        target.sendSystemMessage(Component.literal("¡Recibiste los premios del evento " + event.getTitle() + "!")
                .withStyle(ChatFormatting.GOLD));
        return null;
    }
}
