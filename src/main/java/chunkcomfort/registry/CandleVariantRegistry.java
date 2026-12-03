package chunkcomfort.registry;

import chunkcomfort.ChunkComfort;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.oredict.OreDictionary;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Coloured statue candles from the Candle Colors config:
 *   chunkcomfort:candle@<meta>=[<alias item>,<hex colour>,<dye>]
 *
 * The colour tints the candle's wax (item and in a statue). An alias is a candle from another
 * mod that counts as this candle: it can go in a statue and is drawn there in this colour.
 * The dye makes the crafting recipe: plain candle + dye = this candle.
 */
public class CandleVariantRegistry {

    public static final int WHITE = 0xFFFFFF;

    public static class Variant {
        public final int meta;
        public final int color;
        public final String dye;
        @Nullable public final Item alias;
        public final int aliasMeta; // -1 = any meta
        public final String line;

        Variant(int meta, int color, String dye, @Nullable Item alias, int aliasMeta, String line) {
            this.meta = meta;
            this.color = color;
            this.dye = dye;
            this.alias = alias;
            this.aliasMeta = aliasMeta;
            this.line = line;
        }

        boolean isAlias(ItemStack stack) {
            return alias != null && stack.getItem() == alias && (aliasMeta < 0 || stack.getMetadata() == aliasMeta);
        }
    }

    // Candle meta -> variant, in meta order (creative tab / JEI order)
    private static final Map<Integer, Variant> VARIANTS = new TreeMap<>();

