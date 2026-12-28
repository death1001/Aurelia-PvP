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
        super(type,level);setPersistenceRequired();xpReward=0;
    }
    public AABB getBoundingBoxForCulling(){return of(cast())==STAR?getBoundingBox().inflate(96,176,96):getBoundingBox().inflate(6);}
    static final class Threat {
        final ServerPlayer player;
        boolean left;
        double damage;
        long last;
        Threat(ServerPlayer p){player=p;}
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
    private long approach;
    private Art ritual=PILLARS;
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
    private boolean returning,landed,restart;
    private int seq,peak=1;
    private long review,free,weakUntil,alone;
    boolean vulnerable(){return now()>=weakUntil-WINDOW.get()&&now()<weakUntil;}
    private ServerPlayer focus;
    public void addAdditionalSaveData(CompoundTag n){
        super.addAdditionalSaveData(n);
        if(home!=null) put(n,"throne",home);
        n.putBoolean("returning",returning||!party.isEmpty());
    }
    public void readAdditionalSaveData(CompoundTag n){
        super.readAdditionalSaveData(n);
        if(n.contains("thronex"))home=vec(n,"throne");
        restart=returning=n.getBoolean("returning");
    }
    private void init(){
        if(restart){scaleHealth(1);restart=false;}
        if(home!=null)return;
        home=position();home=arena().center();
        getAttribute(Attributes.ARMOR).setBaseValue(ARMOR.get());
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(TOUGH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SPEED.get());
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(RESIST.get());
        scaleHealth(1);
    }
    private void scaleHealth(int size){
        peak=size;
        float missing=getMaxHealth()-getHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(CAP.get(),HP.get()+BONUS.get()*(size-1)));
        setHealth(size==1?getMaxHealth():Math.max(1,getMaxHealth()-missing));
    }
    boolean valid(ServerPlayer p){
        return p!=null&&p.level()==level()&&p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()
            &&!isAlliedTo(p)&&arena().inside(p.position())&&flat(p.position().subtract(home)).length()<=ARENA.get()&&Math.abs(p.getY()-home.y)<=ARENA.get();
    }
    boolean member(ServerPlayer p){return valid(p)&&party.containsKey(p.getUUID())&&!party.get(p.getUUID()).left&&party.get(p.getUUID()).player==p;}
    private boolean visible(ServerPlayer p){return Math.abs(p.getY()-getY())<=HEIGHT.get()&&hasLineOfSight(p)
        &&clear(position().add(0,1,0),p.position().add(0,1,0));}
    private boolean clear(Vec3 a,Vec3 b){
        return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||!isAlive())return false;
        init();
        if(!(source.getEntity() instanceof ServerPlayer p)||!valid(p))return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&super.hurt(source,amount);
        float before=getHealth();
        boolean hit=super.hurt(source,amount*(vulnerable()?WEAK.get().floatValue():1));
        if(!hit||!isAlive()||getHealth()>=before)return hit;
        if(!enraged&&getHealth()<=getMaxHealth()*THRESHOLD.get())pending=true;
        boolean first=party.isEmpty();
        Threat t=party.compute(p.getUUID(),(id,old)->old==null||old.left||old.player!=p?new Threat(p):old);
        t.damage=t.recent(now())+before-getHealth();t.last=now();
        if(party.size()>peak)scaleHealth(party.size());
        if(level().getServer().getPlayerList().getPlayer(p.getUUID())==p)bar.addPlayer(p);
        engaged.add(this);
        if(first){returning=false;focus=p;review=now()+CHANGE.get();begin(ALERT,p);}
        return true;
    }
    private void clearFight(){
        engaged.remove(this);navigation.stop();Arrays.fill(locks,null);Arrays.fill(remaining,0);
        bar.removeAllPlayers();party.clear();focus=null;
        enraged=pending=false;approach=0;bar.setColor(BossEvent.BossBarColor.RED);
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
        clearFight();scaleHealth(1);returning=true;
    }
    ServerPlayer choose(){
        ServerPlayer best=null;
        double max=-Double.MAX_VALUE;
        for(Threat t:party.values()){
            ServerPlayer p=t.player;
            if(t.left||!valid(p))continue;
            double score=(visible(p)?0:-10000)+t.recent(now())*DPS.get()-distanceTo(p)*DIST.get()-(p==focus?SWAP.get():0);
            if(score>max){best=p;max=score;}
        }
        return best;
    }
    private void face(Vec3 dir){
        float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
        setYRot(yaw);setYHeadRot(yaw);yBodyRot=yaw;
    }
    // Wide mobs can finish a vanilla path two blocks short of the ritual origin.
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
            if(!t.left&&valid(t.player))return false;
            bar.removePlayer(t.player);return true;
        });
        if(focus!=null&&(party.isEmpty()||position().distanceTo(home)>ARENA.get()))reset();
        if(party.isEmpty()){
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
        if(!member(focus)||now()>=review){focus=choose();review=now()+CHANGE.get();}
        if(focus==null){reset();return;}
        if(party.values().stream().anyMatch(t->visible(t.player)))alone=0;
        else if(++alone>=LEAVE.get()){reset();return;}
        if(!enraged&&getHealth()<=getMaxHealth()*THRESHOLD.get())pending=true;
        pulse();
        if(of(cast())!=REST){advance(age());return;}
        if(pending&&!enraged){approach=0;begin(OVERLOAD,focus);return;}
        if(approach!=0){
            if(distanceToSqr(home)<2){approach=0;begin(ritual,focus);return;}
            if(now()>=approach){approach=0;next[ritual.slot]=now()+100;}
            else{
                returnToThrone(1.18);
                return;
            }
        }
        getLookControl().setLookAt(focus,30,15);
        if(now()>=free&&visible(focus)){
            Art choice=pick(focus);
            if((choice==PILLARS||choice==STAR)&&distanceToSqr(home)>=2){ritual=choice;approach=now()+160;return;}
            if(choice!=null){begin(choice,focus);return;}
        }
        if(tickCount%6==0&&distanceTo(focus)>3)navigation.moveTo(focus,1.15);
        else if(distanceTo(focus)<=3)navigation.stop();
    }
    Art pick(ServerPlayer p){
        Art pick=null;
        double sum=0,dist=distanceTo(p);
        for(Art a:CHOICES){
            var s=ARTS[a.slot];
            if(a==STAR&&(!enraged||!rift().isEmpty()||flat(p.position().subtract(home)).length()>s.range().get()))continue;
            if(a==PILLARS&&(!rift().isEmpty()||flat(p.position().subtract(home)).length()>reach()))continue;
            if(next[a.slot]>now()||dist>(a==QUAKE?CRACK.get():s.range().get())||a==RUSH&&dist<NEAR.get())continue;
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
        return t!=null&&party.get(t.player.getUUID())==t&&member(t.player)?t.player:null;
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
