package com.hat.apbasesmod.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

/** Utilidades compartidas por todos los menús: crear ítems con nombre/descripción y rellenar el fondo. */
public final class MenuItems {
    private MenuItems() {}

    /** Ícono a partir de un ítem de Minecraft. */
    public static ItemStack icon(Item item, String name, ChatFormatting color, String... loreLines) {
        return icon(new ItemStack(item), name, color, List.of(loreLines));
    }

    public static ItemStack icon(Item item, String name, ChatFormatting color, List<String> loreLines) {
        return icon(new ItemStack(item), name, color, loreLines);
    }

    /** Ícono a partir de un ítem ya armado (por ejemplo, un estandarte con diseños). Trabaja sobre una copia. */
    public static ItemStack icon(ItemStack base, String name, ChatFormatting color, String... loreLines) {
        return icon(base, name, color, List.of(loreLines));
    }

    public static ItemStack icon(ItemStack base, String name, ChatFormatting color, List<String> loreLines) {
        ItemStack stack = base.copy();
        stack.set(DataComponents.CUSTOM_NAME, plain(name, color));
        if (!loreLines.isEmpty()) {
            List<Component> lines = new ArrayList<>();
            for (String line : loreLines) {
                lines.add(plain(line, ChatFormatting.GRAY));
            }
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
        // Oculta "+7 de daño", efectos de pociones, etc.: en un menú solo molestan.
        stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        return stack;
    }

    /** Agrega el brillo de encantamiento a un ícono (para resaltarlo). */
    public static ItemStack glint(ItemStack stack) {
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    /** Cabeza con la cara del jugador (el cliente baja la skin solo). */
    public static ItemStack head(MinecraftServer server, UUID player, ChatFormatting color, String... loreLines) {
        String name = playerName(server, player);
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile(player, name)));
        return icon(stack, name, color, loreLines);
    }

    public static ItemStack back() {
        return icon(Items.ARROW, "Volver", ChatFormatting.WHITE, "Regresar al menú anterior");
    }

    // Minecraft pone en cursiva los nombres personalizados; se desactiva a mano.
    public static Component plain(String text, ChatFormatting color) {
        return Component.literal(text).setStyle(Style.EMPTY.withItalic(false).withColor(color));
    }

    /** Rellena todo el contenedor con paneles de vidrio gris sin nombre. */
    public static void fill(SimpleContainer container) {
        ItemStack filler = icon(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
        for (int i = 0; i < container.getContainerSize(); i++) {
            container.setItem(i, filler.copy());
        }
    }

    /** Nombre de un jugador aunque esté desconectado (si el servidor lo conoce). */
    public static String playerName(MinecraftServer server, UUID uuid) {
        ServerPlayer online = server.getPlayerList().getPlayer(uuid);
        if (online != null) {
            return online.getName().getString();
        }
        var cache = server.getProfileCache();
        if (cache != null) {
            return cache.get(uuid).map(GameProfile::getName).orElse(uuid.toString().substring(0, 8));
        }
        return uuid.toString().substring(0, 8);
    }

    /** Lista de nombres de jugadores para una descripción, con "...y N más" si son muchos. */
    public static List<String> playerLines(MinecraftServer server, Iterable<UUID> players, int max, String prefix) {
        List<String> lines = new ArrayList<>();
        int count = 0;
        int extra = 0;
        for (UUID uuid : players) {
            if (count < max) {
                lines.add(prefix + playerName(server, uuid));
                count++;
            } else {
                extra++;
            }
        }
        if (extra > 0) {
            lines.add("...y " + extra + " más");
        }
        return lines;
    }

    /** Corta un texto largo en renglones de como mucho `width` caracteres, sin partir palabras. */
    public static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * Un cofre no puede pedir texto. En su lugar se cierra el menú y se manda al chat un mensaje
     * en el que se puede hacer clic: escribe el comando en la barra del chat para que el jugador lo complete.
     */
    public static void promptCommand(ServerPlayer player, String explanation, String command) {
        player.closeContainer();
        player.sendSystemMessage(Component.literal(explanation + " ").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal("[Clic aquí]").withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Escribe en el chat: " + command))))));
    }
}
