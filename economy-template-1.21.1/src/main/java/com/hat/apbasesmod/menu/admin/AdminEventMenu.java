package com.hat.apbasesmod.menu.admin;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hat.apbasesmod.events.EventCommands;
import com.hat.apbasesmod.events.EventPrize;
import com.hat.apbasesmod.events.EventTimes;
import com.hat.apbasesmod.events.EventsData;
import com.hat.apbasesmod.events.ServerEvent;
import com.hat.apbasesmod.menu.EventMenu;
import com.hat.apbasesmod.menu.Manual;
import com.hat.apbasesmod.menu.MenuItems;
import com.hat.apbasesmod.menu.ModMenu;
import com.hat.apbasesmod.menu.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/** Administración de eventos: lista de todos los eventos y editor de cada uno. */
public final class AdminEventMenu {
    private AdminEventMenu() {}

    public static void openList(ServerPlayer player) {
        ModMenu.Builder menu = ModMenu.builder(6, "Admin · Eventos", AdminEventMenu::openList).opOnly();
        menu.item(53, Manual.ADMIN_EVENT_LIST.item(player));

        int slot = 0;
        for (ServerEvent e : EventsData.get(player.getServer()).all()) {
            if (slot > 44) {
                break;
            }
            String name = e.getName();
            menu.link(slot++, MenuItems.icon(EventMenu.iconOf(e), e.getTitle(),
                    e.isActive() ? ChatFormatting.GREEN : ChatFormatting.GRAY,
                    "Id: " + name,
                    e.isActive() ? "Activo" : "Inactivo",
                    e.hasDate() ? EventTimes.formatDateTime(e.getStart()) : "Sin fecha",
                    "Inscritos: " + e.getParticipants().size(),
                    "",
                    "Clic: editar"), p -> open(p, name));
        }

        menu.button(49, MenuItems.icon(Items.EMERALD, "Crear evento", ChatFormatting.GREEN,
                "Se pide un id sin espacios (3 a 24",
                "letras, números o _). El título",
                "visible se cambia después."), (p, c) -> MenuItems.promptCommand(p,
                "Escribe el id del evento nuevo:", "/event create "));
        menu.back(45, AdminMenu::open);
        menu.open(player);
    }

