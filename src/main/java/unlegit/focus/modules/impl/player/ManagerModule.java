package unlegit.focus.modules.impl.player;

import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.*;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.HotbarLayoutSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.player.BlockUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public class ManagerModule extends Module {

    public ManagerModule() {
        super("Manager", "Automatically manages your inventory and armor.", ModuleCategory.PLAYER);
    }

    public static final HotbarLayoutSetting hotbarLayout = new HotbarLayoutSetting(
            ItemType.WEAPON.ordinal(),
            ItemType.PICKAXE.ordinal(),
            ItemType.AXE.ordinal(),
            ItemType.SHOVEL.ordinal(),
            ItemType.BOW.ordinal(),
            ItemType.BLOCK.ordinal(),
            ItemType.GAPPLE.ordinal(),
            ItemType.POTION.ordinal(),
            ItemType.CLUTCH.ordinal());

    public static final BoolSetting instant = bool("Instant", false);
    public static final NumberSetting startDelay = number("Start Delay", 50, 0, 500, 25, () -> !instant.getValue());
    public static final NumberSetting minDelay = number("Min Delay", 100, 0, 500, 25, () -> !instant.getValue());
    public static final NumberSetting maxDelay = number("Max Delay", 150, 0, 500, 25, () -> !instant.getValue());
    public static final BoolSetting autoArmor = bool("Auto Armor", true);
    public static final BoolSetting invOnly = bool("Inv Only", true);
    public static final BoolSetting sendInvPackets = bool("Send Inv Packets", true, () -> !invOnly.getValue());
    public static final BoolSetting onlyWhenNotMoving = bool("Only When Not Moving", false);
    public static final BoolSetting preferRods = bool("Prefer Rods", false, () -> Arrays.stream(hotbarLayout.getValue()).anyMatch(value -> value == ItemType.PROJECTILE.ordinal()));

    public static boolean isInvOpen;

    private static final ItemType[] TYPES = ItemType.values();
    private static final int BLOCK_RESERVE = 2;

    private final String[] blacklist = {"tnt", "stick", "egg", "string", "cake", "mushroom", "flint", "compass", "dyePowder", "feather", "bucket", "chest", "snow", "fish", "enchant", "exp", "anvil", "torch", "seeds", "leather", "reeds", "skull", "record", "snowball", "piston"};
    private final String[] serverItems = {"selector", "tracking compass", "(right click)", "tienda ", "perfil", "salir", "shop", "collectibles", "game", "profil", "lobby", "show all", "hub", "friends only", "cofre", "(click", "teleport", "play", "exit", "hide all", "jeux", "gadget", " (activ", "emote", "amis", "bountique", "choisir", "choose ", "recipe book", "click derecho", "todos", "teletransportador", "configuraci", "jugar de nuevo"};
    private static final List<Integer> BAD_POTION_IDS = Arrays.asList(Potion.moveSlowdown.getId(), Potion.blindness.getId(), Potion.weakness.getId(), Potion.poison.getId(), Potion.harm.getId());
    private static final String[] HEAD_KEYWORDS = {"helmet", "head", "frog", "hat", "mask", "goggle", "hood", "crown"};
    private static final String[] ARMOR_KEYWORDS = {"helmet", "head", "chestplate", "leggings", "boots", "frog", "leather", "chainmail", "golden", "iron", "diamond", "armor", "tunic", "pants"};
    private static final int[] ARMOR_TYPES = {-1, -1, 1, 2, 3, 0, 1, 2, 3};

    private final TimerUtils timer = new TimerUtils();
    private final TimerUtils openTimer = new TimerUtils();

    private record Rule(ItemType type, Predicate<ItemStack> match, ToDoubleFunction<ItemStack> score, boolean single) {
    }

    private final List<Rule> rules = List.of(
            new Rule(ItemType.WEAPON, s -> s.getItem() instanceof ItemSword, ManagerModule::getDamageScore, true),
            new Rule(ItemType.PICKAXE, s -> s.getItem() instanceof ItemPickaxe, this::getToolScore, true),
            new Rule(ItemType.AXE, s -> s.getItem() instanceof ItemAxe, this::getToolScore, true),
            new Rule(ItemType.SHOVEL, s -> s.getItem() instanceof ItemSpade, this::getToolScore, true),
            new Rule(ItemType.BOW, s -> s.getItem() instanceof ItemBow, this::getBowScore, true),
            new Rule(ItemType.BOW, s -> s.getItem() == Items.arrow, s -> s.stackSize, true),
            new Rule(ItemType.GAPPLE, s -> s.getItem() instanceof ItemAppleGold, s -> s.stackSize, true),
            new Rule(ItemType.POTION, this::isGoodPotion, s -> 1.0D, false),
            new Rule(ItemType.CLUTCH, this::isClutchItem, this::getClutchScore, true),
            new Rule(ItemType.PROJECTILE, s -> getProjectileScore(s) > 0, s -> getProjectileScore(s) + s.stackSize * 0.001D, true),
            new Rule(ItemType.FOOD, s -> s.getItem() instanceof ItemFood && !(s.getItem() instanceof ItemAppleGold), this::getFoodScore, true));

    public enum ItemType {
        WEAPON("Weapon"),
        PICKAXE("Pickaxe"),
        AXE("Axe"),
        SHOVEL("Shovel"),
        BLOCK("Block"),
        BOW("Bow"),
        GAPPLE("Gapple"),
        POTION("Potion"),
        CLUTCH("Clutch"),
        PROJECTILE("Projectile"),
        FOOD("Food");

        public final String name;

        ItemType(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onMotionEvent(PreMotionEvent e) {
        String suffix = instant.getValue() ? "Instant" : String.valueOf(maxDelay.getValue().intValue());
        if (getSuffix() != suffix) {
            setSuffix(suffix);
        }

        if (!(mc.currentScreen instanceof GuiInventory)) {
            openTimer.reset();
        }

        if (canContinue()) return;
        if (!mc.thePlayer.isUsingItem() && (mc.currentScreen == null || mc.currentScreen instanceof GuiChat || mc.currentScreen instanceof GuiInventory || mc.currentScreen instanceof GuiIngameMenu)) {
            Set<Integer> claimed = new HashSet<>();
            int[] layout = hotbarLayout.getValue();
            for (int box = 0; box < HotbarLayoutSetting.SLOT_COUNT; box++) {
                int type = layout[box];
                if (type < 0) continue;
                manageBox(TYPES[type], box, claimed);
                claimed.add(desiredSlot(box));
            }
            fillEmptyBlocks(claimed);
            if (autoArmor.getValue()) {
                equipArmor();
            }
            dropItems();
        }
    }

    @EventLink
    public void onPacketSendEvent(ClientPacketEvent e) {
        if (isInvOpen) {
            Packet<?> packet = e.getPacket();
            if ((packet instanceof C16PacketClientStatus && ((C16PacketClientStatus) packet).getStatus() == C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT)
                    || packet instanceof C0DPacketCloseWindow) {
                e.setCancelled(true);
            } else if (packet instanceof C02PacketUseEntity) {
                fakeClose();
            }
        }
    }

    private void manageBox(ItemType type, int box, Set<Integer> used) {
        if (type == ItemType.BLOCK) {
            swapBlocks(box, used);
            return;
        }

        Rule rule = ruleFor(type);
        if (rule != null) {
            place(box, used, rule);
        }
    }

    private Rule ruleFor(ItemType type) {
        for (Rule rule : rules) {
            if (rule.type() == type) {
                return rule;
            }
        }
        return null;
    }

    private boolean isReady() {
        return instant.getValue() || (timer.hasTimeElapsed(Math.round(MathUtils.getRandom(this.maxDelay.getValue().intValue(), this.minDelay.getValue().intValue()))) && openTimer.hasTimeElapsed(startDelay.getValue()));
    }

    private ItemStack stackAt(int slot) {
        return mc.thePlayer.inventoryContainer.getSlot(slot).getStack();
    }

    private boolean selected(ItemType type) {
        for (int assigned : hotbarLayout.getValue()) {
            if (assigned == type.ordinal()) {
                return true;
            }
        }
        return false;
    }

    private int preferredSlot(ItemType type) {
        int[] layout = hotbarLayout.getValue();
        for (int box = 0; box < HotbarLayoutSetting.SLOT_COUNT; box++) {
            if (layout[box] == type.ordinal()) {
                return desiredSlot(box);
            }
        }
        return -1;
    }

    private int assignedCount(ItemType type) {
        int count = 0;
        for (int assigned : hotbarLayout.getValue()) {
            if (assigned == type.ordinal()) {
                count++;
            }
        }
        return count;
    }

    private int slotIndexFor(int box, ItemType type) {
        int index = 0;
        int[] layout = hotbarLayout.getValue();
        for (int i = 0; i < box; i++) {
            if (layout[i] == type.ordinal()) {
                index++;
            }
        }
        return index;
    }

    private int availableFor(ItemType type) {
        Rule rule = ruleFor(type);
        if (rule == null) return 0;
        int available = 0;
        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack != null && rule.match().test(stack) && !isServerItem(stack)) {
                available++;
            }
        }
        return available;
    }

    private boolean isUnavailable(int box) {
        int type = hotbarLayout.getValue()[box];
        if (type < 0 || type == ItemType.BLOCK.ordinal()) return false;
        ItemType itemType = TYPES[type];
        return availableFor(itemType) <= slotIndexFor(box, itemType);
    }

    private boolean isFillBox(int box) {
        return hotbarLayout.getValue()[box] < 0 || isUnavailable(box);
    }

    private boolean holdsBlocks(int box) {
        return layoutIsBlock(box) || isFillBox(box);
    }

    private boolean layoutIsBlock(int box) {
        return hotbarLayout.getValue()[box] == ItemType.BLOCK.ordinal();
    }

    private boolean isServerItem(ItemStack stack) {
        String name = stack.getDisplayName().toLowerCase();
        return Arrays.stream(serverItems).anyMatch(name::contains);
    }

    private boolean isBlockStack(ItemStack stack) {
        return stack != null
                && stack.getItem() instanceof ItemBlock block
                && BlockUtils.isBlockValid(block.getBlock())
                && !isClutchItem(stack)
                && !isServerItem(stack);
    }

    public static float getDamageScore(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0;

        float damage = 0;
        Item item = stack.getItem();

        if (item instanceof ItemSword) {
            damage += ((ItemSword) item).getDamageVsEntity();
        } else if (item instanceof ItemTool) {
            damage += item.getMaxDamage();
        }

        damage += EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25F +
                EnchantmentHelper.getEnchantmentLevel(Enchantment.smite.effectId, stack) * 1.25F +
                EnchantmentHelper.getEnchantmentLevel(Enchantment.baneOfArthropods.effectId, stack) * 1.25F +
                EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) * 0.1F;

        return damage;
    }

    public static float getArmorValue(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0.0F;
        if (stack.getItem() instanceof ItemArmor armor) {
            float armorReduction = armor.damageReduceAmount * 0.04F;
            float enchantReduction = EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack) * 0.04F;

            return 1.0F - (1.0F - Math.min(1.0F, armorReduction)) * (1.0F - Math.min(1.0F, enchantReduction));
        }
        return isHead(stack) ? Math.min(1.0F, getHeadProtection(stack) * 0.04F) : 0.0F;
    }

    public static boolean isHead(ItemStack stack) {
        if (stack == null || stack.getItem() == null || !stack.hasDisplayName()) return false;
        String name = stack.getDisplayName().toLowerCase();
        return Arrays.stream(HEAD_KEYWORDS).anyMatch(name::contains);
    }

    private static boolean isArmorText(ItemStack stack) {
        if (stack == null || stack.getItem() == null || !stack.hasDisplayName()) return false;
        String name = stack.getDisplayName().toLowerCase();
        return Arrays.stream(ARMOR_KEYWORDS).anyMatch(name::contains);
    }

    public static float getHeadProtection(ItemStack stack) {
        float prot = 1.0F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack) * 1.5F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.blastProtection.effectId, stack) / 100F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.fireProtection.effectId, stack) / 100F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.projectileProtection.effectId, stack) / 100F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.respiration.effectId, stack) * 0.5F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.aquaAffinity.effectId, stack) * 0.5F;
        prot += EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack) / 100F;
        return prot;
    }

    private static int pieceOf(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return -1;
        if (stack.getItem() instanceof ItemArmor armor) return armor.armorType;
        return isHead(stack) ? 0 : -1;
    }

    private int bestSlot(Rule rule, Set<Integer> exclude, int preferred) {
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 9; i < 45; i++) {
            if (exclude.contains(i)) continue;
            ItemStack stack = stackAt(i);
            if (stack == null || !rule.match().test(stack) || isServerItem(stack)) continue;
            double score = rule.score().applyAsDouble(stack);
            if (score > bestScore || (score == bestScore && i == preferred)) {
                best = i;
                bestScore = score;
            }
        }
        return best;
    }

    private void place(int box, Set<Integer> used, Rule rule) {
        if (!isReady()) return;
        int desired = desiredSlot(box);
        int best = bestSlot(rule, used, desired);
        if (best < 0 || best == desired) return;
        swap(best, box);
        used.add(best);
    }

    private int getMostBlocks(Set<Integer> used) {
        int stack = 0;
        int biggestSlot = -1;
        for (int i = 9; i < 36; i++) {
            if (used.contains(i)) continue;
            ItemStack is = stackAt(i);
            if (isBlockStack(is) && is.stackSize > stack) {
                stack = is.stackSize;
                biggestSlot = i;
            }
        }
        return biggestSlot;
    }

    private void swapBlocks(int box, Set<Integer> used) {
        if (!isReady()) return;
        int source = getMostBlocks(used);
        if (source == -1) return;
        ItemStack current = stackAt(desiredSlot(box));
        if (isBlockStack(current) && stackAt(source).stackSize <= current.stackSize) return;
        swap(source, box);
        used.add(source);
    }

    private void fillEmptyBlocks(Set<Integer> used) {
        if (!isReady()) return;
        for (int box = 0; box < HotbarLayoutSetting.SLOT_COUNT; box++) {
            if (!isFillBox(box)) continue;
            swapBlocks(box, used);
            used.add(desiredSlot(box));
        }
    }

    private void dropItems() {
        if (!isReady()) return;
        Set<Integer> keep = computeKeep();
        for (int i = 9; i < 45; i++) {
            if (canContinue()) return;
            ItemStack stack = stackAt(i);
            if (stack != null && !keep.contains(i)) {
                drop(i);
                timer.reset();
                if (!instant.getValue()) break;
            }
        }
    }

    private Set<Integer> computeKeep() {
        Set<Integer> keep = new HashSet<>();

        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack != null && isServerItem(stack)) {
                keep.add(i);
            }
        }

        for (Rule rule : rules) {
            if (!selected(rule.type())) continue;
            if (rule.single()) {
                keepBest(rule, keep, assignedCount(rule.type()));
            } else {
                for (int i = 9; i < 45; i++) {
                    ItemStack stack = stackAt(i);
                    if (stack != null && rule.match().test(stack)) {
                        keep.add(i);
                    }
                }
            }
        }

        keepBlocks(keep);
        keepArmor(keep);

        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack != null && !keep.contains(i) && isMiscKeeper(stack)) {
                keep.add(i);
            }
        }

        return keep;
    }

    private void keepBest(Rule rule, Set<Integer> keep, int amount) {
        int preferred = preferredSlot(rule.type());
        List<Integer> candidates = new ArrayList<>();
        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack != null && rule.match().test(stack) && !isServerItem(stack)) {
                candidates.add(i);
            }
        }
        candidates.sort((a, b) -> {
            int score = Double.compare(rule.score().applyAsDouble(stackAt(b)), rule.score().applyAsDouble(stackAt(a)));
            if (score != 0) return score;
            if (a == preferred) return -1;
            if (b == preferred) return 1;
            return Integer.compare(a, b);
        });
        for (int i = 0; i < Math.min(amount, candidates.size()); i++) {
            keep.add(candidates.get(i));
        }
    }

    private void keepBlocks(Set<Integer> keep) {
        List<Integer> extras = new ArrayList<>();
        for (int i = 9; i < 45; i++) {
            if (!isBlockStack(stackAt(i))) continue;
            if (i >= 36 && holdsBlocks(i - 36)) {
                keep.add(i);
            } else {
                extras.add(i);
            }
        }
        extras.sort((a, b) -> Integer.compare(stackAt(b).stackSize, stackAt(a).stackSize));
        for (int k = 0; k < Math.min(BLOCK_RESERVE, extras.size()); k++) {
            keep.add(extras.get(k));
        }
    }

    private void keepArmor(Set<Integer> keep) {
        for (int armorSlot = 5; armorSlot < 9; armorSlot++) {
            ItemStack equipped = stackAt(armorSlot);
            float bestScore = getArmorValue(equipped);
            int best = -1;
            for (int i = 9; i < 45; i++) {
                ItemStack stack = stackAt(i);
                if (stack == null || !isValidPiece(armorSlot, stack)) continue;
                float score = getArmorValue(stack);
                if (score > bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            if (best >= 0) {
                keep.add(best);
            } else if (equipped != null && getArmorValue(equipped) > 0.0F) {
                keep.add(armorSlot);
            }
        }

        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack == null || !isValidPiece(5, stack) || isHead(stack)) continue;
            keep.add(i);
        }
    }

    private boolean isMiscKeeper(ItemStack stack) {
        for (Rule rule : rules) {
            if (rule.match().test(stack)) return false;
        }

        Item item = stack.getItem();
        if (item == Items.wheat || item == Items.spawn_egg || item == Items.arrow
                || item instanceof ItemSword || item instanceof ItemTool || item instanceof ItemHoe
                || item instanceof ItemArmor || item instanceof ItemBow || item instanceof ItemFood || isHead(stack)
                || item instanceof ItemPotion || item instanceof ItemBlock) {
            return false;
        }

        if (isArmorText(stack)) {
            return true;
        }

        String ulName = item.getUnlocalizedName();
        return !(ulName.contains("shears") || item == Items.glass_bottle || Arrays.stream(blacklist).anyMatch(ulName::contains));
    }

    public boolean isBadItem(ItemStack stack, int slot, boolean stealing) {
        if (isServerItem(stack)) return stealing;
        if (!stealing && slot >= 9 && slot < 45) {
            return !computeKeep().contains(slot);
        }
        return !isWorthKeeping(stack);
    }

    private boolean isWorthKeeping(ItemStack stack) {
        if (isBlockStack(stack)) return true;

        for (Rule rule : rules) {
            if (rule.match().test(stack)) {
                return selected(rule.type()) && (!rule.single() || isAmongBestOf(stack, rule, assignedCount(rule.type())));
            }
        }

        Item item = stack.getItem();
        if (item instanceof ItemBlock) return false;
        if (item instanceof ItemArmor) return isBestArmor(stack);
        return isMiscKeeper(stack);
    }

    private boolean isAmongBestOf(ItemStack stack, Rule rule, int amount) {
        if (amount <= 0) return false;
        double mine = rule.score().applyAsDouble(stack);
        int better = 0;
        for (int i = 9; i < 45; i++) {
            ItemStack other = stackAt(i);
            if (other == null || other == stack || !rule.match().test(other)) continue;
            if (rule.score().applyAsDouble(other) > mine) {
                better++;
            }
        }
        return better < amount;
    }

    private boolean isBestArmor(ItemStack stack) {
        int armorSlot = pieceOf(stack) + 5;
        if (armorSlot < 5 || armorSlot > 8 || !isValidPiece(armorSlot, stack)) return false;
        float mine = getArmorValue(stack);
        for (int i = 5; i < 45; i++) {
            ItemStack other = stackAt(i);
            if (other == null || other == stack || !isValidPiece(armorSlot, other)) continue;
            if (getArmorValue(other) > mine) {
                return false;
            }
        }
        return true;
    }

    private float getProjectileScore(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0;
        Item item = stack.getItem();
        if (item == Items.fishing_rod) {
            return preferRods.getValue() ? 3.0F : 1.0F;
        } else if (item == Items.snowball || item == Items.egg) {
            return 2.0F;
        }
        return 0;
    }

    private boolean isGoodPotion(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemPotion)) return false;
        List<PotionEffect> effects = potionEffects(stack);
        if (effects == null) return false;
        for (PotionEffect effect : effects) {
            if (!isGoodEffect(effect)) return false;
        }
        return true;
    }

    public static List<PotionEffect> potionEffects(ItemStack stack) {
        List<PotionEffect> effects;
        try {
            effects = ((ItemPotion) stack.getItem()).getEffects(stack);
        } catch (RuntimeException exception) {
            return null;
        }
        return effects == null || effects.isEmpty() ? null : effects;
    }

    public static boolean isGoodEffect(PotionEffect effect) {
        int id = effect.getPotionID();
        Potion potion = id >= 0 && id < Potion.potionTypes.length ? Potion.potionTypes[id] : null;
        return potion != null && !potion.isBadEffect() && !BAD_POTION_IDS.contains(id);
    }

    private boolean isClutchItem(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return false;
        Item item = stack.getItem();
        return item == Items.water_bucket || Item.getItemFromBlock(Blocks.web).equals(item);
    }

    private double getClutchScore(ItemStack stack) {
        return stack.getItem() == Items.water_bucket ? 2.0D : 1.0D;
    }

    private double getFoodScore(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemFood food)) {
            return 0;
        }

        return food.getHealAmount(stack) + food.getSaturationModifier(stack) * 0.1D + stack.stackSize * 0.001D;
    }

    private float getBowScore(ItemStack stack) {
        float score = 0;
        Item item = stack.getItem();
        if (item instanceof ItemBow) {
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack);
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack) * 0.5F;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) * 0.1F;
        }
        return score;
    }

    private float getToolScore(ItemStack stack) {
        Item item = stack.getItem();
        if (!(item instanceof ItemTool tool)) return 0;

        float penalty = item.getUnlocalizedName().toLowerCase().contains("gold") ? 5 : 0;
        float score;
        if (item instanceof ItemPickaxe) {
            score = tool.getStrVsBlock(stack, Blocks.stone) - penalty;
        } else if (item instanceof ItemSpade) {
            score = tool.getStrVsBlock(stack, Blocks.dirt) - penalty;
        } else if (item instanceof ItemAxe) {
            score = tool.getStrVsBlock(stack, Blocks.log) - penalty;
        } else {
            return 1;
        }

        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) * 0.0075F;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 100F;
        return score;
    }

    private boolean isBadPotion(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemPotion)) return false;
        List<PotionEffect> effects = potionEffects(stack);
        if (effects == null) return true;
        for (PotionEffect effect : effects) {
            if (!isGoodEffect(effect)) return true;
        }
        return false;
    }

    private void equipArmor() {
        if (!isReady()) return;
        if (mc.thePlayer.openContainer instanceof ContainerChest) {
            timer.reset();
        }

        int slot = bestArmorSlot();
        if (slot < 0) return;

        int armorSlot = pieceOf(stackAt(slot)) + 5;
        if (armorSlot < 5 || armorSlot > 8) return;

        if (stackAt(armorSlot) != null) {
            drop(armorSlot);
        } else {
            click(slot, 0, true);
        }

        timer.reset();
    }

    private int bestArmorSlot() {
        int best = -1;
        float maxValue = -1.0F;

        for (int i = 9; i < 45; i++) {
            ItemStack stack = stackAt(i);
            if (stack == null || isServerItem(stack)) continue;
            if (!canEquip(stack) && !isBetterArmor(stack)) continue;

            float value = getArmorValue(stack);
            if (value < maxValue) continue;

            best = i;
            maxValue = value;
        }

        return best;
    }

    private boolean canEquip(ItemStack stack) {
        int armorSlot = pieceOf(stack) + 5;
        return armorSlot >= 5 && armorSlot <= 8 && stackAt(armorSlot) == null;
    }

    private boolean isBetterArmor(ItemStack stack) {
        int armorSlot = pieceOf(stack) + 5;
        if (armorSlot < 5 || armorSlot > 8) return false;

        ItemStack equipped = stackAt(armorSlot);
        if (equipped == null) return false;

        return getArmorValue(stack) > getArmorValue(equipped);
    }

    private boolean isValidPiece(int armorSlot, ItemStack stack) {
        if (stack == null || stack.getItem() == null) return false;
        int type = ARMOR_TYPES[armorSlot];
        if (type < 0) return false;

        if (stack.getItem() instanceof ItemArmor armor) {
            if (armor.armorType != type) return false;
            if (isArmorText(stack)) return true;
            String unlocalizedName = armor.getUnlocalizedName();
            return armor.armorType == 0 && unlocalizedName.startsWith("item.helmet")
                    || armor.armorType == 1 && unlocalizedName.startsWith("item.chestplate")
                    || armor.armorType == 2 && unlocalizedName.startsWith("item.leggings")
                    || armor.armorType == 3 && unlocalizedName.startsWith("item.boots");
        }

        return armorSlot == 5 && isHead(stack);
    }

    private void fakeOpen() {
        if (!isInvOpen) {
            timer.reset();
            if (!invOnly.getValue() && sendInvPackets.getValue())
                PacketUtils.sendSilentPacket(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
            isInvOpen = true;
        }
    }

    private void fakeClose() {
        if (isInvOpen) {
            if (!invOnly.getValue() && sendInvPackets.getValue())
                PacketUtils.sendSilentPacket(new C0DPacketCloseWindow(mc.thePlayer.inventoryContainer.windowId));
            isInvOpen = false;
        }
    }

    private void click(int slot, int mouseButton, boolean shiftClick) {
        mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId, slot, mouseButton, shiftClick ? 1 : 0, mc.thePlayer);
    }

    private void swap(int slot, int hSlot) {
        fakeOpen();
        mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId, slot, hSlot, 2, mc.thePlayer);
        fakeClose();
        timer.reset();
    }

    private void drop(int slot) {
        mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId, slot, 1, 4, mc.thePlayer);
    }

    private boolean canContinue() {
        return (invOnly.getValue() && !(mc.currentScreen instanceof GuiInventory)) || (onlyWhenNotMoving.getValue() && MoveUtils.isMoving());
    }

    private int desiredSlot(int box) {
        return box + 36;
    }
}