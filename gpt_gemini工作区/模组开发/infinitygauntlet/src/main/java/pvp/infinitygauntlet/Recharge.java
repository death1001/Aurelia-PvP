package pvp.infinitygauntlet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Server clock-based per-player/per-item-family lease, persists through death/reconnect; vanilla cooldown drives the HUD. */
final class Recharge {
    private static final String KEY="InfinityGauntletRechargeV1";
    private static CompoundTag persisted(ServerPlayer p){
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG,10))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
    private static CompoundTag leases(ServerPlayer p){
        var outer=persisted(p);
        if(!outer.contains(KEY,10))outer.put(KEY,new CompoundTag());
        return outer.getCompound(KEY);
    }
    static boolean active(ServerPlayer p,Stone s){
        var local=p.getCooldowns();var item=Gauntlet.STONES.get(s).get();
        if(Snap.training(p))return local.isOnCooldown(item);
        long left=leases(p).getLong(s.id())-Snap.now(p);
        if(left>0){
            if(!local.isOnCooldown(item))local.addCooldown(item,(int)Math.min(72000,left));
            return true;
        }
        return local.isOnCooldown(item);
    }
    static void start(ServerPlayer p,Stone s){
        int ticks=Settings.COOLDOWNS.get(s).get();
        if(!Snap.training(p))leases(p).putLong(s.id(),Snap.now(p)+ticks);
        p.getCooldowns().addCooldown(Gauntlet.STONES.get(s).get(),ticks);
    }
    static void sync(ServerPlayer p){for(var s:Stone.values())active(p,s);}
    private Recharge(){}
}
