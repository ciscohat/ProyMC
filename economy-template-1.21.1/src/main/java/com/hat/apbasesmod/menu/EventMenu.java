package com.hat.apbasesmod.menu;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import com.hat.apbasesmod.events.EventCommands;
import com.hat.apbasesmod.events.EventTimes;
import com.hat.apbasesmod.events.EventsData;
import com.hat.apbasesmod.events.ServerEvent;
import com.hat.apbasesmod.menu.admin.AdminEventMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Menús de eventos para los jugadores:
 *  - Calendario del mes: cada día es un ícono con su número; los días con eventos se resaltan.
 *  - Lista de eventos (de un día, o los que no tienen fecha).
 *  - Ficha de un evento: descripción, premios, fecha, duración, inscritos y el botón para inscribirse.
 */
public final class EventMenu {
    private EventMenu() {}

    public static void open(ServerPlayer player) {
        openMonth(player, EventTimes.thisMonth());
    }

    /** Eventos que este jugador puede ver: los operadores ven todos. */
    private static List<ServerEvent> visibleEvents(ServerPlayer player) {
        boolean op = player.hasPermissions(2);
        List<ServerEvent> list = new ArrayList<>();
        for (ServerEvent e : EventsData.get(player.getServer()).all()) {
            if (op || e.isPublic()) {
                list.add(e);
            }
        }
        return list;
    }

    // --- Calendario ---

    /**
     * Cofre de 6 filas: la primera tiene el manual y las flechas; las otras 5 son las semanas, con las
     * columnas 1 a 7 de lunes a domingo. Las columnas 0 y 8 tienen los botones.
     * Si el mes ocupa 6 semanas, los últimos días (uno o dos) van en los huecos de la primera semana,
     * en su misma columna, como en los calendarios de papel.
     */
    public static void openMonth(ServerPlayer player, YearMonth month) {
        Consumer<ServerPlayer> reopen = p -> openMonth(p, month);
        ModMenu.Builder menu = ModMenu.builder(6, "Eventos · " + EventTimes.monthTitle(month), reopen);

        // Eventos de este mes agrupados por día, ordenados por hora.
        Map<Integer, List<ServerEvent>> byDay = new TreeMap<>();
        List<String> undated = new ArrayList<>();
        for (ServerEvent e : visibleEvents(player)) {
            if (!e.hasDate()) {
                undated.add(e.getName());
                continue;
            }
            // Un evento largo aparece en todos los días que dura (también si empezó el mes anterior).
            // El -1 evita contar un día de más cuando termina justo a medianoche.
            LocalDate first = EventTimes.toLocal(e.getStart()).toLocalDate();
            LocalDate last = EventTimes.toLocal(e.getEnd() - 1).toLocalDate();
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                if (!date.isBefore(first) && !date.isAfter(last)) {
                    byDay.computeIfAbsent(day, d -> new ArrayList<>()).add(e);
                }
            }
        }
        byDay.values().forEach(list -> list.sort(Comparator.comparingLong(ServerEvent::getStart)));

        LocalDate today = EventTimes.today();
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1; // lunes = 0
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            int cell = offset + day - 1;
            int slot = (1 + cell / 7 % 5) * 9 + (cell % 7) + 1;
            LocalDate date = month.atDay(day);
            boolean isToday = date.equals(today);
            String title = EventTimes.dayTitle(date) + (isToday ? " (hoy)" : "");
            List<ServerEvent> events = byDay.get(day);

            if (events == null) {
                ItemStack pane = new ItemStack(isToday ? Items.LIGHT_BLUE_STAINED_GLASS_PANE
                        : Items.WHITE_STAINED_GLASS_PANE, day); // la cantidad muestra el número del día
                menu.item(slot, MenuItems.icon(pane, title, ChatFormatting.WHITE, "Sin eventos."));
                continue;
            }

            List<String> lore = new ArrayList<>();
            boolean anyActive = false;
            for (ServerEvent e : events) {
                boolean startsToday = EventTimes.toLocal(e.getStart()).toLocalDate().equals(date);
                lore.add("• " + (startsToday ? EventTimes.formatTime(e.getStart()) : "Continúa:") + "  " + e.getTitle()
                        + (e.isActive() ? " (en curso)" : ""));
                anyActive |= e.isActive();
            }
            lore.add("");
            lore.add(events.size() == 1 ? "Clic: ver el evento" : "Clic: ver los eventos del día");

