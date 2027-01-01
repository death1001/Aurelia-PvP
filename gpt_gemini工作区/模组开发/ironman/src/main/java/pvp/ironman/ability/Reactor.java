package pvp.ironman.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.PacketDistributor;
import pvp.ironman.network.ModPackets;
import pvp.ironman.network.ReactorPacket;

/** Fixed-point energy: ten units per displayed point. Keep across unequip so re-equipping does not refill. */
public final class Reactor {
    private static final String KEY="ironman_flux", RECOVER="ironman_flux_pause";
    public static final int CAP=1000;
    public static int energy(ServerPlayer p){return p.getPersistentData().contains(KEY)?Math.max(0,Math.min(CAP,p.getPersistentData().getInt(KEY))):CAP;}
    private static void set(ServerPlayer p,int e){p.getPersistentData().putInt(KEY,Math.max(0,Math.min(CAP,e)));}
    public static int cost(String action){return switch(action){case "palm"->40;case "fullpower"->180;case "spin"->240;case "missile"->340;default->0;};}
    public static boolean pay(ServerPlayer p,int units,boolean notify){int have=energy(p);
        if(have<units){if(notify&&p.tickCount%5==0)p.displayClientMessage(Component.literal("§6反应堆能量不足 · 着地充能"),true);return false;}
        set(p,have-units);p.getPersistentData().putLong(RECOVER,p.server.overworld().getGameTime()+20);return true;
    }
    public static void groundTick(ServerPlayer p){if(energy(p)<CAP&&p.onGround()&&!p.isInWater()&&p.server.overworld().getGameTime()>=p.getPersistentData().getLong(RECOVER))set(p,energy(p)+6);}
    public static void sync(ServerPlayer p){int value=(energy(p)+9)/10;boolean flying=IronManAbilities.isFlying(p);
        int flags=value|(flying?128:0);
        if(p.getPersistentData().getInt("ironman_flux_last")==flags+1)return;
        p.getPersistentData().putInt("ironman_flux_last",flags+1);ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new ReactorPacket(value,flying));}
    public static void resetSync(ServerPlayer p){p.getPersistentData().remove("ironman_flux_last");}
    private Reactor(){}
}
