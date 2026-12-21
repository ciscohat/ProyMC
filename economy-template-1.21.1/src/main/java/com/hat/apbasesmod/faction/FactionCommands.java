package com.hat.apbasesmod.faction;

import java.util.UUID;
import java.util.regex.Pattern;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.menu.FactionMenu;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = APBasesMod.MODID)
public class FactionCommands {
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("faction")
                .executes(FactionCommands::openMenu)
                .then(Commands.literal("menu").executes(FactionCommands::openMenu))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(FactionCommands::create)))
                .then(Commands.literal("banner").executes(ctx -> {
                    changeBanner(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("invite")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(FactionCommands::invite)))
                .then(Commands.literal("accept").executes(ctx ->
                        accept(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("describe")
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    describeOwn(ctx.getSource().getPlayerOrException(),
                                            StringArgumentType.getString(ctx, "text"));
                                    return 1;
                                })))
                .then(Commands.literal("setlocation").executes(ctx -> {
                    setLocationHere(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                // --- Solo operadores: editar cualquier facción ---
                .then(Commands.literal("admin").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("describe")
                                .then(factionArg().then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(FactionCommands::adminDescribe))))
                        .then(Commands.literal("rename")
                                .then(factionArg().then(Commands.argument("newname", StringArgumentType.word())
                                        .executes(FactionCommands::adminRename)))))
                .then(Commands.literal("leave").executes(ctx -> {
                    leave(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("disband").executes(ctx -> {
                    disband(ctx.getSource().getPlayerOrException());
                    return 1;
                })));
    }

    private static int openMenu(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        FactionMenu.open(ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static int create(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "name");
        FactionsData data = FactionsData.get(ctx.getSource().getServer());

        if (!NAME_PATTERN.matcher(name).matches()) {
            ctx.getSource().sendFailure(Component.literal(
                    "El nombre debe tener entre 3 y 16 caracteres (letras, números o _)."));
            return 0;
        }
        if (data.getFactionOf(player.getUUID()) != null) {
            ctx.getSource().sendFailure(Component.literal("Ya perteneces a una facción."));
            return 0;
        }
        if (data.nameTaken(name)) {
            ctx.getSource().sendFailure(Component.literal("Ese nombre ya está en uso."));
            return 0;
        }

        // El estandarte sale del que tengas en la mano principal (no se consume).
        // Si no tienes ninguno, la facción arranca con uno blanco.
        ItemStack held = Faction.cleanBanner(player.getMainHandItem());
        boolean hasBanner = held != null;
        ItemStack banner = hasBanner ? held : new ItemStack(Items.WHITE_BANNER);

        data.create(name, player.getUUID(), banner);
        String hint = hasBanner ? "" : " Sostén un estandarte y usa /faction banner para ponerle uno.";
        ctx.getSource().sendSuccess(() -> Component.literal("Creaste la facción " + name + "." + hint), false);
        return 1;
    }

    private static int invite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        FactionsData data = FactionsData.get(ctx.getSource().getServer());
        Faction mine = data.getFactionOf(player.getUUID());

        if (mine == null) {
            ctx.getSource().sendFailure(Component.literal("No perteneces a ninguna facción."));
            return 0;
        }
        if (!mine.getOwner().equals(player.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("Solo el dueño puede invitar."));
            return 0;
        }
        if (target.getUUID().equals(player.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("No puedes invitarte a ti mismo."));
            return 0;
        }
        if (data.getFactionOf(target.getUUID()) != null) {
            ctx.getSource().sendFailure(Component.literal("Ese jugador ya pertenece a una facción."));
            return 0;
        }

        data.invite(target.getUUID(), mine.getId());
        ctx.getSource().sendSuccess(
                () -> Component.literal("Invitaste a " + target.getName().getString() + "."), false);
        target.sendSystemMessage(Component.literal(player.getName().getString()
                + " te invitó a la facción " + mine.getName() + ". Usa /faction accept para unirte."));
        return 1;
    }

    // Sugiere los nombres de las facciones al apretar Tab.
    private static RequiredArgumentBuilder<CommandSourceStack, String> factionArg() {
        return Commands.argument("faction", StringArgumentType.word()).suggests((ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        FactionsData.get(ctx.getSource().getServer()).all().stream().map(Faction::getName), builder));
    }

    private static Faction factionOrFail(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "faction");
        Faction faction = FactionsData.get(ctx.getSource().getServer()).findByName(name);
        if (faction == null) {
            ctx.getSource().sendFailure(Component.literal("No existe la facción " + name + "."));
        }
        return faction;
    }

    private static int adminDescribe(CommandContext<CommandSourceStack> ctx) {
        Faction faction = factionOrFail(ctx);
        if (faction == null) {
            return 0;
        }
        faction.setDescription(StringArgumentType.getString(ctx, "text").trim());
        FactionsData.get(ctx.getSource().getServer()).setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Descripción de " + faction.getName() + " actualizada."), true);
        return 1;
    }

    private static int adminRename(CommandContext<CommandSourceStack> ctx) {
        Faction faction = factionOrFail(ctx);
        if (faction == null) {
            return 0;
        }
        String newName = StringArgumentType.getString(ctx, "newname");
        FactionsData data = FactionsData.get(ctx.getSource().getServer());
        if (!NAME_PATTERN.matcher(newName).matches()) {
            ctx.getSource().sendFailure(Component.literal(
                    "El nombre debe tener entre 3 y 16 caracteres (letras, números o _)."));
            return 0;
        }
        if (data.nameTaken(newName) && !faction.getName().equalsIgnoreCase(newName)) {
            ctx.getSource().sendFailure(Component.literal("Ese nombre ya está en uso."));
            return 0;
        }
        String old = faction.getName();
        faction.setName(newName);
        data.setDirty();
        ctx.getSource().sendSuccess(() -> Component.literal("La facción " + old + " ahora se llama " + newName + "."), true);
        return 1;
    }

    // Públicos porque también los usan los menús.

    public static boolean accept(ServerPlayer player) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction joined = data.acceptInvite(player.getUUID());
        if (joined == null) {
            player.sendSystemMessage(Component.literal("No tienes invitaciones pendientes.").withStyle(ChatFormatting.RED));
            return false;
        }
        player.sendSystemMessage(Component.literal("Te uniste a la facción " + joined.getName() + "."));
        notifyMembers(player.getServer(), joined,
                player.getName().getString() + " se unió a la facción.", player.getUUID());
        return true;
    }

    /** El dueño cambia la descripción de su facción. */
    public static void describeOwn(ServerPlayer player, String text) {
        Faction mine = ownFactionOrFail(player);
        if (mine == null) {
            return;
        }
        mine.setDescription(text.trim());
        FactionsData.get(player.getServer()).setDirty();
        player.sendSystemMessage(Component.literal("Descripción de la facción actualizada."));
    }

    /** El dueño fija la ubicación de su facción en el lugar donde está parado. */
    public static void setLocationHere(ServerPlayer player) {
        Faction mine = ownFactionOrFail(player);
        if (mine == null) {
            return;
        }
        mine.setLocation(locationOf(player));
        FactionsData.get(player.getServer()).setDirty();
        player.sendSystemMessage(Component.literal("Ubicación de la facción: " + mine.getLocation().coords()
                + " (" + mine.getLocation().dimensionName() + ")."));
    }

    public static Faction.Location locationOf(ServerPlayer player) {
        return new Faction.Location(player.level().dimension().location().toString(), player.blockPosition());
    }

    /** La facción del jugador si es el dueño; si no, avisa y devuelve null. */
    private static Faction ownFactionOrFail(ServerPlayer player) {
        Faction mine = FactionsData.get(player.getServer()).getFactionOf(player.getUUID());
        if (mine == null) {
            player.sendSystemMessage(Component.literal("No perteneces a ninguna facción.").withStyle(ChatFormatting.RED));
            return null;
        }
        if (!mine.isOwner(player.getUUID())) {
            player.sendSystemMessage(Component.literal("Solo el dueño puede hacer eso.").withStyle(ChatFormatting.RED));
            return null;
        }
        return mine;
    }

    /** Cambia el estandarte de la facción por el que el dueño tiene en la mano principal. */
    public static void changeBanner(ServerPlayer player) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction mine = data.getFactionOf(player.getUUID());

        if (mine == null) {
            player.sendSystemMessage(Component.literal("No perteneces a ninguna facción."));
            return;
        }
        if (!mine.getOwner().equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("Solo el dueño puede cambiar el estandarte."));
            return;
        }
        ItemStack banner = Faction.cleanBanner(player.getMainHandItem());
        if (banner == null) {
            player.sendSystemMessage(Component.literal("Sostén un estandarte en la mano principal."));
            return;
        }
        data.setBanner(player.getUUID(), banner);
        player.sendSystemMessage(Component.literal("Estandarte de la facción actualizado."));
        notifyMembers(player.getServer(), mine, "El dueño cambió el estandarte de la facción.", player.getUUID());
    }

    public static void leave(ServerPlayer player) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction mine = data.getFactionOf(player.getUUID());

        if (mine == null) {
            player.sendSystemMessage(Component.literal("No perteneces a ninguna facción."));
            return;
        }
        if (mine.getOwner().equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("Eres el dueño: usa /faction disband para disolver la facción."));
            return;
        }
        data.leave(player.getUUID());
        player.sendSystemMessage(Component.literal("Saliste de la facción " + mine.getName() + "."));
        notifyMembers(player.getServer(), mine,
                player.getName().getString() + " salió de la facción.", player.getUUID());
    }

    public static void disband(ServerPlayer player) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction removed = data.disband(player.getUUID());

        if (removed == null) {
            player.sendSystemMessage(Component.literal("No eres dueño de ninguna facción."));
            return;
        }
        notifyMembers(player.getServer(), removed, "La facción " + removed.getName() + " fue disuelta.", null);
    }

    public static void notifyMembers(MinecraftServer server, Faction faction, String message, UUID except) {
        for (UUID member : faction.getMembers()) {
            if (member.equals(except)) {
                continue;
            }
            ServerPlayer online = server.getPlayerList().getPlayer(member);
            if (online != null) {
                online.sendSystemMessage(Component.literal(message));
            }
        }
    }
}
