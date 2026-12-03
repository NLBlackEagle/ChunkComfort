package chunkcomfort.statue;

import chunkcomfort.registry.CandleVariantRegistry;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/**
 * The statue candle. Meta 0 is the plain candle; the other metas are the coloured candles
 * from Candle Colors (CandleVariantRegistry), all drawn with the same model and tinted.
 */
public class ItemCandle extends Item {

    public ItemCandle() {
        setHasSubtypes(true);
        setMaxDamage(0);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!isInCreativeTab(tab)) return;
        items.add(new ItemStack(this));
        for (CandleVariantRegistry.Variant variant : CandleVariantRegistry.getVariants()) {
            items.add(new ItemStack(this, 1, variant.meta));
        }
    }

    /** item.chunkcomfort.candle.<meta> when the lang file names that colour, otherwise the plain candle name. */
    @Override
    @SuppressWarnings("deprecation")
    public String getTranslationKey(ItemStack stack) {
        int meta = stack.getMetadata();
        if (meta > 0) {
            String key = getTranslationKey() + "." + meta;
            if (net.minecraft.util.text.translation.I18n.canTranslate(key + ".name")) return key;
        }
        return getTranslationKey();
    }
}
