package chunkcomfort.config;


import chunkcomfort.ChunkComfort;
import chunkcomfort.chunk.AreaComfortCalculator;
import chunkcomfort.handlers.ChunkComfortClientTooltipHandler;
import chunkcomfort.player.PlayerComfortManager;
import chunkcomfort.registry.*;
import net.minecraft.block.Block;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.HashSet;
import java.util.Set;

@Config(modid = ChunkComfort.MODID)
public class ForgeConfigHandler {

    @Config.Name("Server Options")
    public static final ServerConfig server = new ServerConfig();

    @Config.Name("Comfort Effect Display Style")
    public static final DisplayConfig display = new DisplayConfig();

    public static class DisplayConfig {

        @Config.Comment({
                "List the active, locked and blocked comfort effects in the tooltip when hovering the Comfort icon in the inventory",
                "Client side: each player's own config decides"
        })
        @Config.Name("Inventory Hover Tooltip")
        public boolean inventoryHoverTooltip = true;

        @Config.Comment({
                "Show active comfort effects like beacon effects: in the inventory effect list and on the HUD (blue beacon frame),",
                "(no potion particles either way). Off = the effects are hidden and only listed in the hover tooltip",
                "Server side: the server's config decides for all players"
        })
        @Config.Name("Beacon Style")
        public boolean beaconStyle = true;
    }

    public static class ServerConfig {

        //Global Settings

        @Config.Comment({
                "Enable boss bar based comfort blocking",
                "If disabled, boss bars will not affect environment comfort logic"
        })
        @Config.Name("Enable Boss Bar Comfort Blocking")
        public boolean enableBossBarDetection = true;

        @Config.Comment({
                "Set this to true if you do not want wine from the mod rustic to have a effect on hidden potions",
                "and the comfort"
        })
        @Config.Name("Rustic Wine Comfort Blacklist")
        public boolean stopRusticWine = true;

        @Config.Comment("Require shelter from sky for comfort (true/false).")
        @Config.Name("Shelter Requirement (No Skylight)")
        public boolean requireShelter = true;

        @Config.Comment({
                "Require standing in a hearth's comfort zone for comfort (true/false).",
                "Which blocks count as a hearth is set in Fire Blocks, default the Redstone Hearth.",
                "A hearth placed within the radius of an older hearth joins that zone instead of making its own.",
                "When false, the comfort area follows the player instead of a hearth."
        })
        @Config.Name("Fire Requirement")
        public boolean requireFire = true;

        @Config.Comment("Minimum light level required for comfort (0-15).")
        @Config.RangeInt(min = 0, max = 15)
        @Config.Name("Minimum Light Level")
        public int minLightLevel = 7;

        @Config.Comment({
                "Vertical range (in blocks) of a hearth's comfort zone, measured from the hearth's Y position",
                "The player must be within this height of the hearth, and entities are counted within it",
                "Default 24 (48 blocks total)"
        })
        @Config.RangeInt(min = 1, max = 128)
        @Config.Name("Fire Scan Vertical Range")
        public int fireScanVerticalRange = 24;

        @Config.Comment({
                "Chunk radius of a hearth's comfort zone, recommended to leave this default.",
                "The zone is centred on the hearth's chunk, not on the player.",
                "0 = only the hearth's chunk",
                "1 = 3x3 chunks",
                "2 = 5x5 chunks",
                "3 = 7x7 chunks",
                "Bigger zones take longer to count and let hearths block each other from further away."
        })
        @Config.RangeInt(min = 0, max = 3)
        public int chunkRadius = 1;

        @Config.Comment({
                "Player comfort check interval (ticks)",
                "20 = 1 second"
        })
        @Config.RangeInt(min = 20, max = 2000)
        public int comfortCheckInterval = 100;

        @Config.Comment("Enable temperature as a comfort requirement (true/false).")
        @Config.Name("Enable SimpleDifficulty Temperature Comfort Requirement")
        public boolean enableTemperatureComfort = true;

        @Config.Comment({
                "Minimum player temperature (inclusive) required for comfort activation.",
                "Negative values = colder than default, positive = warmer than default",
                "Defaults are set to Hypothermia -1.0 and Hyperthermia 1.0"
        })
        @Config.Name("Minimum Comfort Temperature")
        public double minComfortTemperature = -1.0;

