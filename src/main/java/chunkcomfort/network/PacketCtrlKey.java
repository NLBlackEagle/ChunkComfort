package chunkcomfort.network;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/** Client -> server: the player pressed or released Ctrl (statue candle actions). */
public class PacketCtrlKey implements IMessage {

    public boolean down;

    public PacketCtrlKey() {}

    public PacketCtrlKey(boolean down) {
        this.down = down;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        down = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(down);
    }
}
