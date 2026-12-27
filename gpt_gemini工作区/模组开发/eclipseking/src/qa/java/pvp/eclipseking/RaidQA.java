package pvp.eclipseking;

import java.lang.reflect.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import pvp.pvpbattle.BattleManager;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
@SuppressWarnings({"unchecked","rawtypes"})
public class RaidQA {
    static volatile boolean done;
    static int tick;
    static Field field(String key) throws Exception {
        Field f=BattleManager.class.getDeclaredField(key);
        f.setAccessible(true);
        return f;
    }
    static Map map(String key) throws Exception { return (Map)field(key).get(null); }
    static void call(String method,Object arg) throws Exception {
        Method m=BattleManager.class.getDeclaredMethod(method,arg instanceof ServerPlayer?ServerPlayer.class:MinecraftServer.class);
        m.setAccessible(true);
        m.invoke(null,arg);
    }
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        System.out.println("RAID PASS "+label);
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) {
        if(!Boolean.getBoolean("king.raid") || System.getProperty("taotie.vfx.capture")==null || done ||
            e.phase!=TickEvent.Phase.END || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1 || ++tick!=55) return;
        try { test(e.getServer()); System.out.println("RAID COMPLETE"); }
        catch(Throwable err) { System.out.println("RAID FAILED "+err); err.printStackTrace(); }
        finally { done=true; }
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) {
        if(done) Minecraft.getInstance().stop();
    }
    static void test(MinecraftServer s) throws Exception {
        PlayerList list=s.getPlayerList();
        ServerPlayer p=list.getPlayers().get(0);
        List<ServerPlayer> players=null;
        Map<UUID,ServerPlayer> ids=null;
        for(Field f:PlayerList.class.getDeclaredFields()) {
            f.setAccessible(true);
            Object v=f.get(list);
            if(v instanceof List l && l.contains(p) && !l.getClass().getName().contains("Unmodifiable")) players=l;
            if(v instanceof Map m && m.get(p.getUUID())==p) ids=m;
        }
        check(players!=null && ids!=null,"fixture");
        List<ServerPlayer> bots=new ArrayList<>();
        try {
            for(int i=0;i<5;i++) {
                ServerPlayer q=new FakePlayer(s.overworld(),new GameProfile(UUID.randomUUID(),"RaidTest"+i)) {
                    // These fixtures join the roster only. They have no chunk ticket or camera.
                    @Override public void setCamera(net.minecraft.world.entity.Entity target) {}
                };
                bots.add(q);
                players.add(q);
                ids.put(q.getUUID(),q);
            }
            ServerPlayer h=bots.get(0),other=bots.get(1),watch=bots.get(4);
            for(int round=0;round<4;round++) {
                field("mode").set(null,2);
                field("phase").set(null,3);
                field("multiTeamMatch").set(null,true);
                field("ticksRemaining").set(null,1234);
                int i=0;
                for(ServerPlayer q:players) {
                    q.setPos(14304+(i++),220,-2352);
                    q.setGameMode(GameType.SURVIVAL);
                    int team=q==p || q==h?3:4;
                    q.getTags().removeIf(t->t.matches("al_t[1-4]"));
                    q.addTag("al_t"+team);
                    map("INITIAL_MATCH_TEAMS").put(q.getUUID(),team);
                    map("INITIAL_MATCH_NAMES").put(q.getUUID(),q.getScoreboardName());
                    if(q!=watch) map("SCROLL_ROSTER").put(q.getUUID(),"t"+team);
                }
                Method view=BattleManager.class.getDeclaredMethod("scrollView",ServerPlayer.class);
                view.setAccessible(true);
                for(ServerPlayer q:players) System.out.println("RAID VIEW "+q.position()+" "+view.invoke(null,q));
                check(BattleManager.crownError(p,5)!=null,"minimum");
                String error=BattleManager.crownError(p,4);
                check(error==null,"window "+error);
                for(ServerPlayer q:List.of(p,h)){q.getInventory().setItem(39,ItemStack.EMPTY);Crowning.advance(q);}
                p.getInventory().setItem(39,new ItemStack(EclipseKing.AUTHORITY.get()));
                Crowning.advance(p);
                p.setPos(p.getX()+1,220,-2352);
                Crowning.advance(p);
                check(Crowning.wearing(p) && Crowning.attempts.get(p).stopped && !BattleManager.raidActive(),"movement cancel");
                p.getInventory().setItem(39,ItemStack.EMPTY);Crowning.advance(p);
                for(ServerPlayer q:List.of(p,h)) q.getInventory().setItem(39,new ItemStack(EclipseKing.AUTHORITY.get()));
                for(int k=0;k<79;k++){Crowning.advance(p);Crowning.advance(h);}
                check(!BattleManager.raidActive(),"no early crown");
                Crowning.advance(p);Crowning.advance(h);
                check(Crowning.wearing(h),"losing channel retains authority");
                System.out.println("RAID STATE "+BattleManager.raidActive()+" "+Transformation.active(p)+" "+p.position());
                check(BattleManager.raidActive() && Transformation.intact(p) && RaidLink.current(p),"crown");
                var combat=Regalia.of(p);
                check(combat.hp()==700 && combat.limit()==80 && combat.sun()==8,"locked roster stats");
                p.setHealth(p.getHealth()-7);
                check(combat.begin(Regalia.Skill.E),"skill start");
                new Guards().logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
                check(combat.sun()==6 && !combat.active("action") && combat.active("cdE"),"interrupt keeps cost and cooldown");
                check(BattleManager.crownError(h,1)!=null && watch.isSpectator(),"unique and spectator");
                check(p.getTags().contains("al_t1") && h.getTags().contains("al_t2") && h.isAlliedTo(other) && !p.isAlliedTo(h),"teams");
                check(!BattleManager.isRespawnAllowed() && (int)field("ticksRemaining").get(null)==1234,"no respawn; timer kept");
                var ftb=Class.forName("pvp.crescentbow.BattleAccess$Ftb").getDeclaredMethod("opponents",UUID.class,UUID.class);
                ftb.setAccessible(true);
                check(!(boolean)ftb.invoke(null,h.getUUID(),other.getUUID()) && (boolean)ftb.invoke(null,p.getUUID(),h.getUUID()),"crescentbow");
                var arrow=new net.minecraft.world.entity.projectile.Arrow(s.overworld(),h);
                var hit=new net.minecraftforge.event.entity.ProjectileImpactEvent(arrow,new net.minecraft.world.phys.EntityHitResult(other));
                check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(hit),"arrow");
                var cloud=new net.minecraft.world.entity.AreaEffectCloud(s.overworld(),0,0,0);
                cloud.setOwner(h);
                var damage=new net.minecraftforge.event.entity.living.LivingAttackEvent(other,h.damageSources().indirectMagic(cloud,h),3);
                check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(damage),"area");
                call("endRaidTick",s);
                check((int)field("mode").get(null)==2,"no early victory");
                field("mode").set(null,5);
                call("onPlayerLogout",p);
                players.remove(p);
                ids.remove(p.getUUID());
                call("endRaidTick",s);
                check((int)field("mode").get(null)==5,"final circle grace");
                if(round==3) {
                    map("DISCONNECTED_AT").put(p.getUUID(),-99999L);
                    call("endRaidTick",s);
                }
                players.add(0,p);
                ids.put(p.getUUID(),p);
                call("noteScrollLogin",p);
                if(round!=3) {
                    new Guards().login(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
                    check(RaidLink.current(p) && Regalia.of(p).hp()==693 && Regalia.of(p).sun()==6,"reconnect without refill");
                    if(round!=0) for(ServerPlayer q:bots) if(q!=watch) BattleManager.onPlayerDeath(q,p);
                    if(round!=1) BattleManager.onPlayerDeath(p,h);
                    call("endRaidTick",s);
                } else RaidLink.discard(p);
                String expected=new String[]{"讨伐军","蚀日君王","平局","讨伐军"}[round];
                check(((String)field("winnerDisplay").get(null)).contains(expected),"result "+round);
                BattleManager.stopMatch(s,false,false);
                check(!BattleManager.raidActive() && !Transformation.pending(p) && p.getTags().contains("al_t3") && other.getTags().contains("al_t4"),"reset");
            }
        } finally {
            if(!players.contains(p)) players.add(p);
            ids.put(p.getUUID(),p);
            players.removeAll(bots);
            for(ServerPlayer q:bots) ids.remove(q.getUUID());
            if(BattleManager.isRunning()) BattleManager.stopMatch(s,false,false);
        }
    }
}