        @Config.Comment({
                "Maximum player temperature (inclusive) allowed for comfort activation."
        })
        @Config.Name("Maximum Comfort Temperature")
        public double maxComfortTemperature = 1.0;

        //Comfort Entries

        @Config.Comment({"Blocks that count as a hearth (comfort anchor) for the Fire Requirement.", "Default is the Redstone Hearth, which gives light but no heat (unlike real fire with SimpleDifficulty).", "Supports metadata via @: e.g. minecraft:campfire@1 matches only meta 1, minecraft:campfire matches all variants"})
        @Config.Name("Fire Blocks")
        public String[] fireBlocks = new String[]{
                "chunkcomfort:redstone_hearth",
                "chunkcomfort:fancy_redstone_hearth"
        };

        @Config.Comment({"Items that count as fire starters (tooltip only).", "Empty by default since the hearth is placed, not lit. Add e.g. minecraft:flint_and_steel if you put fire in Fire Blocks."})
        @Config.Name("Fire Source Items")
        public String[] fireSourceItems = new String[] {};

        @Config.Comment({
                "Biome comfort modifiers",
                "Format: <biome>,<modifier>",
                "Example: minecraft:plains,5  or  minecraft:desert,-3"
        })
        @Config.Name("Biome Comfort Modifiers")
        public String[] biomeComfortModifiers = new String[]{};

        @Config.Name("Custom Spawn Eggs")
        @Config.Comment({
                "Format: <entity_registry_name>=<spawn_egg_item>,<nbt_path>",
                "Example: lycanitesmobs:roc=lycanitesmobs:avianspawn,CreatureInfoSpawnEgg.creaturename",
                "This allows the mod to recognize Lycanites spawn eggs for comfort calculations."
        })
        public String[] customSpawnEggs = new String[] {
                "lycanitesmobs:roc=lycanitesmobs:avianspawn,CreatureInfoSpawnEgg.creaturename",
                "lycanitesmobs:morock=lycanitesmobs:dragonspawn,CreatureInfoSpawnEgg.creaturename"
        };


        @Config.Comment({
                "Block Comfort Entries",
                "Format: <block>,<value>,<group>,<block_limit>",
                "Example: minecraft:crafting_table,10,workstation,10",
                "This will make it so you can add up to 10 crafting_tables each giving 10 points,",
                "any extra crafting_tables added won't give points. Also if the group limit of",
                "workstations is 5 then it only counts up to 50 points in total.",
                "Note: do not add materials/entities here that can despawn as these blocks are cached"
        })
        @Config.Name("Block Comfort Entries")
        public String[] blockComfortEntries = new String[]{
                // Furniture (cheap/low points)
                "minecraft:bookshelf,2,furniture,25",
                "minecraft:bed,8,furniture,5",

                // Workstations (functional blocks)
                "minecraft:crafting_table,2,workstation,5",
                "minecraft:furnace,1,workstation,5",
                "minecraft:cauldron,3,workstation,5",
                "minecraft:brewing_stand,10,workstation,1",
                "minecraft:anvil,5,workstation,2",

                // Enchanting (rare, late-game goal)
                "minecraft:enchanting_table,25,enchanting,1",

                // Luxury / decorative (low-per-block)
                "minecraft:jukebox,4,luxury,3",
                "minecraft:armor_stand,5,luxury,10",
                "minecraft:painting,1,luxury,25",
                "minecraft:item_frame,1,luxury,15",
                "minecraft:carpet,1,luxury,25",
                "minecraft:banner,3,luxury,10",
                "minecraft:flower_pot,1,luxury,10",

                // Collectibles
                "minecraft:skull,1,collectibles,10",
                "minecraft:dragon_egg,20,collectibles,1",
                "minecraft:beacon,20,collectibles,1",

                // Statues (each statue counts once; its candles give no comfort)
                "chunkcomfort:artisan_statue,10,statues,1",
                "chunkcomfort:fortune_statue,10,statues,1",
                "chunkcomfort:wind_statue,10,statues,1",
                "chunkcomfort:guardian_statue,10,statues,1",
                "chunkcomfort:elements_statue,10,statues,1",
                "chunkcomfort:arcane_statue,10,statues,1",
                "chunkcomfort:warrior_statue,10,statues,1",
                "chunkcomfort:healer_statue,10,statues,1",

                // Lightsources (small contribution)
                "minecraft:torch,1,lightsources,20",
                "minecraft:redstone_torch,1,lightsources,20",
                "minecraft:redstone_lamp,1,lightsources,20"

        };

