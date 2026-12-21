package com.hat.apbasesmod.menu.admin;

import java.util.UUID;

import com.hat.apbasesmod.menu.Manual;
import com.hat.apbasesmod.menu.MenuItems;
import com.hat.apbasesmod.menu.ModMenu;
import com.hat.apbasesmod.profile.ProfilesData;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/** Administración de jugadores conectados: raza y Favores del arquitecto. */
public final class AdminPlayerMenu {
    private AdminPlayerMenu() {}

    public static void openList(ServerPlayer player) {
        ModMenu.Builder menu = ModMenu.builder(6, "Admin · Jugadores", AdminPlayerMenu::openList).opOnly();
        menu.item(53, Manual.ADMIN_PLAYER_LIST.item(player));
        ProfilesData data = ProfilesData.get(player.getServer());

        int slot = 0;
        for (ServerPlayer target : player.getServer().getPlayerList().getPlayers()) {
            if (slot > 44) {
                break;
            }
            UUID id = target.getUUID();
            menu.link(slot++, MenuItems.head(player.getServer(), id, ChatFormatting.GOLD,
                    "Raza: " + raceText(data, id),
                    "Favores del arquitecto: " + data.getFavors(id),
                    "",
                    "Clic: editar"), p -> open(p, id));
        }
        menu.back(45, AdminMenu::open);
        menu.open(player);
    }

    public static void open(ServerPlayer player, UUID target) {
        ProfilesData data = ProfilesData.get(player.getServer());
        String name = MenuItems.playerName(player.getServer(), target);
        ModMenu.Builder menu = ModMenu.builder(3, "Admin · " + name, p -> open(p, target)).opOnly();

        menu.item(4, MenuItems.head(player.getServer(), target, ChatFormatting.GOLD));
        menu.item(8, Manual.ADMIN_PLAYER.item(player));

        menu.button(10, MenuItems.icon(Items.NAME_TAG, "Raza: " + raceText(data, target), ChatFormatting.YELLOW,
                "Clic: cambiar",
                "Shift + clic: quitar"), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                ProfilesData.get(p.getServer()).setRace(target, "");
                open(p, target);
            } else {
                MenuItems.promptCommand(p, "Escribe la raza de " + name + ":", "/profile race " + name + " ");
            }
        });

        menu.button(12, AdminMenu.minus("-10 favores"), (p, c) -> addFavors(p, target, -10));
        menu.button(13, AdminMenu.minus("-1 favor"), (p, c) -> addFavors(p, target, -1));
        menu.item(14, MenuItems.icon(Items.NETHER_STAR, "Favores del arquitecto: " + data.getFavors(target),
                ChatFormatting.AQUA));
        menu.button(15, AdminMenu.plus("+1 favor"), (p, c) -> addFavors(p, target, 1));
        menu.button(16, AdminMenu.plus("+10 favores"), (p, c) -> addFavors(p, target, 10));

        menu.back(18, AdminPlayerMenu::openList);
        menu.open(player);
    }

    private static void addFavors(ServerPlayer player, UUID target, long amount) {
        ProfilesData data = ProfilesData.get(player.getServer());
        data.setFavors(target, data.getFavors(target) + amount);
        open(player, target);
    }

    private static String raceText(ProfilesData data, UUID player) {
        String race = data.getRace(player);
        return race.isEmpty() ? "sin definir" : race;
    }
}
