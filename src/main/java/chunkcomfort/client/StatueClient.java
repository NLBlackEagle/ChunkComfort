package chunkcomfort.client;

import chunkcomfort.ChunkComfort;
import chunkcomfort.network.NetworkHandler;
import chunkcomfort.network.PacketStatueCandle;
import chunkcomfort.network.PacketCtrlKey;
import chunkcomfort.player.CtrlKeyState;
import chunkcomfort.player.PlayerComfortManager;
import chunkcomfort.registry.CandleVariantRegistry;
import chunkcomfort.registry.StatueRegistry;
import chunkcomfort.statue.BlockStatue;
import chunkcomfort.statue.StatueType;
import chunkcomfort.statue.TileEntityStatue;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Client side of the statues: picking the candle slot the player aims at, the slot
 * highlight, the action bar hint and the candle flames.
 */
@Mod.EventBusSubscriber(modid = ChunkComfort.MODID, value = Side.CLIENT)
public class StatueClient {

    private static int lastHintSlot = -2;
    private static BlockPos lastHintPos = null;
    private static boolean lastHintCtrl = false;
    // The action bar hint waits until this tick after lighting an effect candle, so the server's "you light a candle" text stays up
    private static int hintPausedUntil = 0;
    private static final int LIT_MESSAGE_TICKS = 60;
    // Last Ctrl state sent to the server; null = not sent in this world yet
    private static Boolean sentCtrl = null;

    // The ghost candle and action bar hint only show when the player is this close to the statue (blocks)
    private static final double HINT_RANGE = 2.0;

    /** Call in preInit (client): load candle layouts now and on every resource reload. */
    public static void init() {
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                .registerReloadListener(new StatueLayouts());
    }