            ItemStack book = MenuItems.icon(new ItemStack(Items.BOOK, day), title,
                    anyActive ? ChatFormatting.GREEN : ChatFormatting.AQUA, lore);
            if (anyActive || isToday) {
                MenuItems.glint(book);
            }
            List<String> names = events.stream().map(ServerEvent::getName).toList();
            menu.link(slot, book, p -> {
                if (names.size() == 1) {
                    openDetail(p, names.get(0), reopen);
                } else {
                    openList(p, EventTimes.dayTitle(date), names, reopen);
                }
            });
        }

        // Botones laterales.
        YearMonth prev = month.minusMonths(1);
        YearMonth next = month.plusMonths(1);
        menu.link(0, MenuItems.icon(Items.ARROW, "« " + EventTimes.monthTitle(prev), ChatFormatting.WHITE,
                "Mes anterior"), p -> openMonth(p, prev));
        menu.link(8, MenuItems.icon(Items.ARROW, EventTimes.monthTitle(next) + " »", ChatFormatting.WHITE,
                "Mes siguiente"), p -> openMonth(p, next));
        if (!month.equals(EventTimes.thisMonth())) {
            menu.link(9, MenuItems.icon(Items.CLOCK, "Ir a hoy", ChatFormatting.AQUA,
                    EventTimes.dayTitle(today)), EventMenu::open);
        }
        menu.item(4, Manual.CALENDAR.item(player));
        if (!undated.isEmpty()) {
            menu.link(53, MenuItems.icon(Items.WRITABLE_BOOK, "Eventos sin fecha", ChatFormatting.AQUA,
                    undated.size() + " evento(s)", "", "Clic: verlos"),
                    p -> openList(p, "Eventos sin fecha", undated, reopen));
        }
        menu.back(45, InfoMenu::open);
        menu.open(player);
    }

    // --- Lista de eventos ---

    public static void openList(ServerPlayer player, String title, List<String> eventNames,
                                Consumer<ServerPlayer> back) {
        Consumer<ServerPlayer> reopen = p -> openList(p, title, eventNames, back);
        ModMenu.Builder menu = ModMenu.builder(6, title, reopen);
        menu.item(4, Manual.EVENT_LIST.item(player));
        EventsData data = EventsData.get(player.getServer());

        int slot = 9;
        for (String name : eventNames) {
            ServerEvent e = data.find(name);
            if (e == null || slot > 44) {
                continue;
            }
            List<String> lore = new ArrayList<>();
            lore.add(e.hasDate() ? EventTimes.formatDateTime(e.getStart()) : "Sin fecha");
            lore.add(e.isActive() ? "En curso" : "No iniciado");
            lore.add("Inscritos: " + e.getParticipants().size());
            lore.add("");
            lore.add("Clic: ver el evento");
            menu.link(slot++, MenuItems.icon(iconOf(e), e.getTitle(),
                    e.isActive() ? ChatFormatting.GREEN : ChatFormatting.AQUA, lore),
                    p -> openDetail(p, name, reopen));
        }
        menu.back(45, back);
        menu.open(player);
    }

    // --- Ficha de un evento ---

    public static void openDetail(ServerPlayer player, String eventName, Consumer<ServerPlayer> back) {
        ServerEvent e = EventsData.get(player.getServer()).find(eventName);
        if (e == null) {
            back.accept(player);
            return;
        }
        Consumer<ServerPlayer> reopen = p -> openDetail(p, eventName, back);
        ModMenu.Builder menu = ModMenu.builder(4, e.getTitle(), reopen);
        menu.item(8, Manual.EVENT_DETAIL.item(player));
        long now = System.currentTimeMillis();

        String state = e.isActive() ? "En curso" : e.hasEnded(now) ? "Terminado" : "No iniciado";
        menu.item(4, MenuItems.icon(iconOf(e), e.getTitle(),
                e.isActive() ? ChatFormatting.GREEN : ChatFormatting.AQUA, "Estado: " + state));

        List<String> description = e.getDescription().isEmpty()
                ? List.of("Sin descripción.")
                : MenuItems.wrap(e.getDescription(), 36);
        menu.item(19, MenuItems.icon(Items.WRITABLE_BOOK, "Descripción", ChatFormatting.YELLOW, description));

        menu.item(21, MenuItems.icon(Items.CHEST, "Premio", ChatFormatting.GOLD, e.prizeLines()));

        menu.item(23, MenuItems.icon(Items.CLOCK, "Fecha y duración", ChatFormatting.AQUA,
                "Inicio: " + (e.hasDate() ? EventTimes.formatDateTime(e.getStart()) : "sin fecha"),
                "Duración: " + EventTimes.formatDuration(e.getDurationMinutes()),
                e.hasDate() ? "Fin: " + EventTimes.formatDateTime(e.getEnd()) : ""));

        List<String> people = new ArrayList<>();
        if (e.getParticipants().isEmpty()) {
            people.add("Todavía nadie se inscribió.");
        } else {
            people.addAll(MenuItems.playerLines(player.getServer(), e.getParticipants(), 12, "- "));
        }
        menu.item(25, MenuItems.icon(Items.PLAYER_HEAD, "Participantes (" + e.getParticipants().size() + ")",
                ChatFormatting.WHITE, people));

        boolean joined = e.isParticipant(player.getUUID());
        if (joined) {
            menu.button(31, MenuItems.icon(Items.RED_DYE, "Desinscribirse", ChatFormatting.RED,
                    "Estás inscrito en este evento.", "", "Clic: anular tu inscripción"), (p, click) -> {
                EventCommands.leave(p, eventName);
                reopen.accept(p);
            });
        } else {
            menu.button(31, MenuItems.icon(Items.LIME_DYE, "Inscribirse", ChatFormatting.GREEN,
                    "No estás inscrito.", "", "Clic: inscribirte en este evento"), (p, click) -> {
                EventCommands.join(p, eventName);
                reopen.accept(p);
            });
        }

        if (player.hasPermissions(2)) {
            menu.link(35, MenuItems.icon(Items.COMMAND_BLOCK, "Administrar evento", ChatFormatting.RED,
                    "Solo operadores."), p -> AdminEventMenu.open(p, eventName));
        }
        menu.back(27, back);
        menu.open(player);
    }

    /** Ícono del evento: el que eligió un operador o uno por defecto según el estado. */
    public static ItemStack iconOf(ServerEvent e) {
        if (e.hasIcon()) {
            return e.getIcon();
        }
        return new ItemStack(e.isActive() ? Items.FIREWORK_ROCKET : Items.PAPER);
    }
}
