package pvp.witherstorm;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.effect.*;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.*;
import pvp.classskills.core.PvpCombatUtil;
import static pvp.witherstorm.StormFx.*;

final class StormSkills {
    static final int FIELD_CD=400, WARNING=40, CONTROL=100, SLOW=2, FLOAT=0;
    static final double FIELD_RADIUS=16;
    static final float FIELD_DAMAGE=5;
    static final int MAX=5, RECHARGE=100, GAP=7, BOMB_LIFE=160;
    static final float SPEED=1.35f, GRAVITY=.045f, BOMB_DAMAGE=10;
    static final double BOMB_RADIUS=4, LIFT=.12;
    static final int STORM_CD=700, DURATION=120, INTERVAL=5, MAX_RAYS=2, AIM=4, FADE=5;
    static final int ICD=12, WITHER_TIME=60, WITHER_LEVEL=1;
    static final double RANGE=26, MIN_Y=-.82, WIDTH=.5;
    static final float RAY_DAMAGE=11;

    final UUID token=UUID.randomUUID();
    final ServerPlayer player;
    final ServerLevel level;
    final Set<WitherBombEntity> bombs=new HashSet<>();
    private record Ray(Vec3 start,Vec3 end,long due) {}
    private final List<Ray> rays=new ArrayList<>();
    private final Map<UUID,Long> immunity=new HashMap<>();
    private Vec3 center;
    private long burst, end, next, refill;
    private int charges=MAX;
    // Keep V/R deadlines on the player across manual toggles.
    private static final String V="witherstorm_field_until", R="witherstorm_rays_until";
    private static final String STOCK="witherstorm_bomb_charges", REFILL="witherstorm_bomb_refill", NEXT="witherstorm_bomb_gap";
    StormSkills(ServerPlayer p) {
        player=p; level=p.serverLevel();
        var n=p.getPersistentData();
        if (n.contains(STOCK)) {
            charges=Math.max(0,Math.min(MAX,n.getInt(STOCK)));
            refill=n.getLong(REFILL); next=n.getLong(NEXT);
            while(charges<MAX && now()>=refill){charges++;refill+=RECHARGE;}
        }
    }
    static void resetCooldowns(ServerPlayer p) {
        var n=p.getPersistentData();
        for(String key:List.of(V,R,STOCK,REFILL,NEXT))n.remove(key);
    }
    private void persist() {
        var n=player.getPersistentData();
        n.putInt(STOCK, charges); n.putLong(REFILL,refill); n.putLong(NEXT,next);
    }
    private long now() { return level.getGameTime(); }
    private int left(long deadline) { return (int)Math.max(0,deadline-now()); }
    private int cd(String key) { return left(player.getPersistentData().getLong(key)); }