    /** After a config reload: candle heights and colours are baked into the statue models, so redraw them. */
    public static void onConfigReloaded() {
        StatueBakedModel.invalidateAll();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != null && mc.renderGlobal != null) mc.renderGlobal.loadRenderers();
    }

    /** Number of usable slots: every candle position in the layout, effect or not. */
    private static int usableSlots(BlockStatue block) {
        return Math.min(StatueLayouts.get(block.type).size(), StatueType.MAX_SLOTS);
    }

    /**
     * The slot the player is looking at (ray traced against each candle box), or -1.
     * filled = true only considers lit slots, false only empty slots.
     */
    public static int getAimedSlot(BlockStatue block, BlockPos pos, IBlockState state, EntityPlayer player, boolean filled) {
        TileEntity te = player.world.getTileEntity(pos);
        if (!(te instanceof TileEntityStatue)) return -1;
        TileEntityStatue statue = (TileEntityStatue) te;

        double reach = Minecraft.getMinecraft().playerController.getBlockReachDistance();
        Vec3d eyes = player.getPositionEyes(1.0F);
        Vec3d end = eyes.add(player.getLook(1.0F).scale(reach));
        EnumFacing facing = state.getValue(BlockStatue.FACING);
        List<StatueLayouts.Slot> layout = StatueLayouts.get(block.type);

        int best = -1;
        double bestDist = Double.MAX_VALUE;

        for (int slot = 0; slot < usableSlots(block); slot++) {
            if (statue.hasCandle(slot) != filled) continue;
            // Disabled spots can't be aimed at to place a candle, so no ghost candle or hint shows there
            if (!filled && !StatueRegistry.isSlotEnabled(block, slot)) continue;

            StatueLayouts.Slot candle = layout.get(slot);
            AxisAlignedBB box = StatueType.candleBox(StatueType.rotate(candle.pos, facing), StatueLayouts.height(block.type, slot)).offset(pos);
            RayTraceResult hit = box.calculateIntercept(eyes, end);
            if (hit == null) continue;

            double dist = hit.hitVec.squareDistanceTo(eyes);
            if (dist < bestDist) {
                bestDist = dist;
                best = slot;
            }
        }
        return best;
    }

    /**
     * The lowest free spot that takes a candle, or -1: where a candle goes when Ctrl-right-clicking
     * the statue without aiming at a spot.
     */
    public static int getAutoFillSlot(BlockStatue block, BlockPos pos, EntityPlayer player) {
        TileEntity te = player.world.getTileEntity(pos);
        if (!(te instanceof TileEntityStatue)) return -1;
        TileEntityStatue statue = (TileEntityStatue) te;
        for (int slot = 0; slot < usableSlots(block); slot++) {
            if (!statue.hasCandle(slot) && StatueRegistry.isSlotEnabled(block, slot)) return slot;
        }
        return -1;
    }

    /** Ctrl-right-click on a statue with a candle (insert) or an empty hand (remove). */
    public static boolean onStatueClicked(BlockStatue block, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand) {
        boolean insert = StatueRegistry.isCandle(player.getHeldItem(hand));
        int slot = getAimedSlot(block, pos, state, player, !insert);
        // Not aiming at a free spot: a candle goes in the lowest free spot
        if (slot < 0 && insert) slot = getAutoFillSlot(block, pos, player);

        // Empty hand, not aiming at a candle: list what this statue's candles do
        if (slot < 0 && !insert) {
            // A candle in the off hand still gets its turn (auto-fill)
            if (hand == EnumHand.MAIN_HAND && StatueRegistry.isCandle(player.getHeldItemOffhand())) return false;
            TileEntity te = player.world.getTileEntity(pos);
            if (!(te instanceof TileEntityStatue)) return false;
            showStatus(block, (TileEntityStatue) te);
            return true;
        }
        if (slot < 0) return false;

        if (insert && StatueRegistry.isEffectSlot(block, slot)) hintPausedUntil = player.ticksExisted + LIT_MESSAGE_TICKS;

        NetworkHandler.INSTANCE.sendToServer(new PacketStatueCandle(pos, slot, insert, hand));
        return true;
    }

    public static void spawnCandleFlames(BlockStatue block, IBlockState state, World world, BlockPos pos, Random rand) {
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityStatue)) return;
        TileEntityStatue statue = (TileEntityStatue) te;
        EnumFacing facing = state.getValue(BlockStatue.FACING);
        List<StatueLayouts.Slot> layout = StatueLayouts.get(block.type);

        for (int slot = 0; slot < layout.size(); slot++) {
            // Only candles in a spot with an effect burn; the rest are decoration
            if (!statue.hasCandle(slot) || !StatueRegistry.isEffectSlot(block, slot)) continue;

            StatueLayouts.Slot candle = layout.get(slot);
            Vec3d p = StatueType.rotate(candle.pos, facing);
            double x = pos.getX() + p.x;
            double y = pos.getY() + p.y + (StatueLayouts.height(block.type, slot) + 1) / 16.0;
            double z = pos.getZ() + p.z;

            spawnSmall(EnumParticleTypes.FLAME, x, y, z);
            if (rand.nextInt(4) == 0) spawnSmall(EnumParticleTypes.SMOKE_NORMAL, x, y + 0.03, z);
        }
    }

    // Candle flames are tiny next to torches, so their particles are drawn smaller
    private static final float FLAME_SCALE = 0.5F;

    private static void spawnSmall(EnumParticleTypes type, double x, double y, double z) {
        // Null when the particle setting skips it
        Particle particle = Minecraft.getMinecraft().effectRenderer.spawnEffectParticle(type.getParticleID(), x, y, z, 0, 0, 0);
        if (particle != null) particle.multipleParticleScaleBy(FLAME_SCALE);
    }

    /**
     * The effect's name without formatting codes. REASON: some mods colour their potion names
     * (SRParasites: "§cCall of the Hive"), and a colour code switches off §k, which would show
     * a locked effect's name in clear text.
     */
    private static String plainName(StatueRegistry.SlotEffect effect) {
        String name = TextFormatting.getTextWithoutFormattingCodes(I18n.format(effect.potion.getName()));
        return name == null ? "" : name;
    }

    // --- Statue status in chat: every effect of this statue, active ones in clear text, the rest obfuscated ---

    // Chat line ids for the status, so clicking again replaces the old list instead of spamming chat
    private static final int STATUS_CHAT_ID = 0x43435354;
    private static int statusLines = 0;

    public static void showStatus(BlockStatue block, TileEntityStatue statue) {
        List<String> lines = new ArrayList<>();
        String plaqueKey = block.getTranslationKey() + ".plaque";
        lines.add(I18n.hasKey(plaqueKey)
                ? I18n.format("chat.chunkcomfort.statue.status.header.plaque", block.getLocalizedName(), I18n.format(plaqueKey))
                : I18n.format("chat.chunkcomfort.statue.status.header", block.getLocalizedName()));

        for (int slot : StatueRegistry.getEffectSlots(block)) {
            String candle = StatueType.roman(slot + 1);
            boolean lit = ClientComfortStatus.litStatueSlots.contains(StatueRegistry.slotKey(block, slot));

            for (StatueRegistry.SlotEffect effect : StatueRegistry.getSlotEffects(block, slot)) {
                if (effect.potion == null) {
                    lines.add(I18n.format("chat.chunkcomfort.statue.status.inactive", candle,
                            I18n.format("tooltip.chunkcomfort.statue.notfound"), "", ""));
                    continue;
                }
                String name = plainName(effect);
                String level = effect.isNegation() ? "" : " " + StatueType.roman(effect.amplifier + 1);
                boolean unlocked = ClientComfortStatus.comfort >= effect.comfort;

                if (unlocked && lit) {
                    lines.add(I18n.format(effect.isNegation() ? "chat.chunkcomfort.statue.status.active.negates"
                            : "chat.chunkcomfort.statue.status.active", candle, name + level));
                    continue;
                }

                // Why it isn't active: not unlocked yet, no candle here, or this statue isn't in the comfort zone
                String reason;
                if (!unlocked) {
                    int tier = PlayerComfortManager.getTierForComfort(effect.comfort);
                    reason = I18n.format("chat.chunkcomfort.statue.status.reason.locked", tier >= 0
                            ? I18n.format("tooltip.chunkcomfort.statue.unlock.tier", StatueType.roman(tier + 1))
                            : I18n.format("tooltip.chunkcomfort.statue.unlock.points", effect.comfort));
                } else if (!statue.hasCandle(slot)) {
                    reason = I18n.format("chat.chunkcomfort.statue.status.reason.unlit");
                } else {
                    reason = I18n.format("chat.chunkcomfort.statue.status.reason.zone");
                }
                String prefix = effect.isNegation() ? I18n.format("chat.chunkcomfort.statue.status.blocks") : "";
                lines.add(I18n.format("chat.chunkcomfort.statue.status.inactive", candle, prefix + name, level, reason));
            }
        }
        if (lines.size() == 1) lines.add(I18n.format("chat.chunkcomfort.statue.status.none"));

        GuiNewChat chat = Minecraft.getMinecraft().ingameGUI.getChatGUI();
        for (int i = 0; i < statusLines; i++) chat.deleteChatLine(STATUS_CHAT_ID + i);
        for (int i = 0; i < lines.size(); i++) {
            chat.printChatMessageWithOptionalDeletion(new TextComponentString(lines.get(i)), STATUS_CHAT_ID + i);
        }
        statusLines = lines.size();
    }

    // --- Aiming helpers: what the player is currently pointing at ---

    private static class Aim {
        BlockStatue block;
        BlockPos pos;
        IBlockState state;
        int slot;
        boolean insert;
        ItemStack candle; // the held candle (insert) or the one in the slot (take out), for the ghost's colour
    }

    private static Aim getAim() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        RayTraceResult target = mc.objectMouseOver;
        if (player == null || target == null || target.typeOfHit != RayTraceResult.Type.BLOCK) return null;

        IBlockState state = player.world.getBlockState(target.getBlockPos());
        if (!(state.getBlock() instanceof BlockStatue)) return null;

        BlockPos pos = target.getBlockPos();
        if (player.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > HINT_RANGE * HINT_RANGE) return null;

        Aim aim = new Aim();
        aim.block = (BlockStatue) state.getBlock();
        aim.pos = target.getBlockPos();
        aim.state = state;

        // Main hand first, then the off hand: the same order right-click tries the hands in.
        // An empty main hand only aims at candles, so a candle in the off hand can still aim at empty spots.
        for (EnumHand hand : EnumHand.values()) {
            if (!BlockStatue.isCandleInteraction(player, hand)) continue;
            aim.insert = StatueRegistry.isCandle(player.getHeldItem(hand));
            aim.slot = getAimedSlot(aim.block, aim.pos, state, player, !aim.insert);
            // Same as clicking: a candle not aimed at a free spot shows where auto-fill puts it
            if (aim.slot < 0 && aim.insert) aim.slot = getAutoFillSlot(aim.block, aim.pos, player);
            if (aim.slot >= 0) {
                TileEntity te = player.world.getTileEntity(pos);
                aim.candle = aim.insert ? player.getHeldItem(hand)
                        : te instanceof TileEntityStatue ? ((TileEntityStatue) te).getCandles().get(aim.slot) : ItemStack.EMPTY;
                return aim;
            }
        }
        return null;
    }

    // --- Slot highlight: a see-through ghost candle at the aimed spot instead of the block outline ---

    // Ghost candle opacity (0-255)
    private static final int GHOST_ALPHA = 128;

    @SubscribeEvent
    public static void onDrawHighlight(DrawBlockHighlightEvent event) {
        Aim aim = getAim();
        if (aim == null || aim.slot < 0) return;

        EntityPlayer player = event.getPlayer();
        float partial = event.getPartialTicks();
        double dx = player.lastTickPosX + (player.posX - player.lastTickPosX) * partial;
        double dy = player.lastTickPosY + (player.posY - player.lastTickPosY) * partial;
        double dz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial;

        // Same placement as StatueBakedModel, but relative to the camera
        EnumFacing facing = aim.state.getValue(BlockStatue.FACING);
        StatueLayouts.Slot candle = StatueLayouts.get(aim.block.type).get(aim.slot);
        float height = (float) StatueLayouts.height(aim.block.type, aim.slot);
        int color = CandleVariantRegistry.getColor(aim.candle);
        Vec3d p = StatueType.rotate(candle.pos, facing);
        float ox = (float) (aim.pos.getX() - dx + p.x - 0.5);
        float oy = (float) (aim.pos.getY() - dy + p.y);
        float oz = (float) (aim.pos.getZ() - dz + p.z - 0.5);

        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        // Pulled towards the camera so it draws cleanly over a candle that is already there
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1.0F, -10.0F);
        // Full brightness, so the ghost is visible in the dark too
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM);
        for (BakedQuad quad : ModModels.getCandleQuads()) {
            buffer.addVertexData(StatueBakedModel.place(quad, ox, oy, oz, height).getVertexData());
            // Keep the usual per-side shading so the ghost still reads as a 3D candle, wax in the candle's colour
            float shade = LightUtil.diffuseLight(quad.getFace());
            int tint = quad.getTintIndex() == 0 ? color : CandleVariantRegistry.WHITE;
            int r = (int) ((tint >> 16 & 255) * shade), g = (int) ((tint >> 8 & 255) * shade), b = (int) ((tint & 255) * shade);
            buffer.putColor4(GHOST_ALPHA << 24 | b << 16 | g << 8 | r);
        }
        tessellator.draw();

        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();

        event.setCanceled(true);
    }

    // --- Action bar hint: what the aimed candle does ---

    /**
     * What a candle spot does, for the action bar and the statue tooltip. Effects the player's
     * comfort hasn't unlocked yet are obfuscated, with the Comfort tier they unlock at.
     */
    public static String describeSlot(Block block, int slot) {
        if (!StatueRegistry.isEffectSlot(block, slot)) return I18n.format("tooltip.chunkcomfort.statue.decorative");

        List<String> parts = new ArrayList<>();
        for (StatueRegistry.SlotEffect effect : StatueRegistry.getSlotEffects(block, slot)) {
            if (effect.potion == null) {
                parts.add(I18n.format("tooltip.chunkcomfort.statue.notfound"));
                continue;
            }

            String name = plainName(effect);
            String level = effect.isNegation() ? "" : " " + StatueType.roman(effect.amplifier + 1);

            if (ClientComfortStatus.comfort < effect.comfort) {
                // Name the Comfort tier it unlocks at; points only if it's above every tier
                int tier = PlayerComfortManager.getTierForComfort(effect.comfort);
                String unlock = tier >= 0 ? I18n.format("tooltip.chunkcomfort.statue.unlock.tier", StatueType.roman(tier + 1))
                        : I18n.format("tooltip.chunkcomfort.statue.unlock.points", effect.comfort);
                parts.add(I18n.format(effect.isNegation() ? "tooltip.chunkcomfort.statue.locked.negates"
                        : "tooltip.chunkcomfort.statue.locked.activates", name, level, unlock));
            } else {
                parts.add(effect.isNegation() ? I18n.format("tooltip.chunkcomfort.statue.negates", name)
                        : I18n.format("tooltip.chunkcomfort.statue.activates", name + level));
            }
        }
        return String.join("\u00A77, ", parts);
    }

    /**
     * Ctrl is the statue candle key. Sent at the start of the tick, before this tick's clicks,
     * so the server knows about it when the click arrives. Not while a screen is open.
     */
    @SubscribeEvent
    public static void onClientTickStart(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.getConnection() == null) {
            sentCtrl = null;
            CtrlKeyState.setClient(false);
            return;
        }
        boolean down = mc.currentScreen == null && GuiScreen.isCtrlKeyDown();
        CtrlKeyState.setClient(down);
        if (sentCtrl == null || sentCtrl != down) {
            sentCtrl = down;
            NetworkHandler.INSTANCE.sendToServer(new PacketCtrlKey(down));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.isGamePaused()) return;

        // Leave the action bar to the "you light a candle" message for a moment
        if (hintPausedUntil - mc.player.ticksExisted > LIT_MESSAGE_TICKS) hintPausedUntil = 0; // tick count restarted (respawn, new world)
        if (mc.player.ticksExisted < hintPausedUntil) return;

        Aim aim = getAim();
        if (aim == null || aim.slot < 0) {
            // Clear our own hint right away instead of letting it fade out
            if (lastHintSlot >= 0) mc.ingameGUI.setOverlayMessage("", false);
            lastHintSlot = -2;
            lastHintPos = null;
            return;
        }

        // Only refresh when the aimed slot or Ctrl changes, or the message is about to fade
        boolean ctrl = CtrlKeyState.isDown(mc.player);
        if (aim.slot == lastHintSlot && aim.pos.equals(lastHintPos) && ctrl == lastHintCtrl
                && mc.player.ticksExisted % 40 != 0) return;
        lastHintSlot = aim.slot;
        lastHintPos = aim.pos;
        lastHintCtrl = ctrl;

        // Candle info only while Ctrl is held, otherwise just the Ctrl prompt
        String hint = ctrl
                ? I18n.format("tooltip.chunkcomfort.statue.aim", StatueType.roman(aim.slot + 1), describeSlot(aim.block, aim.slot))
                : I18n.format("tooltip.chunkcomfort.statue.ctrl");
        mc.ingameGUI.setOverlayMessage(new TextComponentString(hint), false);
    }
}
