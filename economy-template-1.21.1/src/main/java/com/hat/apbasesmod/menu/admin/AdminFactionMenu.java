package com.hat.apbasesmod.menu.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hat.apbasesmod.faction.Faction;
import com.hat.apbasesmod.faction.FactionCommands;
import com.hat.apbasesmod.faction.FactionsData;
import com.hat.apbasesmod.menu.FactionMenu;
import com.hat.apbasesmod.menu.Manual;
import com.hat.apbasesmod.menu.MenuItems;
import com.hat.apbasesmod.menu.ModMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Administración de facciones: editar cualquier facción aunque no seas el dueño. */
public final class AdminFactionMenu {
    private AdminFactionMenu() {}

    public static void openList(ServerPlayer player) {
        ModMenu.Builder menu = ModMenu.builder(6, "Admin · Facciones", AdminFactionMenu::openList).opOnly();
        menu.item(53, Manual.ADMIN_FACTION_LIST.item(player));
        FactionsData data = FactionsData.get(player.getServer());

        if (data.all().isEmpty()) {
            menu.item(22, MenuItems.icon(Items.BARRIER, "No hay facciones", ChatFormatting.GRAY,
                    "Los jugadores las crean con /faction create"));
        }
        int slot = 0;
        for (Faction f : data.sorted()) {
            if (slot > 44) {
                break;
            }
            long id = f.getId();
            menu.link(slot++, MenuItems.icon(f.getBanner(), f.getName(), ChatFormatting.GREEN,
                    "Dueño: " + MenuItems.playerName(player.getServer(), f.getOwner()),
                    "Integrantes: " + f.getMembers().size(),
                    "",
                    "Clic: editar"), p -> open(p, id));
        }
        menu.back(45, AdminMenu::open);
        menu.open(player);
    }

    public static void open(ServerPlayer player, long factionId) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction f = data.get(factionId);
        if (f == null) {
            openList(player);
            return;
        }
        String name = f.getName();
        ModMenu.Builder menu = ModMenu.builder(6, "Admin · " + name, p -> open(p, factionId)).opOnly();
        menu.item(8, Manual.ADMIN_FACTION.item(player));

        menu.button(4, MenuItems.icon(f.getBanner(), name, ChatFormatting.GOLD,
                "Dueño: " + MenuItems.playerName(player.getServer(), f.getOwner()),
                "",
                "Clic con un estandarte en la mano:",
                "usarlo como estandarte de la facción."), (p, c) -> {
            ItemStack banner = Faction.cleanBanner(p.getMainHandItem());
            if (banner == null) {
                p.sendSystemMessage(Component.literal("Sostén un estandarte en la mano.").withStyle(ChatFormatting.RED));
            } else {
                edit(p, factionId, x -> x.setBanner(banner));
                p.sendSystemMessage(Component.literal("Estandarte actualizado."));
            }
            open(p, factionId);
        });

        menu.button(10, MenuItems.icon(Items.NAME_TAG, "Nombre", ChatFormatting.YELLOW,
                name, "", "Clic: cambiar"), (p, c) -> MenuItems.promptCommand(p,
                "Escribe el nombre nuevo (3 a 16 letras, números o _):", "/faction admin rename " + name + " "));

        List<String> desc = new ArrayList<>(f.getDescription().isEmpty()
                ? List.of("Sin descripción.") : MenuItems.wrap(f.getDescription(), 36));
        desc.add("");
        desc.add("Clic: cambiar");
        menu.button(12, MenuItems.icon(Items.WRITABLE_BOOK, "Descripción", ChatFormatting.YELLOW, desc),
                (p, c) -> MenuItems.promptCommand(p, "Escribe la descripción de la facción:",
                        "/faction admin describe " + name + " "));

