package com.hat.apbasesmod.menu;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.menu.admin.AdminMenu;
import net.minecraft.commands.Commands;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = APBasesMod.MODID)
public class InfoMenuCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        // /infomenu -> abre el menú de información
        event.getDispatcher().register(Commands.literal("infomenu")
                .executes(ctx -> {
                    InfoMenu.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }));

        // /adminmenu -> abre el menú de administración (solo operadores)
        event.getDispatcher().register(Commands.literal("adminmenu")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    AdminMenu.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }));
    }
}
