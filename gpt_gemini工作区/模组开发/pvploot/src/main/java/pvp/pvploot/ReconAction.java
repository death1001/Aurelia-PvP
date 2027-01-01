package pvp.pvploot;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;

/** No target, position, duration or cooldown is accepted from a client. */
record ReconAction(int button,int slot) {
    static final String CHEST_CD="pvploot_chest_cd";
    private static final Map<ServerPlayer,long[]> REQUESTS=new WeakHashMap<>();
    static boolean held(net.minecraft.world.entity.player.Player p){return p.getMainHandItem().is(PvpLootMod.TREASURE_COMPASS.get());}
    static boolean perform(ServerPlayer p,ReconAction m){
        if(p==null || !p.isAlive() || p.isSpectator() || p.isCreative() || !held(p)
            || m.slot()!=p.getInventory().selected || m.slot()<0 || m.slot()>8 || m.button()<0 || m.button()>1)return false;
        long now=p.level().getGameTime();
        long[] last=REQUESTS.computeIfAbsent(p,k->new long[]{Long.MIN_VALUE,Long.MIN_VALUE});
        if(last[m.button()]>now)return false;
        // Individual input gates: a left click never rate-limits a right click.
        last[m.button()]=now+(m.button()==1?4:1);
        if(!PlayerCompass.enabled(p)){p.displayClientMessage(Component.literal("对局开始后才能侦察"),true);return false;}
        String result=m.button()==0?TreasureCompassItem.findChests(p,now):PlayerCompass.locate(p,now);
        p.displayClientMessage(Component.literal(result+"  §8| §b箱 "+remaining(p,CHEST_CD,now)+"  §c敌 "+remaining(p,PlayerCompass.CD,now)),true);
        return true;
    }
    static String remaining(ServerPlayer p,String key,long now){long delta=p.getPersistentData().getLong(key)-now;return delta<=0?"就绪":((delta+19)/20)+"s";}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent e){if(held(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mine(PlayerInteractEvent.LeftClickBlock e){if(held(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void useBlock(PlayerInteractEvent.RightClickBlock e){if(e.getHand()==InteractionHand.MAIN_HAND && held(e.getEntity())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void useEntity(PlayerInteractEvent.EntityInteract e){if(e.getHand()==InteractionHand.MAIN_HAND && held(e.getEntity())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void useEntityAt(PlayerInteractEvent.EntityInteractSpecific e){if(e.getHand()==InteractionHand.MAIN_HAND && held(e.getEntity())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);}}
}