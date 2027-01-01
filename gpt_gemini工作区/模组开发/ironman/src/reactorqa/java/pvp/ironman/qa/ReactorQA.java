package pvp.ironman.qa;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Actual client keys + server trajectory in one small generated flat test world. */
@Mod.EventBusSubscriber(modid="ironman",value=Dist.CLIENT)
public final class ReactorQA {
    static volatile boolean busy,done;
    static volatile boolean sawWake,sawSpin,sawContact,sawBlast;
    static boolean impactCaptured; static int impactDelay=-1; static final List<Integer> fps = new ArrayList<>(); static long lastSample;
    static java.lang.reflect.Field jets,spins,bursts;
    static java.lang.reflect.Method kind;
    static void observeFx() throws Exception {
        if(jets==null){
            var cl=Class.forName("pvp.ironman.client.IronManVfxClient");
            Class.forName("pvp.ironman.client.ReactorOptics");
            jets=cl.getDeclaredField("JETPACKS");spins=cl.getDeclaredField("SPINS");bursts=cl.getDeclaredField("BURSTS");
            for(var f:List.of(jets,spins,bursts))f.setAccessible(true);
        }
        for(Object jet:((Map<?,?>)jets.get(null)).values()){
            var field=jet.getClass().getDeclaredField("wake");field.setAccessible(true);
            if(((Collection<?>)field.get(jet)).size()>=4)sawWake=true;
        }
        sawSpin|=!((Collection<?>)spins.get(null)).isEmpty();
        for(Object b:((Collection<?>)bursts.get(null))){
            if(kind==null){kind=b.getClass().getDeclaredMethod("type");kind.setAccessible(true);}
            byte k=(byte)kind.invoke(b);
            sawContact|= k==pvp.ironman.network.IronManVfxPacket.LASER_HIT;
            if(k==pvp.ironman.network.IronManVfxPacket.MISSILE_IMPACT){sawBlast=true;
                if(!impactCaptured){impactCaptured=true;impactDelay=3;}
            }
        }
    }
    static int stage,age,ticks,release; static BlockPos origin;
    static Vec3 start,wallStart,markStart; static Zombie foe,other;
    static final List<String> checks=new ArrayList<>();
    static boolean safe(){var mc=Minecraft.getInstance();return Boolean.getBoolean("ironqa")&&
        mc.gameDirectory.getAbsolutePath().replace((char)92,'/').contains("/tools/vfx/.work/vfx_client_v2/runs/qa-");}
    static void ck(boolean ok,String label){if(!ok)throw new AssertionError(label+" stage="+stage+" age="+age);checks.add("OK "+label);}
    static void next(){stage++;age=0;}
    static void client(Runnable r){busy=true;Minecraft.getInstance().execute(()->{try{r.run();}catch(Throwable x){finish(x);}finally{busy=false;}});}
    static void forward(boolean on){client(()->Minecraft.getInstance().options.keyUp.setDown(on));}
    static void jump(){client(()->{var mc=Minecraft.getInstance();mc.setWindowActive(true);mc.options.keyJump.setDown(true);release=3;});}
    static void key(String name){client(()->{var mc=Minecraft.getInstance();mc.setWindowActive(true);var k=Arrays.stream(mc.options.keyMappings).filter(v->v.getName().equals(name)).findFirst().orElseThrow();KeyMapping.click(k.getKey());});}
    static void capture(String name){client(()->{try(var img=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){img.writeToFile(Path.of(System.getProperty("taotie.vfx.capture"),name));}catch(Exception ex){throw new IllegalStateException(ex);}});}
    static Object invoke(String cls,String name,Class<?>[] signature,Object... args)throws Exception{var m=Class.forName(cls).getDeclaredMethod(name,signature);m.setAccessible(true);return m.invoke(null,args);}
    static void finish(Throwable ex){if(done)return;done=true;try{if(ex!=null)checks.add("FAIL "+ex);else checks.add("PASS");Files.write(Path.of(System.getProperty("taotie.vfx.capture"),"iron-results.txt"),checks);}catch(Exception x){x.printStackTrace();}
        Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    static void tp(ServerPlayer p,double x,double y,double z,float yaw){p.setDeltaMovement(Vec3.ZERO);p.connection.teleport(origin.getX()+x,origin.getY()+y,origin.getZ()+z,yaw,0);p.hurtMarked=true;}
    static Zombie mob(ServerPlayer p,double x,double z){Zombie q=EntityType.ZOMBIE.create(p.serverLevel());q.setNoAi(true);q.setCanPickUpLoot(false);q.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.NETHERITE_HELMET));q.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);q.setHealth(100);q.setPersistenceRequired();q.setPos(origin.getX()+x,origin.getY(),origin.getZ()+z);p.serverLevel().addFreshEntity(q);return q;}
    static void transform(ServerPlayer p){var mask=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("ironman:transformer"));
        ck(mask!=null&&mask!=Items.AIR,"registered real transform mask");p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mask));p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);}
    @SubscribeEvent public static void tickClient(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!safe()||done)return;var mc=Minecraft.getInstance();
        if(impactDelay>0 && --impactDelay==0)capture("05-impact.png");
        if(mc.level!=null){long now=System.nanoTime(); if(stage>0 && now-lastSample>=1_000_000_000L){int f=mc.getFps();if(f>0)fps.add(f);lastSample=now;} try{observeFx();}catch(Exception ex){finish(ex);return;}}
        if(release>0&&--release==0)mc.options.keyJump.setDown(false);
        if(mc.player==null&&mc.getSingleplayerServer()==null&&mc.getOverlay()==null&&mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
            // Central quickplay normally opens directly; allow its disposable title fallback once.
            if(ticks++>120){ticks=0;mc.createWorldOpenFlows().loadLevel(mc.screen,"vfx_stage");}
        }
    }
    static void arm(ServerPlayer p){for(String s:List.of("palm","fullpower","spin","missile"))p.getPersistentData().remove("ironman_cd_"+s);p.getPersistentData().putInt("ironman_flux",1000);pvp.ironman.ability.IronManAbilities.syncClassSkills(p);}
    @SubscribeEvent public static void tickServer(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!safe()||done||busy||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
        try{if(++age>240)throw new AssertionError("timeout "+stage);
            switch(stage){
            case 0->{if(age<40)return;origin=p.blockPosition().atY(81);
                for(int x=-3;x<=18;x++)for(int z=-2;z<=20;z++)p.serverLevel().setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());
                p.setGameMode(GameType.ADVENTURE);p.getInventory().clearContent();p.serverLevel().setDayTime(18000);tp(p,.5,0,.5,0);transform(p);client(()->Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));next();}
            case 1->{if(age<20)return;ck(pvp.ironman.ability.IronManAbilities.isTransformed(p),"right-click equipped armor");start=p.position();forward(true);jump();next();}
            case 2->{if(age<5)return;jump();next();}
            case 3->{if(age<11)return;ck(pvp.ironman.ability.IronManAbilities.isFlying(p),"real double jump started thrust");ck(p.getZ()>start.z+1.2,"directional flight dz="+(p.getZ()-start.z));ck(pvp.ironman.ability.Reactor.energy(p)<920,"energy drains in flight");forward(false);capture("01-flight.png");next();}
            case 4->{if(age<130)return;ck(!pvp.ironman.ability.IronManAbilities.isFlying(p),"jet no longer active");client(()->Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));tp(p,10.5,0,.5,0);foe=mob(p,10.5,7.5);arm(p);next();}
            case 5->{if(age<12)return;key("key.classskills.slot_1");next();}
            case 6->{if(age<14)return;ck(foe.getHealth()<100,"V actual projectile hit, hp="+foe.getHealth());capture("02-volleys.png");next();}
            case 7->{if(age<20)return;foe.discard();foe=mob(p,10.5,5.5);other=mob(p,7.5,.5);
                for(int z=-1;z<=2;z++)for(int y=0;y<4;y++)p.serverLevel().setBlockAndUpdate(origin.offset(9,y,z),Blocks.STONE_BRICKS.defaultBlockState());arm(p);key("key.classskills.slot_2");next();}
            case 8->{if(age<19)return;ck(foe.getHealth()<100,"B visible target hurt");ck(other.getHealth()==100,"B covered target unharmed");capture("03-ring.png");next();}
            case 9->{if(age<50)return;foe.discard();other.discard();foe=mob(p,10.5,8.5);arm(p);key("key.classskills.slot_3");next();}
            case 10->{if(age<8)return;capture("04-salvo.png");next();}
            case 11->{if(age<45)return;var hitsField=pvp.ironman.ability.SkillActions.class.getDeclaredField("MISSILE_HITS");hitsField.setAccessible(true);var ledger=(Map<UUID,Map<UUID,Integer>>)hitsField.get(null);int hits=ledger.get(p.getUUID()).getOrDefault(foe.getUUID(),0);ck(hits>=1&&hits<=6&&foe.getHealth()<100,"R successful hits="+hits+" of cap 6; hp="+foe.getHealth());arm(p);p.getPersistentData().putInt("ironman_flux",0);key("key.classskills.slot_1");next();}
            case 12->{if(age<5)return;ck(pvp.ironman.ability.SkillCooldowns.remaining(p,"fullpower",p.serverLevel().getGameTime())==0,"insufficient power does not start cooldown");key("key.hotbar.2");if(foe.isAlive())foe.discard();arm(p);tp(p,10.5,0,.5,0);foe=mob(p,10.5,7.5);next();}
            case 13->{if(age<15)return;key("key.use");next();}
            case 14->{if(age<10)return;ck(p.getMainHandItem().isEmpty() && foe.getHealth()<100,"holding no item fired palm via first-person use key; hp="+foe.getHealth());key("key.hotbar.1");next();}
            case 15->{if(age<8)return;ck(!p.getMainHandItem().isEmpty(),"switched back to reactor");var balance=pvp.ironman.ability.Reactor.energy(p);p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);ck(sawWake,"dual nozzle motion samples reached client");ck(sawSpin,"ring event reached client");ck(sawContact,"beam contact event reached client");ck(sawBlast,"salvo contact event reached client");
            ck(!pvp.ironman.ability.IronManAbilities.isTransformed(p),"normal item releases armor");ck(pvp.ironman.ability.Reactor.energy(p)==balance,"untransform cannot refill reactor");var fs=new ArrayList<>(fps);Collections.sort(fs);if(!fs.isEmpty())checks.add("FPS 1s samples="+fs.size()+", min="+fs.get(0)+", median="+fs.get(fs.size()/2)+", max="+fs.get(fs.size()-1));finish(null);}
            default->throw new AssertionError("invalid stage");}
        }catch(Throwable ex){finish(ex);}
    }
}