    void sync() {
        ClassSkillsAPI.setOverride(player,new OverrideLoadout("witherstorm",List.of(
            new OverrideSlot("witherstorm:gravity_field","重力立场","witherstorm:textures/gui/gravity.png",cd(V),FIELD_CD),
            new OverrideSlot("witherstorm:wither_bomb","凋零炸弹","witherstorm:textures/gui/bomb.png",
                charges==0?left(refill):left(next),charges==0?RECHARGE:GAP),
            new OverrideSlot("witherstorm:storm_rays","风暴","witherstorm:textures/gui/storm.png",cd(R),STORM_CD)
        ),this::cast));
        status(player,charges,left(refill),left(end));
    }
    private void cast(ServerPlayer p,int slot) {
        if (!WitherStormManager.valid(p,this)) return;
        long t=now();
        switch(slot) {
            case 0 -> {
                if (cd(V)>0) return;
                center=p.position();
                burst=t+WARNING;
                p.getPersistentData().putLong(V,t+FIELD_CD);
                send(p,FIELD,center,center);
                sound(center,SoundEvents.END_PORTAL_SPAWN,.55f);
            }
            case 1 -> {
                if (charges==0 || t<next) return;
                WitherBombEntity b=new WitherBombEntity(this);
                if (!level.addFreshEntity(b)) return;
                bombs.add(b);
                if (charges--==MAX) refill=t+RECHARGE;
                next=t+GAP;
                persist();
                sound(p.position(),SoundEvents.WITHER_SHOOT,1.5f);
            }
            case 2 -> {
                if (cd(R)>0) return;
                p.getPersistentData().putLong(R,t+STORM_CD);
                end=t+DURATION;
                send(p,OPEN,p.position(),p.position());
                sound(p.position(),StormSounds.AWAKEN.get(),1,1.8f);
                volley(t);
            }
        }
        sync();
    }
    void tick() {
        long t=now();
        bombs.removeIf(Entity::isRemoved);
        if (charges<MAX && t>=refill) {
            charges++;
            refill+=RECHARGE;
            persist();
            sync();
        }
        if (end>0 && t==end) {
            send(player,FINISH,player.position(),player.position());
            sound(player.position(),StormSounds.COLLAPSE.get(),1);
        }
        if (center!=null && t>=burst) {
            send(player,PULSE,center,center);
            sound(center,SoundEvents.WARDEN_SONIC_BOOM,.6f);
            for (var e:area(center,FIELD_RADIUS)) {
                damage(e,FIELD_DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,CONTROL,SLOW),player);
                e.addEffect(new MobEffectInstance(MobEffects.LEVITATION,CONTROL,FLOAT),player);
            }
            center=null;
        }
        if (t<end && end-t<DURATION && (end-t)%INTERVAL==0) volley(t);
        if (!rays.isEmpty() && rays.get(0).due<=t)
            sound(rays.get(0).start,StormSounds.FIRE.get(),1,.85f);
        rays.removeIf(ray -> {
            if (t<ray.due) return false;
            Vec3 hit=clip(ray.start,ray.end);
            if (hit.distanceToSqr(ray.start)<RANGE*RANGE-.001) {
                send(player,ROCK,hit,ray.start);
                sound(hit,StormSounds.ROCK.get(),1,.58f);
            }
            for (var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(ray.start,hit).inflate(WIDTH),this::enemy)) {
                var box=e.getBoundingBox().inflate(WIDTH);
                if ((!box.contains(ray.start) && box.clip(ray.start,hit).isEmpty()) ||
                    immunity.getOrDefault(e.getUUID(),0L)>t) continue;
                immunity.put(e.getUUID(),t+ICD);
                damage(e,RAY_DAMAGE);
                Vec3 impact=e.getBoundingBox().getCenter();
                send(player,REND,impact,ray.start);
                sound(impact,StormSounds.REND.get(),1,.6f);
                e.addEffect(new MobEffectInstance(MobEffects.WITHER,WITHER_TIME,WITHER_LEVEL),player);
            }
            return true;
        });
        if (t>=end) immunity.clear();
    }
    private Vec3 clip(Vec3 a,Vec3 b) {
        return level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getLocation();
    }
    private void volley(long t) {
        Vec3 a=player.position().add(0,1,0);
        sound(a,StormSounds.AIM.get(),1,.32f);
        var rng=player.getRandom();
        for (int n=1+rng.nextInt(MAX_RAYS);n>0;n--) {
            double y=1-rng.nextDouble()*(1-MIN_Y), angle=rng.nextDouble()*Math.PI*2, h=Math.sqrt(1-y*y);
            Vec3 b=clip(a,a.add(new Vec3(h*Math.cos(angle),y,h*Math.sin(angle)).scale(RANGE)));
            rays.add(new Ray(a,b,t+AIM));
            send(player,BEAM,a,b);
        }
    }
    boolean enemy(LivingEntity e) {
        return e!=player && e.isAlive() && !e.isSpectator() && !PvpCombatUtil.areAllies(player,e);
    }
    private List<LivingEntity> area(Vec3 c,double radius) {
        return level.getEntitiesOfClass(LivingEntity.class,new AABB(c,c).inflate(radius),
            e -> e.distanceToSqr(c)<=radius*radius && enemy(e));
    }
    private void damage(LivingEntity e,float value) {
        var pd=player.getPersistentData();
        net.minecraft.nbt.Tag prev=pd.get("pvp_skill_damage_cat");
        if (prev!=null) prev=prev.copy();
        pd.putString("pvp_skill_damage_cat","none");
        try {
            e.hurt(level.damageSources().indirectMagic(player,player),value);
        } finally {
            if (prev==null) pd.remove("pvp_skill_damage_cat");
            else pd.put("pvp_skill_damage_cat",prev);
        }
    }
    void explode(Vec3 c) {
        for (var e:area(c,BOMB_RADIUS)) damage(e,BOMB_DAMAGE);
        send(player,BLAST,c,c);
        sound(c,SoundEvents.GENERIC_EXPLODE,.75f);
        level.sendParticles(ParticleTypes.DRAGON_BREATH,c.x,c.y,c.z,65,.7,.7,.7,.15);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,c.x,c.y,c.z,42,.5,.5,.5,.12);
    }
    private void sound(Vec3 at,SoundEvent sound,float pitch) {
        sound(at,sound,pitch,1);
    }
    private void sound(Vec3 at,SoundEvent sound,float pitch,float volume) {
        level.playSound(null,at.x,at.y,at.z,sound,SoundSource.PLAYERS,volume,pitch);
    }
    void close() {
        bombs.forEach(Entity::discard);
        rays.clear();
        send(player,CLEAR,player.position(),player.position());
    }
}
