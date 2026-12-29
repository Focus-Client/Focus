package unlegit.focus.core.settings.impl;

public enum Representation {

    INT {
        @Override
        public String format(double value) {
            return String.valueOf((int) Math.round(value));
        }
    },
    DOUBLE {
        @Override
        public String format(double value) {
            return trimZeros(Math.round(value * 100.0D) / 100.0D);
        }
    },
    PERCENTAGE {
        @Override
        public String format(double value) {
            return (int) Math.round(value * 100.0D) + "%";
        }
    },
    MILLISECONDS {
        @Override
        public String format(double value) {
            return (int) Math.round(value) + "ms";
        }
    },
    DISTANCE {
        @Override
        public String format(double value) {
            return trimZeros(Math.round(value * 100.0D) / 100.0D) + "m";
        }
    };

    public abstract String format(double value);

    protected static String trimZeros(double value) {
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return String.valueOf((long) value);
        }

        String text = String.valueOf(value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}