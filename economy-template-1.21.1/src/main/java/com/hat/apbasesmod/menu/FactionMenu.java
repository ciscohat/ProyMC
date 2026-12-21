package com.hat.apbasesmod.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hat.apbasesmod.faction.Faction;
import com.hat.apbasesmod.faction.FactionCommands;
import com.hat.apbasesmod.faction.FactionsData;
import com.hat.apbasesmod.menu.admin.AdminFactionMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/**
 * Menús de facciones para los jugadores:
 *  - Lista de todas las facciones (al pasar el mouse: nombre e integrantes).
 *  - Ficha de una facción: nombre, integrantes, ubicación y descripción.
 *    Si eres el dueño, desde la ficha también la administras.
 */
public final class FactionMenu {
    private FactionMenu() {}

    private static final int BODY_START = 9;
    private static final int BODY_END = 44; // inclusive

    public static void open(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        FactionsData data = FactionsData.get(server);
        Faction mine = data.getFactionOf(player.getUUID());

        ModMenu.Builder menu = ModMenu.builder(6, "Facciones", FactionMenu::open);

        menu.item(4, Manual.FACTIONS.item(player));

        List<Faction> all = data.sorted();
        if (all.isEmpty()) {
            menu.item(22, MenuItems.icon(Items.BARRIER, "Todavía no hay facciones", ChatFormatting.GRAY,
                    "Crea la primera con /faction create <nombre>"));
        }
        int slot = BODY_START;
        for (Faction f : all) {
            if (slot > BODY_END) {
                break;
            }
            List<String> lore = new ArrayList<>();
            lore.add("Integrantes (" + f.getMembers().size() + "):");
            for (String line : MenuItems.playerLines(server, f.getMembers(), 8, "- ")) {
                lore.add(line);
            }
            lore.add("");
            lore.add("Clic: ver detalles");
            long id = f.getId();
            menu.link(slot++, MenuItems.icon(f.getBanner(), f.getName(),
                    f == mine ? ChatFormatting.GOLD : ChatFormatting.GREEN, lore), p -> openDetail(p, id));
        }

        // Fila de abajo: tu facción, o cómo conseguir una.
        if (mine != null) {
            long id = mine.getId();
            menu.link(49, MenuItems.glint(MenuItems.icon(mine.getBanner(), "Mi facción: " + mine.getName(),
                    ChatFormatting.GOLD, "Clic: ver y administrar")), p -> openDetail(p, id));
        } else if (data.hasInvite(player.getUUID())) {
            menu.button(49, MenuItems.icon(Items.WRITABLE_BOOK, "Tienes una invitación", ChatFormatting.YELLOW,
                    "Clic: aceptarla y unirte"), (p, click) -> {
                FactionCommands.accept(p);
                open(p);
            });
        } else {
            menu.button(49, MenuItems.icon(Items.WHITE_BANNER, "Crear una facción", ChatFormatting.YELLOW,
                    "Sostén un estandarte en la mano (será",
                    "el de tu facción) y haz clic aquí.",
                    "",
                    "Para unirte a otra, pídele al dueño",
                    "que te invite."), (p, click) -> MenuItems.promptCommand(p,
                    "Escribe el nombre de tu facción (3 a 16 letras, números o _):", "/faction create "));
        }
        menu.back(45, InfoMenu::open);
        menu.open(player);
    }

    /** Ficha de una facción. Si el jugador es el dueño o miembro, también tiene los botones de gestión. */
    public static void openDetail(ServerPlayer player, long factionId) {
        MinecraftServer server = player.getServer();
        FactionsData data = FactionsData.get(server);
        Faction f = data.get(factionId);
        if (f == null) {
            open(player);
            return;
        }
        UUID me = player.getUUID();
        boolean isOwner = f.isOwner(me);
        boolean isMember = f.getMembers().contains(me);

        ModMenu.Builder menu = ModMenu.builder(6, "Facción " + f.getName(), p -> openDetail(p, factionId));
        menu.item(8, Manual.FACTION_DETAIL.item(player));

        menu.item(4, MenuItems.icon(f.getBanner(), f.getName(), ChatFormatting.GOLD,
                "Dueño: " + MenuItems.playerName(server, f.getOwner()),
                "Integrantes: " + f.getMembers().size()));

        List<String> description = f.getDescription().isEmpty()
                ? List.of("Sin descripción.")
                : MenuItems.wrap(f.getDescription(), 36);
        menu.item(11, MenuItems.icon(Items.BOOK, "Descripción", ChatFormatting.YELLOW, description));

        Faction.Location loc = f.getLocation();
        menu.item(15, MenuItems.icon(Items.COMPASS, "Ubicación", ChatFormatting.AQUA,
                loc == null ? List.of("Sin ubicación.") : List.of(loc.dimensionName(), loc.coords())));

        // Integrantes: el dueño primero (la lista guarda el orden de ingreso y el dueño es el primero).
        int slot = 18;
        for (UUID member : f.getMembers()) {
            if (slot > 44) {
                break;
            }
            boolean owner = f.isOwner(member);
            menu.item(slot++, MenuItems.head(server, member, owner ? ChatFormatting.GOLD : ChatFormatting.WHITE,
                    owner ? "Dueño" : "Miembro"));
        }

        // Gestión (fila de abajo).
        if (isOwner) {
            menu.button(46, MenuItems.icon(Items.LODESTONE, "Fijar ubicación aquí", ChatFormatting.YELLOW,
                    "Guarda tu posición actual como",
                    "la ubicación de la facción."), (p, click) -> {
                FactionCommands.setLocationHere(p);
                openDetail(p, factionId);
            });
            menu.button(47, MenuItems.icon(Items.WRITABLE_BOOK, "Cambiar descripción", ChatFormatting.YELLOW,
                    "Máximo " + Faction.MAX_DESCRIPTION + " caracteres."), (p, click) -> MenuItems.promptCommand(p,
                    "Escribe la descripción de tu facción:", "/faction describe "));
            menu.button(48, MenuItems.icon(Items.LOOM, "Cambiar estandarte", ChatFormatting.YELLOW,
                    "Sostén un estandarte en la mano",
                    "y haz clic aquí."), (p, click) -> {
                FactionCommands.changeBanner(p);
                openDetail(p, factionId);
            });
            menu.button(50, MenuItems.icon(Items.PAPER, "Invitar a un jugador", ChatFormatting.YELLOW,
                    "La invitación no vence."), (p, click) -> MenuItems.promptCommand(p,
                    "Escribe el nombre del jugador a invitar:", "/faction invite "));
            menu.button(53, MenuItems.icon(Items.TNT, "Disolver facción", ChatFormatting.RED,
                    "Shift + clic para confirmar.",
                    "Se borra para todos los miembros."), (p, click) -> {
                if (click != ClickType.QUICK_MOVE) {
                    p.sendSystemMessage(Component.literal("Para disolver la facción mantén Shift y haz clic."));
                    return;
                }
                FactionCommands.disband(p);
                open(p);
            });
        } else if (isMember) {
            menu.button(53, MenuItems.icon(Items.OAK_DOOR, "Salir de la facción", ChatFormatting.RED,
                    "Clic para salir."), (p, click) -> {
                FactionCommands.leave(p);
                open(p);
            });
        }

        if (player.hasPermissions(2)) {
            menu.link(52, MenuItems.icon(Items.COMMAND_BLOCK, "Administrar facción", ChatFormatting.RED,
                    "Solo operadores."), p -> AdminFactionMenu.open(p, factionId));
        }
        menu.back(45, FactionMenu::open);
        menu.open(player);
    }
}
