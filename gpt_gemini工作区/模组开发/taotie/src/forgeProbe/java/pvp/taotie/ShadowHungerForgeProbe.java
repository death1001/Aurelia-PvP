package pvp.taotie;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.PvpCombatUtil;

/** Optional isolated-world fixture. Never package this class into the player-facing jar. */
@Mod.EventBusSubscriber(modid=TaotieMod.MOD_ID)
public final class ShadowHungerForgeProbe {
    static final Vec3 O=new Vec3(.5,180,.5); static ServerPlayer p,enemy,ally,extra,spare;
    static int phase,serial,checks; static long expiry;
    static final String B="taotie_cd_b",R="taotie_cd_r";
    static void ok(boolean b,String name) { if(!b)throw new AssertionError(name);checks++;LogUtils.getLogger().info("TAOTIE QA PASS: {}",name); }
    static final class Sink extends Connection {
        Sink(){super(PacketFlow.SERVERBOUND);}
        public void send(Packet<?> packet){}
        public void send(Packet<?> packet,PacketSendListener listener){}
    }
    static ServerPlayer actor(ServerLevel w,String team,double x,double z) {
        var a=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"HungryQA"+(++serial)));
        var c=new Sink();new EmbeddedChannel(c);w.getServer().getPlayerList().placeNewPlayer(c,a);
        a.setGameMode(GameType.SURVIVAL);a.addTag(team);move(a,x,z,0);return a;
    }
    static void move(ServerPlayer a,double x,double z,float yaw){a.teleportTo(a.serverLevel(),O.x+x,O.y,O.z+z,yaw,0);}
    static void cast(int slot)throws Exception {
        // This is the server entry point directly called by C2SCastSlotPacket's consumer.
        Method m=ClassSkillsMod.class.getDeclaredMethod("handleCast",ServerPlayer.class,int.class,UUID.class);
        m.setAccessible(true);m.invoke(null,p,slot,new UUID(0,0));
    }
    static void buff(ServerPlayer a,MobEffect f,int amp){a.addEffect(new MobEffectInstance(f,400,amp,false,true));}
    static double harvestMod(Attribute a){return p.getAttribute(a).getModifiers().stream()
        .filter(m->m.getName().startsWith("taotie_hunger_")).mapToDouble(m->m.getAmount()).sum();}
    static void setup(MinecraftServer s)throws Exception{
        ServerLevel w=s.overworld();s.setPvpAllowed(true);
        for(int x=-9;x<=9;x++)for(int z=-3;z<=22;z++)w.setBlockAndUpdate(new BlockPos(x,179,z),Blocks.STONE.defaultBlockState());
        p=actor(w,"al_t1",0,0);ally=actor(w,"al_t1",0,4);enemy=actor(w,"al_t2",0,20);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TaotieMod.MORPHER.get()));
        p.getMainHandItem().use(w,p,InteractionHand.MAIN_HAND);
        ok(ClassSkillsAPI.hasOverride(p,"taotie"),"using the morpher installs the ClassSkills override");
        cast(1);ok(!p.getPersistentData().contains(B) && p.position().distanceToSqr(O)<.0001,"ally and out-of-range enemy rejected, cooldown unchanged");
        move(ally,4,0,0);move(enemy,0,7,0);enemy.setGameMode(GameType.CREATIVE);cast(1);
        ok(!p.getPersistentData().contains(B),"creative target rejected");enemy.setGameMode(GameType.SPECTATOR);cast(1);
        ok(!p.getPersistentData().contains(B),"spectator target rejected");enemy.setGameMode(GameType.SURVIVAL);
        w.setBlockAndUpdate(new BlockPos(0,181,3),Blocks.STONE.defaultBlockState());cast(1);
        ok(!p.getPersistentData().contains(B),"wall occludes target");w.setBlockAndUpdate(new BlockPos(0,181,3),Blocks.AIR.defaultBlockState());
        enemy.setYRot(180);
        for(int x=-2;x<=2;x++)for(int z=8;z<=10;z++)w.setBlockAndUpdate(new BlockPos(x,179,z),Blocks.AIR.defaultBlockState());
        cast(1);ok(!p.getPersistentData().contains(B),"void behind target is not a landing");
        for(int x=-2;x<=2;x++)for(int z=8;z<=10;z++)w.setBlockAndUpdate(new BlockPos(x,179,z),Blocks.MAGMA_BLOCK.defaultBlockState());
        cast(1);ok(!p.getPersistentData().contains(B),"magma rejected for every candidate");
        for(int x=-2;x<=2;x++)for(int z=8;z<=10;z++)w.setBlockAndUpdate(new BlockPos(x,179,z),Blocks.STONE.defaultBlockState());
        PvpCombatUtil.applyRoot(p,s,50);cast(1);
        ok(!p.getPersistentData().contains(B) && p.position().distanceToSqr(O)<.0001,"rooted caster cannot blink or waste B cooldown");
        PvpCombatUtil.clearRoot(p);
        cast(1);ok(p.getZ()>enemy.getZ()+1 && p.position().distanceToSqr(enemy.position())<3,"lands behind current target yaw after turn");
        ok(p.getPersistentData().getLong(B)-w.getGameTime()==360,"18 s B cooldown only on success");
        Vec3 first=p.position();move(enemy,0,11,90);cast(1);ok(first.distanceToSqr(p.position())<.001,"B repeated during cooldown cannot move");
        move(p,0,0,0);move(enemy,0,3,180);buff(ally,MobEffects.MOVEMENT_SPEED,2);
        enemy.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,-1,0));
        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,300,0,true,true));
        enemy.addEffect(new MobEffectInstance(MobEffects.POISON,200,0));
        enemy.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,200,0));
        enemy.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,140,1));
        PvpCombatUtil.applyRoot(enemy,s,50);
        enemy.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,60,4,false,true));cast(2);
        ok(!p.getPersistentData().contains(R) && harvestMod(Attributes.ATTACK_DAMAGE)==0,"no eligible buffs: no R cooldown or stats");
        ok(ally.hasEffect(MobEffects.MOVEMENT_SPEED)&&enemy.hasEffect(MobEffects.FIRE_RESISTANCE)&&enemy.hasEffect(MobEffects.POISON)&&enemy.hasEffect(MobEffects.NIGHT_VISION)&&enemy.hasEffect(MobEffects.MOVEMENT_SPEED)&&enemy.getEffect(MobEffects.FIRE_RESISTANCE).getAmplifier()==1&&enemy.hasEffect(MobEffects.JUMP)&&enemy.getEffect(MobEffects.JUMP).getAmplifier()==128&&enemy.hasEffect(MobEffects.DAMAGE_RESISTANCE)&&enemy.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier()==4,"ally, layered infinite, ambient, harmful, utility, anti-jump root and respawn protection retained");
        PvpCombatUtil.clearRoot(enemy);enemy.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        buff(enemy,MobEffects.DAMAGE_BOOST,2);move(enemy,0,9.02,0);cast(2);
        ok(enemy.hasEffect(MobEffects.DAMAGE_BOOST) && !p.getPersistentData().contains(R),"R uses a true 9-block sphere");
        move(enemy,0,3,0);w.setBlockAndUpdate(new BlockPos(0,181,1),Blocks.STONE.defaultBlockState());cast(2);
        ok(enemy.hasEffect(MobEffects.DAMAGE_BOOST) && !p.getPersistentData().contains(R),"R does not strip buffs through a solid wall");
        w.setBlockAndUpdate(new BlockPos(0,181,1),Blocks.AIR.defaultBlockState());
        buff(enemy,MobEffects.DAMAGE_RESISTANCE,1);buff(enemy,MobEffects.JUMP,0);
        extra=actor(w,"al_t2",4,3);buff(extra,MobEffects.JUMP,0);buff(extra,MobEffects.REGENERATION,1);
        spare=actor(w,"al_t2",6,4);buff(spare,MobEffects.DAMAGE_BOOST,1);cast(2);
        ok(!enemy.hasEffect(MobEffects.DAMAGE_BOOST)&&!enemy.hasEffect(MobEffects.DAMAGE_RESISTANCE)&&enemy.hasEffect(MobEffects.JUMP),"strongest two per target, third remains");
        ok(!extra.hasEffect(MobEffects.JUMP)&&!extra.hasEffect(MobEffects.REGENERATION)&&spare.hasEffect(MobEffects.DAMAGE_BOOST),"four removals total, nearest first");
        ok(harvestMod(Attributes.ATTACK_DAMAGE)==6 && harvestMod(Attributes.ARMOR)==6 && Math.abs(harvestMod(Attributes.MOVEMENT_SPEED)-.12)<1e-8,"six-point cap on all three transient attributes");
        ok(!p.hasEffect(MobEffects.DAMAGE_BOOST)&&p.getPersistentData().getLong(R)-w.getGameTime()==900,"no copied potion and 45 s cooldown");
        buff(enemy,MobEffects.DAMAGE_BOOST,2);cast(2);ok(enemy.hasEffect(MobEffects.DAMAGE_BOOST),"repeat R does not consume another effect");
        expiry=w.getGameTime()+120;phase=1;
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(!Boolean.getBoolean("taotie.br.qa")||e.phase!=TickEvent.Phase.END||phase==3||e.getServer().getTickCount()<10)return;
        MinecraftServer s=e.getServer();
        try{
            if(phase==0){setup(s);return;}
            // Embedded network sinks are not in the socket tick list. Drive the same player
            // tick invoked by ServerGamePacketListenerImpl, not the ability or its timer.
            if(phase==1) p.doTick();
            if(phase!=1 || s.overworld().getGameTime()<=expiry)return;
            ok(harvestMod(Attributes.ATTACK_DAMAGE)==0 && harvestMod(Attributes.ARMOR)==0 && harvestMod(Attributes.MOVEMENT_SPEED)==0,"all R attributes removed after 120 server ticks");
            p.getPersistentData().remove(R);buff(enemy,MobEffects.DAMAGE_BOOST,0);cast(2);
            ok(harvestMod(Attributes.ARMOR)>0,"can earn a fresh non-stacking reward");
            var nether=s.getLevel(Level.NETHER);p.teleportTo(nether,0,128,0,0,0);
            ok(harvestMod(Attributes.ARMOR)==0 && !ShadowHunger.enemy(p,enemy),"changing dimension cleans buff and excludes old-world targets");
            p.teleportTo(s.overworld(),O.x,O.y,O.z,0,0);buff(enemy,MobEffects.DAMAGE_BOOST,1);p.getPersistentData().remove(R);cast(2);
            ok(harvestMod(Attributes.ARMOR)>0,"R still works after dimension round trip");
            p.kill();ok(harvestMod(Attributes.ARMOR)==0 && !TaotieManager.isTransformed(p),"death clears stats and transform");
            p=spare;move(p,3,0,0);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TaotieMod.MORPHER.get()));
            p.getMainHandItem().use(p.serverLevel(),p,InteractionHand.MAIN_HAND);
            buff(ally,MobEffects.DAMAGE_BOOST,1);cast(2);ok(harvestMod(Attributes.ARMOR)>0,"independent second caster receives their own modifiers");
            s.getPlayerList().remove(p);
            ok(harvestMod(Attributes.ARMOR)==0 && !TaotieManager.isTransformed(p),"logout clears modifiers and the registered override");
            LogUtils.getLogger().info("TAOTIE QA COMPLETE: {} checks",checks);phase=3;s.halt(false);
        }catch(Throwable ex){LogUtils.getLogger().error("TAOTIE QA FAILED after "+checks,ex);phase=3;s.halt(false);}
    }
}
