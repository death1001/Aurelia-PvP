package pvp.pvpbattle;

import net.minecraft.server.level.ServerPlayer;

/** Lightweight server-only bridge, queried on latch and while a cable is under tension. */
public final class OdmMatchGate {
    private OdmMatchGate(){}
    public static boolean allows(ServerPlayer player){
        return player!=null && player.isAlive() && !player.isRemoved() && !player.isSpectator()
            && !BattleManager.odmWaiting(player) && !Judgment.odmLocked(player)
            && !CombatScrolls.rooted(player) && !HolyBell.blocksActiveSkill(player);
    }
}
