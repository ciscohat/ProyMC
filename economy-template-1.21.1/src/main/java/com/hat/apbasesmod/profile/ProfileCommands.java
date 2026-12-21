package com.hat.apbasesmod.profile;

import com.hat.apbasesmod.APBasesMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /profile (solo operadores): asigna la raza y los Favores del arquitecto de un jugador. */
@EventBusSubscriber(modid = APBasesMod.MODID)
public class ProfileCommands {
    private static final int MAX_RACE = 24;

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("profile")
                .requires(src -> src.hasPermission(2))
                // /profile race <jugador> <raza>
                .then(Commands.literal("race")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("race", StringArgumentType.greedyString())
                                        .executes(ProfileCommands::setRace))))
                // /profile favors <jugador> set|add <cantidad>  (add acepta negativos para restar)
                .then(Commands.literal("favors")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.literal("set")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                                .executes(ctx -> changeFavors(ctx, false))))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer())
                                                .executes(ctx -> changeFavors(ctx, true)))))));
    }

    private static int setRace(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String text = StringArgumentType.getString(ctx, "race").trim();
        String race = text.length() > MAX_RACE ? text.substring(0, MAX_RACE) : text;
        ProfilesData.get(ctx.getSource().getServer()).setRace(target.getUUID(), race);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Raza de " + target.getName().getString() + ": " + race), true);
        return 1;
    }

    private static int changeFavors(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        ProfilesData data = ProfilesData.get(ctx.getSource().getServer());
        data.setFavors(target.getUUID(), add ? data.getFavors(target.getUUID()) + amount : amount);
        long total = data.getFavors(target.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Favores del arquitecto de " + target.getName().getString() + ": " + total), true);
        return 1;
    }
}
