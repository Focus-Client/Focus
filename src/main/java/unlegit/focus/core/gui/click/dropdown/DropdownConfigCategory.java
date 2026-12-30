package unlegit.focus.core.gui.click.dropdown;

import unlegit.focus.Focus;
import unlegit.focus.core.config.CloudConfigs;
import unlegit.focus.core.config.ConfigPaths;
import unlegit.focus.core.config.ModuleConfig;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The "Configs" panel: configs from the cloud repository and the ones in the config folder. */
public class DropdownConfigCategory extends DropdownCategory {

    private static final Color LABEL_DIM = new Color(0x666666);
    private static final Color LABEL_BRIGHT = new Color(0xBBBBBB);
    private static final long RESCAN_MS = 1000L;

    // static so they survive the click gui being reopened
    private static boolean cloudOpen = true;
    private static boolean localOpen = true;
    private static String active;

    private final List<Row> rows = new ArrayList<>();
    private List<String> localNames = new ArrayList<>();
    private long nextScan;

    private double viewTop;
    private double viewBottom;

    public DropdownConfigCategory() {
        super("CONFIGS", "Configs", "F");
    }

    private static final class Row {
        private final String label;
        private final boolean header;
        private final Runnable action;
        private String indicator = "";
        private boolean highlighted;
        private double y;

        private Row(String label, boolean header, Runnable action) {
            this.label = label;
            this.header = header;
            this.action = action;
        }
    }

    private void rebuild() {
        if (System.currentTimeMillis() >= nextScan) {
            localNames = ConfigPaths.moduleProfiles();
            Collections.sort(localNames, String.CASE_INSENSITIVE_ORDER);
            nextScan = System.currentTimeMillis() + RESCAN_MS;
        }

        rows.clear();

        Row cloud = new Row("Cloud", true, () -> cloudOpen = !cloudOpen);
        cloud.indicator = cloudOpen ? "-" : "+";
        rows.add(cloud);

        if (cloudOpen) {
            CloudConfigs.refreshIfStale();
            addCloudRows();
        }

        Row local = new Row("Local", true, () -> localOpen = !localOpen);
        local.indicator = localOpen ? "-" : "+";
        rows.add(local);

        if (localOpen) {
            addLocalRows();
        }
    }

    private void addCloudRows() {
        List<String> names = CloudConfigs.names();

        for (String name : names) {
            Row row = new Row(name, false, () -> CloudConfigs.download(name, () -> {
                active = name;
                nextScan = 0L;
            }));

            row.indicator = CloudConfigs.isDownloading(name) ? "..." : CloudConfigs.hasFailed(name) ? "!" : "";
            rows.add(row);
        }

        if (CloudConfigs.state() == CloudConfigs.State.FAILED) {
            rows.add(new Row("Failed, retry", false, CloudConfigs::refresh));
        } else if (names.isEmpty()) {
            rows.add(new Row(CloudConfigs.state() == CloudConfigs.State.LOADING ? "Loading..." : "No configs",
                    false, null));
        }
    }

    private void addLocalRows() {
        if (localNames.isEmpty()) {
            rows.add(new Row("No configs", false, null));
            return;
        }

        for (String name : localNames) {
            Row row = new Row(name, false, () -> load(name));

            row.highlighted = name.equals(active);
            rows.add(row);
        }
    }

    private void load(String name) {
        if (new ModuleConfig(name).loadFromFile()) {
            active = name;
            Focus.Logger.chatLog("Loaded config " + name + "!");
        } else {
            Focus.Logger.chatLog("Failed to load config " + name + ".");
        }
    }

    @Override
    protected double layoutRows(int mouseX, int mouseY, double top, double bodyTop, double previousBottom) {
        rebuild();

        viewTop = bodyTop;
        viewBottom = previousBottom;

        double rowY = top;

        for (Row row : rows) {
            row.y = rowY;
            rowY += GuiMetrics.ROW_HEIGHT;
        }

        return rowY - top;
    }

    @Override
    protected double lastRowPadding() {
        return GuiMetrics.PADDING;
    }

    @Override
    protected void clipRows(double top, double bottom) {
        viewTop = top;
        viewBottom = bottom;
    }

    @Override
    protected void drawRows(int mouseX, int mouseY, double alpha) {
        if (viewBottom - viewTop <= 0.5D) {
            return;
        }

        CustomFontRenderer font = GuiDraw.font();

        GuiDraw.pushClip(x(), viewTop, x() + width(), viewBottom);

        try {
            for (Row row : rows) {
                drawRow(font, row, mouseX, mouseY, alpha);
            }
        } finally {
            GuiDraw.popClip();
        }
    }

    private void drawRow(CustomFontRenderer font, Row row, int mouseX, int mouseY, double alpha) {
        boolean hovered = row.action != null && isOver(row, mouseX, mouseY);

        if (hovered) {
            GuiDraw.fill(x(), row.y, x() + width(), row.y + GuiMetrics.ROW_HEIGHT,
                    GuiDraw.fade(Color.WHITE.getRGB(), 0.12D * alpha));
        }

        double left = x() + (row.header ? 0.0D : GuiMetrics.PADDING * 2.0D);
        double textY = GuiDraw.textY(font, row.y, GuiMetrics.ROW_HEIGHT);
        double indicatorWidth = font.getStringWidthF(row.indicator);
        String label = GuiDraw.trim(font, row.label,
                width() - GuiMetrics.PADDING * 8.0D - indicatorWidth);

        int colour = row.header || row.highlighted ? Color.WHITE.getRGB()
                : hovered ? LABEL_BRIGHT.getRGB() : LABEL_DIM.getRGB();

        font.drawStringWithShadow(label, (float) GuiDraw.leftX(left), (float) textY, GuiDraw.fade(colour, alpha));

        if (row.highlighted) {
            GuiDraw.fill(x() + GuiMetrics.PADDING, row.y + 2.0D,
                    x() + GuiMetrics.PADDING + GuiMetrics.TRACK_WIDTH, row.y + GuiMetrics.ROW_HEIGHT - 2.0D,
                    GuiDraw.fade(GuiAccent.accentRgb(), alpha));
        }

        if (!row.indicator.isEmpty()) {
            font.drawStringWithShadow(row.indicator,
                    (float) (x() + width() - 2.0D - GuiMetrics.PADDING - indicatorWidth), (float) textY,
                    GuiDraw.fade(Color.WHITE.getRGB(), alpha));
        }
    }

    private boolean isOver(Row row, int mouseX, int mouseY) {
        return mouseY >= viewTop && mouseY <= viewBottom
                && mouseX >= x() && mouseX <= x() + width()
                && mouseY >= row.y && mouseY < row.y + GuiMetrics.ROW_HEIGHT;
    }

    @Override
    protected void clickRows(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 && mouseButton != 1) {
            return;
        }

        for (Row row : rows) {
            if (row.action != null && isOver(row, mouseX, mouseY) && (row.header || mouseButton == 0)) {
                row.action.run();
                return;
            }
        }
    }
}
