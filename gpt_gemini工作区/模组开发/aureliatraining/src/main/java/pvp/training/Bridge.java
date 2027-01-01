package pvp.training;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** AlbaHall and PvpBattle own the roster, countdown, loot and match. */
public final class Bridge {
    static final String RETURN="AureliaTrainReturn",STAY="AureliaTrainStay";
    final List<MobEffectInstance> before;
    final long since;
    final float absorption;
    final CompoundTag food=new CompoundTag();
    final boolean flying,mayFly,wasCreative;
    final float flightSpeed;
    Bridge(ServerPlayer p){
        since=p.server.overworld().getGameTime();
        before=p.getActiveEffects().stream().map(MobEffectInstance::new).toList();
        absorption=p.getAbsorptionAmount();
        p.getFoodData().addAdditionalSaveData(food);
        var abilities=p.getAbilities();
        wasCreative=p.isCreative();flying=abilities.flying;mayFly=abilities.mayfly;flightSpeed=abilities.getFlyingSpeed();
    }
    void restore(ServerPlayer p){
        long elapsed=Math.max(0,p.server.overworld().getGameTime()-since);
        // Restore even effects which milk, arena entry or a transformation removed entirely.
        for(var effect:List.copyOf(p.getActiveEffects()))
            if(before.stream().noneMatch(old->old.getEffect()==effect.getEffect()))p.removeEffect(effect.getEffect());
        for(var old:before){
            var current=p.getEffect(old.getEffect());
            int left=old.isInfiniteDuration()?-1:(int)Math.max(0,old.getDuration()-elapsed);
            if(current!=null && left!=0 && current.getAmplifier()==old.getAmplifier()
                    && current.isInfiniteDuration()==old.isInfiniteDuration() && Math.abs(current.getDuration()-left)<=2)continue;
            p.removeEffect(old.getEffect());
            if(left!=0)p.addEffect(new MobEffectInstance(old.getEffect(),left,old.getAmplifier(),
                    old.isAmbient(),old.isVisible(),old.showIcon()));
        }
        p.getFoodData().readAdditionalSaveData(food);
        var abilities=p.getAbilities();
        if(!p.isCreative()&&!p.isSpectator()&&!wasCreative &&
                (abilities.mayfly!=mayFly || abilities.flying!=flying || abilities.getFlyingSpeed()!=flightSpeed)){
            abilities.mayfly=mayFly;abilities.flying=flying&&mayFly;
            abilities.setFlyingSpeed(flightSpeed);p.onUpdateAbilities();
        }
        p.setAbsorptionAmount(absorption);
        p.clearFire();p.fallDistance=0;
    }
    static int score(MinecraftServer server,String key){
        var b=server.getScoreboard();var obj=b.getObjective("alba");
        return obj!=null&&b.hasPlayerScore(key,obj)?b.getOrCreatePlayerScore(key,obj).getScore():-1;
    }
    static CompoundTag prefs(ServerPlayer p){
        var n=p.getPersistentData();
        if(!n.contains(Player.PERSISTED_NBT_TAG))n.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return n.getCompound(Player.PERSISTED_NBT_TAG);
    }
    static void menu(Panel pane){
        var s=pane.s;var p=s.player;
        boolean ready=p.getTags().contains("al_ready");
        int total=0,n=0;
        for(var a:p.server.getPlayerList().getPlayers())if(!a.isSpectator()){total++;if(a.getTags().contains("al_ready"))n++;}
        pane.button(4,Items.BELL,"§6正式比赛 · 已准备 "+n+" / "+total+" · 点击刷新",()->{});
        pane.button(11,Items.WHITE_BANNER,"§b选择正式小队",()->action(p,0));
        pane.button(13,ready?Items.LIME_DYE:Items.GRAY_DYE,ready?"§a已准备 · 点击取消":"§e点击准备",()->action(p,1));
        pane.button(15,Items.NETHER_STAR,"§6房主启程 · 需全员准备",()->action(p,2));
        pane.button(31,Items.OAK_DOOR,"§e赛后返回 · "+(prefs(p).getBoolean(STAY)?"白昼圣殿":"训练广场")+" · 点击切换",()->{
            var tag=prefs(p);tag.putBoolean(STAY,!tag.getBoolean(STAY));
        });
    }
    static void action(ServerPlayer p,int option){
        if(!Training.allowed(p)||!p.server.getPlayerList().getPlayers().contains(p))return;
        var s=Training.sessions.get(p.getUUID());
        if(s==null||s.games.active()||s.arena.active() || option<0 || option>2)return;
        if(option==2 && !(p.server.isSingleplayer()?p.server.isSingleplayerOwner(p.getGameProfile()):p.hasPermissions(4))){
            s.msg("§e仅房主或 OP4 可启程。");return;
        }
        // Only fixed lobby actions; no player-provided command text.
        String cmd=switch(option){case 0->"pvpbattle lobby menu";case 1->"function alba:act4";default->"pvpbattle lobby start";};
        p.closeContainer();
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),cmd);
        if(option==1)s.msg(p.getTags().contains("al_ready")?"§a已准备，仍可继续练习。":"§e已取消准备。");
    }
    @SubscribeEvent public static void phase(TickEvent.ServerTickEvent e){
        var srv=e.getServer();int phase=score(srv,"#state");
        if(e.phase==TickEvent.Phase.START){
            // Some PvPBattle releases require a player source even while parsing alba:pick.
            if(phase==0 && srv.getFunctions().get(net.minecraft.resources.ResourceLocation.parse("alba:pick")).isEmpty()){
                var b=srv.getScoreboard();var o=b.getObjective("al_pick");
                if(o!=null)for(var p:srv.getPlayerList().getPlayers()){
                    if(p.isSpectator()||!b.hasPlayerScore(p.getScoreboardName(),o))continue;
                    var pick=b.getOrCreatePlayerScore(p.getScoreboardName(),o);
                    int n=pick.getScore();
                    if(n<1||n>5)continue;
                    pick.setScore(0);
                    srv.getCommands().performPrefixedCommand(p.createCommandSourceStack(),n==5?"al_team leave":"al_team join "+n);
                }
            }
            return;
        }
        if(phase<0||phase>1)return;
        int round=score(srv,"#round");
        for(var p:srv.getPlayerList().getPlayers()){
            if(p.isSpectator()||!p.isAlive())continue;
            if(phase==1 && Training.inside(p)){
                var tag=prefs(p);
                if(!Training.leave(p))continue; // Escrow still pending: do not advance or teleport.
                tag.putInt(RETURN,round);
                p.stopRiding();p.closeContainer();
                p.teleportTo(srv.overworld(),13680.5,75,-2335.5,180,-8);
                p.sendSystemMessage(Component.literal("§6正式比赛即将开始 · 训练已结束，已归还借物。"));
            }else if(phase==0){
                if(!p.getPersistentData().contains(Player.PERSISTED_NBT_TAG))continue;
                var tag=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
                if(!tag.contains(RETURN))continue;
                boolean cancelled=round==tag.getInt(RETURN);
                if(!cancelled && tag.getBoolean(STAY)){tag.remove(RETURN);continue;}
                if(!cancelled && score(srv,p.getScoreboardName())!=round)continue;
                if(p.serverLevel()!=srv.overworld()||p.distanceToSqr(13680.5,75,-2335.5)>16*16){
                    tag.remove(RETURN);continue;
                }
                tag.remove(RETURN);
                srv.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"function aurelia:training/enter");
                p.sendSystemMessage(Component.literal(cancelled?"§e启程取消，已返回演武场。":"§a本轮结束，已回到演武场。"));
            }
        }
    }
}