        @Config.Comment({
                "Block ID aliases",
                "Allows multiple block IDs to be treated as one logical block in configs.",
                "Example: minecraft:banner=minecraft:standing_banner,minecraft:wall_banner",
                "Using 'minecraft:banner' will match both banner variants."
        })
        @Config.Name("Block ID aliases")
        public String[] blockAliases = new String[] {
                "minecraft:banner=minecraft:standing_banner,minecraft:wall_banner",
                "minecraft:redstone_lamp=minecraft:lit_redstone_lamp,minecraft:redstone_lamp"
        };

        @Config.Comment({
                "Have living entities wander around your base to boost comfort!",
                "Format: <entity>,<value>,<group>,<entity_limit>,<optional_nbt>",
                "Example: minecraft:ocelot,2,pets,5,{CatType:*,OwnerUUID:*}",
                "Example: minecraft:parrot,2,birds,5",
                "Rules: * is wildcard, {},{} equals {} or {}, a singular {} = no nbt check",
                "{!CatType:1} means it can't have CatType1, {OwnerUUID:'*-*'} will check for - in the OwnerUUID",
                "{OwnerUUID:'*-*'} basically means tamed for practically all entities including modded ones.",
                "Disclaimer: Do not add multiple entities of the same type!"
        })
        @Config.Name("Living Comfort Entries")
        public String[] livingComfortEntries = new String[]{
                "minecraft:villager,1,villagers,10,{Profession:5}",
                "minecraft:ocelot,4,pets,2,{!CatType:0,OwnerUUID:'*-*'}",
                "minecraft:parrot,1,pets,3,{OwnerUUID:'*-*'}",
                "minecraft:wolf,4,pets,2,{OwnerUUID:'*-*'}",
                "minecraft:horse,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:pig,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:donkey,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:mule,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:llama,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:skeleton_horse,2,pets,1,{OwnerUUID:'*-*'}",
                "minecraft:squid,1,farm,5,{}",
                "minecraft:sheep,1,farm,5,{}",
                "minecraft:cow,1,farm,5,{}",
                "minecraft:chicken,1,farm,5,{}",
                "minecraft:mooshroom,5,farm,1,{}"
        };

        @Config.Comment({
                "Give your pets names for extra comfort!",
                "Format: <entity>,<name|name2|etc>,<points>"
        })
        @Config.Name("Additional Comfort Names")
        public String[] livingTooltipEntries = new String[]{
                "minecraft:ocelot,'Dilly|Skully|Gizmo',1",
                "minecraft:parrot,'Eagle|BaldEagle|Heaven',1",
                "minecraft:pig,'Technoblade',1",
                "minecraft:wolf,'Stitch|Lyn',1",
                "minecraft:donkey,'Donkey',1",
                "minecraft:villager,'ijsbrand',1",
                "minecraft:squid,'Octo',5"

        };

        @Config.Comment({
                "Pet a entity to gain a temporary comfort boost.",
                "Format: <entity>,<comfort_boost>,<entities_pettable>,<boost_seconds>,<boost_cooldown>,<tamed>,<owner_only>,<requires_comfort_activation>",
                "Example: minecraft:ocelot,2,3,pets,60,360,true,true,true",
                "This would boost the owner comfort by 2 points for 1 minute if all minimal comfort requirements are met",
                "such as fire, shelter, etc. The ocelot must be tamed by said owner which can pet the ocelot every 300 seconds.",
                "In this case 3 different ocelots can be petted for a maximum boost of 6 comfort points",
                "It is recommended to keep <entities_pettable> the same as <entity_limit> from Living Comfort Entries"
        })
        @Config.Name("Comfort Petting Entries")
        public String[] pettingComfortEntries = new String[]{
                "minecraft:ocelot,3,2,300,600,true,true,true",
                "minecraft:wolf,3,2,300,600,true,true,true",
                "minecraft:parrot,1,3,300,1200,true,true,true",
                "minecraft:horse,2,1,300,600,true,true,true",
                "minecraft:donkey,1,1,300,600,true,true,true",
                "minecraft:mule,1,1,300,600,true,true,true",
                "minecraft:llama,1,1,300,600,true,true,true",
                "minecraft:skeleton_horse,3,1,300,1200,true,true,true"
        };

