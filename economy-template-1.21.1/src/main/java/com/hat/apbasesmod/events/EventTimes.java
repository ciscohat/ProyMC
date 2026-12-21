package com.hat.apbasesmod.events;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fechas y horas de los eventos, siempre en la zona horaria del servidor y en español. */
public final class EventTimes {
    public static final ZoneId ZONE = ZoneId.systemDefault();
    public static final Locale ES = Locale.forLanguageTag("es");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("EEE dd/MM/yyyy HH:mm", ES);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", ES);

    private EventTimes() {}

    public static LocalDateTime toLocal(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZONE);
    }

    public static long toMillis(LocalDateTime time) {
        return time.atZone(ZONE).toInstant().toEpochMilli();
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static YearMonth thisMonth() {
        return YearMonth.now(ZONE);
    }

    /** "lun 14/12/2026 20:00" */
    public static String formatDateTime(long millis) {
        return DATE_TIME.format(toLocal(millis));
    }

    /** "20:00" */
    public static String formatTime(long millis) {
        return TIME.format(toLocal(millis));
    }

    /** "45 min", "1 h 30 min", "1 día", "3 días 2 h" */
    public static String formatDuration(int minutes) {
        int d = minutes / (24 * 60);
        int h = minutes / 60 % 24;
        int m = minutes % 60;
        List<String> parts = new ArrayList<>();
        if (d > 0) parts.add(d + (d == 1 ? " día" : " días"));
        if (h > 0) parts.add(h + " h");
        if (m > 0 || parts.isEmpty()) parts.add(m + " min");
        return String.join(" ", parts);
    }

    /** "Diciembre 2026" */
    public static String monthTitle(YearMonth month) {
        return capitalize(month.getMonth().getDisplayName(TextStyle.FULL, ES)) + " " + month.getYear();
    }

    /** "Lunes 14 de diciembre" */
    public static String dayTitle(LocalDate date) {
        return capitalize(date.getDayOfWeek().getDisplayName(TextStyle.FULL, ES))
                + " " + date.getDayOfMonth()
                + " de " + date.getMonth().getDisplayName(TextStyle.FULL, ES);
    }

    public static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
