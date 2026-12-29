package unlegit.focus.core.gui.main.status;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class SeasonalMessages {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);

    private SeasonalMessages() {
    }

    public static List<StatusEntry> upcoming(LocalDate today) {
        LocalDate limit = today.plusMonths(1);

        return Arrays.stream(Holiday.values())
                .map(holiday -> new Occurrence(holiday, holiday.nextOccurrence(today)))
                .filter(occurrence -> !occurrence.date().isAfter(limit))
                .sorted(Comparator.comparing(Occurrence::date))
                .map(occurrence -> toEntry(occurrence, today))
                .toList();
    }

    private static StatusEntry toEntry(Occurrence occurrence, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, occurrence.date());
        String body;

        if (days == 0L) {
            body = "Today!";
        } else if (days == 1L) {
            body = "Tomorrow!";
        } else {
            body = "In " + days + " days (" + DATE_FORMAT.format(occurrence.date()) + ")";
        }

        return new StatusEntry(StatusEntry.Kind.SEASONAL, occurrence.holiday().getDisplayName(), body,
                occurrence.holiday().createIcon(), 0L);
    }

    private record Occurrence(Holiday holiday, LocalDate date) {
    }
}