        @Config.Comment({
                "Maximum allowed points per comfort group",
                "Format: <group>,<limit>",
                "Example: furniture,10"
        })
        @Config.Name("Group Comfort Limits")
        public String[] groupLimits = new String[]{
                "furniture,90",
                "workstation,50",
                "enchanting,25",
                "luxury,175",
                "lightsources,20",
                "pets,15",
                "collectibles,50",
                "statues,80",
                "villagers,10",
                "farm,10"
        };

        @Config.Comment({
                "Comfort tier effects. Optionally add a statue and candle spot (1-19): the effect then only runs while that",
                "candle has a candle in it, on a statue of that type in the comfort zone. Spots used here (and in the",
                "Comfort Potion Blacklist) are the statue's effect spots; only those burn with a flame. The other spots are decorative.",
                "Format: <comfort>,[[<potion>,<amplifier>],[<potion>,<amplifier>,<statue>,<candle_spot>]]",
                "Example: 10,[[minecraft:speed,0],[minecraft:regeneration,0,chunkcomfort:healer_statue,7]]"
        })
        public String[] comfortEffects = new String[]{
                "25,[[minecraft:haste,0,chunkcomfort:artisan_statue,1]]",
                "50,[[minecraft:speed,0,chunkcomfort:wind_statue,2],[minecraft:glowing,0,chunkcomfort:arcane_statue,2]]",
                "75,[[minecraft:jump_boost,0,chunkcomfort:wind_statue,3],[minecraft:night_vision,0,chunkcomfort:arcane_statue,3]]",
                "100,[[minecraft:resistance,0,chunkcomfort:guardian_statue,4]]",
                "125,[[minecraft:fire_resistance,0,chunkcomfort:elements_statue,5]]",
                "150,[[minecraft:absorption,0,chunkcomfort:guardian_statue,6]]",
                "175,[[minecraft:strength,0,chunkcomfort:warrior_statue,7],[potioncore:magic_shield,0,chunkcomfort:arcane_statue,7]]",
                "225,[[minecraft:regeneration,0,chunkcomfort:healer_statue,8]]",
                "250,[[minecraft:water_breathing,0,chunkcomfort:elements_statue,9]]",
                "275,[[minecraft:luck,0,chunkcomfort:fortune_statue,10]]",
                "350,[[minecraft:health_boost,0,chunkcomfort:guardian_statue,11],[potioncore:reach,0,chunkcomfort:arcane_statue,11]]",
                "455,[[minecraft:regeneration,1,chunkcomfort:healer_statue,12],[minecraft:luck,1,chunkcomfort:fortune_statue,12]]"
        };

        @Config.Comment({
                "Items that can be placed in a statue candle slot",
                "Format: <item_id>"
        })
        @Config.Name("Statue Candle Items")
        public String[] statueCandleItems = new String[]{
                "chunkcomfort:candle",
                "rustic:candle",
                "rustic:candle_gold"
        };

        @Config.Comment({
                "Candle spots (1-19) that take no candle, one line per statue. A spot used by a Comfort Effects or",
                "Comfort Potion Blacklist entry ignores this list and always takes a candle.",
                "By default every spot is listed, so only the effect spots take a candle. Remove a spot from a",
                "statue's line to let it take a decorative candle (no effect, no flame), or remove the line for all of them.",
                "Candles already in a disabled spot can still be taken out.",
                "Format: <statue>,[<candle_spot>,<candle_spot>,...]",
                "Example: chunkcomfort:guardian_statue,[1,3,6,8]"
        })
        @Config.Name("Statue Disabled Candle Spots")
        public String[] statueDisabledCandleSpots = new String[]{
                "chunkcomfort:artisan_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:fortune_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:wind_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:guardian_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:elements_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:arcane_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:warrior_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]",
                "chunkcomfort:healer_statue,[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19]"
        };