    public static void open(ServerPlayer player, String eventName) {
        EventsData data = EventsData.get(player.getServer());
        ServerEvent e = data.find(eventName);
        if (e == null) {
            openList(player);
            return;
        }
        String name = e.getName();
        ModMenu.Builder menu = ModMenu.builder(6, "Admin · " + e.getTitle(), p -> open(p, name)).opOnly();
        menu.item(8, Manual.ADMIN_EVENT.item(player));

        // Fila 1: ícono.
        menu.button(4, MenuItems.icon(EventMenu.iconOf(e), e.getTitle(), ChatFormatting.AQUA,
                "Id: " + name,
                "",
                "Shift + clic con un ítem en la mano:",
                "usarlo como ícono.",
                "Clic sin nada en la mano: ícono por defecto."), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                EventCommands.setIconFromHand(p, name);
            } else if (p.getMainHandItem().isEmpty()) {
                edit(p, name, ev -> ev.clearIcon());
            }
            open(p, name);
        });

        // Fila 2: textos, premios y estado.
        menu.button(10, MenuItems.icon(Items.NAME_TAG, "Título", ChatFormatting.YELLOW,
                e.getTitle(), "", "Clic: cambiar"), (p, c) -> MenuItems.promptCommand(p,
                "Escribe el título del evento:", "/event title " + name + " "));

        List<String> desc = new ArrayList<>(e.getDescription().isEmpty()
                ? List.of("Sin descripción.") : MenuItems.wrap(e.getDescription(), 36));
        desc.add("");
        desc.add("Clic: cambiar");
        menu.button(11, MenuItems.icon(Items.WRITABLE_BOOK, "Descripción", ChatFormatting.YELLOW, desc),
                (p, c) -> MenuItems.promptCommand(p, "Escribe la descripción del evento:",
                        "/event describe " + name + " "));

        List<String> prizes = new ArrayList<>(e.prizeLines());
        prizes.add("");
        prizes.add("Clic: agregar el ítem de tu mano");
        prizes.add("Shift + clic: borrar todos");
        menu.button(13, MenuItems.icon(Items.CHEST, "Premios", ChatFormatting.GOLD, prizes), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                edit(p, name, ServerEvent::clearPrizes);
                p.sendSystemMessage(Component.literal("Premios borrados."));
            } else if (p.getMainHandItem().isEmpty()) {
                p.sendSystemMessage(Component.literal("Sostén en la mano el ítem que será el premio.")
                        .withStyle(ChatFormatting.RED));
            } else {
                EventPrize prize = EventPrize.ofItem(p.getMainHandItem());
                edit(p, name, ev -> ev.addPrize(prize));
                p.sendSystemMessage(Component.literal("Premio agregado: " + prize.describe() + "."));
            }
            open(p, name);
        });
        menu.button(14, MenuItems.icon(ModItems.GOLD_COIN.get(), "Premio en monedas", ChatFormatting.GOLD,
                "Se depositan en el banco del ganador.", "", "Clic: agregar"), (p, c) -> MenuItems.promptCommand(p,
                "Escribe cuántas monedas da el premio:", "/event prize coins " + name + " "));

        menu.button(16, e.isActive()
                ? MenuItems.icon(Items.REDSTONE_BLOCK, "Detener evento", ChatFormatting.RED,
                        "Ahora está en curso.", "", "Clic: detener")
                : MenuItems.icon(Items.EMERALD_BLOCK, "Iniciar evento", ChatFormatting.GREEN,
                        "Ahora no está en curso.", "", "Clic: iniciar y avisar a todos"), (p, c) -> {
            ServerEvent ev = EventsData.get(p.getServer()).find(name);
            if (ev == null) return;
            boolean start = !ev.isActive();
            edit(p, name, x -> x.setActive(start));
            if (start) {
                p.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                        "¡Comenzó el evento " + ev.getTitle() + "! Mira los detalles en /infomenu.")
                        .withStyle(ChatFormatting.GOLD), false);
            } else {
                p.sendSystemMessage(Component.literal("Evento " + ev.getTitle() + " detenido."));
            }
            open(p, name);
        });

        // Fila 3: fecha.
        menu.button(19, AdminMenu.minus("-1 día"), (p, c) -> shiftDate(p, name, -1, ChronoUnit.DAYS));
        menu.button(20, AdminMenu.plus("+1 día"), (p, c) -> shiftDate(p, name, 1, ChronoUnit.DAYS));
        menu.button(21, AdminMenu.minus("-1 hora"), (p, c) -> shiftDate(p, name, -1, ChronoUnit.HOURS));
        menu.button(22, MenuItems.icon(Items.CLOCK, "Fecha", ChatFormatting.AQUA,
                e.hasDate() ? EventTimes.formatDateTime(e.getStart()) : "Sin fecha",
                "",
                "Los botones de los costados la cambian.",
                "Shift + clic: quitar la fecha."), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                edit(p, name, ServerEvent::clearDate);
            }
            open(p, name);
        });
        menu.button(23, AdminMenu.plus("+1 hora"), (p, c) -> shiftDate(p, name, 1, ChronoUnit.HOURS));
        menu.button(24, AdminMenu.minus("-15 min"), (p, c) -> shiftDate(p, name, -15, ChronoUnit.MINUTES));
        menu.button(25, AdminMenu.plus("+15 min"), (p, c) -> shiftDate(p, name, 15, ChronoUnit.MINUTES));

        // Fila 4: duración.
        menu.button(28, AdminMenu.minus("-1 día"), (p, c) -> changeDurationDays(p, name, -1));
        menu.button(29, AdminMenu.minus("-30 min"), (p, c) -> changeDuration(p, name, -30));
        menu.button(30, AdminMenu.minus("-5 min"), (p, c) -> changeDuration(p, name, -5));
        menu.item(31, MenuItems.icon(Items.HOPPER, "Duración: " + EventTimes.formatDuration(e.getDurationMinutes()),
                ChatFormatting.AQUA, "Es informativa: el evento se inicia", "y se detiene a mano."));
        menu.button(32, AdminMenu.plus("+5 min"), (p, c) -> changeDuration(p, name, 5));
        menu.button(33, AdminMenu.plus("+30 min"), (p, c) -> changeDuration(p, name, 30));

        menu.button(34, AdminMenu.plus("+1 día"), (p, c) -> changeDurationDays(p, name, 1));

        // Fila 5: inscritos y premios.
        List<String> people = new ArrayList<>();
        people.addAll(e.getParticipants().isEmpty()
                ? List.of("Nadie inscrito.")
                : MenuItems.playerLines(player.getServer(), e.getParticipants(), 12, "- "));
        people.add("");
        people.add("Shift + clic: vaciar inscripciones");
        menu.button(38, MenuItems.icon(Items.PLAYER_HEAD, "Inscritos (" + e.getParticipants().size() + ")",
                ChatFormatting.WHITE, people), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                edit(p, name, ServerEvent::clearParticipants);
                p.sendSystemMessage(Component.literal("Inscripciones borradas."));
            }
            open(p, name);
        });
        menu.button(40, MenuItems.icon(Items.GOLD_INGOT, "Entregar premios a los inscritos", ChatFormatting.GOLD,
                "Solo a los que están conectados y",
                "todavía no los recibieron.",
                "Ya los recibieron: " + e.getAwarded().size()), (p, c) -> {
            awardParticipants(p, name);
            open(p, name);
        });
        menu.button(42, MenuItems.icon(Items.BARRIER, "Reiniciar entregas", ChatFormatting.RED,
                "Permite volver a entregar los premios",
                "a todos (por ejemplo, al repetir el evento).",
                "",
                "Shift + clic para confirmar."), (p, click) -> {
            if (click == ClickType.QUICK_MOVE) {
                edit(p, name, ServerEvent::clearAwarded);
                p.sendSystemMessage(Component.literal("Entregas reiniciadas."));
            }
            open(p, name);
        });

        // Fila 6.
        menu.link(49, MenuItems.icon(Items.SPYGLASS, "Ver como jugador", ChatFormatting.WHITE,
                "Abre la ficha pública del evento."), p -> EventMenu.openDetail(p, name, q -> open(q, name)));
        menu.button(53, MenuItems.icon(Items.TNT, "Borrar evento", ChatFormatting.RED,
                "Shift + clic para confirmar."), (p, click) -> {
            if (click != ClickType.QUICK_MOVE) {
                p.sendSystemMessage(Component.literal("Mantén Shift y haz clic para borrar."));
                return;
            }
            EventsData.get(p.getServer()).delete(name);
            p.sendSystemMessage(Component.literal("Evento " + name + " borrado."));
            openList(p);
        });
        menu.back(45, AdminEventMenu::openList);
        menu.open(player);
    }

    /** Modifica el evento y marca los datos para guardar. */
    private static void edit(ServerPlayer player, String name, java.util.function.Consumer<ServerEvent> change) {
        EventsData data = EventsData.get(player.getServer());
        ServerEvent e = data.find(name);
        if (e != null) {
            change.accept(e);
            data.setDirty();
        }
    }

    /** Corre la fecha. Si el evento no tenía fecha, arranca desde la próxima hora en punto. */
    private static void shiftDate(ServerPlayer player, String name, long amount, ChronoUnit unit) {
        edit(player, name, e -> {
            LocalDateTime base = e.hasDate()
                    ? EventTimes.toLocal(e.getStart())
                    : LocalDateTime.now(EventTimes.ZONE).truncatedTo(ChronoUnit.HOURS).plusHours(1);
            e.setStart(EventTimes.toMillis(e.hasDate() ? base.plus(amount, unit) : base));
        });
        open(player, name);
    }

    private static void changeDuration(ServerPlayer player, String name, int minutes) {
        edit(player, name, e -> e.setDurationMinutes(e.getDurationMinutes() + minutes));
        open(player, name);
    }

    private static void changeDurationDays(ServerPlayer player, String name, int days) {
        edit(player, name, e -> e.addDurationDays(days));
        open(player, name);
    }

    private static void awardParticipants(ServerPlayer admin, String name) {
        ServerEvent e = EventsData.get(admin.getServer()).find(name);
        if (e == null) return;
        if (e.getPrizes().isEmpty()) {
            admin.sendSystemMessage(Component.literal("Ese evento no tiene premios.").withStyle(ChatFormatting.RED));
            return;
        }
        int given = 0;
        int offline = 0;
        for (UUID uuid : new ArrayList<>(e.getParticipants())) {
            if (e.wasAwardedTo(uuid)) {
                continue;
            }
            ServerPlayer target = admin.getServer().getPlayerList().getPlayer(uuid);
            if (target == null) {
                offline++;
            } else if (EventCommands.giveAwards(e, target) == null) {
                given++;
            }
        }
        admin.sendSystemMessage(Component.literal("Premios entregados a " + given + " jugador(es)."
                + (offline > 0 ? " Desconectados (sin entregar): " + offline + "." : "")));
    }
}
