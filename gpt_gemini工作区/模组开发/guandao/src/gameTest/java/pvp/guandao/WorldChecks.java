package pvp.guandao;
import java.util.*;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;

@GameTestHolder("guandao")
@PrefixGameTestTemplate(false)
public final class WorldChecks {
    static final Map<UUID,Sink> clients=new HashMap<>();
    static final class Sink extends Connection{
        Sink(){super(PacketFlow.SERVERBOUND);}
        final List<Net.Flight> seen=new ArrayList<>();
        @Override public void send(Packet<?> p){
            if(p instanceof net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket pkt
                &&pkt.getIdentifier().toString().equals("guandao:spells")){
                var b=pkt.getData();
                try{
                    if(b.readVarInt()==3){
                        var f=new Net.Flight(b.readVarInt(),b.readUnsignedByte(),
                            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readFloat(),b.readBoolean());
                        if(b.isReadable())throw new AssertionError("extra animation bytes");
                        seen.add(f);
                    }
                }finally{b.release();}
            }
        }
        @Override public void send(Packet<?> p, PacketSendListener s){send(p);}
    }
    static int serial;
    static ServerPlayer actor(ServerLevel w,Vec3 a){
        var p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"SabQA"+(++serial)));var c=new Sink();new EmbeddedChannel(c);clients.put(p.getUUID(),c);
        w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);for(int t=0;t<65;t++)p.tick();p.teleportTo(w,a.x,a.y,a.z,0,0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Saber.SWORD.get()));return p;
    }
    static final class Target extends Zombie {
        final List<Float> damage=new ArrayList<>();
        Target(ServerLevel w,Vec3 pos){
            super(w);setNoAi(true);setNoGravity(true);moveTo(pos);
            getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
            setHealth(100);w.addFreshEntity(this);
        }
        @Override public boolean hurt(DamageSource src,float n){
            boolean ok=super.hurt(src,n);
            if(ok&&src.getEntity() instanceof ServerPlayer)damage.add(n);
            return ok;
        }
    }
    static void motion(GameTestHelper h,ServerPlayer p,Motions.Clip expected){
        if(!net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))return;
        h.assertTrue(Motions.playing(p,expected),"active animation "+expected);
        var anim=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatchAsOptional(p)
            .orElseThrow().getServerAnimator().getPlayerFor(null).getRealAnimation().get();
        var clip=new yesman.epicfight.api.asset.JsonAssetLoader(yesman.epicfight.api.animation.AnimationManager.getAnimationResourceManager(),anim.getLocation())
            .loadAnimationClip(yesman.epicfight.gameasset.Armatures.BIPED.get());
        for(String bone:new String[]{"Torso","Head","Arm_R","Arm_L","Hand_R","Hand_L","Tool_R","Tool_L"})
            h.assertTrue(clip.hasJointTransform(bone),"missing "+bone+" in "+expected);
        h.assertTrue(!clip.hasJointTransform("Root")&&clip.getClipTime()>=.49f,"in-place motion");
    }
    static void advance(ServerPlayer p,int n){while(n-->0)Magic.step(p);}
    @GameTest(template="empty",timeoutTicks=150)
    public static void combat(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(8,0,8));
        var base=new BlockPos(pos.getX(),180,pos.getZ());
        Vec3 o=Vec3.atBottomCenterOf(base);
        for(int x=-5;x<=5;x++)for(int z=-3;z<=25;z++)w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        // The launch lane is above the template and persists between Gradle runs.
        for(int y=0;y<3;y++)w.setBlockAndUpdate(base.offset(0,y,4),Blocks.AIR.defaultBlockState());
        for(var mob:w.getEntitiesOfClass(Zombie.class,new AABB(o,o.add(0,0,25)).inflate(6)))mob.discard();
        var p=actor(w,o);
        p.setYRot(0);
        if(net.minecraftforge.fml.ModList.get().isLoaded("epicfight")){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemStackCapability(p.getMainHandItem());
            h.assertTrue(cap.getWeaponCategory()==yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.SPEAR,"weapon type "+cap.getWeaponCategory());
        }
        var near=new Target(w,o.add(2,0,0));
        var far=new Target(w,o.add(-4,0,0));
        var ally=actor(w,o.add(0,0,-2));
        p.addTag("al_t1");ally.addTag("al_t1");
        w.getChunkSource().move(p);w.getChunkSource().move(ally);
        h.assertTrue(AudioBank.clips.size()==20&&AudioBank.clips.values().stream().allMatch(a->a.isPresent()),"20 registered sounds");
        h.assertTrue(!BattleAccess.target(p,ally),"ally");
        h.assertTrue(p.getMainHandItem().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,new net.minecraft.resources.ResourceLocation("pvp_skills","weapons"))),"weapon tag");
        h.assertTrue(Magic.cast(p,1)&&!Magic.cast(p,1),"Z");
        motion(h,p,Motions.Clip.SWEEP);advance(p,4);h.assertTrue(near.damage.isEmpty(),"windup");
        advance(p,1);
        var s=Magic.states.get(p);
        h.assertTrue(near.damage.equals(List.of(7f))&&far.damage.equals(List.of(9.1f)),"sweep "+near.damage+far.damage);
        h.assertTrue(s.stacks==1&&!Magic.cast(p,1),"one stack and cooldown");
        h.assertTrue(s.shared==1&&s.lastImpact==Long.MIN_VALUE,"Z shares power without a basic attack cue");
        near.discard();far.discard();
        var foe=new Target(w,o.add(0,0,6));
        h.assertTrue(Magic.cast(p,2),"charge");
        motion(h,p,Motions.Clip.DRAG);advance(p,3);
        motion(h,p,Motions.Clip.LIFT);h.assertTrue(s.follow==40&&s.stacks==2&&foe.damage.equals(List.of(5f)),"launch "+foe.damage+" at "+p.position());
        h.assertTrue(Magic.cast(p,2),"follow");motion(h,p,Motions.Clip.BACKCUT);advance(p,3);
        h.assertTrue(foe.damage.equals(List.of(5f,7f))&&s.stacks==2&&!Magic.cast(p,2),"backcut");
        foe.discard();
        p.teleportTo(w,o.x,o.y,o.z,0,0);
        var boss=new Target(w,o.add(0,0,4));
        var distant=new Target(w,o.add(0,0,16));
        var dummy=new Target(w,o.add(1,0,0));
        dummy.hurt(p.damageSources().playerAttack(p),3);
        h.assertTrue(s.stacks==3,"melee builds meter");
        h.assertTrue(s.shared==3&&s.lastImpact==Magic.now(p),"basic hit shares awakening and impact");
        dummy.discard();
        h.assertTrue(Magic.cast(p,3)&&s.stacks==0,"empowered");
        h.assertTrue(s.shared==0,"empower consumption clears remote aura");
        motion(h,p,Motions.Clip.CLEAVE);advance(p,23);h.assertTrue(boss.damage.isEmpty(),"telegraph");
        advance(p,24);
        h.assertTrue(boss.damage.equals(List.of(8f,12f,6f))&&distant.damage.equals(List.of(12f,6f)),"wave "+boss.damage+distant.damage);
        boss.discard();distant.discard();
        var ring=new Target(w,o.add(3,0,0));
        s.stacks=3;
        p.getPersistentData().remove("guandao_cd1");
        h.assertTrue(Magic.cast(p,1),"empowered Z");motion(h,p,Motions.Clip.REVERSAL);advance(p,13);
        h.assertTrue(ring.damage.equals(List.of(7f,5f))&&s.stacks==1,"second sweep "+ring.damage);
        ring.discard();
        s.decay=Magic.now(p);advance(p,1);
        h.assertTrue(s.stacks==0&&s.shared==0,"decay and aura");
        s.stacks=3;
        p.getPersistentData().remove("guandao_cd2");
        var chargeTarget=new Target(w,o.add(0,0,15));
        h.assertTrue(Magic.cast(p,2),"start charged X");advance(p,10);
        h.assertTrue(s.follow>0&&chargeTarget.damage.equals(List.of(3f,5f)),"empowered rush "+chargeTarget.damage+" "+p.position()+" "+s.dir+" "+s.range+" "+s.follow+" "+s.empowered+" "+Magic.targets(p,p.position().add(0,1,0),4));
        Magic.cast(p,2);advance(p,3);
        h.assertTrue(chargeTarget.damage.equals(List.of(3f,5f,11f)),"empowered return");
        chargeTarget.discard();
        p.teleportTo(w,o.x,o.y,o.z,0,0);
        for(int y=0;y<3;y++)w.setBlockAndUpdate(base.offset(0,y,4),Blocks.STONE.defaultBlockState());
        var behind=new Target(w,o.add(0,0,5));
        p.getPersistentData().remove("guandao_cd2");
        Magic.cast(p,2);advance(p,12);
        h.assertTrue(p.getZ()<o.z+4&&behind.damage.isEmpty()&&s.follow==0,"wall");
        p.getPersistentData().remove("guandao_cd3");
        Magic.cast(p,3);
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);advance(p,1);
        h.assertTrue(s.action==0&&Magic.left(p,3)>0,"swap cancels");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Saber.SWORD.get()));
        p.teleportTo(w,o.x,o.y,o.z,0,0);
        p.getPersistentData().remove("guandao_cd3");
        s.stacks=3;
        h.assertTrue(Magic.cast(p,3),"short cleave");
        advance(p,28);
        h.assertTrue(behind.damage.isEmpty()&&Math.abs(s.range-3.5)<.001,"clipped C wave and return");
        var self=clients.get(p.getUUID()).seen;
        var other=clients.get(ally.getUUID()).seen;
        h.assertTrue(self.stream().map(Net.Flight::kind).toList().containsAll(List.of(0,1,2,3,4,5,6,8,9,10,11)),"cast phases "+self.size());
        h.assertTrue(self.equals(other),"observer packets match caster "+self.size()+" vs "+other.size());
        var last=self.get(self.size()-1);
        h.assertTrue(last.kind()==6&&last.empowered()&&Math.abs(last.range()-3.5)<.001,"clipped release packet");
        LogUtils.getLogger().info("Guandao QA: {} matching caster/observer messages, 20 sound registrations",self.size());
        clients.clear();
        w.getServer().getPlayerList().remove(p);w.getServer().getPlayerList().remove(ally);
        h.succeed();
    }
}


