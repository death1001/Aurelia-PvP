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
    private record Channel(Vec3 start,InteractionHand hand,long round,ItemStack stack) {}
    private static final Map<ServerPlayer,Channel> channels=new WeakHashMap<>();
    static boolean marked(ServerPlayer p) {
        return p.getPersistentData().getCompound(Transformation.KEY).hasUUID("raid");
    }
    static boolean current(ServerPlayer p) {
        return marked(p) && Bridges.match() && BattleManager.raidKing(p,p.getPersistentData()
            .getCompound(Transformation.KEY).getUUID("raid"));
    }
    static InteractionResultHolder<ItemStack> start(ServerPlayer p,InteractionHand hand) {
        String error=BattleManager.crownError(p,EclipseKing.MIN_HUNTERS.get());
        var item=p.getItemInHand(hand);
        if(error!=null) {
            p.displayClientMessage(Component.literal(error),true);
            return InteractionResultHolder.fail(item);
        }
        channels.put(p,new Channel(p.position(),hand,BattleManager.raidRoundId(),item));
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(item);
    }
    private static boolean valid(ServerPlayer p,Channel c) {
        return c!=null && Bridges.match() && c.round()==BattleManager.raidRoundId()
            && p.getItemInHand(c.hand())==c.stack() && c.stack().is(EclipseKing.AUTHORITY.get())
            && c.start().distanceToSqr(p.position())<=.25 && !p.isPassenger() && p.isAlive();
    }
    static void channel(ServerPlayer p,int left) {
        if(!valid(p,channels.get(p))) {
            channels.remove(p);
            p.stopUsingItem();
        } else if(left%20==0) p.displayClientMessage(Component.literal("§6加冕中 · "+left/20+" 秒 · 受伤或移动会中断"),true);
    }
    static ItemStack finish(ServerPlayer p) {
        Channel c=channels.remove(p);
        if(!valid(p,c)) return p.getUseItem();
        String error=BattleManager.crown(p,EclipseKing.MIN_HUNTERS.get(),
            token->Transformation.equip(p,c.hand(),true,token),
            king->current(king) && Transformation.active(king) && Transformation.intact(king),
            RaidLink::discard);
        if(error!=null) p.displayClientMessage(Component.literal(error),true);
        return p.getItemInHand(c.hand());
    }
    // Never return match loot to the lobby, including on a login after the session ended.
    static void discard(ServerPlayer p) {
        if(!marked(p)) return;
        p.stopUsingItem();
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)
            if(Transformation.bound(inv.getItem(i))) inv.setItem(i,ItemStack.EMPTY);
        if(Transformation.bound(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        p.getPersistentData().remove(Transformation.KEY);
        Rewards.restore(p);
        p.refreshDimensions();
        Transformation.sync(p,false);
    }
}
