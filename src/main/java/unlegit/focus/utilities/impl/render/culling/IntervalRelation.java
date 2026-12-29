package unlegit.focus.utilities.impl.render.culling;

enum IntervalRelation {
    INSIDE,
    POSITIVE,
    NEGATIVE;

    public static IntervalRelation classify(int min, int max, int value) {
        if (max > value && min > value) {
            return POSITIVE;
        }
        return min < value && max < value ? NEGATIVE : INSIDE;
    }
}