        @Config.Comment({
                "Coloured statue candles. Each line adds chunkcomfort:candle with that meta, tinted with the colour,",
                "crafted from a plain candle + the dye. The alias is a candle from another mod that counts as this",
                "candle: it can be placed in a statue and is drawn there in this colour. Leave the alias empty for none.",
                "Dye: an item (minecraft:dye@1) or an ore dictionary name (dyeRed or ore:dyeRed).",
                "Colours and aliases reload live; new candles, removed candles and dyes need a restart.",
                "Item names come from the lang file (item.chunkcomfort.candle.<meta>.name).",
                "Format: chunkcomfort:candle@<meta>=[<alias_mod:alias_item@alias_meta>,<#hexcolor>,<dye>]",
                "Example: chunkcomfort:candle@15=[quark:candle@14,#B02E26,minecraft:dye@1]"
        })
        @Config.Name("Candle Colors")
        public String[] candleColors = new String[]{
                "chunkcomfort:candle@1=[quark:candle@0,#F9FFFE,minecraft:dye@15]",
                "chunkcomfort:candle@2=[quark:candle@1,#F9801D,minecraft:dye@14]",
                "chunkcomfort:candle@3=[quark:candle@2,#C74EBD,minecraft:dye@13]",
                "chunkcomfort:candle@4=[quark:candle@3,#3AB3DA,minecraft:dye@12]",
                "chunkcomfort:candle@5=[quark:candle@4,#FED83D,minecraft:dye@11]",
                "chunkcomfort:candle@6=[quark:candle@5,#80C71F,minecraft:dye@10]",
                "chunkcomfort:candle@7=[quark:candle@6,#F38BAA,minecraft:dye@9]",
                "chunkcomfort:candle@8=[quark:candle@7,#474F52,minecraft:dye@8]",
                "chunkcomfort:candle@9=[quark:candle@8,#9D9D97,minecraft:dye@7]",
                "chunkcomfort:candle@10=[quark:candle@9,#169C9C,minecraft:dye@6]",
                "chunkcomfort:candle@11=[quark:candle@10,#8932B8,minecraft:dye@5]",
                "chunkcomfort:candle@12=[quark:candle@11,#3C44AA,minecraft:dye@4]",
                "chunkcomfort:candle@13=[quark:candle@12,#835432,minecraft:dye@3]",
                "chunkcomfort:candle@14=[quark:candle@13,#5E7C16,minecraft:dye@2]",
                "chunkcomfort:candle@15=[quark:candle@14,#B02E26,minecraft:dye@1]",
                "chunkcomfort:candle@16=[quark:candle@15,#1D1D21,minecraft:dye@0]"
        };

        @Config.Comment({
                "Candle height (wax, in pixels) per candle spot, overriding the statue's layout. One line per spot.",
                "Client side: each player's own config decides how candles are drawn and aimed at.",
                "Format: <statue>=<candle_spot>,<height>",
                "Example: healer_statue=3,2.5"
        })
        @Config.Name("Statue Candle Heights")
        public String[] statueCandleHeights = new String[]{};

        @Config.Comment({
                "Dimension blacklist (comfort disabled in these dimensions)",
                "Format: <dimension_id>",
                "Example: the_nether",
                "Use /chunkcomfort biome to check dimension/biome_id"
        })
        @Config.Name("Dimension Blacklist")
        public String[] dimensionBlacklist = new String[]{
                "the_nether"
        };

        @Config.Comment({
                "Biome blacklist (comfort disabled in these biomes)",
                "Format: <biome_id>",
                "Example: minecraft:hell"
        })
        @Config.Name("Biome Blacklist")
        public String[] biomeBlacklist = new String[]{
                "minecraft:hell"
        };

