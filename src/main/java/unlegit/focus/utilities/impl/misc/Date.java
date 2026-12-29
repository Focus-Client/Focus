package unlegit.focus.utilities.impl.misc;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

public class Date {
    public static String getDate() {
        LocalDate date = LocalDate.now();
        if (date == null) return "";
        int day = date.getDayOfMonth();
        String suffix = day >= 11 && day <= 13 ? "th"
                : day % 10 == 1 ? "st"
                : day % 10 == 2 ? "nd"
                : day % 10 == 3 ? "rd" : "th";
        return date.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                + " " + day + suffix;
    }

    public static String getMonth()
    {
        return LocalDate.now().getMonth().name();
    }

    public static int getDayOfMonth() {
        return LocalDate.now().getDayOfMonth();
    }
}
