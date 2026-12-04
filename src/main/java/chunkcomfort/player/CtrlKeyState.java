package chunkcomfort.player;

import chunkcomfort.ChunkComfort;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a player holds Ctrl, the key for statue candle actions. The server can't see keys,
 * so the client sends every change (PacketCtrlKey) before the click it belongs to.
 */
@Mod.EventBusSubscriber(modid = ChunkComfort.MODID)
public final class CtrlKeyState {

    private static final Set<UUID> SERVER_DOWN = ConcurrentHashMap.newKeySet();
    private static volatile boolean clientDown;

    private CtrlKeyState() {}

    public static boolean isDown(EntityPlayer player) {
        return player.world.isRemote ? clientDown : SERVER_DOWN.contains(player.getUniqueID());
    }

    public static void setClient(boolean down) {
        clientDown = down;
    }

    public static void setServer(UUID player, boolean down) {
        if (down) SERVER_DOWN.add(player);
        else SERVER_DOWN.remove(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER_DOWN.remove(event.player.getUniqueID());
    }
}
