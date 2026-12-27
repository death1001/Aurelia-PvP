package pvp.infinitygauntlet;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** One server thread, no request/GUI packets, no field held across a tick or deferred inventory mutation. */
final class Snap {
    static final Map<UUID,Long> RECENT=new HashMap<>();
    private record Missing(int mask,long time){}
    private static final Map<UUID,Missing> MISSING=new HashMap<>();
    static void clearHint(UUID id){MISSING.remove(id);}
    static void clearHints(){MISSING.clear();}
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static boolean online(ServerPlayer p){
        return !p.hasDisconnected() && !p.isRemoved() && p.connection!=null && p.connection.isAcceptingMessages()
                && p.server.getPlayerList().getPlayer(p.getUUID())==p;
    }
    static boolean training(ServerPlayer p){
        return p.level().dimension().location().toString().equals("aurelia:training_ground");
    }
    static boolean candidatesMatch(ServerPlayer caster,ServerPlayer t,long scope){
        if(training(caster)&&caster!=t)return false;
        return Rules.eligible(t.isAlive(),t.isSpectator(),t.serverLevel()==caster.serverLevel(),online(t),scope,BattleBridge.scope(t));
    }
    static boolean use(ServerPlayer p){
        if(training(p)){
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"train snap");
            return true;
        }
        if(!p.server.isSameThread()||(!Settings.ENABLE_SNAP.get() || !p.server.isPvpAllowed() && !Settings.ALLOW_NON_PVP_SNAP.get()))return deny(p,"disabled");
        if(!online(p)||!p.isAlive()||p.isSpectator()||!p.getMainHandItem().is(Gauntlet.GLOVE.get()))return false;
        if(!BattleBridge.ready())return deny(p,"bridge");
        long scope=BattleBridge.scope(p),now=now(p);
        if(scope<0)return deny(p,"ineligible");
        if(RECENT.getOrDefault(p.getUUID(),Long.MIN_VALUE)==now)return false;
        var inv=p.getInventory();
        int[] ids=new int[inv.items.size()];
        Arrays.fill(ids,-1);
        for(int i=0;i<ids.length;i++) {
            var stack=inv.items.get(i);
            if(!stack.isEmpty() && stack.getItem() instanceof RelicItem r && r.stone!=null)ids[i]=r.stone.ordinal();
        }
        int[] slots=Rules.paymentSlots(ids);
        if(Arrays.stream(slots).anyMatch(slot->slot<0)){
            int mask=0,count=0;var names=Component.empty();
            for(Stone s:Stone.values())if(slots[s.ordinal()]<0){
                if(count>0)names.append(", ");mask|=1<<s.ordinal();count++;
                names.append(Gauntlet.STONES.get(s).get().getDescription());
            }
            msg(p,"missing_count",count);
            var last=MISSING.get(p.getUUID());
            if(last==null || last.mask!=mask || now-last.time>=100){
                p.sendSystemMessage(Component.translatable("msg.infinitygauntlet.missing",names));
                MISSING.put(p.getUUID(),new Missing(mask,now));
            }
            return false;
        }
        var eligible=p.serverLevel().players().stream().filter(t->candidatesMatch(p,t,scope)).toList();
        var victims=Rules.chooseHalf(eligible,p.getRandom()::nextInt);
        if(victims.isEmpty())return deny(p,"players");
        if(!BattleBridge.claim(p,scope))return deny(p,"spent");
        RECENT.put(p.getUUID(),now);
        inv.removeItem(inv.selected,1);
        for(int slot:slots)inv.removeItem(slot,1);
        inv.setChanged();
        p.inventoryMenu.broadcastChanges();
        // Capture recipients and emit the tell before a possible death of the wearer.
        for(var viewer:eligible)viewer.sendSystemMessage(Component.translatable("msg.infinitygauntlet.snap",p.getDisplayName(),victims.size(),eligible.size()).withStyle(ChatFormatting.GOLD));
        for(var t:victims)Fx.snap(t);
        BattleBridge.resolve(scope>0,victims);
        return true;
    }
    static void msg(ServerPlayer p,String key,Object... args){p.displayClientMessage(Component.translatable("msg.infinitygauntlet."+key,args),true);}
    static boolean deny(ServerPlayer p,String key){msg(p,key);return false;}
    private Snap(){}
}
