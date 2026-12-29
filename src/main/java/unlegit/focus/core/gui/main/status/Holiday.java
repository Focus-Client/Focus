package unlegit.focus.core.gui.main.status;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.function.IntFunction;
import java.util.function.Supplier;

public enum Holiday {
    NEW_YEARS_DAY("New Year's Day", fixed(Month.JANUARY, 1), () -> Items.clock),
    MLK_DAY("MLK Day", nth(Month.JANUARY, DayOfWeek.MONDAY, 3), () -> Items.book),
    VALENTINES_DAY("Valentine's Day", fixed(Month.FEBRUARY, 14), () -> Items.cake),
    PRESIDENTS_DAY("Presidents' Day", nth(Month.FEBRUARY, DayOfWeek.MONDAY, 3), () -> Items.gold_ingot),
    EASTER("Easter", Holiday::easter, () -> Items.egg),
    MEMORIAL_DAY("Memorial Day", last(Month.MAY, DayOfWeek.MONDAY), () -> Item.getItemFromBlock(Blocks.red_flower)),
    JUNETEENTH("Juneteenth", fixed(Month.JUNE, 19), () -> Items.diamond),
    INDEPENDENCE_DAY("Independence Day", fixed(Month.JULY, 4), () -> Items.fireworks),
    LABOR_DAY("Labor Day", nth(Month.SEPTEMBER, DayOfWeek.MONDAY, 1), () -> Items.iron_pickaxe),
    HALLOWEEN("Halloween", fixed(Month.OCTOBER, 31), () -> Item.getItemFromBlock(Blocks.lit_pumpkin)),
    VETERANS_DAY("Veterans Day", fixed(Month.NOVEMBER, 11), () -> Items.iron_sword),
    THANKSGIVING("Thanksgiving", nth(Month.NOVEMBER, DayOfWeek.THURSDAY, 4), () -> Items.cooked_chicken),
    CHRISTMAS("Christmas", fixed(Month.DECEMBER, 25), () -> Items.snowball);

    private final String displayName;
    private final IntFunction<LocalDate> resolver;
    private final Supplier<Item> icon;

    Holiday(String displayName, IntFunction<LocalDate> resolver, Supplier<Item> icon) {
        this.displayName = displayName;
        this.resolver = resolver;
        this.icon = icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ItemStack createIcon() {
        return new ItemStack(icon.get());
    }

    public LocalDate nextOccurrence(LocalDate today) {
        LocalDate thisYear = resolver.apply(today.getYear());
        return thisYear.isBefore(today) ? resolver.apply(today.getYear() + 1) : thisYear;
    }

    private static IntFunction<LocalDate> fixed(Month month, int day) {
        return year -> LocalDate.of(year, month, day);
    }

    private static IntFunction<LocalDate> nth(Month month, DayOfWeek dayOfWeek, int ordinal) {
        return year -> LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dayOfWeek));
    }

    private static IntFunction<LocalDate> last(Month month, DayOfWeek dayOfWeek) {
        return year -> LocalDate.of(year, month, 1).with(TemporalAdjusters.lastInMonth(dayOfWeek));
    }

    private static LocalDate easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = (h + l - 7 * m + 114) % 31 + 1;

        return LocalDate.of(year, month, day);
    }
}