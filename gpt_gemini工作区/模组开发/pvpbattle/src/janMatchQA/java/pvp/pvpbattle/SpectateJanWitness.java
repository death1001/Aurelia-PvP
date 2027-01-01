package pvp.pvpbattle;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;

/** QA-only; the real local player is eliminated and operates the actual keyboard/mouse callbacks.
 * Two other connected server-player identities are packet sinks, not two remote rendering clients. */
public final class SpectateJanWitness {
    private static int phase, age, since, count;
    private static UUID host, initial;
    private static final List<Guest> guests = new ArrayList<>();
    private static CompletableFuture<Boolean> answer;
    private static final Minecraft mc = Minecraft.getInstance();
    private static class Wire extends Connection {
        int teleport=-1;
        Wire(){super(PacketFlow.SERVERBOUND);}
        private void accept(Packet<?> p){if(p instanceof ClientboundPlayerPositionPacket pos) teleport=pos.getId();}
        @Override public void send(Packet<?> p){accept(p);}
        @Override public void send(Packet<?> p,PacketSendListener l){accept(p);}
        @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
        @Override public boolean isMemoryConnection(){return true;}
    }
    private record Guest(ServerPlayer p,Wire w,EmbeddedChannel channel){}
    private static void guest(MinecraftServer s,ServerPlayer h,String name,int offset){
        var w=new Wire();var c=new EmbeddedChannel(w);w.setProtocol(ConnectionProtocol.PLAY);
        var g=new ServerPlayer(s,s.overworld(),new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)),name));
        s.getPlayerList().placeNewPlayer(w,g);g.setGameMode(GameType.ADVENTURE);
        g.teleportTo(h.serverLevel(),h.getX()+offset,h.getY(),h.getZ(),0,0);
        g.setInvulnerable(true);guests.add(new Guest(g,w,c));
    }
    private static void next(String what){
        System.out.println("[JAN_SPECTATE_PASS] "+(++count)+" "+what);phase++;since=age;
    }
    private static boolean onClient(BooleanSupplier probe){
        if(answer==null){answer=CompletableFuture.supplyAsync(probe::getAsBoolean,mc);return false;}
        if(!answer.isDone())return false;
        boolean b=answer.join();answer=null;return b;
    }
    private static void nativeCall(Object receiver,String mapped,String srg,Class<?>[] sig,Object...args){
        try{
            Method m;
            try{m=receiver.getClass().getMethod(mapped,sig);}
            catch(NoSuchMethodException publicMiss){
                try{m=receiver.getClass().getDeclaredMethod(mapped,sig);}
                catch(NoSuchMethodException noMoj){
                    try{m=receiver.getClass().getDeclaredMethod(srg,sig);}
                    catch(NoSuchMethodException noSrg){
                        m=Arrays.stream(receiver.getClass().getDeclaredMethods()).filter(v->!v.isSynthetic()&&!Modifier.isStatic(v.getModifiers())
                            &&v.getReturnType()==void.class && Arrays.equals(v.getParameterTypes(),sig)).reduce((a,b)->{throw new IllegalStateException("ambiguous native callback: "+mapped);}).orElseThrow();
                    }
                }
            }
            m.setAccessible(true);m.invoke(receiver,args);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("native callback "+mapped,e);}
    }
    private static long win(){return mc.getWindow().getWindow();}
    private static void key(KeyMapping k,int action){
        int code=k.getKey().getValue();if(k.getKey().getType()!=InputConstants.Type.KEYSYM)throw new IllegalStateException("QA profile needs keyboard mapping: "+k.getKey());
        nativeCall(mc.keyboardHandler,"keyPress","m_90893_",new Class<?>[]{long.class,int.class,int.class,int.class,int.class},win(),code,GLFW.glfwGetKeyScancode(code),action,0);
    }
    private static void click(int button){
        for(int action:new int[]{GLFW.GLFW_PRESS,GLFW.GLFW_RELEASE})
            nativeCall(mc.mouseHandler,"onPress","m_91530_",new Class<?>[]{long.class,int.class,int.class,int.class},win(),button,action,0);
    }
    private static void require(boolean condition,String why){if(!condition)throw new IllegalStateException(why);}
    public static boolean tick(MinecraftServer s,int ignored) {
        ++age;
        if(age-since>480)throw new IllegalStateException("spectator timeout in stage "+phase+", mode="+BattleManager.isRunning()+", host "+(host==null?"none":s.getPlayerList().getPlayer(host)));
        for(var g:guests){
            if(g.w.teleport>=0){int id=g.w.teleport;g.w.teleport=-1;g.p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));}
            g.p.connection.tick();
        }
        ServerPlayer h=host==null?s.getPlayerList().getPlayers().get(0):s.getPlayerList().getPlayer(host);
        switch(phase) {
        case 0 -> {host=h.getUUID();guest(s,h,"SpecQAAlpha",3);guest(s,h,"SpecQABeta",-3);next("two target identities joined PlayerList");}
        case 1 -> {if(age-since>20){
            for(var g:guests){g.p.setGameMode(GameType.ADVENTURE);g.p.teleportTo(h.serverLevel(),h.getX()+2,h.getY(),h.getZ()+1,0,0);}
            for(int i=0;i<18&&BattleManager.isRespawnAllowed();i++)BattleManager.skipStage(s);
            require(BattleManager.isRunning()&&!BattleManager.isRespawnAllowed(),"match never reached elimination");
            h.setInvulnerable(false);h.kill();next("real participant killed after respawn cutoff");}}
        case 2 -> {if(onClient(()->{
            if(mc.player==null)return false;if(mc.player.isSpectator())return true;
            if(mc.screen instanceof DeathScreen || mc.player.isDeadOrDying()){mc.player.respawn();mc.setScreen(null);return true;}return false;
        }))next("death/respawn lifecycle");}
        case 3 -> {if(h!=null && h.isSpectator() && h.getCamera() instanceof ServerPlayer p && p!=h
            && onClient(()->mc.screen==null&&SpectateClient.isAttachedActive())){
            initial=h.getCamera().getUUID();next("authoritative auto-attach and matching client camera");}}
        case 4 -> {if(onClient(()->{int before=SpectateClient.getViewMode();key(SpectateClient.KEY_TOGGLE_VIEW,GLFW.GLFW_PRESS);
            int changed=SpectateClient.getViewMode();key(SpectateClient.KEY_TOGGLE_VIEW,GLFW.GLFW_REPEAT);key(SpectateClient.KEY_TOGGLE_VIEW,GLFW.GLFW_RELEASE);
            require(before!=changed && SpectateClient.getViewMode()==changed,"V did not toggle exactly once");
            double z=SpectateClient.getZoomDistance();
            nativeCall(mc.mouseHandler,"onScroll","m_91526_",new Class<?>[]{long.class,double.class,double.class},win(),0D,z<=2.6?-1D:1D);
            require(z!=SpectateClient.getZoomDistance(),"actual wheel callback ignored");return true;}))next("native V press without repeat and mouse-wheel zoom");}
        case 5 -> {if(onClient(()->{click(GLFW.GLFW_MOUSE_BUTTON_LEFT);return true;}))next("native left click");}
        case 6 -> {if(h.getCamera()!=h&&!h.getCamera().getUUID().equals(initial)&&onClient(()->SpectateClient.isAttachedActive()))next("server switched to different live target");}
        case 7 -> {if(age-since>=4&&onClient(()->{click(GLFW.GLFW_MOUSE_BUTTON_RIGHT);return true;}))next("native right click");}
        case 8 -> {if(h.getCamera().getUUID().equals(initial)&&onClient(SpectateClient::isAttachedActive))next("server switched back");}
        case 9 -> {if(age-since>=4&&onClient(()->{key(mc.options.keyShift,1);key(mc.options.keyShift,0);return true;}))next("native sneak tap");}
        case 10 -> {if(h.getCamera()==h&&onClient(SpectateClient::isFreeRoamActive))next("free camera acknowledged by client and server");}
        case 11 -> {if(age-since>=4&&onClient(()->{key(SpectateClient.KEY_TOGGLE_VIEW,1);key(SpectateClient.KEY_TOGGLE_VIEW,0);return true;}))next("native V request in free flight");}
        case 12 -> {if(h.getCamera()!=h&&onClient(SpectateClient::isAttachedActive)){
            next("reattached after C2S and S2C");BattleManager.endMatchEarly(s,true);
        }}
        case 13 -> {if(!BattleManager.isRunning()&&h.getCamera()==h&&onClient(()->!SpectateClient.isAttachedActive()&&!SpectateClient.isFreeRoamActive())){
            for(var g:guests){s.getPlayerList().remove(g.p);g.channel.finishAndReleaseAll();}guests.clear();
            next("lobby reset and QA guest cleanup");return true;
        }}
        default -> {return true;}
        }return false;
    }
}
