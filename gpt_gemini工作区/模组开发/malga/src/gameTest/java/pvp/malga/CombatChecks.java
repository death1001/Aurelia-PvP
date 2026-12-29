package pvp.malga;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static pvp.malga.Art.*;

@GameTestHolder("malga")
@PrefixGameTestTemplate(false)
public final class CombatChecks {
    static class Tester extends FakePlayer {
        Tester(ServerLevel w){this(w,UUID.randomUUID());}
        Tester(ServerLevel w,UUID id){
            super(w,new GameProfile(id,"Challenger"));
            connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(w.getServer(),new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),this){
                public void send(net.minecraft.network.protocol.Packet<?> packet){}
            };
            setGameMode(GameType.SURVIVAL);
            getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);setHealth(100);
            try{
                var f=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                f.setAccessible(true);f.setInt(this,0);
            }catch(Exception e){throw new RuntimeException(e);}
        }
        public boolean isInvulnerableTo(DamageSource s){return false;}
    }
    static void check(boolean value,String msg){
        if(!value)throw new AssertionError(msg);
        System.out.println("[MALGA PASS] "+msg);
    }
    static void join(Duke b,Tester p){
        b.invulnerableTime=0;
        check(b.hurt(b.damageSources().playerAttack(p),3),"engage "+p.getId());
    }
    static void starChecks(ServerLevel w,Vec3 o){
        var b=Malga.DUKE.get().create(w);b.setPos(o);
        var p=new Tester(w);var q=new Tester(w);var r=new Tester(w);
        p.setPos(o.add(0,0,12));q.setPos(o.add(4,0,12));r.setPos(o.add(2,0,10));
        join(b,p);join(b,q);join(b,r);r.setGameMode(GameType.SPECTATOR);
        b.begin(REST,null);b.begin(STAR,p);
        check(of(b.cast())==REST,"star phase one forbidden");
        b.begin(OVERLOAD,p);b.advance(24);b.advance(40);
        b.begin(PILLARS,p);b.begin(STAR,p);check(of(b.cast())==PILLARS,"pillar exclusion");
        b.advance(144);b.begin(STAR,p);b.begin(PILLARS,p);
        var t=b.cast();
        check(of(t)==STAR&&b.next[6]-b.now()==1500,"star exclusion and cooldown");
        var post=BlockPos.containing(o.add(0,0,8));
        for(int k=0;k<3;k++)w.setBlockAndUpdate(post.above(k),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        put(t,"pillar0",o.add(0,0,8));
        check(!Inferno.sheltered(w,t,p.position()),"virtual projection is not cover");
        t.putBoolean("physical",true);
        check(Inferno.sheltered(w,t,p.position()),"solid column");
        check(!Inferno.sheltered(w,t,q.position())&&!Inferno.sheltered(w,t,o.add(0,0,6)),"outside column shadow");
        w.setBlockAndUpdate(post.above(),Blocks.AIR.defaultBlockState());
        check(!Inferno.sheltered(w,t,p.position()),"broken column");
        w.setBlockAndUpdate(post.above(),Blocks.DIRT.defaultBlockState());
        check(!Inferno.sheltered(w,t,p.position()),"wrong material");
        w.setBlockAndUpdate(post.above(),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for(int i=1;i<72;i++)b.advance(i);
        check(p.getHealth()==100&&q.getHealth()==100,"no early star hit");
        b.advance(72);
        float hp=p.getHealth(),hq=q.getHealth();
        check(Math.abs(hp-79)<.001&&Math.abs(hq-40)<.001&&r.getHealth()==100,"star protected="+hp+" exposed="+hq+" spectator intact");
        p.invulnerableTime=q.invulnerableTime=0;
        for(int i=72;i<110;i++)b.advance(i);
        check(p.getHealth()==hp&&q.getHealth()==hq,"one hit including replay");
        b.advance(110);b.begin(STAR,p);check(of(b.cast())==REST,"cooldown gate");
        for(int k=0;k<3;k++)w.setBlockAndUpdate(post.above(k),Blocks.AIR.defaultBlockState());
        b.next[6]=0;b.begin(STAR,p);b.advance(54);
        p.setPos(o.add(0,0,82));q.setPos(o.add(0,0,85));for(int wait=0;wait<600;wait++)b.tick();
        check(of(b.cast())==REST&&b.party.isEmpty()&&b.rift().isEmpty(),"star disengage");
        p.setPos(o.add(0,0,7));join(b,p);b.begin(OVERLOAD,p);b.advance(40);b.begin(STAR,p);b.advance(71);
        b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),5000);
        check(of(b.cast())==DEATH&&b.party.isEmpty()&&p.getHealth()==hp,"lethal before impact");
        for(int tick:new int[]{60,72,120}){
            t.putInt("impact",tick);
            check(Inferno.clock(t,tick)==72&&Inferno.clock(t,tick+38)==110,"clock "+tick);
        }
    }

    static void freeCastAndMigration(ServerLevel w,Vec3 o){
        var key=net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
        var antique=Malga.DUKE.get().create(w);antique.setPos(o);antique.tick();
        var old=new net.minecraft.nbt.CompoundTag();antique.saveWithoutId(old);
        old.remove("malgaVitalityVersion");old.putFloat("Health",300);
        for(var a:old.getList("Attributes",10))if(a instanceof net.minecraft.nbt.CompoundTag at&&at.getString("Name").endsWith("max_health"))at.putDouble("Base",300);
        var b=Malga.DUKE.get().create(w);b.load(old);b.tick();
        check(b.getHealth()==1200&&b.getMaxHealth()==1200&&b.getAttributes().getValue(key)==1200&&b.getAttribute(key).getValue()==1200&&b.getAttributeBaseValue(key)==1200,"legacy throne actual HP/max/map/instance/base="+b.getHealth()+"/"+b.getMaxHealth()+"/"+b.getAttributes().getValue(key)+"/"+b.getAttribute(key).getValue()+"/"+b.getAttributeBaseValue(key));
        b.setHealth(1101);var saved=new net.minecraft.nbt.CompoundTag();b.saveWithoutId(saved);
        var copy=Malga.DUKE.get().create(w);copy.load(saved);copy.tick();
        check(copy.getHealth()==1101&&copy.getMaxHealth()==1200,"new neutral save preserves actual health above 1024");
        var p=new Tester(w);var q=new Tester(w);
        p.setPos(o.add(0,0,5));q.setPos(o.add(1,0,5));
        join(b,p);float before=b.getHealth();join(b,q);
        check(b.getMaxHealth()==1200&&b.getHealth()<before&&p.getMaxHealth()==100,"additional challenger does not heal or scale participants");
        b.begin(REST,null);b.setHealth(481);b.tick();check(of(b.cast())!=OVERLOAD,"481 is above phase threshold");
        b.begin(REST,null);b.setHealth(480);b.tick();check(of(b.cast())==OVERLOAD,"480 triggers 40 percent phase");
        b.advance(40);
        int[][] loc={{0,17},{-3,16},{1,37}};
        for(var pos:loc)for(Art art:new Art[]{PILLARS,STAR}){
            var at=o.add(pos[0],0,pos[1]);for(int x=-3;x<=3;x++)for(int z=-7;z<=3;z++)for(int y=-1;y<=7;y++)
                w.setBlockAndUpdate(BlockPos.containing(at).offset(x,y,z),y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
            b.setPos(at);p.setPos(at.add(0,0,-4));q.setPos(at.add(1,0,-4));
            b.begin(REST,null);java.util.Arrays.fill(b.next,Long.MAX_VALUE);b.next[art.slot]=0;
            for(int i=0;i<30&&of(b.cast())==REST;i++){if(i==0){try{var f=Duke.class.getDeclaredField("free");f.setAccessible(true);f.setLong(b,0);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}b.tick();}
            var tag=b.cast();
            check(of(tag)==art&&b.position().distanceToSqr(at)<.05&&b.getNavigation().isDone(),"free "+art+" from "+java.util.Arrays.toString(pos)+" got="+of(tag)+" pos="+b.position()+" delta="+b.position().distanceToSqr(at)+" party="+b.party.size()+" nav="+b.getNavigation().isDone());
            check(vec(tag,"o").distanceToSqr(at)<.05&&vec(tag,"center").distanceToSqr(o)<.05,"distinct caster and court anchor "+art);
        }
        p.setPos(o.add(82,0,0));q.setPos(o.add(88,0,0));for(int wait=0;wait<600;wait++)b.tick();
        check(b.party.isEmpty()&&b.getHealth()==1200,"disengage resets actual HP");
    }
    static void arenaChecks(ServerLevel w,Vec3 o){

        for(int seed=-4096;seed<4096;seed++){
            int[] masks=Arena.safe(seed);
            if(!java.util.Arrays.equals(masks,Arena.safe(seed)))throw new AssertionError("random");
            int shared=255;
            for(int i=0;i<4;i++){
                shared&=masks[i];
                if(Integer.bitCount(masks[i])!=2||i>0&&Integer.bitCount(masks[i]&masks[i-1])!=1)
                    throw new AssertionError("bad wave "+seed);
            }
            if(Integer.bitCount(shared)!=1)throw new AssertionError("no continuous refuge");
        }
        check(true,"8192 reproducible sequences with a continuous safe sector");
        String layout="minecraft:overworld;0,50,0";
        for(int i=0;i<8;i++){
            Vec3 p=Arena.ray(.28+i*Arena.STEP).scale(37);
            layout+=";"+p.x+",50,"+p.z;
        }
        Vec3 center=new Vec3(0,50,0);
        var custom=Arena.resolve(layout,"minecraft:overworld",center,40);
        check(Math.abs(custom.angle()-.28)<.001,"rotated custom layout");
        check(Arena.resolve(layout,"minecraft:the_nether",center,40).angle()==0,"dimension fallback");
        boolean invalid=false;
        try{Arena.resolve(layout+";0,0,0","minecraft:overworld",center,40);}catch(IllegalArgumentException e){invalid=true;}
        check(invalid,"bad anchors rejected");
        var p=new Tester(w);p.setPos(o.add(0,0,5));
        var b=Malga.DUKE.get().create(w);b.setPos(o);join(b,p);b.begin(PILLARS,p);
        check(b.next[5]-b.now()==800,"pillars cooldown");
        var t=b.cast().copy();
        for(int i=0;i<4;i++){
            int safe=t.getIntArray("safe")[i];
            for(int k=0;k<8;k++){
                Vec3 location=o.add(Arena.ray(k*Arena.STEP).scale(10));
                if(Arena.danger(t,i,location)!=((safe&(1<<k))==0))throw new AssertionError("sector mismatch");
            }
            p.setPos(o.add(Arena.ray(Integer.numberOfTrailingZeros(safe)*Arena.STEP).scale(8)));
            p.invulnerableTime=0;p.setHealth(100);b.advance(Arena.IMPACT[i]-16);
            b.advance(Arena.IMPACT[i]);check(p.getHealth()==100,"safe "+i);
        }
        b.begin(PILLARS,p);
        for(int i=0;i<4;i++){
            int safe=b.cast().getIntArray("safe")[i];
            p.setPos(o.add(Arena.ray(Integer.numberOfTrailingZeros(~safe)*Arena.STEP).scale(8)));
            p.invulnerableTime=0;p.setHealth(100);
            b.advance(Arena.IMPACT[i]-1);check(p.getHealth()==100,"warning "+i);
            b.advance(Arena.IMPACT[i]);float hp=p.getHealth();check(hp==85,"15 damage eruption "+i);
            p.invulnerableTime=0;b.advance(Arena.IMPACT[i]);check(p.getHealth()==hp,"dedup "+i);
        }
        b.setHealth(481);join(b,p);
        check(of(b.cast())==PILLARS,"no interrupted wave");
        b.advance(144);b.tick();
        check(of(b.cast())==OVERLOAD,"threshold queued at recovery");
        b.advance(24);check(b.cast().getInt("phase")==2,"heat sync");
        b.advance(40);join(b,p);b.tick();
        check(of(b.cast())!=OVERLOAD&&b.cast().getInt("phase")==2,"one transition");
        b.begin(QUAKE,p);b.advance(16);
        check(b.rift().getLong("until")-b.now()==100&&b.next[2]-b.now()==238,"phase two timings");
        p.setPos(o.add(0,0,85));for(int wait=0;wait<600;wait++)b.tick();
        check(of(b.cast())==REST&&b.cast().getInt("phase")==1&&b.rift().isEmpty(),"reset phase");
        p.setPos(o.add(0,0,5));join(b,p);b.begin(REST,null);b.setHealth(481);join(b,p);b.tick();
        check(of(b.cast())==OVERLOAD,"new encounter");
        b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),5000);check(of(b.cast())==DEATH,"lethal during transition");
    }
    @GameTest(template="forgefloor",timeoutTicks=62000)
    public static void combat(GameTestHelper h){
        var w=h.getLevel();w.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);var floor=h.absolutePos(new BlockPos(0,110,0));
        for(int x=-4;x<=6;x++)for(int z=-3;z<27;z++)for(int y=0;y<9;y++)w.setBlockAndUpdate(floor.offset(x,y,z),(y==0?Blocks.STONE:Blocks.AIR).defaultBlockState());
        Vec3 o=floor.getCenter().add(0,.5,0);
        freeCastAndMigration(w,o);starChecks(w,o);arenaChecks(w,o);lifecycle(w,o);court(w,o);
        var p=new Tester(w);var q=new Tester(w);var other=new Tester(w);
        var b=Malga.DUKE.get().create(w);
        b.setPos(o);p.setPos(o.add(0,0,4));q.setPos(o.add(2,0,5));other.setPos(o.add(-2,0,3));
        b.tick();check(b.party.isEmpty()&&of(b.cast())==REST,"neutral");
        join(b,p);check(of(b.cast())==ALERT,"alert");
        b.begin(CHAIN,p);check(b.cast().getInt("count")==1,"one chain "+o+" "+p.position()+" "+b.position()+" "+b.member(p)+" "+b.hasLineOfSight(p)+" "+b.cast());
        join(b,q);check(b.choose()==q&&b.getMaxHealth()==1200,"switch");
        join(b,other);b.begin(CHAIN,p);check(b.cast().getInt("count")==2&&b.getMaxHealth()==1200,"two of three");
        q.setGameMode(GameType.CREATIVE);other.setGameMode(GameType.SPECTATOR);
        b.tick();check(b.party.size()==1,"filter");
        for(Art a:new Art[]{A1,A2,A3,CHAIN,QUAKE,RUSH,BLAST}){
            for(int mode=0;mode<3;mode++){
                b.setPos(o);p.setPos(o.add(0,0,a==RUSH?14:a==CHAIN?10:5));
                p.setHealth(100);p.invulnerableTime=0;p.setDeltaMovement(Vec3.ZERO);
                b.begin(a,p);
                if(mode==1)p.setPos(o.add(12,0,1));
                if(mode==2)for(int y=1;y<=7;y++)w.setBlockAndUpdate(floor.offset(0,y,3),Blocks.STONE.defaultBlockState());
                Vec3 start=p.position();
                for(int i=1;i<a.hit;i++)b.advance(i);
                check(p.getHealth()==100,a+" telegraph "+mode);
                b.advance(a.hit);
                double expected=switch(a){case A1,A2 ->12;case A3,RUSH ->18;case CHAIN ->9;case QUAKE ->21;case BLAST ->15;default->0;};
                check(Math.abs(p.getHealth()-(mode==0?100-expected:100))<.001,a+" damage "+mode+" hp="+p.getHealth());
                if(a==RUSH)check(mode==0?p.getDeltaMovement().y>.8:mode!=2||b.getZ()<o.z+2,"charge "+mode);
                if(a==CHAIN){
                    for(int i=17;i<=26;i++)b.advance(i);
                    check(Math.abs(start.distanceTo(p.position())-(mode==0?6:0))<.05,"pull "+mode+" "+start.distanceTo(p.position()));
                }
                if(a==QUAKE&&mode==0){
                    float hp=p.getHealth();p.invulnerableTime=0;
                    b.rift().putLong("start",b.now()-36);b.pulse();
                    check(p.getHealth()==hp-6,"one fissure tick");
                }
                if(mode==2)for(int y=1;y<=7;y++)w.setBlockAndUpdate(floor.offset(0,y,3),Blocks.AIR.defaultBlockState());
            }
        }
        check(b.pick(p)!=BLAST,"cooldown");
        b.setPos(o);p.setPos(o.add(0,0,5));
        b.begin(A1,p);p.setPos(o.add(8,0,0));b.advance(6);b.advance(16);
        check(of(b.cast())==REST,"miss stops combo");
        p.setPos(o.add(0,0,5));p.setHealth(100);p.invulnerableTime=0;
        b.begin(A1,p);b.advance(6);p.setPos(o.add(0,0,11));b.advance(16);
        check(of(b.cast())==REST,"distance stops combo");
        b.begin(CHAIN,p);p.invulnerableTime=0;b.advance(16);b.advance(17);
        Vec3 before=p.position();
        w.setBlockAndUpdate(floor.offset(0,2,6),Blocks.STONE.defaultBlockState());
        for(int i=18;i<=26;i++)b.advance(i);
        check(p.position().equals(before),"wall during pull");
        w.setBlockAndUpdate(floor.offset(0,2,6),Blocks.AIR.defaultBlockState());
        b.begin(QUAKE,p);b.advance(16);b.rift().putLong("until",b.now());b.pulse();
        check(b.rift().isEmpty(),"rift expires");
        p.setPos(o.add(86,0,0));for(int wait=0;wait<600;wait++)b.tick();
        check(b.party.isEmpty()&&of(b.cast())==REST&&b.rift().isEmpty(),"disengage");
        p.setPos(o.add(0,0,4));join(b,p);b.begin(QUAKE,p);b.advance(16);
        b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),5000);
        check(of(b.cast())==DEATH&&b.party.isEmpty()&&b.rift().isEmpty(),"death");
        var live=Malga.DUKE.get().create(w);live.setPos(o);w.addFreshEntity(live);
        p.setPos(o.add(0,0,5));p.setHealth(100);p.invulnerableTime=0;join(live,p);
        live.begin(BLAST,p);
        h.runAfterDelay(13,()->check(p.getHealth()<100&&!live.vulnerable(),"real tick blast impact"));
        h.runAfterDelay(19,()->check(live.vulnerable(),"real tick vulnerability opens"));
        h.runAfterDelay(36,()->{
            check(!live.vulnerable()&&of(live.cast())==REST,"real tick vulnerability closes");
            live.begin(QUAKE,p);live.advance(16);
            var saved=new net.minecraft.nbt.CompoundTag();live.saveWithoutId(saved);
            live.discard();
            check(live.party.isEmpty()&&live.rift().isEmpty(),"remove");
            var copy=Malga.DUKE.get().create(w);copy.load(saved);copy.tick();check(copy.getHealth()==live.getHealth()&&!copy.party.isEmpty(),"reload preserves fight");for(int wait=1;wait<600;wait++)copy.tick();
            check(copy.party.isEmpty()&&copy.rift().isEmpty()&&of(copy.cast())==REST&&copy.getHealth()==1200,"reload");
            join(copy,p);
            w.addFreshEntity(copy);
            h.runAfterDelay(22,()->check(of(copy.cast())==READY,"natural alert to engage"));
            h.runAfterDelay(39,()->{
                check(of(copy.cast())==REST,"natural engage to rest");
                // Keep all candidate openers in reach without triggering ritual navigation.
                p.setPos(o.add(0,0,2.5));
            });
            h.runAfterDelay(54,()->{
                check(of(copy.cast()).slot>=0,"natural weighted opener "+of(copy.cast()));
                p.setPos(o.add(88,0,0));
            });
            h.runAfterDelay(657,()->{
                check(copy.party.isEmpty()&&of(copy.cast())==REST,"interrupt opener on exit");
                p.setPos(o.add(0,0,4));join(copy,p);
                check(of(copy.cast())==ALERT,"re-engage");
                copy.discard();soak(h,w,o);
            });
        });
    }

    static void soak(GameTestHelper h,ServerLevel w,Vec3 o){
        var boss=Malga.DUKE.get().create(w);
        boss.setPos(o);boss.getRandom().setSeed(47821);w.addFreshEntity(boss);
        var group=new Tester[]{new Tester(w),new Tester(w),new Tester(w)};
        for(var p:group){p.setPos(o.add(0,0,3));join(boss,p);}
        long start=System.nanoTime();
        class Loop implements Runnable{
            int tick,seq,mask,changes,stars;
            public void run(){
                tick++;
                if(tick==300)group[1].discard();
                if(tick==310){
                    var old=group[1];
                    check(!boss.member(old)&&boss.party.size()==2,"disconnect while two remain");
                    group[1]=new Tester(w,old.getUUID());group[1].setPos(o.add(0,0,3));
                    check(!boss.member(group[1]),"reconnect no inherited threat");
                    join(boss,group[1]);
                    check(boss.member(group[1])&&!boss.member(old),"rejoined identity");
                }
                for(int i=0;i<3;i++){
                    var p=group[i];if(p.isRemoved())continue;
                    p.setHealth(100);p.invulnerableTime=0;
                    p.setPos(o.add(i-1,0,tick%500<420?2.5:14));
                }
                if(tick>=480&&tick%20==0&&boss.getHealth()>boss.getMaxHealth()*.37){boss.invulnerableTime=0;boss.hurt(boss.damageSources().playerAttack(group[0]),38);}
                var c=boss.cast();Art art=of(c);
                if(seq!=c.getInt("seq")){
                    seq=c.getInt("seq");
                    if(art.slot>=0)mask|=1<<art.slot;
                    if(art==OVERLOAD)changes++;
                    if(art==STAR)stars++;
                    System.out.println("[FLOW] "+tick+" "+art+" party="+boss.party.size());
                }
                if(tick%1000==0)System.out.println("[POS] "+tick+" "+boss.position().subtract(o)+" nav="+boss.getNavigation().isDone()+" hp="+boss.getHealth());
                if(tick%600==0)System.out.println("[SOAK] ticks="+tick+" mask="+mask+" rate="+tick*1.e9/(System.nanoTime()-start));
                if(tick<60000){h.runAfterDelay(1,this::run);return;}
                check(changes==1&&stars>0&&mask==127,"natural seven skills + single phase");
                for(var p:group)p.discard();
                h.runAfterDelay(604,()->{
                    check(boss.party.isEmpty()&&boss.rift().isEmpty()&&of(boss.cast())==REST,"all gone cleanup");
                    boss.discard();h.succeed();
                });
            }
        }
        h.runAfterDelay(1,new Loop());
    }

    static void lifecycle(ServerLevel w,Vec3 o){
        var boss=Malga.DUKE.get().create(w);boss.setPos(o);
        var p=new Tester(w);var q=new Tester(w);
        p.setPos(o.add(0,0,6));q.setPos(o.add(1,0,5));
        join(boss,p);join(boss,q);boss.begin(CHAIN,p);
        var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.post(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(p,w.dimension(),net.minecraft.world.level.Level.NETHER));
        check(!boss.member(p)&&boss.choose()==q&&!boss.canChangeDimensions(),"dimension departure before next tick");
        join(boss,p);boss.advance(16);
        check(p.getHealth()==100&&q.getHealth()<100,"return cannot inherit chain");
        bus.post(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(q));
        check(!boss.member(q)&&boss.choose()==p,"logout during chain");
        boss.tick();check(boss.party.size()==1,"one competitor remains");
        boss.begin(QUAKE,p);boss.advance(16);
        Encounter.death(new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic()));
        for(int wait=0;wait<600;wait++)boss.tick();
        check(boss.party.isEmpty()&&boss.rift().isEmpty()&&of(boss.cast())==REST,"last challenger death clears fissure");
        join(boss,p);check(of(boss.cast())==ALERT,"fresh fight after player death event");
        boss.discard();
        var a=Arena.virtual(o,8);
        var fixed=new Arena(o,a.pillars(),a.angle(),true);
        for(Vec3 v:a.pillars()){
            var base=BlockPos.containing(v);
            for(int y=0;y<2;y++)w.setBlockAndUpdate(base.above(y),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        }
        check(Encounter.coverMask(w,fixed)==255,"eight physical cover rays");
        w.setBlockAndUpdate(BlockPos.containing(a.pillars()[2]).above(),Blocks.AIR.defaultBlockState());
        check(Encounter.coverMask(w,fixed)==251&&Encounter.coverMask(w,a)==0,"broken third and virtual anchors");
        for(Vec3 v:a.pillars())for(int y=0;y<2;y++)w.setBlockAndUpdate(BlockPos.containing(v).above(y),Blocks.AIR.defaultBlockState());
    }

    static void court(ServerLevel w,Vec3 o){
        var a=Arena.resolve("minecraft:overworld;13824.5,-7,-2847.5;13869.5,-7,-2847.5;13865.5,-7,-2816.5;13824.5,-7,-2802.5;13783.5,-7,-2816.5;13779.5,-7,-2847.5;13783.5,-7,-2878.5;13824.5,-7,-2892.5;13865.5,-7,-2878.5;court","minecraft:overworld",new Vec3(13824.5,-7,-2847.5),59);
        check(a.court()&&a.inside(a.center())&&!a.inside(a.center().add(0,0,52))&&!a.inside(a.center().add(0,70,0)),"court excludes bridge and surface");
        for(int i=1;i<8;i+=2)check(a.inside(Arena.ledge(a.center(),a.pillars()[i])),"ledge inside "+i);
        var t=new net.minecraft.nbt.CompoundTag();a.write(t,59);
        put(t,"center",o);t.putDouble("width",1.6);
        for(int i=0;i<8;i++)put(t,"pillar"+i,o.add(30,0,30));
        var p=BlockPos.containing(o.add(0,0,8));
        w.setBlockAndUpdate(p,Blocks.DEEPSLATE_TILES.defaultBlockState());
        w.setBlockAndUpdate(p.above(),Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        put(t,"pillar0",o.add(0,0,8));
        check(!Inferno.sheltered(w,t,o.add(0,0,12)),"court projection never shelters");
        put(t,"pillar1",o.add(0,0,8));
        var old=Tuning.STONE.get();
        try{
            Tuning.STONE.set(old+",minecraft:polished_blackstone_bricks");
            check(Inferno.sheltered(w,t,o.add(0,0,12))&&!Inferno.sheltered(w,t,o.add(0,0,5)),"court real material rear only");
        }finally{
            Tuning.STONE.set(old);
            w.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
            w.setBlockAndUpdate(p.above(),Blocks.AIR.defaultBlockState());
        }
    }
}
