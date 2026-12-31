package pvp.dodge;

import java.util.*;
import java.net.*;
import java.lang.reflect.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import yesman.epicfight.gameasset.Animations;

/** Opt-in integration fixture. Runs on the shared disposable world's server thread, never stops a client.
 * A real ServerPlayer with an in-memory packet sink avoids borrowing any test pilot's skill slot/health. */
public final class PriorityQA {
    private static final Class<ServerPlayer> P=ServerPlayer.class;
    private static int checks;
    private static void ok(boolean b,String label){if(!b)throw new AssertionError("DODGE_PRIORITY_QA "+label);checks++;System.out.println("DODGE_PRIORITY_CHECK "+label);}
    private static Object call(String cl,String method,Class<?>[] sig,Object... args)throws Exception {
        Method m=Class.forName(cl).getDeclaredMethod(method,sig);m.setAccessible(true);return m.invoke(null,args);
    }
    private static Object enumValue(String type,String key)throws Exception{return Class.forName(type).getField(key).get(null);}
    private static void gap(ServerPlayer p){Server.live.remove(p.getUUID());p.getPersistentData().putLong(Server.LAST,Server.now(p)-Rules.MIN_INTERVAL);}
    private static void test(ServerPlayer p)throws Exception{
        var pp=Server.patch(p);ok(pp!=null,"actual EF server capability");var c=Server.slot(pp);
        c.setSkill(Dodge.skill);float fee=Server.cost(pp);
        for(var pose:Dodge.poses){var a=pose.get();ok(a.isMainFrameAnimation()&&a.getPriority()==yesman.epicfight.api.client.animation.Layer.Priority.HIGHEST,"highest non-root-motion step "+pose);}
        pp.getAnimator().playAnimationInstantly(Animations.SWORD_AUTO1);
        pp.setStamina(fee-.5f);long count=Server.castCount(p);
        ok(!Server.intent(p,1,0,1)&&Server.castCount(p)==count,"insufficient stamina cannot cancel");
        pp.setStamina(fee);p.addTag(Server.NO);ok(!Server.intent(p,1,0,1)&&pp.getStamina()==fee,"hard opt-out preserved");p.removeTag(Server.NO);
        ok(Server.intent(p,1,0,1),"dodge during actual EF sword attack");
        var anim=pp.getAnimator().getPlayerFor(null).getAnimation().get().getRealAnimation().get();
        ok(anim==Dodge.poses.get(0).get(),"old attack replaced by forward step");
        ok(pp.getStamina()<.01f&&Server.castCount(p)==count+1,"spends once");
        ok(!Server.intent(p,1,0,1),"same packet rejected");gap(p);ok(!Server.intent(p,1,0,1),"older packet rejected when interval clear");

        String k="pvp.eclipseking.",sy="pvp.saiyan.",sa=sy+"ability.";Class<?>[] one={P};
        var equip=call(k+"Transformation","equip",new Class<?>[]{P,net.minecraft.world.InteractionHand.class,boolean.class,UUID.class,int.class},p,null,false,null,2);
        ok(equip==null,"royal trial actor: "+equip);
        try{
            var session=call(k+"Halberd","session",one,p);
            call(k+"Halberd","input",new Class<?>[]{P,UUID.class,int.class,int.class},p,session,1,3);
            var reg=call(k+"Regalia","of",one,p);var rf=reg.getClass().getDeclaredField("d");rf.setAccessible(true);var rd=(net.minecraft.nbt.CompoundTag)rf.get(reg);
            int cd=rd.getInt("cdQ"),sun=rd.getInt("sun");
            ok(cd>0&&call(k+"RoyalSkills","view",one,p)!=null,"real royal Q queued");
            pp.setStamina(fee);gap(p);ok(Server.intent(p,0,1,2),"royal windup cancellable");
            ok(call(k+"RoyalSkills","view",one,p)==null&&rd.getInt("cdQ")==cd&&rd.getInt("sun")==sun,"unfired Q removed; CD and resources kept");
            rd.putInt("shiftStart",rd.getInt("tick"));pp.setStamina(fee);gap(p);
            ok(!Server.intent(p,0,1,3)&&pp.getStamina()==fee,"royal phase shift remains binding");rd.remove("shiftStart");
        }finally{call(k+"Transformation","end",one,p);}

        var sd=call(sa+"SaiyanManager","getData",new Class<?>[]{net.minecraft.world.entity.player.Player.class},p);
        var dc=sd.getClass();var af=dc.getField("action");var ff=dc.getField("form");
        ff.set(sd,enumValue(sy+"SaiyanForm","BASE"));
        af.set(sd,enumValue(sy+"SaiyanAction","TRANSFORM"));pp.setStamina(fee);gap(p);
        ok(!Server.intent(p,1,0,4)&&pp.getStamina()==fee,"Saiyan transformation is binding");
        af.set(sd,enumValue(sy+"SaiyanAction","IDLE"));
        var skill=enumValue(sy+"SaiyanSkillId","BASE_B");
        ok(Boolean.TRUE.equals(call(sa+"SaiyanSkills","tryCast",new Class<?>[]{P,dc,skill.getClass()},p,sd,skill)),"real Saiyan barrage queued");
        var charge=dc.getField("activeCast");ok(charge.get(sd)!=null,"pending barrage exists");
        var cds=(Map<?,?>)dc.getField("skillCooldownEnds").get(sd);var snapshot=Map.copyOf(cds);
        ok(Server.intent(p,1,0,4),"Saiyan barrage interrupt accepted");ok(charge.get(sd)==null&&af.get(sd).toString().equals("IDLE")&&cds.equals(snapshot),"unfired barrage cleared without refund");
    }
    private static final class Wire extends Connection{
        Wire(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> p){}
        @Override public void send(Packet<?> p,PacketSendListener cb){}
        @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
        @Override public boolean isMemoryConnection(){return true;}
    }
    public static void run(MinecraftServer s)throws Exception{
        if(!s.isSameThread())throw new IllegalStateException("call on server thread");
        var w=new Wire();var ch=new EmbeddedChannel(w);w.setProtocol(ConnectionProtocol.PLAY);
        var p=new ServerPlayer(s,s.overworld(),new GameProfile(UUID.randomUUID(),"DodgeQaGuest"));checks=0;
        try{s.getPlayerList().placeNewPlayer(w,p);p.setGameMode(GameType.SURVIVAL);p.setPos(p.getX(),Math.max(160,p.getY()+15),p.getZ());test(p);}
        finally{if(s.getPlayerList().getPlayer(p.getUUID())==p)s.getPlayerList().remove(p);ch.finishAndReleaseAll();Server.acceptedSequence.remove(p.getUUID());Server.forget(p);}
        System.out.println("DODGE_PRIORITY_QA PASS "+checks);
    }
}
