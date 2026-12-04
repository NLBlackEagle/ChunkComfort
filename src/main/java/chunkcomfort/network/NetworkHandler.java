package chunkcomfort.network;

import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public class NetworkHandler {

    public static final SimpleNetworkWrapper INSTANCE =
            NetworkRegistry.INSTANCE.newSimpleChannel("chunkcomfort");

    public static void register() {

        INSTANCE.registerMessage(
                PacketSyncHiddenEffectHandler.class,
                PacketSyncHiddenEffect.class,
                0,
                Side.CLIENT
        );

        INSTANCE.registerMessage(
                SpawnParticlePacketHandler.class,
                SpawnParticlePacket.class,
                1,
                Side.CLIENT
        );

        INSTANCE.registerMessage(
                PacketTierUpHandler.class,
                PacketTierUp.class,
                2,
                Side.CLIENT
        );

        INSTANCE.registerMessage(
                PacketComfortStatusHandler.class,
                PacketComfortStatus.class,
                3,
                Side.CLIENT
        );

        INSTANCE.registerMessage(
                PacketStatueStatusHandler.class,
                PacketStatueStatus.class,
                4,
                Side.CLIENT
        );

        INSTANCE.registerMessage(
                PacketStatueCandleHandler.class,
                PacketStatueCandle.class,
                5,
                Side.SERVER
        );

        INSTANCE.registerMessage(
                PacketCtrlKeyHandler.class,
                PacketCtrlKey.class,
                6,
                Side.SERVER
        );

    }
}