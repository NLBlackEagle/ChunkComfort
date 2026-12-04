package chunkcomfort.network;

import chunkcomfort.player.CtrlKeyState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketCtrlKeyHandler implements IMessageHandler<PacketCtrlKey, IMessage> {

    @Override
    public IMessage onMessage(PacketCtrlKey message, MessageContext ctx) {
        EntityPlayerMP player = ctx.getServerHandler().player;
        // REASON: scheduled like the vanilla click packets, so a Ctrl press sent before a click is applied before it
        player.getServerWorld().addScheduledTask(() -> CtrlKeyState.setServer(player.getUniqueID(), message.down));
        return null;
    }
}
