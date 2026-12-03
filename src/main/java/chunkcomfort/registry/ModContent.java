package chunkcomfort.registry;

import chunkcomfort.ChunkComfort;
import chunkcomfort.config.ForgeConfigHandler;
import chunkcomfort.hearth.BlockHearth;
import chunkcomfort.hearth.TileEntityHearth;
import chunkcomfort.statue.BlockStatue;
import chunkcomfort.statue.ItemCandle;
import chunkcomfort.statue.StatueType;
import chunkcomfort.statue.TileEntityStatue;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import java.util.ArrayList;
import java.util.List;

/** Blocks, items and tile entities added by ChunkComfort (statues, candles and the hearth). */
@Mod.EventBusSubscriber(modid = ChunkComfort.MODID)
public class ModContent {

    public static final List<BlockStatue> STATUES = new ArrayList<>();
    public static Item CANDLE;
    public static Block REDSTONE_HEARTH;

    public static final CreativeTabs TAB = new CreativeTabs(ChunkComfort.MODID) {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(CANDLE);
        }
    };

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        for (StatueType type : StatueType.values()) {
            BlockStatue statue = new BlockStatue(type);
            statue.setRegistryName(ChunkComfort.MODID, type.name);
            statue.setTranslationKey(ChunkComfort.MODID + "." + type.name);
            statue.setCreativeTab(TAB);
            STATUES.add(statue);
            event.getRegistry().register(statue);
        }

        REDSTONE_HEARTH = new BlockHearth()
                .setRegistryName(ChunkComfort.MODID, "redstone_hearth")
                .setTranslationKey(ChunkComfort.MODID + ".redstone_hearth")
                .setCreativeTab(TAB);
        event.getRegistry().register(REDSTONE_HEARTH);

        GameRegistry.registerTileEntity(TileEntityStatue.class, new ResourceLocation(ChunkComfort.MODID, "statue"));
        GameRegistry.registerTileEntity(TileEntityHearth.class, new ResourceLocation(ChunkComfort.MODID, "hearth"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (BlockStatue statue : STATUES) {
            event.getRegistry().register(new ItemBlock(statue).setRegistryName(statue.getRegistryName()));
        }

        event.getRegistry().register(new ItemBlock(REDSTONE_HEARTH).setRegistryName(REDSTONE_HEARTH.getRegistryName()));

        CANDLE = new ItemCandle()
                .setRegistryName(ChunkComfort.MODID, "candle")
                .setTranslationKey(ChunkComfort.MODID + ".candle")
                .setCreativeTab(TAB);
        event.getRegistry().register(CANDLE);
    }

    /**
     * Coloured candles from Candle Colors: plain candle + dye. Built from the config at startup,
     * so new colours or dyes need a restart (colours and aliases reload live).
     */
    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        // Items of every mod exist by now, so aliases and dyes resolve
        CandleVariantRegistry.reload(ForgeConfigHandler.server.candleColors);
        ResourceLocation group = new ResourceLocation(ChunkComfort.MODID, "candle_dyeing");

        for (CandleVariantRegistry.Variant variant : CandleVariantRegistry.getVariants()) {
            Object dye = CandleVariantRegistry.parseIngredient(variant);
            if (dye == null) continue;
            IRecipe recipe = new ShapelessOreRecipe(group, new ItemStack(CANDLE, 1, variant.meta), new ItemStack(CANDLE, 1, 0), dye);
            recipe.setRegistryName(new ResourceLocation(ChunkComfort.MODID, "candle_" + variant.meta));
            event.getRegistry().register(recipe);
        }
    }
}
