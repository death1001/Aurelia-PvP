package pvp.starbolt;

import net.minecraft.world.entity.player.Player;

public final class CrossbowHand {
    private CrossbowHand() {}

    public static boolean active(Player player) {
        return player != null
            && player.isAlive()
            && !player.isRemoved()
            && !player.isSpectator()
            && player.getMainHandItem().is(StarboltMod.STARBOLT_CROSSBOW.get());
    }
}
