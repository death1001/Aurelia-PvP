package pvp.eclipseking;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import pvp.pvpbattle.BattleManager;

public final class RaidLink {
    public static int relation(UUID a,UUID b) {
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server!=null && server.isSameThread() && Bridges.match()?BattleManager.raidRelation(a,b):0;
    }

    public static int combatRelation(UUID a,UUID b){int relation=relation(a,b);return relation!=0&&BattleManager.judgmentSplit(a,b)?1:relation;}
    static boolean split(ServerPlayer a,ServerPlayer b){return Bridges.match()&&BattleManager.judgmentSplit(a.getUUID(),b.getUUID());}
    static float[] outsideVitals(ServerPlayer p,UUID viewer){return Bridges.match()?BattleManager.judgmentOutsideVitals(p,viewer):null;}
    static float judgmentHealth(ServerPlayer p,float hp){return BattleManager.judgmentHealth(p,hp);}
    static boolean judgmentDamage(ServerPlayer p,net.minecraft.world.damagesource.DamageSource src,float lost){return BattleManager.judgmentDamage(p,src,lost);}
    static long judgmentWarning(ServerPlayer p){return Bridges.match()?BattleManager.judgmentWarning(p):0;}
    static boolean marked(ServerPlayer p) {
        return p.getPersistentData().getCompound(Transformation.KEY).hasUUID("raid");
    }
    static boolean current(ServerPlayer p) {
        return marked(p) && Bridges.match() && BattleManager.raidKing(p,p.getPersistentData()
            .getCompound(Transformation.KEY).getUUID("raid"));
    }
    static String coronate(ServerPlayer p) {
        return BattleManager.crown(p,EclipseKing.MIN_HUNTERS.get(),
            (token,count)->Transformation.equip(p,null,true,token,count),
            king->current(king) && Transformation.active(king) && Transformation.raidIntact(king),
            RaidLink::discard,Crowning::victory);
    }
    // Never return match loot to the lobby, including on a login after the session ended.
    static void discard(ServerPlayer p) {
        if(!marked(p)) return;
        p.stopUsingItem();
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)
            if(Transformation.bound(inv.getItem(i))) inv.setItem(i,ItemStack.EMPTY);
        if(Transformation.bound(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        KingCombat.remove(p);
        p.getPersistentData().remove(Transformation.KEY);
        Rewards.restore(p);
        p.refreshDimensions();
        Transformation.sync(p,false);
    }
}
