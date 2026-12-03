package chunkcomfort.registry;

import chunkcomfort.ChunkComfort;
import chunkcomfort.statue.BlockStatue;
import chunkcomfort.statue.StatueType;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Which effects each statue candle spot controls, and which items count as candles.
 * Every candle spot on a statue takes a candle (except the ones in Statue Disabled Candle Spots);
 * only the spots that a comfortEffects or Comfort Potion Blacklist entry points at have an effect
 * (and a flame while a candle is in them).
 *
 * An entry that names a statue and candle spot is "statue-gated":
 *  - a comfort tier effect only applies while that candle is lit
 *  - a Comfort Potion Blacklist potion is only negated while that candle is lit
 * Entries without a statue work as before.
 */
public class StatueRegistry {

    /** The statue candle a comfort effect or negation needs. */
    public static class Requirement {
        public final Block statue;
        public final int slot; // 0-based

        Requirement(Block statue, int slot) {
            this.statue = statue;
            this.slot = slot;
        }
    }

    /** What one candle spot does: a comfort effect (amplifier >= 0) or a negation (amplifier -1). */
    public static class SlotEffect {
        @Nullable public final Potion potion; // null = the potion id in the config was not found
        public final int comfort;
        public final int amplifier;

        public SlotEffect(@Nullable Potion potion, int comfort, int amplifier) {
            this.potion = potion;
            this.comfort = comfort;
            this.amplifier = amplifier;
        }

        public boolean isNegation() {
            return amplifier < 0;
        }
    }

    // Statue -> (slot index, 0-based -> effects), only the slots that have an effect
    private static final Map<Block, Map<Integer, List<SlotEffect>>> SLOTS = new HashMap<>();
    // Statue -> slots (0-based) that take no candle, from Statue Disabled Candle Spots
    private static final Map<Block, Set<Integer>> DISABLED_SLOTS = new HashMap<>();
    private static final Set<Item> CANDLE_ITEMS = new HashSet<>();
    // Statue type -> (slot, 0-based -> wax height in pixels), from Statue Candle Heights
    private static final Map<StatueType, Map<Integer, Double>> CANDLE_HEIGHTS = new EnumMap<>(StatueType.class);
    // Tallest candle allowed by Statue Candle Heights (pixels), a full block
    private static final double MAX_CANDLE_HEIGHT = 16;

    /** Called before comfortEffects and the blacklist are parsed; they add their statue entries again. */
    public static void clearSlots() {
        SLOTS.clear();
    }

    /**
     * Parses the optional "<statue>,<candle_spot>" part of a comfortEffects / blacklist entry.
     * The statue can be written with or without "chunkcomfort:", spots are 1-19.
     * Returns null (and logs why) when the statue or spot is invalid.
     */
    @Nullable
    public static Requirement parseRequirement(String statueId, String spot, String line) {
        Block block = parseStatue(statueId, line);
        if (block == null) return null;

        int number;
        try {
            number = Integer.parseInt(spot.trim());
        } catch (NumberFormatException e) {
            ChunkComfort.LOGGER.warn("Candle spot {} is not a number in config entry: {}", spot.trim(), line);
            return null;
        }
        if (number < 1 || number > StatueType.MAX_SLOTS) {
            ChunkComfort.LOGGER.warn("Candle spot {} is not between 1 and {} in config entry: {}", number, StatueType.MAX_SLOTS, line);
            return null;
        }
        return new Requirement(block, number - 1);
    }

    /** A statue id from the config, with or without "chunkcomfort:". Returns null (and logs why) if it isn't a statue. */
    @Nullable
    private static Block parseStatue(String statueId, String line) {
        statueId = statueId.trim();
        if (!statueId.contains(":")) statueId = ChunkComfort.MODID + ":" + statueId;

        Block block = Block.getBlockFromName(statueId);
        if (!(block instanceof BlockStatue)) {
            ChunkComfort.LOGGER.warn("Unknown statue {} in config entry: {}", statueId, line);
            return null;
        }
        return block;
    }