        Faction.Location loc = f.getLocation();
        menu.button(14, MenuItems.icon(Items.COMPASS, "Ubicación", ChatFormatting.AQUA,
                loc == null ? "Sin ubicación." : loc.dimensionName(),
                loc == null ? "" : loc.coords(),
                "",
                "Clic: fijarla donde estás",
                "Shift + clic: quitarla"), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                edit(p, factionId, x -> x.setLocation(null));
            } else {
                Faction.Location here = FactionCommands.locationOf(p);
                edit(p, factionId, x -> x.setLocation(here));
            }
            open(p, factionId);
        });
        menu.button(16, MenuItems.icon(Items.ENDER_PEARL, "Ir a la ubicación", ChatFormatting.AQUA,
                loc == null ? "La facción no tiene ubicación." : "Clic: teletransportarte"), (p, c) -> {
            Faction current = FactionsData.get(p.getServer()).get(factionId);
            if (current != null && current.getLocation() != null) {
                teleport(p, current.getLocation());
            }
        });

        // Integrantes: Shift + clic para expulsar.
        int slot = 18;
        for (UUID member : f.getMembers()) {
            if (slot > 44) {
                break;
            }
            boolean owner = f.isOwner(member);
            menu.button(slot++, MenuItems.head(player.getServer(), member,
                    owner ? ChatFormatting.GOLD : ChatFormatting.WHITE,
                    owner ? "Dueño (no se puede expulsar)" : "Miembro",
                    owner ? "" : "Shift + clic: expulsar"), (p, click) -> {
                if (click != ClickType.QUICK_MOVE || owner) {
                    return;
                }
                FactionsData d = FactionsData.get(p.getServer());
                if (d.kick(factionId, member)) {
                    String who = MenuItems.playerName(p.getServer(), member);
                    p.sendSystemMessage(Component.literal(who + " fue expulsado de " + name + "."));
                    ServerPlayer kicked = p.getServer().getPlayerList().getPlayer(member);
                    if (kicked != null) {
                        kicked.sendSystemMessage(Component.literal("Un administrador te expulsó de la facción " + name + "."));
                    }
                }
                open(p, factionId);
            });
        }

        menu.link(49, MenuItems.icon(Items.SPYGLASS, "Ver como jugador", ChatFormatting.WHITE,
                "Abre la ficha pública de la facción."), p -> FactionMenu.openDetail(p, factionId));
        menu.button(53, MenuItems.icon(Items.TNT, "Disolver facción", ChatFormatting.RED,
                "Shift + clic para confirmar."), (p, click) -> {
            if (click != ClickType.QUICK_MOVE) {
                p.sendSystemMessage(Component.literal("Mantén Shift y haz clic para disolverla."));
                return;
            }
            Faction removed = FactionsData.get(p.getServer()).disbandById(factionId);
            if (removed != null) {
                FactionCommands.notifyMembers(p.getServer(), removed,
                        "Un administrador disolvió la facción " + removed.getName() + ".", p.getUUID());
                p.sendSystemMessage(Component.literal("Facción " + removed.getName() + " disuelta."));
            }
            openList(p);
        });
        menu.back(45, AdminFactionMenu::openList);
        menu.open(player);
    }

    private static void edit(ServerPlayer player, long factionId, java.util.function.Consumer<Faction> change) {
        FactionsData data = FactionsData.get(player.getServer());
        Faction f = data.get(factionId);
        if (f != null) {
            change.accept(f);
            data.setDirty();
        }
    }

    private static void teleport(ServerPlayer player, Faction.Location loc) {
        ResourceKey<net.minecraft.world.level.Level> key =
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(loc.dimension()));
        ServerLevel level = player.getServer().getLevel(key);
        if (level == null) {
            player.sendSystemMessage(Component.literal("Esa dimensión no existe.").withStyle(ChatFormatting.RED));
            return;
        }
        player.closeContainer();
        player.teleportTo(level, loc.pos().getX() + 0.5, loc.pos().getY(), loc.pos().getZ() + 0.5,
                player.getYRot(), player.getXRot());
    }
}
