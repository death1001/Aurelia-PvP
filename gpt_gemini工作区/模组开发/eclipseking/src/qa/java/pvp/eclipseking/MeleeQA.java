package pvp.eclipseking;
import net.minecraft.client.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Isolated integration script: actual client -> network -> transformed server player -> world, not a render mock. */
@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class MeleeQA {
    static final boolean ON=Boolean.getBoolean("king.melee");
    static final java.util.UUID guestId=java.util.UUID.fromString("8aab725c-6df7-4429-ba0b-5befcf8028c9");
    static net.minecraftforge.common.util.FakePlayer guest;
    static volatile boolean observer,remoteClean;static int remoteTime;
    static boolean seenWind,seenWard;
    static Cow target;static int serial,round,step,ticks,since;static boolean shot,done;
    static void req(KingSync s,int op){
        // Exercise Forge's physical mouse event entry, including Epic Fight interception, without moving the OS cursor.
        var mc=Minecraft.getInstance();boolean focus=mc.isWindowActive();
        try{
            mc.setWindowActive(true);
            var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            int button=op==0?0:1;
            var e=new net.minecraftforge.client.event.InputEvent.MouseButton.Pre(button,op==2?0:1,0);
            bus.post(e);if(op!=2&&!e.isCanceled())throw new AssertionError("Input event did not capture");
            if(op==0)bus.post(new net.minecraftforge.client.event.InputEvent.MouseButton.Pre(0,0,0));
            serial++;
        }finally{mc.setWindowActive(focus);}
    }
    static void snap(String name){ModelQA.snap("melee-"+(round==0?"third-":"first-")+name);}
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        if(observer){
            if(++remoteTime==1){
                // The real client is an unrelated observer, not the transformed subject.
                guest=new net.minecraftforge.common.util.FakePlayer(p.serverLevel(),new com.mojang.authlib.GameProfile(guestId,"MeleeRegent"));
                guest.moveTo(p.getX(),p.getY(),p.getZ()+5,180,0);
                String err=Transformation.begin(guest,null,false);if(err!=null)throw new AssertionError(err);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,guest));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(guest));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(guest.getId(),java.util.List.of(com.mojang.datafixers.util.Pair.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND,guest.getMainHandItem()))));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundRotateHeadPacket(guest,(byte)128));
                KingSync.send(p,guest,true);
            }
            if(remoteTime==18)Halberd.input(guest,Halberd.session(guest),1,0);
            if(remoteTime==46)Halberd.input(guest,Halberd.session(guest),2,1);
            if(remoteTime<66){var r=Regalia.of(guest);r.tick();Halberd.update(guest,r);if(remoteTime==18||remoteTime==23||remoteTime==32||remoteTime==46)KingSync.send(p,guest,true);}
            if(remoteTime==66){KingSync.send(p,guest,false);Transformation.end(guest);p.connection.send(new net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket(guest.getId()));}
            if(remoteTime==78){
                if(!remoteClean)throw new AssertionError("observer did not clear snapshot");
                System.out.println("MELEE COMPLETE observed=2 remainingTargetHp="+target.getHealth()+" inputEvents="+serial); done=true;ModelQA.done=true;
            }
            return;
        }
        if(!Transformation.active(p))return;
        if(target==null){
            target=EntityType.COW.create(p.level());target.setNoAi(true);target.setSilent(true);target.setInvulnerable(false);
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
            target.setHealth(500);p.level().addFreshEntity(target);Regalia.of(p).d.putInt("sun",5);
        }
        target.setPos(p.getX()+.8,p.getY(),p.getZ()+3);
        var m=Halberd.view(p);
        if(m!=null&&m.type==4&&Regalia.of(p).time()-m.start==5){
            p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(target),8);
            if(p.hurtTime!=0)throw new AssertionError("perfect guard still staggered king");
            if(!m.perfect)throw new AssertionError("did not perfect-guard live attack");
            System.out.println("MELEE REAL PARRY "+p.level().getGameTime());
        }
    }
    static void next(){step++;since=ticks;shot=false;}
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||done)return;
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        if(observer){
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;mc.player.setXRot(0);
            var remote=KingSync.get(guestId);
            if(remote!=null){
                long age=mc.level.getGameTime()-remote.meleeStart();
                if(remote.melee()==1&&age>=5&&!seenWind){ModelQA.snap("melee-remote-01-sweep");seenWind=true;}
                if(remote.melee()==4&&age>=5&&!seenWard){ModelQA.snap("melee-remote-02-wall");seenWard=true;}
            } else if(seenWind && seenWard)remoteClean=true;
            return;
        }
        // Only the sandbox JVM focus flag; no hardware events, cursor manipulation or desktop focus change.
        mc.setWindowActive(true);
        KingSync s=KingSync.get(mc.player.getUUID());if(s==null)return;
        var p=mc.player;ticks++;
        p.setYRot(0);p.yBodyRot=p.yBodyRotO=0;p.setXRot(round==0?-4:12);
        mc.options.setCameraType(round==0?CameraType.THIRD_PERSON_FRONT:CameraType.FIRST_PERSON);
        mc.options.hideGui=round==0;mc.options.bobView().set(false);
        int move=s.melee();long age=p.level().getGameTime()-s.meleeStart();
        if(ticks-since>210){System.out.println("MELEE FAILED step="+step+" move="+move+" age="+age);done=true;ModelQA.failed=true;mc.stop();return;}
        switch(step){
           case 0->{if(ticks-since>=20){req(s,0);next();}}
           case 1->{if(move==1&&age>=6&&!shot){snap("01-sweep");shot=true;}if(move==1&&age>=9){req(s,0);next();}}
           case 2->{if(move==2&&age>=8&&!shot){snap("02-rise");shot=true;}if(move==2&&age>=11){req(s,0);next();}}
           case 3->{if(move==3&&age>=15&&!shot){snap("03-slam");shot=true;}if(move==0&&shot){req(s,1);next();}}
           case 4->{if(move==4&&age>=3&&!shot){snap("04-wall");shot=true;}
                    if(move==4&&age>=7 && s.flash()>s.meleeStart()){snap("05-perfect");req(s,0);next();}}
           case 5->{if(move==5&&age>=7&&!shot){snap("06-counter");shot=true;}
                    if(move==0&&shot){req(s,2);next();}}
           case 6->{if(ticks-since>=122){if(round++==0){step=0;since=ticks;shot=false;}
                    else{step=7;mc.getSingleplayerServer().execute(()->{
                       var a=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                       Transformation.end(a);observer=true;});}}}
        }
    }
}