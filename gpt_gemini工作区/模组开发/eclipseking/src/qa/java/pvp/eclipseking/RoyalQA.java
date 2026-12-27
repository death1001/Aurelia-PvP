package pvp.eclipseking;
import net.minecraft.client.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RoyalQA {
    static final boolean ON=Boolean.getBoolean("king.royal"), NO_SKY=Boolean.getBoolean("king.nosky"), LIVE_ONLY=Boolean.getBoolean("king.domainlive"), PLANT_ONLY=Boolean.getBoolean("king.plant");
    static boolean livePassed;
    static volatile int netherStep;static int netherTicks;static Vec3 home;
    static int round,stage=PLANT_ONLY?3:0,clock,started,serial;
    static volatile boolean reset=true,done;
    static Cow target,second;
    static Vec3 base;
    static boolean shot1,shot2,shot3,observed,outside,sun,planted;
    static volatile boolean observer;static int obsTicks;static net.minecraftforge.common.util.FakePlayer monarch;static float before;
    static final int[] KEYS={81,69,82,70,86};
    static void next(){stage++;started=clock;shot1=shot2=shot3=observed=false;reset=true;}
    static void input(int code){
        var mc=Minecraft.getInstance();mc.setWindowActive(true);var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.post(new net.minecraftforge.client.event.InputEvent.Key(code,0,1,0));
        bus.post(new net.minecraftforge.client.event.InputEvent.Key(code,0,0,0));
        serial++;
    }
    static void snap(String name){ModelQA.snap("royal-"+(round==0?"third-":"first-")+name);}
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        if(NO_SKY&&(!LIVE_ONLY||livePassed)){
            if(netherStep==0){
                home=p.position();Transformation.end(p);var level=e.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
                for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){var loc=new net.minecraft.core.BlockPos(x,100,z);level.setBlockAndUpdate(loc,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());for(int y=1;y<=5;y++)level.removeBlock(loc.above(y),false);}
                p.teleportTo(level,.5,101,.5,0,0);netherStep=1;netherTicks=0;
            }else if(netherStep==1&&++netherTicks>=20){
                String err=Transformation.begin(p,null,false);if(err!=null)throw new AssertionError(err);
                var r=Regalia.of(p);r.d.putFloat("hp",r.max()*.5f);r.settle();netherStep=2;
            }else if(netherStep==3){
                p.teleportTo(e.getServer().overworld(),home.x,home.y,home.z,0,0);
                if(RoyalSkills.domains.containsKey(p)||RoyalSkills.view(p)!=null)throw new AssertionError("dimension did not clear domain");
                netherStep=4;
            }else if(netherStep==5){
                System.out.println("ROYAL NOSKY COMPLETE");done=true;ModelQA.done=true;
            }
            return;
        }
        if(LIVE_ONLY&&!livePassed&&!observer&&base==null){base=p.position();Transformation.end(p);observer=true;}
        if(observer){
            if(++obsTicks==1){
                p.setPos(base);RoyalSkills.syncPosition(p);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.setHealth(p.getMaxHealth());p.invulnerableTime=0;
                monarch=new net.minecraftforge.common.util.FakePlayer(p.serverLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"DomainQA"));
                monarch.setPos(base.add(0,0,6));String err=Transformation.begin(monarch,null,false);if(err!=null)throw new AssertionError(err);
                var r=Regalia.of(monarch);r.d.putFloat("hp",r.max()*.5f);r.settle();before=p.getHealth();
                RoyalSkills.input(monarch,10);
            }
            if(obsTicks<=85){if(p.position().distanceToSqr(base)>1){p.setPos(base);RoyalSkills.syncPosition(p);}var r=Regalia.of(monarch);r.tick();RoyalSkills.update(monarch,r);}
            if(obsTicks==60){if(p.getHealth()>=before)throw new AssertionError("domain pulse missed real enemy "+p.getHealth()+" / "+before+" cast="+RoyalSkills.view(monarch)+" domain="+RoyalSkills.domains.get(monarch)+" owner="+monarch.position()+" target="+p.position()+" eligible="+Halberd.target(monarch,p)+" god="+p.getAbilities().invulnerable+" fireImmune="+p.fireImmune()+" resistance="+p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE));before=p.getHealth();p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,80));}
            if(obsTicks==80){if(p.getHealth()!=before)throw new AssertionError("fire resistance did not protect");p.removeEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE);}
            if(obsTicks==85){RoyalSkills.clear(monarch);Transformation.end(monarch);System.out.println("ROYAL REAL DOMAIN pulse/fire-resistance verified");System.out.println("ROYAL COMPLETE keys="+serial+" domain="+RoyalSkills.domains.size());observer=false;livePassed=true;if(!NO_SKY)ModelQA.done=true;}
            return;
        }
        if(!Transformation.active(p))return;
        if(base==null){
            base=p.position();target=EntityType.COW.create(p.level());target.setNoAi(true);target.setSilent(true);target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);target.setPos(base.add(0,0,4));p.level().addFreshEntity(target);
            second=EntityType.COW.create(p.level());second.setNoAi(true);second.setSilent(true);second.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);second.setHealth(500);second.setPos(base.add(3,0,8));p.level().addFreshEntity(second);
        }
        if(reset && RoyalSkills.view(p)==null && !RoyalSkills.domains.containsKey(p)){
            var r=Regalia.of(p);r.d.putFloat("hp",r.max()*.55f);r.settle();r.d.putInt("sun",8);
            for(var skill:Regalia.Skill.values())r.d.remove("cd"+skill);
            r.d.remove("open");r.d.remove("action");p.setPos(base);RoyalSkills.syncPosition(p);
            target.setPos(base.add(0,0,4));target.setDeltaMovement(Vec3.ZERO);second.setPos(base.add(3,0,8));second.setDeltaMovement(Vec3.ZERO);reset=false;
        }
    }
    static void fail(String msg){System.out.println("ROYAL FAILED "+msg);ModelQA.failed=true;done=true;Minecraft.getInstance().stop();}
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END||!ModelQA.ready||done)return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        if(NO_SKY){
            if(netherStep==2&&KingSync.clientActive(mc.player.getUUID())&&!mc.level.dimensionType().hasSkyLight()&&mc.screen==null){
                mc.options.hideGui=false;mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(0);mc.player.setYRot(0);
                var v=KingSync.skills().stream().filter(a->a.kind()==10).findFirst().orElse(null);
                if(!observed){input(86);observed=true;}
                if(v!=null&&mc.level.getGameTime()-v.start()>=68){ModelQA.snap("royal-nosky-domain");netherStep=3;}
            }
            if(netherStep==4&&mc.level.dimensionType().hasSkyLight()&&mc.screen==null&&!KingSync.clientActive(mc.player.getUUID())){
                if(KingSync.skills().stream().anyMatch(v->v.dimension().equals(mc.level.dimension().location().toString())))throw new AssertionError("stale domain");
                ModelQA.snap("royal-nosky-restored");netherStep=5;
            }
            return;
        }
        if(!KingSync.clientActive(mc.player.getUUID()))return;
        mc.setWindowActive(true);clock++;var p=mc.player;p.setYRot(0);p.yBodyRot=p.yBodyRotO=0;p.setXRot(round==0?0:18);
        mc.options.setCameraType(round==0?CameraType.THIRD_PERSON_FRONT:CameraType.FIRST_PERSON);mc.options.hideGui=round==0;mc.options.bobView().set(false);
        var state=KingSync.get(p.getUUID());var visual=KingSync.skills().stream().filter(a->a.actor().equals(p.getUUID())&&a.kind()==stage+6).findFirst().orElse(null);
        if(clock-started>450){fail("stage="+stage+" round="+round+" visual="+visual);return;}
        if(!observed&&visual==null&&!reset&&clock-started>=12){input(KEYS[stage]);observed=true;return;}
        if(visual!=null){
            float t=mc.level.getGameTime()-visual.start();
            int[] first={7,8,20,14,25};int[] second={13,15,43,64,65};
            if(!shot1&&t>=first[stage]){snap((stage+1)+"-windup");shot1=true;}
            if(!shot2&&t>=second[stage]){snap((stage+1)+"-impact");shot2=true;}
            if(stage==4&&t>=37&&t<=39&&!planted){snap("5-plant");planted=true;}
            if(stage==4&&t>=82&&t<=90&&!sun){p.setYRot(90);p.setXRot(-4);mc.options.setCameraType(CameraType.FIRST_PERSON);if(t>=85){snap("5-domain-sun");sun=true;}}
            if(stage==4&&t>=100&&!shot3){snap("5-domain-sky");shot3=true;mc.getSingleplayerServer().execute(()->{var a=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);a.setPos(base.add(26,0,0));RoyalSkills.syncPosition(a);});}
            if(stage==4&&shot3&&t>=115&&t<=117&&!outside){outside=true;snap("5-domain-outside");}
        }
        if(observed&&shot1&&shot2&&visual==null){
            if(stage<4){next();return;}
            snap("5-domain-restored");if(round++==0){stage=PLANT_ONLY?3:0;outside=sun=planted=false;started=clock;shot1=shot2=shot3=observed=false;reset=true;}
            else {
                done=true;mc.getSingleplayerServer().execute(()->{
                    var a=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                    Transformation.end(a);observer=true;
                });
            }
        }
    }
}