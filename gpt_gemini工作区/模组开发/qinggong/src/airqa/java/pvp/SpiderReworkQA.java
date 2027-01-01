package pvp;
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
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Actual client keys + server trajectory in one small generated flat test world. */
@Mod.EventBusSubscriber(modid="qinggong",value=Dist.CLIENT)
public final class SpiderReworkQA {
    static volatile boolean busy,done;
    static int stage,age,ticks,release; static BlockPos origin;
    static Vec3 start,wallStart,markStart; static Zombie foe,other;
    static final List<String> checks=new ArrayList<>();
    static boolean safe(){var mc=Minecraft.getInstance();return Boolean.getBoolean("spiderqa")&&
        mc.gameDirectory.getAbsolutePath().replace((char)92,'/').contains("/tools/vfx/.work/vfx_client_v2/runs/qa-");}
    static void ck(boolean ok,String label){if(!ok)throw new AssertionError(label+" stage="+stage+" age="+age);checks.add("OK "+label);}
    static void next(){stage++;age=0;}
    static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
    static void stamina(ServerPlayer p,float n){patch(p).setStamina(n);patch(p).resetActionTick();}
    static float stamina(ServerPlayer p){return patch(p).getStamina();}
    static void client(Runnable r){busy=true;Minecraft.getInstance().execute(()->{try{r.run();}catch(Throwable x){finish(x);}finally{busy=false;}});}
    static void forward(boolean on){client(()->Minecraft.getInstance().options.keyUp.setDown(on));}
    static void jump(){client(()->{var mc=Minecraft.getInstance();mc.setWindowActive(true);mc.options.keyJump.setDown(true);release=3;});}
    static void key(String name){client(()->{var mc=Minecraft.getInstance();mc.setWindowActive(true);var k=Arrays.stream(mc.options.keyMappings).filter(v->v.getName().equals(name)).findFirst().orElseThrow();KeyMapping.click(k.getKey());});}
    static void capture(String name){client(()->{try(var img=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){img.writeToFile(Path.of(System.getProperty("taotie.vfx.capture"),name));}catch(Exception ex){throw new IllegalStateException(ex);}});}
    static Object invoke(String cls,String name,Class<?>[] signature,Object... args)throws Exception{var m=Class.forName(cls).getDeclaredMethod(name,signature);m.setAccessible(true);return m.invoke(null,args);}
    static void finish(Throwable ex){if(done)return;done=true;try{if(ex!=null)checks.add("FAIL "+ex);else checks.add("PASS");Files.write(Path.of(System.getProperty("taotie.vfx.capture"),"spider-results.txt"),checks);}catch(Exception x){x.printStackTrace();}
        Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    static void tp(ServerPlayer p,double x,double y,double z,float yaw){p.setDeltaMovement(Vec3.ZERO);p.connection.teleport(origin.getX()+x,origin.getY()+y,origin.getZ()+z,yaw,0);p.hurtMarked=true;}
    static void resetSlots(ServerPlayer p){for(String s:List.of("spiderman_cd_slow","spiderman_cd_pull","spiderman_cd_domain"))p.getPersistentData().remove(s);try{invoke("pvp.spiderman.ability.SkillCooldowns","clear",new Class[]{ServerPlayer.class},p);invoke("pvp.spiderman.ability.SpiderAbilities","syncClassSkills",new Class[]{ServerPlayer.class},p);}catch(Exception e){throw new IllegalStateException(e);}}
    static Zombie mob(ServerPlayer p,double x,double z){Zombie q=EntityType.ZOMBIE.create(p.serverLevel());q.setNoAi(true);q.setPersistenceRequired();q.setPos(origin.getX()+x,origin.getY(),origin.getZ()+z);p.serverLevel().addFreshEntity(q);return q;}
    static void transform(ServerPlayer p){var mask=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("spiderman:transform_item"));
        ck(mask!=null&&mask!=Items.AIR,"registered real transform mask");p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mask));p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);}
    @SubscribeEvent public static void tickClient(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!safe()||done)return;var mc=Minecraft.getInstance();
        if(release>0&&--release==0)mc.options.keyJump.setDown(false);
        if(mc.player==null&&mc.getSingleplayerServer()==null&&mc.getOverlay()==null&&mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
            // Central quickplay normally opens directly; allow its disposable title fallback once.
            if(ticks++>120){ticks=0;mc.createWorldOpenFlows().loadLevel(mc.screen,"vfx_stage");}
        }
    }
    @SubscribeEvent public static void tickServer(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!safe()||done||busy||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
        try{
            if(++age>350)throw new AssertionError("stage timeout "+stage);
            switch(stage){
                case 0->{if(age<30)return;origin=p.blockPosition().atY(81);
                    for(int x=-10;x<=30;x++)for(int z=-5;z<=24;z++)p.serverLevel().setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());
                    for(int x=-3;x<=3;x++)for(int y=0;y<8;y++)p.serverLevel().setBlockAndUpdate(origin.offset(x,y,6),Blocks.STONE_BRICKS.defaultBlockState());
                    p.setGameMode(GameType.ADVENTURE);p.getInventory().clearContent();p.serverLevel().setDayTime(18000);p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,p.server);
                    patch(p).toVanillaMode(true);tp(p,.5,0,.5,0);transform(p);p.addTag(Qinggong.BASIC);p.addTag(Qinggong.THIRD);next();}
                case 1->{if(age<20)return;ck(Qinggong.spiderExclusive(p),"Spider-specific jump exclusive even with legacy triple-jump tags");stamina(p,12);start=p.position();forward(true);jump();next();}
                case 2->{if(age<7)return;double dz=p.getZ()-start.z,dy=p.getY()-start.y;
                    ck(dz>1.7&&dy>.35,"actual directional W jump z="+dz+" y="+dy);ck(Math.abs(stamina(p)-12)<.12,"ground jump free");next();}
                case 3->{if(p.getZ()<origin.getZ()+5.3)return;wallStart=p.position();next();}
                case 4->{if(age<12)return;ck(p.getY()-wallStart.y>.45,"hold W climbs actual wall dy="+(p.getY()-wallStart.y));capture("spider-climb.png");wallStart=p.position();jump();next();}
                case 5->{if(age<7)return;ck(p.getZ()<wallStart.z-.7,"wall-kick pushes away from solid wall dz="+(p.getZ()-wallStart.z));ck(Qinggong.used(p)==1&&Math.abs(stamina(p)-8)<.15,"wall-kick uses exactly one shared four-stamina air jump");forward(false);jump();next();}
                case 6->{if(age<8)return;ck(Qinggong.used(p)==1&&Math.abs(stamina(p)-8)<.15,"third jump rejected despite extra legacy tag");p.removeTag(Qinggong.BASIC);p.removeTag(Qinggong.THIRD);
                    tp(p,13.5,0,.5,0);foe=mob(p,13.5,13.5);resetSlots(p);next();}
                case 7->{if(age<15)return;start=p.position();key("key.classskills.slot_1");next();}
                case 8->{if(foe.getHealth()>=20f)return;ck(foe.getHealth()<20f,"real V skill projectile damaged enemy: hp="+foe.getHealth());ck(foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"V slow applied");capture("spider-mark.png");markStart=p.position();key("key.classskills.slot_2");next();}
                case 9->{if(age<9)return;ck(p.getZ()-markStart.z>1,"actual far B pursuit movement z="+(p.getZ()-markStart.z));ck(foe.getHealth()<20f,"B target remains valid");capture("spider-pursuit.png");
                    foe.discard();tp(p,13.5,0,.5,0);foe=mob(p,13.5,13.5);resetSlots(p);next();}
                case 10->{if(age<15)return;key("key.classskills.slot_1");next();}
                case 11->{if(foe.getHealth()>=20f)return;
                    for(int x=11;x<=15;x++)for(int y=0;y<3;y++)p.serverLevel().setBlockAndUpdate(origin.offset(x,y,5),Blocks.BLACKSTONE.defaultBlockState());
                    markStart=p.position();key("key.classskills.slot_2");next();}
                case 12->{if(age<10)return;ck(p.position().distanceTo(markStart)<.8,"marked target behind solid wall cannot pull caster through");foe.discard();
                    for(int x=11;x<=15;x++)for(int y=0;y<3;y++)p.serverLevel().setBlockAndUpdate(origin.offset(x,y,5),Blocks.AIR.defaultBlockState());
                    other=mob(p,13.5,15.5);resetSlots(p);key("key.classskills.slot_3");next();}
                case 13->{if(age<24)return;boolean active=(boolean)invoke("pvp.spiderman.domain.DomainManager","isActive",new Class[]{UUID.class},p.getUUID());
                    ck(active,"actual R activates moving domain");ck(other.getHealth()<20f,"R reaches enemy 15 blocks away");capture("spider-domain.png");
                    p.getPersistentData().remove("spiderman_sense_last");Arrow arrow=new Arrow(p.serverLevel(),other);arrow.setPos(p.getX(),p.getY()+1.1,p.getZ()+10);arrow.setDeltaMovement(0,0,-1.25);p.serverLevel().addFreshEntity(arrow);next();}
                case 14->{if(age<6)return;ck(p.getPersistentData().contains("spiderman_sense_last"),"approaching hostile arrow triggers private sense pre-warning");p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);next();}
                case 15->{if(age<8)return;boolean transformed=(boolean)invoke("pvp.spiderman.ability.SpiderAbilities","isTransformed",new Class[]{net.minecraft.world.entity.player.Player.class},p);ck(!transformed,"normal right-click untransforms");finish(null);}
                default->throw new AssertionError("unreachable stage");
            }
        }catch(Throwable ex){finish(ex);}
    }
}