        @Config.Comment({
                "Potion blacklist per comfort tier. Optionally add a statue and candle spot (1-19): the potion is then only",
                "negated while that candle has a candle in it, on a statue of that type in the comfort zone.",
                "Use a comfort value from Comfort Effects, so statues can show the Comfort tier it unlocks at.",
                "Format: <min_comfort>,[[<potion>],[<potion>,<statue>,<candle_spot>]]",
                "Example: 50,[[minecraft:poison]]",
                "Example: 100,[[minecraft:wither],[minecraft:mining_fatigue,chunkcomfort:artisan_statue,1]]"
        })
        @Config.Name("Comfort Potion Blacklist")
        public String[] comfortPotionBlacklist = new String[]{
                "100,[[minecraft:slowness,chunkcomfort:wind_statue,4]]",
                "150,[[minecraft:unluck,chunkcomfort:fortune_statue,6]]",
                "225,[[minecraft:nausea,chunkcomfort:healer_statue,8],[lycanitesmobs:insomnia,chunkcomfort:arcane_statue,8]]",
                "250,[[minecraft:blindness,chunkcomfort:arcane_statue,9]]",
                "275,[[minecraft:poison,chunkcomfort:healer_statue,10],[lycanitesmobs:instability,chunkcomfort:arcane_statue,10]]",
                "350,[[minecraft:instant_damage,chunkcomfort:guardian_statue,11],[minecraft:mining_fatigue,chunkcomfort:artisan_statue,11]]",
                "455,[[minecraft:weakness,chunkcomfort:warrior_statue,12],[minecraft:wither,chunkcomfort:healer_statue,12]]"
        };




        @Config.Comment("Percentage chance for messages from Comfort Waking Messages to display after waking up in-game")
        @Config.RangeInt(min = 0, max = 100)
        @Config.Name("Comfort Waking Messages Percentage")
        public int messagePercentage = 100;

        @Config.Comment({
                "Syntax: <comfort-min>,<comfort-max>,<message>",
                "These messages will be displayed randomly after you slept in-game with a",
                "% chance configured in Comfort Waking Messages Percentage",
                "Each message has a min-max comfort requirement for it to display.",
                "0,0 is an exception and will show when the base requirements are not met."
        })
        @Config.Name("Comfort Waking Messages")
        public String[] stagedMessages = new String[]{
                "0,0,chunkcomfort.config.message.1",
                "0,0,chunkcomfort.config.message.2",
                "1,10,chunkcomfort.config.message.3",
                "10,30,chunkcomfort.config.message.4",
                "30,60,chunkcomfort.config.message.5",
                "60,100,chunkcomfort.config.message.6",
                "100,150,chunkcomfort.config.message.7",
                "150,200,chunkcomfort.config.message.8",
                "200,250,chunkcomfort.config.message.9",
                "250,300,chunkcomfort.config.message.10",
                "300,350,chunkcomfort.config.message.11",
                "350,425,chunkcomfort.config.message.12",
                "425,450,chunkcomfort.config.message.13"
        };
    }

