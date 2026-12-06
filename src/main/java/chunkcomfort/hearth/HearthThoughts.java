package chunkcomfort.hearth;

import chunkcomfort.chunk.ComfortRequirementCheck;
import chunkcomfort.registry.ComfortRequirements;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.List;

/**
 * The action bar line a player gets when placing or right-clicking a hearth: what the spot they stand on
 * still misses (roof, light, comfortable temperature), or that it is cozy. Built from parts so every
 * combination reads naturally; requirements turned off in the config never show.
 */
public class HearthThoughts {

    private static final String KEY = "chunkcomfort.hearth.thought.";

    public static void send(EntityPlayer player) {
        int missing = ComfortRequirementCheck.getAllMissingFlags(player.world, player.getPosition(), player);

        // Same order as the sentence: roof, light, temperature
        List<ITextComponent> parts = new ArrayList<>();
        if ((missing & ComfortRequirements.MISSING_SHELTER) != 0) parts.add(new TextComponentTranslation(KEY + "roof"));
        if ((missing & ComfortRequirements.MISSING_LIGHT) != 0) parts.add(new TextComponentTranslation(KEY + "light"));
        if ((missing & ComfortRequirements.TOO_COLD) != 0) parts.add(new TextComponentTranslation(KEY + "too_cold"));
        if ((missing & ComfortRequirements.TOO_HOT) != 0) parts.add(new TextComponentTranslation(KEY + "too_hot"));

        ITextComponent message;
        if (parts.isEmpty()) {
            message = new TextComponentTranslation(KEY + "cozy");
        } else if (parts.size() == 1) {
            message = new TextComponentTranslation(KEY + "missing", parts.get(0));
        } else if (parts.size() == 2) {
            message = new TextComponentTranslation(KEY + "missing", new TextComponentTranslation(KEY + "join2", parts.toArray()));
        } else {
            message = new TextComponentTranslation(KEY + "missing", new TextComponentTranslation(KEY + "join3", parts.toArray()));
        }
        message.getStyle().setColor(TextFormatting.GRAY).setItalic(true);
        player.sendStatusMessage(message, true);
    }
}
