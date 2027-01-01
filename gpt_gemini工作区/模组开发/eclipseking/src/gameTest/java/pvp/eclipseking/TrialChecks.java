package pvp.eclipseking;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import net.minecraftforge.event.entity.player.PlayerEvent;

@GameTestHolder("eclipseking")
@PrefixGameTestTemplate(false)
public final class TrialChecks {
    static void advance(Regalia r,int n){for(int i=0;i<n;i++) r.tick();}
    @GameTest(template="eclipsekit")
    public static void sovereignHealth(GameTestHelper h) {
        var p=actor(h);
        double speed=p.getSpeed(),range=p.getEntityReach();
        check(Transformation.equip(p,null,false,null,20)==null,"equip");
        var r=Regalia.of(p);
        check(r.hp()==2300 && r.limit()==0,"high health");
        p.setHealth(p.getHealth()-8);
        p.heal(8);
        check(r.hp()==2292 && p.getMaxHealth()==2300,"absolute damage and blocked natural heal "+r.hp());
        p.setHealth(p.getMaxHealth());
        check(r.hp()==2300 && r.hp()==p.getHealth(),"arena reset changes the real health");
        p.setHealth(2012);
        KingCombat.resume(p);
        check(r.hp()==2012 && p.getEntityReach()==range+2.5,"resume");
        check(Transformation.end(p)==null && p.getEntityReach()==range && p.getSpeed()==speed,"remove");
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void solarCycle(GameTestHelper h) {
        var r=new Regalia(new CompoundTag());r.init(4);
        check(!r.begin(Regalia.Skill.G) && r.begin(Regalia.Skill.E),"phase gate");
        r.interrupt();
        check(!r.begin(Regalia.Skill.E) && r.sun()==6,"no refund or reset");
        r.strike();r.strike();r.strike();check(r.sun()==7,"three hits");
        advance(r,79);check(r.sun()==7,"regen early");
        r.tick();check(r.sun()==8,"regen");
        r.d.putInt("sun",1);
        check(r.begin(Regalia.Skill.Q),"spend");
        advance(r,23);check(!r.open() && r.sun()==0,"defer weakness");
        r.tick();check(r.open() && !r.begin(Regalia.Skill.RIPOSTE),"locked");
        r.gain(2);advance(r,79);check(r.sun()==0,"no recovery when open");
        r.tick();check(!r.open() && r.sun()==1,"close");
        r.gain(2);check(r.sun()==3,"kill recovery");
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void pressure(GameTestHelper h) {
        var r=new Regalia(new CompoundTag());r.init(4);
        UUID a=UUID.randomUUID();
        r.hit(a,false,false,true);r.hit(a,true,true,true);
        check(r.guard()==0&&!r.down(),"no posture");
        r.hit(UUID.randomUUID(),true,false,false);r.hit(UUID.randomUUID(),false,true,false);
        check(r.factor(false)==.8f,"pressure reduction retained");
        advance(r,20);check(r.factor(false)==.85f,"pressure end");
        r.d.putInt("guard",1);r.d.putInt("down",999);r.removeLegacyPosture();
        check(r.begin(Regalia.Skill.F),"no legacy posture lock");
        for(int i=0;i<200;i++)r.hit(a,true,true,true);
        check(!r.down()&&r.active("action")&&!r.open()&&r.sun()==5,"accepted hits cannot posture-break or interrupt");
        r.expose(50);check(Math.abs(r.factor(true)-.85f*1.75f)<.001&&Math.abs(r.factor(false)-.85f*1.3f)<.001,"intentional open/core still applies");
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void controls(GameTestHelper h) {
        var r=new Regalia(new CompoundTag());r.init(4);
        check(r.control("slow",100)==30 && r.control("slow",100)==15 && r.control("slow",100)==0,"control");
        check(r.control("blind",100)==30 && r.control("slow",100)==0,"independent");
        advance(r,20);check(r.control("slow",100)==30,"immune expired");
        r.d.putFloat("hp",400);r.settle();r.d.putInt("sun",6);
        advance(r,60);check(r.sun()==7,"phase two");
        r.d.putFloat("hp",120);r.settle();advance(r,50);
        check(r.sun()==8 && r.factor(false)==.85f && r.factor(true)==.85f*1.25f,"phase three");
        check(r.begin(Regalia.Skill.G),"ultimate");
        advance(r,100);check(r.active("weak") && r.open(),"ultimate exposure");
        advance(r,100);check(!r.open() && r.sun()==1,"ultimate recovery");
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void heartBox(GameTestHelper h) {
        var p=actor(h);
        for(int angle:new int[]{0,90,180,270}) {
            p.yBodyRot=angle;
            var f=KingCombat.facing(p);
            var chest=p.position().add(0,KingScale.body(1.95),0);
            var front=chest.add(f.scale(2));
            check(KingCombat.heart(p,front,chest),"front "+angle);
            check(!KingCombat.heart(p,chest.subtract(f.scale(2)),front),"back");
            check(!KingCombat.heart(p,front.add(0,.5,0),chest.add(0,.5,0)),"high");
            var wall=net.minecraft.core.BlockPos.containing(chest.add(f.scale(1.2)));
            h.getLevel().setBlockAndUpdate(wall,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            try {check(!KingCombat.heart(p,front,chest),"occlusion");}
            finally {h.getLevel().removeBlock(wall,false);}
        }
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void routedDamage(GameTestHelper h) {
        var p=actor(h);var enemy=actor(h);
        check(Transformation.begin(p,null,false)==null,"equip");
        Regalia r=Regalia.of(p);
        var types=p.damageSources();
        var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        for(var source:java.util.List.of(types.fall(),types.onFire()))
            check(bus.post(new net.minecraftforge.event.entity.living.LivingAttackEvent(p,source,6)),"immune");
        var storm=new net.minecraftforge.event.entity.living.LivingDamageEvent(p,types.fellOutOfWorld(),12);
        bus.post(storm);
        check(storm.getAmount()==12,"unmodified storm");
        var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(slow,100));
        check(p.hasEffect(slow) && p.getEffect(slow).getDuration()==30,"real control");
        p.yBodyRot=0;
        enemy.setPos(p.getX(),p.getY()+KingScale.body(1.95)-enemy.getEyeHeight(),p.getZ()+2);
        enemy.setYRot(180);enemy.setXRot(0);
        r.expose(80);
        var arrow=new net.minecraft.world.entity.projectile.Arrow(h.getLevel(),enemy);
        arrow.setPos(p.getX(),p.getY()+KingScale.body(1.95),p.getZ()+.7);
        arrow.setDeltaMovement(0,0,-1);
        for(var src:java.util.List.of(types.playerAttack(enemy),types.arrow(arrow,enemy))) {
            var incoming=new net.minecraftforge.event.entity.living.LivingDamageEvent(p,src,10);
            bus.post(incoming);
            check(Math.abs(incoming.getAmount()-14.875f)<.01,"core ray "+src+" "+incoming.getAmount());
        }
        check(r.guard()==0 && !r.canDefend(),"single source and shield lock");
        advance(r,80);
        r.d.putInt("sun",3);r.perfectGuard();
        check(r.sun()==4,"parry");
        bus.post(new net.minecraftforge.event.entity.living.LivingDeathEvent(enemy,types.playerAttack(p)));
        check(r.sun()==6,"player kill");
        Transformation.end(p);
        h.succeed();
    }
    static FakePlayer actor(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"TrialKing"));
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new net.minecraft.core.BlockPos(0,6,0)).getCenter());
        var inv=p.getInventory();
        inv.selected=4;
        for (int i=0;i<36;i++) inv.setItem(i,new ItemStack(Items.DIAMOND,i+1));
        inv.setItem(36,new ItemStack(Items.IRON_BOOTS));
        inv.setItem(37,new ItemStack(Items.GOLDEN_LEGGINGS));
        inv.setItem(38,new ItemStack(Items.ELYTRA));
        inv.setItem(39,new ItemStack(Items.CARVED_PUMPKIN));
        inv.setItem(40,new ItemStack(Items.SHIELD));
        inv.getItem(40).getOrCreateTag().putString("token","试验");
        p.addTag("pvp_class_archer");
        p.addTag("pvp_keystone_archer_sniper");
        p.addTag("al_t1");
        return p;
    }
    static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    @GameTest(template="eclipsekit")
    public static void clearance(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        p.setPos(p.getX(),Math.floor(p.getY()),p.getZ()); // Feet on integer floor, not BlockPos center
        var roof=p.blockPosition().above(2);
        h.getLevel().setBlockAndUpdate(roof,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        try {
            check(Transformation.begin(p,null,false)==null,"ordinary two-block clearance");
            check(p.getBbHeight()==1.8f && p.getBbWidth()==.6f && p.getEyeHeight()==1.62f,"standing unchanged");
            check(Transformation.end(p)==null,"revert under two-block ceiling");
            check(!Transformation.pending(p) && p.getBbHeight()==1.8f &&
                before.equals(p.getInventory().save(new ListTag())),"unchanged when blocked");
        } finally {
            h.getLevel().removeBlock(roof,false);
        }
        h.succeed();
    }

    @GameTest(template="eclipsekit")
    public static void repeated(GameTestHelper h) {
        var p=actor(h);
        var inv=p.getInventory();
        var reward=new AttributeModifier(UUID.randomUUID(),"",5,AttributeModifier.Operation.ADDITION);
        var attack=p.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.addTransientModifier(reward);
        Rewards.updated(p,Attributes.ATTACK_DAMAGE,java.util.List.of(reward.getId()));
        var before=inv.save(new ListTag());
        for(int n=0;n<20;n++) {
            String error=Transformation.begin(p,null,false);
            check(error==null,"begin "+error);
            check(!attack.hasModifier(reward),"skill modifier");
            check(p.getBbHeight()==1.8f && p.getBbWidth()==.6f && p.getEyeHeight()==1.62f,"dimensions");
            check(Transformation.active(p)&&Transformation.intact(p),"kit");
            check(p.getTags().contains("al_t1")&&!p.getTags().contains("pvp_class_archer"),"tag");
            check(Transformation.begin(p,null,false)!=null,"double");
            check(!p.getMainHandItem().getItem().onDroppedByPlayer(p.getMainHandItem(),p),"drop");
            check(Transformation.end(p)==null,"end");
            check(Transformation.end(p)!=null,"double restore");
            check(p.getBbHeight()==1.8f,"size restored");
            check(attack.hasModifier(reward),"attribute restore");
            check(inv.selected==4 && before.equals(inv.save(new ListTag())),"inventory");
            check(p.getTags().contains("pvp_keystone_archer_sniper") && !Transformation.pending(p),"cleanup");
        }
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void endPortalClone(GameTestHelper h) {
        var old=actor(h);
        var inventory=old.getInventory().save(new ListTag());
        float normal=old.getMaxHealth();
        check(Transformation.begin(old,null,false)==null,"trial equip");
        old.setHealth(old.getMaxHealth()/2);
        var replacement=new FakePlayer(h.getLevel(),old.getGameProfile());
        replacement.setPos(old.position());
        replacement.getInventory().replaceWith(old.getInventory());
        var guard=new Guards();
        guard.clone(new PlayerEvent.Clone(replacement,old,false));
        check(!Transformation.pending(old)&&Transformation.pending(replacement),"single transaction owner after clone");
        guard.respawn(new PlayerEvent.PlayerRespawnEvent(replacement,true));
        check(!Transformation.pending(replacement) && replacement.getMaxHealth()==normal,"vitality cleared");
        check(Math.abs(replacement.getHealth()-normal/2)<.01,"injury ratio preserved");
        check(inventory.equals(replacement.getInventory().save(new ListTag())),"inventory, offhand and armor returned once");
        var after=replacement.getInventory().save(new ListTag());
        guard.dimension(new PlayerEvent.PlayerChangedDimensionEvent(replacement,net.minecraft.world.level.Level.END,net.minecraft.world.level.Level.OVERWORLD));
        check(after.equals(replacement.getInventory().save(new ListTag())),"dimension event did not replay");
        check(Transformation.begin(replacement,null,false)==null,"second trial");
        var deadCopy=new FakePlayer(h.getLevel(),old.getGameProfile());
        guard.clone(new PlayerEvent.Clone(deadCopy,replacement,true));
        check(!Transformation.pending(deadCopy),"no resurrection replay on death");
        Transformation.end(replacement);
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void authority(GameTestHelper h) {
        for (var hand:InteractionHand.values()) {
            var p=actor(h);
            p.setItemInHand(hand,new ItemStack(EclipseKing.AUTHORITY.get()));
            p.inventoryMenu.setCarried(new ItemStack(Items.EMERALD));
            check(Transformation.begin(p,hand,true)!=null && !p.getItemInHand(hand).isEmpty(),"cursor");
            p.inventoryMenu.setCarried(ItemStack.EMPTY);
            check(Transformation.begin(p,hand,true)==null,"activation");
            new Guards().logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            check(p.getItemInHand(hand).isEmpty() && !Transformation.pending(p),"consume once");
        }
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void invalidSnapshot(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        check(Transformation.begin(p,null,false)==null,"begin");
        var tx=p.getPersistentData().getCompound(Transformation.KEY);
        var entries=tx.getList("inventory",Tag.TAG_COMPOUND);
        entries.add(entries.get(0).copy());
        check(Transformation.end(p)!=null && Transformation.intact(p),"duplicate slot must quarantine");
        entries.remove(entries.size()-1);
        tx.putString("phase","RESTORING");
        new Guards().login(new PlayerEvent.PlayerLoggedInEvent(p));
        check(!Transformation.pending(p) && before.equals(p.getInventory().save(new ListTag())),"interrupted replay");
        h.succeed();
    }

    @GameTest(template="eclipsekit")
    public static void journal(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        check(Transformation.begin(p,null,false)==null,"start");
        var saved=p.getPersistentData().copy();
        var tx=saved.getCompound(Transformation.KEY);
        tx.putUUID("owner",UUID.randomUUID());
        p.getPersistentData().put(Transformation.KEY,tx);
        check(Transformation.end(p)!=null && Transformation.pending(p),"foreign");
        tx.putUUID("owner",p.getUUID());
        new Guards().login(new PlayerEvent.PlayerLoggedInEvent(p));
        check(before.equals(p.getInventory().save(new ListTag())) && !Transformation.pending(p),"restore");
        check(Transformation.begin(p,null,false)==null,"restart");
        new Guards().death(new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic()));
        check(before.equals(p.getInventory().save(new ListTag())) && !Transformation.pending(p),"death policy");
        h.succeed();
    }
}
