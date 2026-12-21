package com.hat.apbasesmod.events;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hat.apbasesmod.faction.Faction;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;

/**
 * Un evento del servidor: nombre, título, descripción, fecha, duración, estado, premios e inscritos.
 * (Se llama ServerEvent y no GameEvent porque GameEvent ya existe en Minecraft.)
 *
 * La fecha es solo informativa (para el calendario): el evento se inicia y se detiene a mano.
 */
public class ServerEvent {
    private static final int MAX_PRIZE_LINES = 6;
    public static final int DEFAULT_DURATION = 60;
    public static final int DAY_MINUTES = 24 * 60;
    private static final int MAX_DURATION = 365 * DAY_MINUTES;

    private final String name;              // id interno: sin espacios, se usa en los comandos
    private String title = "";              // título visible; vacío = se muestra el nombre
    private String description = "";
    private boolean active = false;
    private long start = 0;                 // fecha y hora de inicio (milisegundos), 0 = sin fecha
    private int durationMinutes = DEFAULT_DURATION;
    private final List<EventPrize> prizes = new ArrayList<>();
    private ItemStack icon = ItemStack.EMPTY; // vacío = se usa el ícono por defecto del menú
    private final Set<UUID> participants = new LinkedHashSet<>(); // inscritos, en orden de inscripción
    private final Set<UUID> awarded = new HashSet<>(); // jugadores que ya recibieron los premios

    public ServerEvent(String name) {
        this.name = name;
    }

    public String getName() { return name; }
    public String getTitle() { return title.isEmpty() ? name : title; }
    public String getRawTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    // --- Fecha y duración ---
    public boolean hasDate() { return start > 0; }
    public long getStart() { return start; }
    public void setStart(long start) { this.start = Math.max(0, start); }
    public void clearDate() { this.start = 0; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int minutes) { this.durationMinutes = Math.max(5, Math.min(minutes, MAX_DURATION)); }

    /**
     * Suma o resta un día. Desde menos de un día, sumar lo deja en 1 día justo (y no en "1 día 1 h");
     * restar cuando queda un día o menos lo devuelve a la duración por defecto.
     */
    public void addDurationDays(int days) {
        if (days > 0 && durationMinutes < DAY_MINUTES) {
            setDurationMinutes(days * DAY_MINUTES);
        } else if (days < 0 && durationMinutes + days * DAY_MINUTES <= 0) {
            setDurationMinutes(DEFAULT_DURATION);
        } else {
            setDurationMinutes(durationMinutes + days * DAY_MINUTES);
        }
    }

    public long getEnd() { return start + durationMinutes * 60_000L; }

    /** Terminó según su fecha (los eventos sin fecha nunca "terminan" solos). */
    public boolean hasEnded(long now) { return hasDate() && now >= getEnd(); }

    /** Los jugadores comunes ven los eventos activos y los que tienen fecha (los del calendario). */
    public boolean isPublic() { return active || hasDate(); }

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

    // --- Inscripciones ---
    public boolean isParticipant(UUID player) { return participants.contains(player); }
    public boolean join(UUID player) { return participants.add(player); }
    public boolean leave(UUID player) { return participants.remove(player); }
    public Set<UUID> getParticipants() { return Collections.unmodifiableSet(participants); }
    public void clearParticipants() { participants.clear(); }

    // --- Premio de un solo uso: cada jugador puede recibirlo una sola vez ---
    public boolean wasAwardedTo(UUID player) { return awarded.contains(player); }
    public void markAwarded(UUID player) { awarded.add(player); }
    public Set<UUID> getAwarded() { return Collections.unmodifiableSet(awarded); }
    public void clearAwarded() { awarded.clear(); }

    /** Líneas con los premios, para el menú y el comando /event info. */
    public List<String> prizeLines() {
        List<String> lines = new ArrayList<>();
        if (prizes.isEmpty()) {
            lines.add("Sin premios.");
            return lines;
        }
        for (int i = 0; i < prizes.size() && i < MAX_PRIZE_LINES; i++) {
            lines.add("- " + prizes.get(i).describe());
        }
        if (prizes.size() > MAX_PRIZE_LINES) {
            lines.add("...y " + (prizes.size() - MAX_PRIZE_LINES) + " más");
        }
        return lines;
    }

    /** Líneas de texto con los datos del evento: las usa el comando /event info. */
    public List<String> infoLines() {
        List<String> lines = new ArrayList<>();
        lines.add(description.isEmpty() ? "Sin descripción." : description);
        lines.add("Estado: " + (active ? "Activo" : "Inactivo"));
        lines.add("Fecha: " + (hasDate() ? EventTimes.formatDateTime(start) : "sin fecha"));
        lines.add("Duración: " + EventTimes.formatDuration(durationMinutes));
        lines.add("Inscritos: " + participants.size());
        lines.add("Premios:");
        lines.addAll(prizeLines());
        if (!awarded.isEmpty()) {
            lines.add("Premios entregados a: " + awarded.size() + " jugador(es)");
        }
        return lines;
    }
}
