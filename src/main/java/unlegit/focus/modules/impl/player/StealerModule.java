package unlegit.focus.modules.impl.player;

import lombok.Getter;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;

import java.util.List;

public class StealerModule extends Module {
    public StealerModule() {
        super("Stealer", "Steals items from chests", ModuleCategory.PLAYER);
    }

    // way simpler than Yuri stealer or the script stealer, but it works and is less detectable

    public static final NumberSetting minDelay = number("Min Delay", 100, 0, 500, 25);
    public static final NumberSetting maxDelay = number("Max Delay", 150, 0, 500, 25);
    public static final BoolSetting ignoreTrash = bool("Ignore Trash", true);
    public static final BoolSetting detectGui = bool("Detect GUI", true);

    private final TimerUtils timer = new TimerUtils();
    private long nextClick;
    private int lastClick;
    private int lastSteal;
    private int open;
    @Getter
    private boolean finished;

    private final String[] MENU_KEYWORDS = {"menu", "selector", "game", "shop", "server", "teleport", "lobby", "hub", "profile", "setting", "play", "vault", "collectible", "bountique", "choisir", "choose", "recipe"};

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (getSuffix() != String.valueOf(maxDelay.getValue().intValue())) {
            setSuffix(String.valueOf(maxDelay.getValue().intValue()));
        }

        if (mc.currentScreen instanceof GuiChest) {
            open++;
            this.finished = false;
            final ContainerChest container = (ContainerChest) mc.thePlayer.openContainer;

            for (String keyword : MENU_KEYWORDS) {
                if (detectGui.getValue() && container.getLowerChestInventory().getDisplayName().getUnformattedText().toLowerCase().contains(keyword)) {
                    return;
                }
            }

            if (!this.timer.hasTimeElapsed(this.nextClick)) {
                return;
            }

            this.lastSteal++;

            for (int i = 0; i < container.inventorySlots.size(); i++) {
                final ItemStack stack = container.getLowerChestInventory().getStackInSlot(i);

                if (stack == null || this.lastSteal <= 1) {
                    continue;
                }

                if (this.ignoreTrash.getValue()) {
                    if (ManagerModule.isHead(stack)) {
                        continue;
                    }
                    if (stack.getItem() instanceof ItemPotion potion && ItemPotion.isSplash(stack.getMetadata())) {
                        final List<PotionEffect> effects = ManagerModule.potionEffects(stack);
                        if (effects == null || effects.stream().noneMatch(ManagerModule::isGoodEffect)) {
                            continue;
                        }
                    } else if (!InventoryUtils.isWorthStealing(stack)) {
                        continue;
                    }
                }

                this.nextClick = Math.round(MathUtils.getRandom(this.maxDelay.getValue().intValue(), this.minDelay.getValue().intValue()));
                mc.playerController.windowClick(container.windowId, i, 0, 1, mc.thePlayer);
                this.timer.reset();
                this.lastClick = 0;
                if (this.nextClick > 0) return;
            }

            this.lastClick++;

            if (this.lastClick > 1 && open > 2 + (2 * Math.random())) {
                mc.thePlayer.closeScreen();
                this.finished = true;
            }
        } else {
            this.lastClick = 0;
            this.open = 0;
            this.lastSteal = 0;
        }
    }

}
