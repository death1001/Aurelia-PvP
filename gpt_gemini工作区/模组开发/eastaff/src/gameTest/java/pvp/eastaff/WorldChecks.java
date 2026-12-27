package pvp.eastaff;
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

@GameTestHolder("eastaff")
@PrefixGameTestTemplate(false)
public final class WorldChecks {
    static final class Sink extends Connection{
        Sink(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> p){}
        @Override public void send(Packet<?> p, PacketSendListener s){}
    }
    static int serial;
    static ServerPlayer actor(ServerLevel w,Vec3 a){
        var p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"EaQA"+(++serial)));var c=new Sink();new EmbeddedChannel(c);
        w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,a.x,a.y,a.z,0,0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ea.STAFF.get()));return p;
    }
    static final class Enemy extends Zombie{
        int hits;float requested;boolean credited=true,staff=true;
        Enemy(ServerLevel w,Vec3 pos){super(w);setNoAi(true);setNoGravity(true);setPersistenceRequired();moveTo(pos);setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));}
        @Override public boolean hurt(DamageSource s,float amount){
            if(s.getEntity() instanceof ServerPlayer p){hits++;requested+=amount;credited&=s.is(DamageTypes.INDIRECT_MAGIC);staff&="staves".equals(p.getPersistentData().getString("pvp_skill_damage_cat"));}
            return super.hurt(s,amount);
        }
    }
    static Enemy mob(ServerLevel w,Vec3 a){var e=new Enemy(w,a);w.addFreshEntity(e);return e;}
    static void check(GameTestHelper g,boolean ok,String msg){g.assertTrue(ok,msg);LogUtils.getLogger().info("EA WORLD PASS: {}",msg);}
    private static long count(ServerLevel w){long n=0;for(var e:w.getAllEntities())n++;return n;}
    private static boolean trigger(ServerPlayer p,int slot){
        if(!Magic.cast(p,slot))return false;
        Magic.resolveCast(p);
        return true;
    }
    @GameTest(template="empty",timeoutTicks=320)
    public static void allSkills(GameTestHelper g){
        var w=g.getLevel();w.getServer().setPvpAllowed(true);
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        var near=g.absolutePos(new BlockPos(4,11,4));var base=new BlockPos(near.getX(),156,near.getZ());var o=Vec3.atBottomCenterOf(base);var p=actor(w,o);
        var ally=actor(w,o.add(3,0,0));var foe=actor(w,o.add(-4,0,-2));p.addTag("al_t1");ally.addTag("al_t1");
        for(int x=-15;x<=15;x++)for(int z=-5;z<=22;z++)w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        check(g,p.getMainHandItem().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,new net.minecraft.resources.ResourceLocation("pvp_skills","staves"))),"native Aurelia staff category tag resolved in Forge");
        double h=p.getEyeHeight()-.975; // zombie is 1.95 m tall
        var in=mob(w,o.add(0,h,14.95));var out=mob(w,o.add(0,h,15.1));
        var behind=mob(w,o.add(0,h,-4));var side=mob(w,o.add(4,h,0));
        var cover=mob(w,o.add(2,h,8));w.setBlockAndUpdate(BlockPos.containing(o.x+1,p.getEyeY(),o.z+4),Blocks.STONE.defaultBlockState());
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Ea.STAFF.get()));
        check(g,!trigger(p,1),"offhand cannot cast");p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ea.STAFF.get()));
        p.getPersistentData().putInt("pvp_skill_damage_cat",9);
        check(g,trigger(p,1)&&!trigger(p,1),"Z first accepted and same-tick duplicate rejected");
        LogUtils.getLogger().info("EA FIXTURE Z pos={} eye={} aim={} target={} allowed={} dist={} hp={} hits={} wall={} hitSource={} category={}",p.position(),p.getEyePosition(),p.getLookAngle(),in.position(),BattleAccess.target(p,in),p.getEyePosition().distanceTo(in.getBoundingBox().getCenter()),in.getHealth(),in.hits,w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),in.getBoundingBox().getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType(),in.credited,in.staff);
        check(g,in.hits==1&&in.credited&&in.staff&&in.getHealth()<in.getMaxHealth(),"Z inside 15m: one actual credited magic damage (staves)");
        check(g,out.hits==0&&behind.hits==0&&side.hits==0,"Z outside 15m, rear, or outside cone: no hit");
        check(g,cover.hits==0&&p.getPersistentData().getInt("pvp_skill_damage_cat")==9,"Z wall and restored category");
        var front=mob(w,o.add(0,0,3));Vec3 pinned=behind.position();
        check(g,trigger(p,2)&&Magic.locked()==5,"X acquires four monsters plus hostile player in every direction, not ally/player outside");
        check(g,!trigger(p,2)&&Magic.locked()==5,"X input repeat cannot renew lock or stack");
        var helper=actor(w,o.add(-2,0,0));helper.addTag("al_t1");
        check(g,trigger(helper,2)&&Magic.locked()==5,"second caster does not refresh already locked enemies");
        Vec3 foeAnchor=foe.position();g.runAfterDelay(4,()->{foe.setYRot(115);foe.setXRot(-13);foe.teleportTo(w,foeAnchor.x+2,foeAnchor.y+1,foeAnchor.z,115,-13);behind.setDeltaMovement(.4,.25,.4);behind.moveTo(pinned.add(1,1,1));});
        g.runAfterDelay(7,()->check(g,behind.position().distanceToSqr(pinned)<1e-6,"X undoes walking/jump displacement without changing look"));
        g.runAfterDelay(8,()->check(g,foe.position().distanceToSqr(foeAnchor)<.0001&&Math.abs(foe.getYRot()-115)<.05,"X anchors hostile ServerPlayer but preserves turning"));
        g.runAfterDelay(39,()->check(g,Magic.locked()==5&&behind.hits==3,"X still active before tick 40; three real pulses so far"));
        g.runAfterDelay(41,()->{
            check(g,Magic.locked()==0&&behind.hits==4&&front.hits==4,"X releases after exactly 40 ticks with four pulses");
            check(g,Math.abs(behind.requested-8f)<.01&&Math.abs(behind.getHealth()-12f)<.01&&behind.credited,"X actually applies eight points of magic over 2 seconds");
            var third=actor(w,o.add(2,0,-1));third.addTag("al_t1");
            check(g,trigger(third,2)&&Magic.locked()==0,"20-tick grace prevents chaining a fresh 2-second root immediately after expiry");
            w.getServer().getPlayerList().remove(third);w.getServer().getPlayerList().remove(foe);
            behind.moveTo(pinned.add(1,0,0));
        });
        g.runAfterDelay(44,()->{
            check(g,behind.position().distanceToSqr(pinned)>.25,"X movement restored after expiry");
            for(var m:List.of(in,out,behind,side,cover,front))m.discard();
            // Sink has no incoming movement packets to drive ServerPlayer.doTick.
            p.doTick();
            var dummy=mob(w,p.position().add(0,0,1.5));
            check(g,p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)>=8,"Ea grants melee damage: "+p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            float hp=dummy.getHealth();
            p.attack(dummy);
            check(g,dummy.getHealth()<hp,"main hand attack removes health");
            dummy.discard();
            TickProbe probe=new TickProbe();net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(probe);
            long entities=count(w),before=System.nanoTime();check(g,trigger(p,3)&&!trigger(p,3),"C cast accepted once");
            Net.Crown c=Magic.active(Magic.lastId());check(g,c!=null&&c.count()==3200&&c.waves()==20&&c.period()==10&&c.warning()==10&&c.radius()==48,"3200 gates; 20 distinct waves with advance warnings");
            check(g,Math.abs(c.blade()-1.725)<.00001,"blade warning radius 1.725");
            Vec3 ray=new Vec3(0,10,0);
            check(g,Magic.blade(ray,0,new AABB(1.724,1,0,2,2,1),c.blade()),"new outer band hits");
            check(g,!Magic.blade(ray,0,new AABB(1.726,1,0,2,2,1),c.blade()),"outside expanded radius misses");
            Vec3 center=c.pos(),g0=Magic.gate(c,0),g8=Magic.gate(c,80),g16=Magic.gate(c,160),g24=Magic.gate(c,240);
            check(g,g0.y-center.y>42&&g0.y-center.y<54&&Pattern.top(318,128,3,320)==319.75,"~48m overhead, capped at build ceiling");
            check(g,Double.isNaN(Magic.hitFloor(w,new Vec3(22000000,220,22000000),p)),"unloaded distant chunk is not force-loaded");
            var hit=mob(w,new Vec3(g0.x,center.y,g0.z));var roof=mob(w,new Vec3(g8.x,center.y,g8.z));
            var exit=mob(w,new Vec3(g16.x,center.y,g16.z));var remain=mob(w,new Vec3(g24.x,center.y,g24.z));
            // Newly placed roofs must be respected on impact, even though warning geometry was already sent.
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)w.setBlockAndUpdate(BlockPos.containing(g8.x,center.y+4,g8.z).offset(x,0,z),Blocks.STONE.defaultBlockState());
            exit.moveTo(center.add(0,0,60));p.teleportTo(w,center.x+28,center.y,center.z+30,0,0);
            check(g,c.pos().equals(center),"C remains fixed after caster moves");
            // No-gate-entity invariant compares synchronous cast. Only four explicit QA enemies have been added.
            check(g,count(w)==entities+4,"3200 portals added zero gameplay entities");
            check(g,trigger(helper,3),"two players can overlap ultimates without sharing cooldown");
            LogUtils.getLogger().info("EA BENCH two-cast setup INCLUDING QA terrain edits {} ms; world entities {}",(System.nanoTime()-before)*1e-6,count(w));
            g.runAfterDelay(2,()->check(g,hit.hits==0&&remain.hits==0,"warnings precede damage"));
            g.runAfterDelay(c.warning()+1,()->{
                check(g,hit.hits>=1&&hit.credited&&hit.staff,"C: actual light-sword lane deals staff magic");
                check(g,roof.hits==0&&exit.hits==0,"C: solid roof and leaving disk prevent strikes");
                check(g,remain.hits<=2,"one hit per caster per wave under two simultaneous casts");
            });
            g.runAfterDelay(198,()->check(g,Magic.active(c.id())!=null,"storm remains live just before ten seconds"));
            g.runAfterDelay(203,()->{
                check(g,Magic.active(c.id())==null&&Magic.active(c.id()+1)==null,"both storms retired after final volley");
                check(g,exit.hits==0,"untargeted escape stayed safe for all twenty waves");
                probe.report();net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(probe);for(var m:List.of(hit,roof,exit,remain))m.discard();var players=w.getServer().getPlayerList();
                var target=mob(w,p.position().add(0,0,3));
                p.setXRot(0);p.setYRot(0);
                check(g,Magic.cast(p,1)&&!Magic.cast(p,3),"real windup reserves the caster");
                g.runAfterDelay(10,()->check(g,target.hits==0,"no melee spell damage before swing"));
                g.runAfterDelay(16,()->{
                    check(g,target.hits==1,"rift damage lands on release");
                    check(g,Magic.cast(helper,1),"second player starts independent windup");
                    helper.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                    g.runAfterDelay(2,()->{
                        check(g,!Magic.windingUp(helper),"switching item interrupts pending spell");
                        target.discard();
                        for(var player:List.of(p,ally,helper))players.remove(player);
                        g.succeed();
                    });
                });
            });
        });
    }
    @GameTest(template="empty",timeoutTicks=120,batch="superArmor")
    public static void crownSuperArmor(GameTestHelper g){
        var w=g.getLevel();
        var near=g.absolutePos(new BlockPos(4,11,4));var base=new BlockPos(near.getX(),156,near.getZ());
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        var o=Vec3.atBottomCenterOf(base);
        var p=actor(w,o);var p2=actor(w,o.add(2,0,0));
        p.addTag("al_t1");p2.addTag("al_t1");
        long beforeId=Magic.lastId();
        check(g,Magic.cast(p,3)&&Magic.windingUp(p),"C windup starts");
        check(g,Magic.cast(p2,1)&&Magic.windingUp(p2),"Z windup starts");
        g.runAfterDelay(5,()->{
            p.hurt(w.damageSources().fellOutOfWorld(),2f);
            p2.hurt(w.damageSources().fellOutOfWorld(),2f);
            p.knockback(1.0,1.0,0.0);
            check(g,p.getDeltaMovement().horizontalDistanceSqr()<1e-6,"C windup cancels knockback");
        });
        g.runAfterDelay(8,()->{
            check(g,Magic.windingUp(p),"C windup is not interrupted by hurtTime");
            check(g,!Magic.windingUp(p2),"Z windup is still interrupted by hurtTime");
        });
        g.runAfterDelay(56,()->{
            check(g,!Magic.windingUp(p),"C windup completes after 52 ticks");
            check(g,Magic.lastId()>beforeId&&Magic.active(Magic.lastId())!=null,"Gate of Babylon fires after super-armor windup");
            var players=w.getServer().getPlayerList();
            players.remove(p);players.remove(p2);
            g.succeed();
        });
    }
}
