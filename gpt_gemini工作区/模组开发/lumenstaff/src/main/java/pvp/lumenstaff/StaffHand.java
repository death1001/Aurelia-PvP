package pvp.lumenstaff;
import net.minecraft.world.entity.player.Player;
/** Like both reference weapons, the active weapon owns combat inputs in the main hand only. */
public final class StaffHand {
    public static boolean active(Player p){return p!=null && p.isAlive() && !p.isSpectator()
        && p.getMainHandItem().is(LumenStaff.PIERCER.get());}
    private StaffHand(){}
}
