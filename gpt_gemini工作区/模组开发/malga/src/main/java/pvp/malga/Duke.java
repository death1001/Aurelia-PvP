package pvp.malga;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;
import static pvp.malga.Art.*;
import static pvp.malga.Tuning.*;

public final class Duke extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    public void registerControllers(AnimatableManager.ControllerRegistrar c){}
    public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    private static final EntityDataAccessor<CompoundTag> CAST=SynchedEntityData.defineId(Duke.class,EntityDataSerializers.COMPOUND_TAG),
        RIFT=SynchedEntityData.defineId(Duke.class,EntityDataSerializers.COMPOUND_TAG);
    protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(CAST,new CompoundTag());entityData.define(RIFT,new CompoundTag());
    }
    CompoundTag cast(){return entityData.get(CAST);}
    CompoundTag rift(){return entityData.get(RIFT);}
    long now(){return level().getGameTime();}
    int age(){return (int)(now()-cast().getLong("start"));}
    public Duke(EntityType<? extends PathfinderMob> type,Level level){
        super(type,level);DukeVitality.attach(getAttributes());setHealth(DukeVitality.HP);setPersistenceRequired();xpReward=0;
    }
    public AABB getBoundingBoxForCulling(){return of(cast())==STAR?getBoundingBox().inflate(96,176,96):getBoundingBox().inflate(6);}
    static final class Threat {
        final UUID id;
        ServerPlayer player;
        boolean left;
        double damage;
        long last;
        Threat(ServerPlayer p){this(p.getUUID());player=p;}
        Threat(UUID id){this.id=id;}
        double recent(long t){return damage*Math.exp((last-t)/80.0);}
    }
    // Server-thread only. Mark departures immediately, defer removal during damage iteration.
    private static final Set<Duke> engaged=Collections.newSetFromMap(new WeakHashMap<>());
    static void departed(ServerPlayer p){
        for(var b:engaged){
            Threat t=b.party.get(p.getUUID());
            if(t!=null&&t.player==p){
                t.left=true;
                b.bar.removePlayer(p);
                for(int k=0;k<b.locks.length;k++)if(b.locks[k]==t)b.locks[k]=null;
            }
        }
    }
    private final Threat[] locks=new Threat[2];
    public boolean canChangeDimensions(){return false;}
    final Map<UUID,Threat> party=new LinkedHashMap<>();
    final long[] next=new long[ARTS.length];
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.NOTCHED_10);
    private final double[] remaining=new double[2];
    private Vec3 home;
    private Arena arena;
    private boolean enraged,pending;
    private int impacted=-1;
    private int lastWave=-1;
    private int pace(int ticks){return enraged?Math.max(1,(int)Math.round(ticks*TEMPO.get())):ticks;}
    private double reach(){return Math.min(ARENA.get(),ARTS[5].range().get());}
    private Arena arena(){
        if(arena==null){
            try{arena=Arena.resolve(MAP.get(),level().dimension().location().toString(),home,reach());}
            catch(IllegalArgumentException e){
                com.mojang.logging.LogUtils.getLogger().warn("Invalid malga arenaLayout, using virtual arena: {}",e.getMessage());
                arena=Arena.virtual(home,reach());
            }
        }
        return arena;
    }
    // Encounter admission and retention are independent from the existing skill/ritual radii.
    static final double AGGRO=72, RETAIN=80, AGGRO_Y=12, RETAIN_Y=16, CHASE=60, HARD_LEASH=64, CHASE_Y=6;
    static final int EMPTY_GRACE=600;
    private boolean returning,landed,restart,fightActive;
    private int seq;
    private long review,free,weakUntil,alone;
    private UUID blockedFocus;
    private long blockedUntil;
    boolean vulnerable(){return now()>=weakUntil-WINDOW.get()&&now()<weakUntil;}
    private ServerPlayer focus;
    public void addAdditionalSaveData(CompoundTag n){
        super.addAdditionalSaveData(n);
        if(home!=null) put(n,"throne",home);
        n.putBoolean("returning",returning);
        n.putInt("malgaVitalityVersion",1);
        n.putInt("malgaAggroVersion",1);
        n.putBoolean("fighting",fightActive);
        n.putBoolean("enraged",enraged);
        n.putBoolean("pendingOverload",pending);
        n.putLongArray("skillNext",next);
        n.putLong("free",free);n.putLong("weakUntil",weakUntil);n.putLong("alone",alone);
        var roster=new net.minecraft.nbt.ListTag();
        for(Threat t:party.values())if(!t.left){
            CompoundTag e=new CompoundTag();e.putUUID("id",t.id);e.putDouble("damage",t.damage);e.putLong("last",t.last);roster.add(e);
        }
        n.put("combatants",roster);
    }
    public void readAdditionalSaveData(CompoundTag n){
        super.readAdditionalSaveData(n);
        setPersistenceRequired(); // Mob.load also applies missing/false vanilla NBT after construction.
        if(n.contains("thronex"))home=vec(n,"throne");
        returning=n.getBoolean("returning");
        // Old saved format did not distinguish an active encounter from completed disengagement.
        boolean legacyActive=n.getInt("malgaAggroVersion")<1&&returning&&n.getInt("malgaVitalityVersion")>=1
            &&n.getFloat("Health")>0&&n.getFloat("Health")<getMaxHealth();
        // Legacy format has no attacker UUIDs. Keep wounded HP and allow fresh legitimate hits
        // for the full grace instead of treating the upgrade as an immediate encounter reset.
        restart=n.getInt("malgaAggroVersion")<1&&returning&&!legacyActive;
        if(legacyActive){fightActive=true;returning=false;engaged.add(this);}
        if(n.getInt("malgaAggroVersion")>=1){
            fightActive=n.getBoolean("fighting");enraged=n.getBoolean("enraged");pending=n.getBoolean("pendingOverload");
            returning=returning&&!fightActive;
            long[] cd=n.getLongArray("skillNext");if(cd.length==next.length)System.arraycopy(cd,0,next,0,next.length);
            free=n.getLong("free");weakUntil=n.getLong("weakUntil");alone=Math.max(0,Math.min(EMPTY_GRACE-1,n.getLong("alone")));
            if(fightActive){
                for(var raw:n.getList("combatants",10)){CompoundTag t=(CompoundTag)raw;if(!t.hasUUID("id"))continue;Threat v=new Threat(t.getUUID("id"));v.damage=Math.max(0,t.getDouble("damage"));v.last=t.getLong("last");party.put(v.id,v);}
                bar.setColor(enraged?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.RED);engaged.add(this);
            }
        }
        // A living legacy court boss already has its throne set, so migrate before init can early-return.
        if(n.getInt("malgaVitalityVersion")<1 && getHealth()>0)setHealth(getMaxHealth());
    }
    private void init(){
        if(restart){if(isAlive())setHealth(getMaxHealth());restart=false;}
        var follow=getAttribute(Attributes.FOLLOW_RANGE);
        if(follow!=null&&follow.getBaseValue()!=RETAIN)follow.setBaseValue(RETAIN);
        if(home!=null)return;
        home=position();home=arena().center();
        getAttribute(Attributes.ARMOR).setBaseValue(ARMOR.get());
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(TOUGH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SPEED.get());
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(RESIST.get());
    }
    private boolean aliveOpponent(ServerPlayer p){
        return p!=null&&p.level()==level()&&p.isAlive()&&!p.isRemoved()&&!p.hasDisconnected()&&!p.isCreative()&&!p.isSpectator()&&!isAlliedTo(p);
    }
    private boolean within(Vec3 p,double radius,double height){return flat(p.subtract(home)).lengthSqr()<=radius*radius&&Math.abs(p.y-home.y)<=height;}
    private boolean mayEngage(ServerPlayer p){return aliveOpponent(p)&&within(p.position(),AGGRO,AGGRO_Y);}
    boolean valid(ServerPlayer p){return aliveOpponent(p)&&within(p.position(),RETAIN,RETAIN_Y);}
    boolean member(ServerPlayer p){return valid(p)&&party.containsKey(p.getUUID())&&!party.get(p.getUUID()).left&&party.get(p.getUUID()).player==p;}
    private boolean visible(ServerPlayer p){return p!=null&&Math.abs(p.getY()-getY())<=HEIGHT.get()&&hasLineOfSight(p)
        &&clear(position().add(0,1,0),p.position().add(0,1,0));}
    private boolean clear(Vec3 a,Vec3 b){
        return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||!isAlive())return false;
        init();
        ServerPlayer p=source.getEntity() instanceof ServerPlayer player?player:null;
        if(p==null&&source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile&&projectile.getOwner() instanceof ServerPlayer owner)p=owner;
        if(p==null||!(mayEngage(p)||member(p)))return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&super.hurt(source,amount);
        float before=getHealth();
        boolean hit=super.hurt(source,amount*(vulnerable()?WEAK.get().floatValue():1));
        if(!hit||!isAlive()||getHealth()>=before)return hit;
        if(!enraged&&getHealth()<=getMaxHealth()*THRESHOLD.get())pending=true;
        boolean first=!fightActive;
        fightActive=true;alone=0;
        Threat t=party.get(p.getUUID());if(t==null||t.left||t.player!=p){t=new Threat(p);party.put(p.getUUID(),t);}
        t.damage=t.recent(now())+before-getHealth();t.last=now();
        if(level().getServer().getPlayerList().getPlayer(p.getUUID())==p)bar.addPlayer(p);
        engaged.add(this);
        if(first){returning=false;focus=p;review=now()+CHANGE.get();begin(ALERT,p);}
        return true;
    }
    private void clearFight(){
        engaged.remove(this);navigation.stop();Arrays.fill(locks,null);Arrays.fill(remaining,0);
        bar.removeAllPlayers();party.clear();focus=null;fightActive=false;blockedFocus=null;blockedUntil=0;
        enraged=pending=false;bar.setColor(BossEvent.BossBarColor.RED);
        Arrays.fill(next,0);weakUntil=free=alone=0;
        entityData.set(RIFT,new CompoundTag());begin(REST,null);
    }
    public void onRemovedFromWorld(){
        if(!level().isClientSide)clearFight();
        super.onRemovedFromWorld();
    }
    public void die(DamageSource s){
        super.die(s);
        if(!level().isClientSide&&isDeadOrDying()){clearFight();begin(DEATH,null);}
    }
    protected void tickDeath(){
        if(++deathTime>=60&&!level().isClientSide&&!isRemoved())remove(RemovalReason.KILLED);
    }
    private void reset(){
        clearFight();setHealth(getMaxHealth());returning=true;
    }
    ServerPlayer choose(){
        ServerPlayer best=null;
        double max=-Double.MAX_VALUE;
        for(Threat t:party.values()){
            ServerPlayer p=t.player;
            if(t.left||!valid(p))continue;
            // Visibility can affect target choice but cannot remove a combatant.
            double score=(visible(p)?32:0)+t.recent(now())*DPS.get()-distanceTo(p)*DIST.get()-(p==focus?SWAP.get():0);
            if(t.id.equals(blockedFocus)&&now()<blockedUntil)score-=48;
            if(score>max){best=p;max=score;}
        }
        return best;
    }
    private void face(Vec3 dir){
        float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
        setYRot(yaw);setYHeadRot(yaw);yBodyRot=yaw;
    }
    // Disengagement only. Never navigate here as a prerequisite for an attack.
    private void returnToThrone(double speed){
        if(distanceToSqr(home)<16 && Math.abs(home.y-getY())<.6 &&
            clear(position().add(0,1,0),home.add(0,1,0)) &&
            path(this,flat(home.subtract(position()))).distanceToSqr(flat(home.subtract(position())))<.01){
            navigation.stop();
            getMoveControl().setWantedPosition(home.x,home.y,home.z,speed);
        }else if(tickCount%8==0)navigation.moveTo(home.x,home.y,home.z,speed);
    }
    public void tick(){
        super.tick();
        if(!isAlive())return;
        if(of(cast())!=REST)face(vec(cast(),"d"));
        if(level().isClientSide||isNoAi())return;
        init();
        party.values().removeIf(t->{
            if(t.player==null&&!t.left){
                var online=level().getServer().getPlayerList().getPlayer(t.id);
                if(online!=null)t.player=online;
            }
            if(t.left||(t.player!=null&&!aliveOpponent(t.player))){
                if(t.player!=null)bar.removePlayer(t.player);return true;
            }
            if(t.player!=null){
                if(valid(t.player)&&level().getServer().getPlayerList().getPlayer(t.id)==t.player)bar.addPlayer(t.player);
                else bar.removePlayer(t.player);
            }
            return false;
        });
        if(!fightActive){
            if(returning){
                if(distanceToSqr(home)<2){returning=false;navigation.stop();}
                else returnToThrone(1);
            }else{
                var p=level().getNearestPlayer(this,NOTICE.get());
                if(p!=null)getLookControl().setLookAt(p,25,18);
                if(tickCount%100==0&&PATROL.get()>0){
                    Vec3 v=home.add(random.nextDouble()*2*PATROL.get()-PATROL.get(),0,random.nextDouble()*2*PATROL.get()-PATROL.get());
                    navigation.moveTo(v.x,v.y,v.z,.55);
                }
            }
            return;
        }
        bar.setProgress(getHealth()/getMaxHealth());
        if(!member(focus)||now()>=review){focus=choose();review=now()+Math.min(10,CHANGE.get());}
        if(focus==null){
            navigation.stop();if(of(cast())!=REST)begin(REST,null);pulse();
            if(++alone>=EMPTY_GRACE)reset();
            return;
        }
        alone=0;
        // Hard leash is a navigation safeguard, not an engagement reset or casting prerequisite.
        if(!within(position(),HARD_LEASH,CHASE_Y)){
            if(of(cast())!=REST)begin(REST,null);
            pursuit(home.add(flat(position().subtract(home)).normalize().scale(CHASE)),false);
            return;
        }
        if(!enraged&&getHealth()<=getMaxHealth()*THRESHOLD.get())pending=true;
        pulse();
        if(of(cast())!=REST){advance(age());return;}
        if(pending&&!enraged){begin(OVERLOAD,focus);return;}
        getLookControl().setLookAt(focus,30,15);
        if(now()>=free&&visible(focus)){
            Art choice=pick(focus);
            if(choice!=null){begin(choice,focus);return;}
        }
        if(distanceTo(focus)<=3&&visible(focus)){navigation.stop();return;}
        if(tickCount%5==0){
            Vec3 d=flat(focus.position().subtract(home));
            boolean direct=d.length()<=CHASE&&Math.abs(focus.getY()-home.y)<=CHASE_Y;
            Vec3 goal=direct?focus.position():home.add(d.normalize().scale(Math.min(d.length(),CHASE)));
            if(!pursuit(goal,direct)){blockedFocus=focus.getUUID();blockedUntil=now()+40;review=now();}
            else if(focus.getUUID().equals(blockedFocus)){blockedFocus=null;blockedUntil=0;}
        }
    }
    private boolean pursuit(Vec3 goal,boolean direct){
        if(!navigation.isDone()&&navigation.getTargetPos()!=null&&navigation.getTargetPos().distToCenterSqr(goal.x,goal.y,goal.z)<9&&tickCount%20!=0)return true;
        if(direct&&focus!=null&&navigation.moveTo(focus,1.15))return true;
        if(navigation.moveTo(goal.x,goal.y,goal.z,1.15))return true;
        // Partial obstruction: try a reachable nearby approach rather than dropping combat.
        Vec3 toward=flat(goal.subtract(position())).normalize();
        for(double a:new double[]{0,45,-45,90,-90}){
            Vec3 step=path(this,toward.yRot((float)Math.toRadians(a)).scale(3));
            if(step.length()<1||!within(position().add(step),HARD_LEASH,CHASE_Y))continue;
            Vec3 p=position().add(step);
            if(navigation.moveTo(p.x,p.y,p.z,1.15))return true;
        }
        return false;
    }
    Art pick(ServerPlayer p){
        Art pick=null;
        double sum=0,dist=distanceTo(p);
        for(Art a:CHOICES){
            var s=ARTS[a.slot];
            if(a==STAR&&(!enraged||!rift().isEmpty()||flat(p.position().subtract(home)).length()>s.range().get()))continue;
            if(a==PILLARS&&(!rift().isEmpty()||flat(p.position().subtract(home)).length()>reach()))continue;
            boolean courtArt=a==PILLARS||a==STAR;
            // Rituals strike the arena, NOT a disc around the caster. The boss stays put.
            if(courtArt&&(!arena().inside(position())||!level().getWorldBorder().isWithinBounds(getBoundingBox())||!level().noCollision(this,getBoundingBox().deflate(.03))||level().noCollision(getBoundingBox().move(0,-.45,0))))continue;
            if(next[a.slot]>now()||(!courtArt&&dist>(a==QUAKE?CRACK.get():s.range().get()))||a==RUSH&&dist<NEAR.get())continue;
            if(a==RUSH&&path(this,flat(p.position().subtract(position())).normalize().scale(2)).length()<1.9)continue;
            double w=s.weight().get();
            if(a==Art.BLAST&&party.values().stream().filter(t->valid(t.player)&&distanceTo(t.player)<=s.range().get()).count()>1)w*=CROWDED.get();
            if(w>0&&random.nextDouble()*(sum+=w)<w)pick=a;
        }
        return pick;
    }
    private void omen(String key,Vec3 p){
        level().playSound(null,p.x,p.y,p.z,Malga.BANK.get(key).get(),SoundSource.HOSTILE,
            Math.max(2.6f,(float)(Math.min(ARENA.get(),ARTS[6].range().get())/16+.2)),1);
    }
    private void sound(String key,Vec3 p){
        level().playSound(null,p.x,p.y,p.z,Malga.BANK.get(key).get(),SoundSource.HOSTILE,1.6f,1);
    }
    // Sweep the actual bounding box, including head clearance and support underfoot.
    private Vec3 path(Entity e,Vec3 delta){
        int steps=(int)Math.ceil(delta.length()/.22);
        Vec3 last=Vec3.ZERO;
        for(int i=1;i<=steps;i++){
            Vec3 step=delta.scale((double)i/steps);
            AABB box=e.getBoundingBox().move(step);
            if(e==this&&fightActive&&within(position(),HARD_LEASH,CHASE_Y)&&!within(position().add(step),HARD_LEASH,CHASE_Y))break;
            if(!level().getWorldBorder().isWithinBounds(box)||!level().noCollision(e,box)||level().noCollision(box.move(0,-.42,0)))break;
            last=step;
        }
        return last;
    }
    private Vec3 ground(Vec3 dir,double length){
        Vec3 end=position();
        for(double i=.25;i<=length+.25;i+=.25){
            Vec3 p=position().add(dir.scale(Math.min(length,i)));
            if(!clear(end.add(0,.2,0),p.add(0,.2,0))||clear(p.add(0,.2,0),p.add(0,-.22,0)))break;
            end=p;
        }
        return end;
    }
    void begin(Art a,ServerPlayer target){
        if(a==STAR&&(!enraged||of(cast())!=REST||!rift().isEmpty()||next[6]>now()))return;
        if(a==PILLARS&&of(cast())==STAR)return;
        CompoundTag t=new CompoundTag();
        navigation.stop();landed=false;Arrays.fill(remaining,0);
        Vec3 o=position(),dir=flat(target==null?getLookAngle():target.position().subtract(o)).normalize();
        if(dir.lengthSqr()<.5)dir=new Vec3(0,0,1);
        t.putInt("skill",a.ordinal());t.putLong("start",now());t.putInt("seq",++seq);
        t.putInt("phase",enraged?2:1);t.putInt("seed",random.nextInt());put(t,"o",o);put(t,"d",dir);
        Arrays.fill(locks,null);
        if(target!=null){t.putInt("id0",target.getId());locks[0]=party.get(target.getUUID());}
        if(a==OVERLOAD){pending=false;enraged=true;sound("charge",o);}
        if(a.slot>=0){
            face(dir);
            var s=ARTS[a.slot];
            if(a!=A2&&a!=A3)next[a.slot]=now()+((a==PILLARS||a==STAR)?s.cooldown().get():pace(s.cooldown().get()));
            double range=a==A3?END.get():s.range().get();
            t.putDouble("r",range);
            t.putDouble("angle",a==A3?NARROW.get():ANGLE.get());
            if(a==STAR){
                Inferno.prepare(t,arena());
            }else if(a==PILLARS){
                arena().write(t,reach());lastWave=-1;
            }else if(a==CHAIN){
                t.putDouble("width",LINE.get());
                int i=0;
                for(ServerPlayer p:party.values().stream().map(b->b.player).filter(p->member(p)&&visible(p)&&distanceTo(p)<=range)
                    .sorted(Comparator.comparingDouble(p->p==target?-1:distanceTo(p))).limit(2).toList()){
                    locks[i]=party.get(p.getUUID());t.putInt("id"+i,p.getId());
                    Vec3 ray=flat(p.position().subtract(o)).normalize().scale(range);
                    Vec3 stop=level().clip(new ClipContext(o.add(0,1,0),o.add(ray).add(0,1,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getLocation();
                    put(t,"end"+i,stop.add(0,-1,0));
                    put(t,"lock"+i,p.position());i++;
                }
                t.putInt("count",i);
            }else if(a==QUAKE){
                t.putDouble("width",WIDTH.get()/2);
                for(int i=0;i<3;i++)put(t,"end"+i,ground(dir.yRot((float)Math.toRadians((i-1)*SPREAD.get())),CRACK.get()));
                put(t,"center",ground(dir,IMPACT.get()));
            }else if(a==RUSH){
                double length=Math.max(0,Math.min(range,flat(target.position().subtract(o)).length()-1.65));
                put(t,"center",o.add(path(this,dir.scale(length))));
                t.putDouble("r",UPPER.get());
            }
            if(t.getBoolean("court")&&(a==STAR||a==PILLARS)){
                String hint=a==STAR?"天坠 · 金色实柱背后减伤，或撞击时闪避。悬环无掩护":"八柱 · 移至青色扇区，悬环仅标方位";
                for(Threat entry:party.values())if(member(entry.player)&&!(entry.player instanceof net.minecraftforge.common.util.FakePlayer))
                    entry.player.displayClientMessage(net.minecraft.network.chat.Component.literal(hint),true);
            }
            if(a==STAR)omen("charge",o);
            else sound(switch(a){case CHAIN->"shackle";case RUSH->"drag";case BLAST,PILLARS->"charge";default->"wind";},o);
        }
        entityData.set(CAST,t);
    }
    private boolean damage(ServerPlayer p,double value,boolean magic){
        return value>0&&member(p)&&visible(p)&&p.hurt(magic?damageSources().indirectMagic(this,this):damageSources().mobAttack(this),(float)value);
    }
    private ServerPlayer locked(int i){
        Threat t=locks[i];
        return t!=null&&party.get(t.id)==t&&member(t.player)?t.player:null;
    }
    private void chain(int tick){
        var t=cast();
        for(int i=0;i<t.getInt("count");i++){
            ServerPlayer p=locked(i);
            if(p==null||!visible(p)||p.isPassenger()){remaining[i]=0;continue;}
            if(tick==16&&strip(p.position(),vec(t,"o"),vec(t,"end"+i),t.getDouble("width"))
                &&damage(p,ARTS[1].damage().get(),false)){
                sound("iron",p.position());remaining[i]=PULL.get();
                var updated=cast().copy();updated.putBoolean("caught"+i,true);entityData.set(CAST,updated);
            }else if(tick>16&&tick<=26&&remaining[i]>0){
                Vec3 to=flat(position().subtract(p.position()));
                double amount=Math.min(Math.max(0,to.length()-2),remaining[i]/(27-tick));
                Vec3 step=path(p,to.normalize().scale(amount));
                if(step.length()<.01){remaining[i]=0;continue;}
                Vec3 dest=p.position().add(step);
                p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());
                remaining[i]-=step.length();
            }
        }
    }
    void pulse(){
        var t=rift();
        if(t.isEmpty())return;
        long left=t.getLong("until")-now();
        if(left<=0){entityData.set(RIFT,new CompoundTag());return;}
        long elapsed=now()-t.getLong("start")-QUAKE.hit;
        if(elapsed<=0||elapsed%PERIOD.get()!=0)return;
        for(Threat b:party.values()){
            var p=b.player;
            if(!member(p)||Math.abs(p.getY()-t.getDouble("oy"))>.85||BURN.get()==0)continue;
            for(int i=0;i<3;i++)if(strip(p.position(),vec(t,"o"),vec(t,"end"+i),t.getDouble("width"))){
                if(clear(vec(t,"o").add(0,.4,0),p.position().add(0,.4,0)))
                    p.hurt(damageSources().indirectMagic(this,this),BURN.get().floatValue());
                break;
            }
        }
    }
    private void erupt(CompoundTag t,int tick){
        if(tick<16&&tick%2==0)sound("shackle",vec(t,"pillar"+(tick/2)));
        for(int i=0;i<4;i++){
            if(tick==Arena.IMPACT[i]-16)sound("charge",vec(t,"center"));
            if(tick!=Arena.IMPACT[i]||i<=lastWave)continue;
            lastWave=i;
            sound("quake",vec(t,"center"));
            double amount=ARTS[5].damage().get();
            for(Threat threat:party.values()){
                var p=threat.player;
                if(amount>0&&member(p)&&Math.abs(p.getY()-t.getDouble("centery"))<=HEIGHT.get()&&Arena.danger(t,i,p.position()))
                    p.hurt(damageSources().indirectMagic(this,this),(float)amount);
            }
        }
        if(tick==112)sound("vent",position());
    }
    private void descend(CompoundTag t,int tick){
        int hit=Inferno.hit(t);
        Vec3 c=vec(t,"center");
        if(tick==Math.round(hit/6f))omen("shackle",position());
        if(tick==Math.round(hit*25/72f))omen("drag",position());
        if(tick==Math.round(hit*.75f))omen("wind",position());
        if(tick==hit-7)omen("iron",position());
        if(tick!=hit||impacted==t.getInt("seq"))return;
        impacted=t.getInt("seq");
        level().playSound(null,c.x,c.y,c.z,Malga.BANK.get("quake").get(),SoundSource.HOSTILE,3f,.76f);
        for(Threat threat:List.copyOf(party.values())){
            ServerPlayer p=threat.player;
            if(!member(p)||flat(p.position().subtract(c)).length()>t.getDouble("r"))continue;
            double value=ARTS[6].damage().get()*(Inferno.sheltered(level(),t,p.position())?COVER.get():1);
            if(value>0)p.hurt(damageSources().indirectMagic(this,this),(float)value);
        }
    }
    void advance(int tick){
        var t=cast();Art a=of(t);
        Vec3 o=vec(t,"o"),dir=vec(t,"d"),center=vec(t,"center");
        double r=t.getDouble("r");
        if(a==STAR){
            descend(t,tick);
            if(tick>=Inferno.hit(t)+38){begin(REST,null);free=now()+pace(GAP.get());}
            return;
        }
        if(a==PILLARS)erupt(t,tick);
        if(a==OVERLOAD&&tick==24){
            var hot=t.copy();hot.putInt("phase",2);entityData.set(CAST,hot);
            sound("vent",position());bar.setColor(BossEvent.BossBarColor.YELLOW);
            for(int i=0;i<5;i++)if(next[i]>now())next[i]=now()+pace((int)(next[i]-now()));
        }
        if(a==CHAIN&&tick==10)sound("shackle",position());
        if(a==CHAIN&&tick>=16&&tick<=26)chain(tick);
        if(a==RUSH&&!t.getBoolean("blocked")&&tick>8&&tick<=24){
            Vec3 expected=o.lerp(center,(tick-8)/16.0);
            Vec3 step=flat(expected.subtract(position()));
            move(MoverType.SELF,path(this,step));
            if(flat(position().subtract(expected)).length()>.02){
                var update=t.copy();put(update,"center",position());update.putBoolean("blocked",true);entityData.set(CAST,update);
            }
        }
        if(tick==a.hit&&a.slot>=0&&a!=CHAIN&&a!=PILLARS){
            if(a==QUAKE){
                var fissure=t.copy();fissure.putLong("until",now()+Math.round(LIFE.get()*(enraged?LONGER.get():1)));entityData.set(RIFT,fissure);
            }
            if(a==BLAST)weakUntil=now()+6+WINDOW.get();
            for(Threat b:party.values()){
                var p=b.player;
                if(!member(p))continue;
                Vec3 origin=a==QUAKE?center:a==RUSH?position():o;
                if(a.slot==0?!sector(p.position(),o,dir,r,t.getDouble("angle")):flat(p.position().subtract(origin)).length()>r)continue;
                double amount=a==A2?TWO.get():a==A3?THREE.get():ARTS[a.slot].damage().get();
                if(!damage(p,amount,a==BLAST))continue;
                landed=true;
                if(a==A3||a==BLAST||a==RUSH){
                    Vec3 push=flat(p.position().subtract(origin)).normalize().scale(a==A3?PUSH.get():a==BLAST?BLAST_PUSH.get():.15);
                    p.push(push.x,a==RUSH?LAUNCH.get():.22,push.z);p.hurtMarked=true;
                }
            }
            if(a.slot!=0||landed)sound(a==QUAKE?"quake":a==BLAST?"vent":"iron",a==QUAKE?center:position());
        }
        if(tick>=a.duration){
            if(a==ALERT){begin(READY,focus);return;}
            ServerPlayer p=locked(0);
            if(!pending&&(a==A1||a==A2)&&landed&&p!=null&&visible(p)&&distanceTo(p)<=(a==A1?ARTS[0].range().get():END.get())&&random.nextDouble()<LINK.get()){
                begin(a==A1?A2:A3,p);return;
            }
            begin(REST,null);free=now()+pace(GAP.get());
        }
    }
}
