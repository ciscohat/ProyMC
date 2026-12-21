package com.hat.apbasesmod.events;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hat.apbasesmod.faction.Faction;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;

/**
 * Un evento del servidor: nombre, descripción, estado y premios.
 * (Se llama ServerEvent y no GameEvent porque GameEvent ya existe en Minecraft.)
 *
 * Esto es solo el esqueleto: acá se podrían agregar después fecha de fin,
 * condición de victoria, participantes, etc.
 */
public class ServerEvent {
    private static final int MAX_PRIZE_LINES = 6;

    private final String name;
    private String description = "";
    private boolean active = false;
    private final List<EventPrize> prizes = new ArrayList<>();
    private ItemStack icon = ItemStack.EMPTY; // vacío = se usa el ícono por defecto del menú

    public ServerEvent(String name) {
        this.name = name;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    // --- Ícono del evento ---
    public boolean hasIcon() { return !icon.isEmpty(); }
    public ItemStack getIcon() { return icon.copy(); }
    public void setIcon(ItemStack icon) { this.icon = icon.copy(); }
    public void clearIcon() { this.icon = ItemStack.EMPTY; }

    /**
     * Toma un ítem de la mano y devuelve uno "limpio" para usar de ícono (cantidad 1, sin nombre ni datos extra).
     * Si es un estandarte, conserva sus diseños: reutiliza Faction.cleanBanner, el mismo código de las facciones.
     * Devuelve ItemStack.EMPTY si la mano está vacía.
     */
    public static ItemStack cleanIcon(ItemStack held) {
        if (held.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (held.getItem() instanceof BannerItem) {
            return Faction.cleanBanner(held);
        }
        return new ItemStack(held.getItem());
    }

    public List<EventPrize> getPrizes() { return Collections.unmodifiableList(prizes); }
    public void addPrize(EventPrize prize) { prizes.add(prize); }
    public void clearPrizes() { prizes.clear(); }

    /** Líneas de texto con los datos del evento: las usan el comando /event info y el menú. */
    public List<String> infoLines() {
        List<String> lines = new ArrayList<>();
        lines.add(description.isEmpty() ? "Sin descripción." : description);
        lines.add("Estado: " + (active ? "Activo" : "Inactivo"));
        if (prizes.isEmpty()) {
            lines.add("Premios: ninguno");
        } else {
            lines.add("Premios:");
            for (int i = 0; i < prizes.size() && i < MAX_PRIZE_LINES; i++) {
                lines.add("- " + prizes.get(i).describe());
            }
            if (prizes.size() > MAX_PRIZE_LINES) {
                lines.add("...y " + (prizes.size() - MAX_PRIZE_LINES) + " más");
            }
        }
        return lines;
    }
}