    public static void reloadRegistries() {

        try { DimensionBiomeBlacklistRegistry.reload(server.dimensionBlacklist,server.biomeBlacklist); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Dimension and Biome Blacklist", e); }

        // Statue candle spots are filled in by the blacklist and comfortEffects (PlayerComfortManager) below
        StatueRegistry.clearSlots();

        try { PotionBlacklistRegistry.reload(server.comfortPotionBlacklist); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Potion Blacklist", e); }

        try { CandleVariantRegistry.reload(server.candleColors); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Candle Colors", e); }

        try { StatueRegistry.reloadCandleHeights(server.statueCandleHeights); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Statue Candle Heights", e); }

        try { StatueRegistry.reloadCandles(server.statueCandleItems); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Statue Candle Items", e); }

        try { FireBlockRegistry.reload(server.fireBlocks); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Fire Blocks", e); }

        try { FireSourceItemRegistry.reload(server.fireSourceItems); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Fire Source Items", e); }

        try { BlockComfortRegistry.reloadAliases(server.blockAliases); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Block Aliases", e); }

        try { BlockComfortRegistry.reload(server.blockComfortEntries); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Block Comfort Entries", e); }

        try { EntityComfortRegistry.reload(server.blockComfortEntries); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Entity Comfort Entries", e); }

        // REASON: both registries share the same blockComfortEntries array. An entry
        // that fails block registration may still be a valid entity (rustic:vase,
        // variedcommodities:chair), and vice versa. Warn only after both have had
        // a chance to claim the entry — if neither registered it, it's genuinely invalid.
        for (String line : server.blockComfortEntries) {
            if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) continue;
            try {
                String id = line.split(",")[0].trim();
                boolean inBlock = BlockComfortRegistry.isRegisteredEntryId(id);
                boolean inEntity = EntityComfortRegistry.getEntityEntryFromId(new net.minecraft.util.ResourceLocation(id)) != null;
                if (!inBlock && !inEntity) {
                    ChunkComfort.LOGGER.warn(
                            "[ChunkComfort] Entry '{}' was not registered as a block or entity — check the ID is correct and the mod is loaded.",
                            id
                    );
                }
            } catch (Exception ignored) {}
        }

        try { CustomSpawnEggRegistry.reload(server.customSpawnEggs); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Custom Spawn Eggs", e); }

        try { LivingComfortRegistry.reload(server.livingComfortEntries); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Living Comfort Entries", e); }

        try { PettingComfortRegistry.loadFromConfig(server.pettingComfortEntries); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Petting Comfort Entries", e); }

        try { BiomeComfortRegistry.reload(server.biomeComfortModifiers); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Biome Comfort Modifiers", e); }

        try { NamedPetComfortRegistry.reload(server.livingTooltipEntries); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Named Pet Comfort Entries", e); }

        PlayerComfortManager.reloadConfig();

        // After comfortEffects and the blacklist, so spots they use can be reported as staying enabled
        try { StatueRegistry.reloadDisabledSlots(server.statueDisabledCandleSpots); }
        catch (Exception e) { ChunkComfort.LOGGER.error("Failed to reload Statue Disabled Candle Spots", e); }

        // Statues show "Unlocked at Comfort <tier>", which is only exact on a tier threshold
        for (PotionBlacklistRegistry.Entry entry : PotionBlacklistRegistry.getEntries()) {
            if (!PlayerComfortManager.isTierThreshold(entry.comfort)) {
                ChunkComfort.LOGGER.warn("Comfort Potion Blacklist comfort {} ({}) is not a Comfort Effects tier, statues will show the next tier above it",
                        entry.comfort, entry.potionId);
            }
        }

        // REASON: these caches feed only the client-side ItemTooltipEvent handler, and
        // refreshGroupTooltips() touches net.minecraft.client.resources.I18n which does not
        // exist on a dedicated server. Gate them on the physical side so the server never
        // links a client-only class during config reload.
        if (net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide().isClient()) {
            ChunkComfortClientTooltipHandler.refreshFireBlocks();
            ChunkComfortClientTooltipHandler.refreshFireSourceItems();
            ChunkComfortClientTooltipHandler.refreshConfiguredBlocks();
            ChunkComfortClientTooltipHandler.refreshGroupLimits();
            ChunkComfortClientTooltipHandler.refreshNonBlockEntities();
            ChunkComfortClientTooltipHandler.refreshGroupTooltips();
            // Candle colours and heights are baked into the statue models
            chunkcomfort.client.StatueClient.onConfigReloaded();
        }

        AreaComfortCalculator.invalidateMaxComfortCache();
        GroupLimitRegistry.reload();

        // REASON: clear cached comfort values so the next tick recalculates with
        // fresh caps. Without this, stale values from before a reload persist in
        // the cache and the client-side render keeps displaying the wrong number.
        PlayerComfortManager.clearComfortCache();



    }

    public static Set<String> getDefinedGroups() {
        Set<String> groups = new HashSet<>();

        collectGroups(groups, server.blockComfortEntries, 2);
        collectGroups(groups, server.livingComfortEntries, 2);
        collectGroups(groups, server.pettingComfortEntries, 2);

        return groups;
    }

    private static void collectGroups(Set<String> out, String[] entries, int groupIndex) {
        if (entries == null) return;

        for (String entry : entries) {
            if (entry == null) continue;

            String[] parts = entry.split(",");
            if (parts.length > groupIndex) {
                out.add(parts[groupIndex].trim());
            }
        }
    }

    @Mod.EventBusSubscriber(modid = ChunkComfort.MODID)
    public static class EventHandler {
        @SubscribeEvent
        public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (event.getModID().equals(ChunkComfort.MODID)) {
                ConfigManager.sync(ChunkComfort.MODID, Config.Type.INSTANCE);
                reloadRegistries();
            }
        }
    }

    public static void initialize() {
        reloadRegistries();
    }
}