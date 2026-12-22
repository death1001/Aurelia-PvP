package pvp.crescentbow;

import net.minecraft.world.entity.player.Player;

public final class BowHand {
    private BowHand() {}

    public static boolean active(Player player) {
        return player != null
            && player.isAlive()
            && !player.isRemoved()
            && !player.isSpectator()
            && player.getMainHandItem().is(CrescentBowMod.CRESCENT_BOW.get());
    }
}