    public static void reload(String[] entries) {
        VARIANTS.clear();
        if (entries == null) return;

        for (String line : entries) {
            if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) continue;
            try {
                Variant variant = parse(line.trim());
                if (variant == null) continue;
                if (VARIANTS.put(variant.meta, variant) != null) {
                    ChunkComfort.LOGGER.warn("Candle Colors has candle meta {} twice, the last one wins: {}", variant.meta, line);
                }
            } catch (Exception e) {
                ChunkComfort.LOGGER.warn("Could not read Candle Colors entry: {}", line, e);
            }
        }
    }

    @Nullable
    private static Variant parse(String line) {
        int eq = line.indexOf('=');
        if (eq < 0) {
            ChunkComfort.LOGGER.warn("Candle Colors entry needs the form chunkcomfort:candle@<meta>=[<alias>,<color>,<dye>]: {}", line);
            return null;
        }

        String left = line.substring(0, eq).trim();
        int at = left.lastIndexOf('@');
        String id = at < 0 ? left : left.substring(0, at).trim();
        if (!id.equals(ChunkComfort.MODID + ":candle") && !id.equals("candle")) {
            ChunkComfort.LOGGER.warn("Candle Colors entries must start with chunkcomfort:candle@<meta>: {}", line);
            return null;
        }
        int meta;
        try {
            meta = at < 0 ? -1 : Integer.parseInt(left.substring(at + 1).trim());
        } catch (NumberFormatException e) {
            meta = -1;
        }
        // Meta 0 is the plain candle
        if (meta < 1 || meta > Short.MAX_VALUE) {
            ChunkComfort.LOGGER.warn("Candle Colors meta must be a number from 1 to {}: {}", Short.MAX_VALUE, line);
            return null;
        }

        String[] parts = line.substring(eq + 1).trim().replace("[", "").replace("]", "").split(",", -1);
        if (parts.length != 3) {
            ChunkComfort.LOGGER.warn("Candle Colors entry needs 3 values in [<alias>,<color>,<dye>] (leave the alias empty for none): {}", line);
            return null;
        }

        int color;
        try {
            String hex = parts[1].trim().replace("#", "").replace("0x", "").replace("0X", "");
            color = Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            ChunkComfort.LOGGER.warn("Candle Colors colour {} is not a hex colour like #B02E26: {}", parts[1].trim(), line);
            return null;
        }

        Item alias = null;
        int aliasMeta = -1;
        String aliasSpec = parts[0].trim();
        if (!aliasSpec.isEmpty() && !aliasSpec.equalsIgnoreCase("none")) {
            int aliasAt = aliasSpec.lastIndexOf('@');
            String aliasId = aliasAt < 0 ? aliasSpec : aliasSpec.substring(0, aliasAt).trim();
            alias = Item.getByNameOrId(aliasId);
            if (alias == null) {
                // A missing optional mod is normal (the defaults name Quark), only an unknown item of a loaded mod is a mistake
                String mod = aliasId.contains(":") ? aliasId.substring(0, aliasId.indexOf(':')) : "minecraft";
                if (Loader.isModLoaded(mod)) {
                    ChunkComfort.LOGGER.warn("Candle Colors alias {} is not an item: {}", aliasId, line);
                } else {
                    ChunkComfort.LOGGER.debug("Candle Colors alias {} skipped, {} is not loaded", aliasId, mod);
                }
            } else if (aliasAt >= 0) {
                try {
                    aliasMeta = Integer.parseInt(aliasSpec.substring(aliasAt + 1).trim());
                } catch (NumberFormatException e) {
                    ChunkComfort.LOGGER.warn("Candle Colors alias meta is not a number, any meta counts: {}", line);
                }
            }
        }

        return new Variant(meta, color, parts[2].trim(), alias, aliasMeta, line);
    }

    /**
     * The crafting ingredient for a dye entry: "minecraft:dye@1" (item, optional meta) or an ore
     * dictionary name ("dyeRed" or "ore:dyeRed"). Null (and logged) when it can't be found.
     */
    @Nullable
    public static Object parseIngredient(Variant variant) {
        String spec = variant.dye;
        if (spec.isEmpty()) return null;

        if (spec.startsWith("ore:") || !spec.contains(":")) {
            String ore = spec.startsWith("ore:") ? spec.substring(4) : spec;
            if (!OreDictionary.doesOreNameExist(ore)) {
                ChunkComfort.LOGGER.warn("Candle Colors dye {} is not an ore dictionary name, no recipe for candle meta {}: {}",
                        ore, variant.meta, variant.line);
                return null;
            }
            return ore;
        }

        int at = spec.lastIndexOf('@');
        Item item = Item.getByNameOrId(at < 0 ? spec : spec.substring(0, at));
        if (item == null) {
            ChunkComfort.LOGGER.warn("Candle Colors dye {} is not an item, no recipe for candle meta {}: {}", spec, variant.meta, variant.line);
            return null;
        }
        int meta = OreDictionary.WILDCARD_VALUE;
        if (at >= 0) {
            try {
                meta = Integer.parseInt(spec.substring(at + 1).trim());
            } catch (NumberFormatException e) {
                ChunkComfort.LOGGER.warn("Candle Colors dye meta is not a number, any meta counts: {}", variant.line);
            }
        }
        return new ItemStack(item, 1, meta);
    }

    public static Collection<Variant> getVariants() {
        return VARIANTS.values();
    }

    public static boolean isVariant(int meta) {
        return VARIANTS.containsKey(meta);
    }

    /** True if this stack is another mod's candle listed as an alias. */
    public static boolean isAlias(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (Variant variant : VARIANTS.values()) {
            if (variant.isAlias(stack)) return true;
        }
        return false;
    }

    /** Wax colour (0xRRGGBB) of a candle stack: its own variant, or the variant it is an alias of. White if none. */
    public static int getColor(ItemStack stack) {
        if (stack.isEmpty()) return WHITE;
        if (stack.getItem() == ModContent.CANDLE) {
            Variant variant = VARIANTS.get(stack.getMetadata());
            return variant != null ? variant.color : WHITE;
        }
        for (Variant variant : VARIANTS.values()) {
            if (variant.isAlias(stack)) return variant.color;
        }
        return WHITE;
    }
}