    /**
     * Parses Statue Disabled Candle Spots: "<statue>,[1,3,6,8]", one line per statue.
     * Call after comfortEffects and the blacklist are parsed, so spots they use can be reported:
     * those keep taking a candle (see isSlotEnabled).
     */
    public static void reloadDisabledSlots(String[] entries) {
        DISABLED_SLOTS.clear();
        if (entries == null) return;

        for (String line : entries) {
            if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) continue;

            int comma = line.indexOf(',');
            if (comma < 0) {
                ChunkComfort.LOGGER.warn("Statue Disabled Candle Spots entry needs a statue and spots, like guardian_statue,[1,3]: {}", line);
                continue;
            }
            Block block = parseStatue(line.substring(0, comma), line);
            if (block == null) continue;

            Set<Integer> disabled = DISABLED_SLOTS.computeIfAbsent(block, k -> new TreeSet<>());
            for (String spot : line.substring(comma + 1).replace("[", "").replace("]", "").split(",")) {
                if (spot.trim().isEmpty()) continue;
                int number;
                try {
                    number = Integer.parseInt(spot.trim());
                } catch (NumberFormatException e) {
                    ChunkComfort.LOGGER.warn("Candle spot {} is not a number in Statue Disabled Candle Spots entry: {}", spot.trim(), line);
                    continue;
                }
                if (number < 1 || number > StatueType.MAX_SLOTS) {
                    ChunkComfort.LOGGER.warn("Candle spot {} is not between 1 and {} in Statue Disabled Candle Spots entry: {}",
                            number, StatueType.MAX_SLOTS, line);
                    continue;
                }
                // Debug only: the default config lists every spot and relies on effect spots overriding it
                if (isEffectSlot(block, number - 1)) {
                    ChunkComfort.LOGGER.debug("Candle spot {} on {} is used by a Comfort Effects or Comfort Potion Blacklist entry, so it stays enabled: {}",
                            number, block.getRegistryName(), line);
                }
                disabled.add(number - 1);
            }
        }
    }

    /**
     * True if a candle can be placed in this slot. Disabled spots take no candle, unless an
     * effect uses the spot: the effect config wins over the disabled list.
     */
    public static boolean isSlotEnabled(Block statue, int slot) {
        Set<Integer> disabled = DISABLED_SLOTS.get(statue);
        return disabled == null || !disabled.contains(slot) || isEffectSlot(statue, slot);
    }

    public static void addSlotEffect(Requirement requirement, SlotEffect effect) {
        SLOTS.computeIfAbsent(requirement.statue, k -> new TreeMap<>())
                .computeIfAbsent(requirement.slot, k -> new ArrayList<>())
                .add(effect);
    }

    /** Key for a lit candle (statue + slot), as collected from the statues in a comfort zone. */
    public static int slotKey(Block statue, int slot) {
        return Block.getIdFromBlock(statue) * 32 + slot;
    }

    /** True if the entry needs no statue, or its candle is lit in the comfort zone. */
    public static boolean isLit(@Nullable Requirement requirement, Set<Integer> litSlots) {
        return requirement == null || litSlots.contains(slotKey(requirement.statue, requirement.slot));
    }

    public static void reloadCandles(String[] items) {
        CANDLE_ITEMS.clear();
        if (items == null) return;

        for (String id : items) {
            if (id == null || id.trim().isEmpty()) continue;
            Item item = Item.getByNameOrId(id.trim());
            if (item != null) CANDLE_ITEMS.add(item);
        }
    }

    /** A Statue Candle Item, or another mod's candle listed as an alias in Candle Colors. */
    public static boolean isCandle(ItemStack stack) {
        return !stack.isEmpty() && (CANDLE_ITEMS.contains(stack.getItem()) || CandleVariantRegistry.isAlias(stack));
    }

    /** Parses Statue Candle Heights: "<statue>=<candle_spot>,<height>", one line per spot. */
    public static void reloadCandleHeights(String[] entries) {
        CANDLE_HEIGHTS.clear();
        if (entries == null) return;

        for (String line : entries) {
            if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) continue;

            String[] parts = line.split("[=,]");
            if (parts.length != 3) {
                ChunkComfort.LOGGER.warn("Statue Candle Heights entry needs a statue, spot and height, like healer_statue=3,2: {}", line);
                continue;
            }
            Requirement spot = parseRequirement(parts[0], parts[1], line);
            if (spot == null) continue;

            double height;
            try {
                height = Double.parseDouble(parts[2].trim());
            } catch (NumberFormatException e) {
                ChunkComfort.LOGGER.warn("Candle height {} is not a number in Statue Candle Heights entry: {}", parts[2].trim(), line);
                continue;
            }
            if (height <= 0 || height > MAX_CANDLE_HEIGHT) {
                ChunkComfort.LOGGER.warn("Candle height {} must be above 0 and at most {} in Statue Candle Heights entry: {}",
                        height, MAX_CANDLE_HEIGHT, line);
                continue;
            }
            CANDLE_HEIGHTS.computeIfAbsent(((BlockStatue) spot.statue).type, k -> new HashMap<>()).put(spot.slot, height);
        }
    }

    /** The configured wax height of a candle spot (pixels), or null to use the statue layout's height. */
    @Nullable
    public static Double getCandleHeight(StatueType type, int slot) {
        Map<Integer, Double> heights = CANDLE_HEIGHTS.get(type);
        return heights == null ? null : heights.get(slot);
    }

    /** The slots (0-based, in order) that have an effect on this statue. */
    public static Set<Integer> getEffectSlots(Block statue) {
        Map<Integer, List<SlotEffect>> slots = SLOTS.get(statue);
        return slots == null ? Collections.emptySet() : slots.keySet();
    }

    /** True if a candle in this slot does something (and burns with a flame). */
    public static boolean isEffectSlot(Block statue, int slot) {
        return getEffectSlots(statue).contains(slot);
    }

    public static List<SlotEffect> getSlotEffects(Block statue, int slot) {
        Map<Integer, List<SlotEffect>> slots = SLOTS.get(statue);
        if (slots == null) return Collections.emptyList();
        return slots.getOrDefault(slot, Collections.emptyList());
    }
}
