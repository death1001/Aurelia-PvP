package pvp.eclipseking;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.effect.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="eclipseking")
public final class KingCombat {
    private static final UUID MOD=UUID.fromString("1fb253de-64e8-4b2f-b273-1429b6ca1701");
    private static final Map<ServerPlayer,KingSync> attached=new WeakHashMap<>();
    static void start(ServerPlayer p,int n) {
        var data=new net.minecraft.nbt.CompoundTag();
        p.getPersistentData().getCompound(Transformation.KEY).put("combat",data);
        data.putFloat("before",p.getHealth());
        Regalia.of(p).init(n);
        resume(p);
    }
    static void resume(ServerPlayer p) {
        Regalia r=Regalia.of(p);
        if(r.max()==0) return;
        if(!r.d.contains("form") && !r.d.contains("formGoal"))r.settle();
        if(RoyalSkills.view(p)==null && java.util.Set.of("Q","E","R","F","V","G").contains(r.d.getString("move")))r.interrupt();
        if(!RoyalSkills.domains.containsKey(p))r.d.remove("domain");
        RoyalSkills.dodgeLock(p,false);
        attached.remove(p);
        p.setHealth(Math.max(.01f,p.getMaxHealth()*r.hp()/r.max()));
        p.setAbsorptionAmount(0);
        modifiers(p,r);
        attached.put(p,KingSync.snapshot(p,true));
    }
    static void remove(ServerPlayer p) {
        Halberd.clear(p); RoyalSkills.clear(p);
        attached.remove(p);
        modifiers(p,null);
        var r=Regalia.of(p);
        if(p.isAlive() && r.max()>0 && !RaidLink.marked(p)) p.setHealth(Math.min(p.getHealth(),r.d.getFloat("before")));
    }
    private static void mod(ServerPlayer p,Attribute a,double amount,AttributeModifier.Operation op) {
        AttributeInstance i=p.getAttribute(a);
        if(i==null) return;
        var old=i.getModifier(MOD);
        if(old!=null && old.getAmount()==amount) return;
        if(old!=null) i.removeModifier(MOD);
        if(amount!=0) i.addTransientModifier(new AttributeModifier(MOD,"Eclipse King",amount,op));
    }
    private static void modifiers(ServerPlayer p,Regalia r) {
        // Netherite kit already grants 20 armor, 12 toughness and 0.4 knockback resistance.
        var add=AttributeModifier.Operation.ADDITION;
        mod(p,Attributes.KNOCKBACK_RESISTANCE,r==null?0:.5,add);
        Attribute step=ForgeMod.STEP_HEIGHT_ADDITION.get();
        var prior=p.getAttribute(step).getModifier(MOD);
        double base=p.getStepHeight()-(prior==null?0:prior.getAmount());
        mod(p,step,r==null?0:Math.round((1.5-base)*1000)/1000d,add);
        mod(p,ForgeMod.ENTITY_REACH.get(),r==null?0:2.5,add);
        double speed=r==null?1:r.down()||RoyalSkills.rooted(p)?0:(r.phase()==3?1.2:1)*1.40*(r.active("weak")?.5:Halberd.guarding(p)?.55:Halberd.heavyRecovery(p)?.30:RoyalSkills.bonus(p)?1.1:1);
        mod(p,Attributes.MOVEMENT_SPEED,speed-1,AttributeModifier.Operation.MULTIPLY_TOTAL);
        mod(p,Attributes.ATTACK_SPEED,r!=null&&r.phase()==3?.2:0,AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
    // Final health setter covers Forge damage and direct health subtraction. Keep vanilla hearts proportional.
    public static float project(ServerPlayer p,float requested) {
        if(!attached.containsKey(p)) return requested;
        Regalia r=Regalia.of(p);
        if(r.max()==0) return requested;
        if (displayWrite.get()==p) return requested;
        float delta=p.getHealth()-requested;
        if(Float.isNaN(delta) || delta<=0) return p.getHealth();
        float hp=Math.max(0,r.hp()-delta*(settling.get()==p?1f:0.85f));
        r.d.putFloat("hp",hp);r.observe();
        return hp==0?0:Math.max(.01f,p.getMaxHealth()*hp/r.max());
    }
    // Actual vanilla health write bracket, after Forge cancellation, armor and absorption.
    // Both LivingEntity and Player implement actuallyHurt, so both call this at their final setter.
    private static final ThreadLocal<ServerPlayer> settling = new ThreadLocal<>(), displayWrite = new ThreadLocal<>();
    static final net.minecraft.tags.TagKey<DamageType> PHYSICAL = net.minecraft.tags.TagKey.create(
        net.minecraft.core.registries.Registries.DAMAGE_TYPE,new net.minecraft.resources.ResourceLocation("eclipseking:physical"));
    private static boolean crowned(ServerPlayer p){return attached.containsKey(p) && Transformation.active(p);}
    @SubscribeEvent(priority=EventPriority.HIGH) public static void strength(LivingHurtEvent e){
        if(e.getAmount()>0 && e.getSource().is(PHYSICAL) && e.getSource().getEntity() instanceof ServerPlayer a
            && crowned(a) && Halberd.target(a,e.getEntity())){
            float domain=RoyalPolearm.nativeDamage(e.getSource()) && RoyalSkills.bonus(a)?1.15f:1;
            e.setAmount(e.getAmount()*1.50f*domain);
        }
    }
    public static void settleHealth(LivingEntity victim,float requested,DamageSource src) {
        ServerPlayer targetKing=victim instanceof ServerPlayer v && crowned(v)?v:null;
        ServerPlayer attacker=src.getEntity() instanceof ServerPlayer a && crowned(a) && a.isAlive()
            && Halberd.target(a,victim)?a:null;
        if(targetKing==null && attacker==null){victim.setHealth(requested);return;}
        float before=targetKing==null?victim.getHealth():Regalia.of(targetKing).hp();
        ServerPlayer previous=settling.get();
        if(targetKing!=null)settling.set(targetKing);
        try{victim.setHealth(requested);}
        finally{if(targetKing!=null){if(previous==null)settling.remove();else settling.set(previous);}}
        if(attacker!=null){
            float after=targetKing==null?victim.getHealth():Regalia.of(targetKing).hp();
            float lost=Math.max(0,before-Math.max(0,after));
            if(lost>0 && Float.isFinite(lost)) siphon(attacker,lost*.15f);
        }
    }
    private static void siphon(ServerPlayer p,float amount){
        Regalia r=Regalia.of(p);
        if(r.hp()<=0 || r.hp()>=r.max())return;
        float health=Math.min(r.max(),r.hp()+amount);
        r.d.putFloat("hp",health);
        ServerPlayer previous=displayWrite.get();displayWrite.set(p);
        try{p.setHealth(Math.max(.01f,p.getMaxHealth()*health/r.max()));}
        finally{if(previous==null)displayWrite.remove();else displayWrite.set(previous);}
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !attached.containsKey(p)) return;
        Regalia r=Regalia.of(p);
        boolean wasDown=r.down();
        r.tick();
        if(wasDown&&!r.down()&&p.isAlive())KingSounds.play(p,KingSounds.ARMOR_RECOVER,.65f,1f);
        Halberd.update(p,r); RoyalSkills.update(p,r);
        if(p.isAlive() && r.hp()>0){
            var move=Halberd.view(p);int change=r.shift((move!=null&&move.type!=0)||RoyalSkills.view(p)!=null);
            if(change>=2){
                KingSounds.play(p,change==3?KingSounds.PHASE_THREE:KingSounds.PHASE_TWO,change==3?1f:.90f,1f);
                if(change==3)for(ServerPlayer watcher:p.serverLevel().players()){
                    if(watcher==p || (RaidLink.marked(p)?RaidLink.relation(p.getUUID(),watcher.getUUID())<0:watcher.distanceToSqr(p)<=128*128))
                        watcher.sendSystemMessage(net.minecraft.network.chat.Component.literal("◆ 决战 · 神陨之前  |  赤金王心已经暴露！").withStyle(net.minecraft.ChatFormatting.GOLD));
                }
            }
        }
        RoyalSkills.dodgeLock(p,r.active("action")||r.down()||r.shifting());
        p.clearFire();
        p.setAbsorptionAmount(0);
        modifiers(p,r);
        if(r.down()) {
            p.setSprinting(false);
            p.setDeltaMovement(0,Math.min(0,p.getDeltaMovement().y),0);
        }
        KingSync now=KingSync.snapshot(p,true);
        if(!now.equals(attached.put(p,now))) KingSync.broadcast(p,true);
    }
    @SubscribeEvent public static void heal(LivingHealEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && attached.containsKey(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void swing(AttackEntityEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && attached.containsKey(p) && Regalia.of(p).down()) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void immune(LivingAttackEvent e) {
        DamageSource src=e.getSource();
        if(e.getEntity() instanceof ServerPlayer p && attached.containsKey(p)
            && (src.is(DamageTypeTags.IS_FIRE)||src.is(DamageTypes.FALL))) e.setCanceled(true);
        if(src.getDirectEntity() instanceof ServerPlayer a && attached.containsKey(a) && Regalia.of(a).down()) e.setCanceled(true);
    }
    private static final Set<MobEffect> CONTROL=Set.of(MobEffects.MOVEMENT_SLOWDOWN,MobEffects.LEVITATION,
        MobEffects.BLINDNESS,MobEffects.DARKNESS,MobEffects.DIG_SLOWDOWN,MobEffects.WEAKNESS);
    private static boolean shortening;
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void control(MobEffectEvent.Applicable e) {
        if(shortening || e.getResult()==Event.Result.DENY || !(e.getEntity() instanceof ServerPlayer p) || !attached.containsKey(p)) return;
        MobEffectInstance effect=e.getEffectInstance();
        MobEffect type=effect.getEffect();
        if(type==MobEffects.ABSORPTION || type==MobEffects.REGENERATION || type==MobEffects.HEAL) {
            e.setResult(Event.Result.DENY);return;
        }
        if(!CONTROL.contains(type)) return;
        e.setResult(Event.Result.DENY);
        int ticks=Regalia.of(p).control(type.getDescriptionId(),effect.getDuration());
        if(ticks==0) return;
        shortening=true;
        try {p.addEffect(new MobEffectInstance(type,ticks,effect.getAmplifier(),effect.isAmbient(),effect.isVisible(),effect.showIcon()));}
        finally {shortening=false;}
    }
    static Vec3 facing(ServerPlayer p){return Vec3.directionFromRotation(0,p.yBodyRot);}
    static boolean heart(ServerPlayer p,Vec3 from,Vec3 to) {
        Vec3 front=facing(p);
        Vec3 center=p.position().add(0,1.95-(p.isCrouching()?.16:0)-(Regalia.of(p).down()?.56:0),0).add(front.scale(.42));
        Vec3 ray=to.subtract(from);
        double start=from.subtract(center).dot(front),forward=ray.dot(front);
        if(start<.125 || forward>=0) return false;
        double t=(.125-start)/forward;
        if(t<0 || t>1) return false;
        Vec3 hit=from.add(ray.scale(t)),offset=hit.subtract(center);
        if(Math.abs(offset.y)>.28 || Math.abs(offset.dot(new Vec3(front.z,0,-front.x)))>.32) return false;
        return p.level().clip(new ClipContext(from,hit,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static boolean core(ServerPlayer p,DamageSource source) {
        Entity direct=source.getDirectEntity();
        if(source.is(DamageTypeTags.IS_EXPLOSION)) return false;
        if(direct instanceof Projectile shot) {
            Vec3 v=shot.getDeltaMovement();
            if(v.lengthSqr()<1e-6) return false;
            return heart(p,shot.position().subtract(v),shot.position().add(v).add(v.normalize().scale(.45)));
        }
        if(direct instanceof ServerPlayer a && source.is(DamageTypes.PLAYER_ATTACK)) {
            Vec3 eye=a.getEyePosition();
            return heart(p,eye,eye.add(a.getLookAngle().scale(a.getEntityReach()+.5)));
        }
        return false;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e) {
        if(e.getAmount()<=0) return;
        var src=e.getSource();
        if(src.getEntity() instanceof ServerPlayer a && attached.containsKey(a) && a!=e.getEntity()
            && src.is(DamageTypes.PLAYER_ATTACK)) {
            if(RoyalPolearm.nativeDamage(src)) RoyalPolearm.credit(a);
            else if(Halberd.view(a)==null&&RoyalSkills.view(a)==null)Regalia.of(a).strike();
        }
        if(!(e.getEntity() instanceof ServerPlayer p) || !attached.containsKey(p)
            || src.is(DamageTypes.FELL_OUT_OF_WORLD) || src.is(DamageTypes.GENERIC_KILL)) return;
        Regalia r=Regalia.of(p);
        boolean core=(r.open() || r.phase()==3) && core(p,src);
        float scale=r.factor(core);
        if(src.getEntity() instanceof LivingEntity a && a!=p) {
            boolean behind=a.position().subtract(p.position()).dot(facing(p))<0;
            boolean wasDown=r.down();
            r.hit(a.getUUID(),e.getAmount()>=10,core,behind);
            if(!wasDown&&r.down())KingSounds.play(p,KingSounds.ARMOR_BREAK,.90f,1f);
        }
        e.setAmount(e.getAmount()*scale);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void kill(LivingDeathEvent e) {
        if(e.getEntity() instanceof ServerPlayer v && e.getSource().getEntity() instanceof ServerPlayer a
            && v!=a && attached.containsKey(a) && (!RaidLink.marked(a) || RaidLink.relation(a.getUUID(),v.getUUID())<0))
            Regalia.of(a).gain(2);
    }
}
