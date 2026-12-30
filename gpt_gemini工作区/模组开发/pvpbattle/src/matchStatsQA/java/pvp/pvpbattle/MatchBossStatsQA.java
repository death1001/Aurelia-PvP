package pvp.pvpbattle;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Isolated central flat QA world; no production listener. */
public final class MatchBossStatsQA {
    private static int checks;
    private static final String DUKE="malga:ashen_grand_duke",KNIGHT="white_night:vesper_cantor",TITAN="zulan_titan:zulan_titan";
    private static void check(boolean b,String label){if(!b)throw new AssertionError("boss stats: "+label);System.out.println("[STATS_BOSS_PASS] "+(++checks)+" "+label);}
    private static Field field(Class<?> c,String n)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    private static void invoke(Object obj,String name)throws Exception{var m=obj.getClass().getDeclaredMethod(name);m.setAccessible(true);m.invoke(obj);}
    @SuppressWarnings("unchecked") private static Map<UUID,String> attempts()throws Exception{return (Map<UUID,String>)field(MatchStats.class,"bossInstances").get(null);}
    private static Mob boss(ServerPlayer p,String id,double x,double y,double z,List<Mob> list){
        // Only the official arena chunk is explicitly loaded in the tiny integration save; no instance clone.
        ServerLevel w=p.serverLevel();w.getChunkAt(BlockPos.containing(x,y,z));
        var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));check(type!=null,"formal registry "+id);
        Mob m=(Mob)Objects.requireNonNull(type.create(w));m.moveTo(x,y,z,0,0);m.setNoAi(true);list.add(m);check(w.addFreshEntity(m),"official arena entity "+id);
        check(BossAnnounce.identify(m)!=null,"official boss eligibility "+id);
        p.moveTo(x+3,y,z,180,0);check(BattleManager.statsActor(p),"real participant at "+id);return m;
    }
    private static void strike(ServerPlayer p,Mob m,float points){m.invulnerableTime=0;m.hurt(p.damageSources().playerAttack(p),points);}
    private static void begin(ServerPlayer p,Mob m,String id)throws Exception{float hp=m.getHealth();strike(p,m,12);
        check(m.getHealth()<hp&&id.equals(attempts().get(m.getUUID())),"actual first settled HP opens "+id);}
    private static void reset(Mob m,String method)throws Exception{invoke(m,method);check(!attempts().containsKey(m.getUUID()),"native "+method+" abandons current attempt");}
    @SuppressWarnings("unchecked")
    public static void run(ServerPlayer p)throws Exception{
        if(System.getProperty("taotie.vfx.capture","").isBlank()||!FMLPaths.GAMEDIR.get().toString().contains(".work")||!p.server.isSameThread())throw new IllegalStateException("disposable QA only");
        var s=p.server;var w=s.overworld();if(p.serverLevel()!=w)throw new IllegalStateException("QA overworld");
        var mode=field(BattleManager.class,"mode");int oldMode=mode.getInt(null);
        var roster=(Map<UUID,String>)field(BattleManager.class,"SCROLL_ROSTER").get(null);var before=new HashMap<>(roster);
        Vec3 oldPos=p.position();float oldY=p.getYRot(),oldX=p.getXRot(),oldHp=p.getHealth(),oldGold=p.getAbsorptionAmount();GameType oldGame=p.gameMode.getGameModeForPlayer();
        boolean hadTag=p.getTags().contains("al_t1");var list=new ArrayList<Mob>();
        check(field(MatchStats.class,"session").get(null)==null,"independent disposable boss session");
        try{
            p.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");roster.clear();roster.put(p.getUUID(),"t1");
            mode.setInt(null,BattleManager.MODE_GRACE);MatchStats.start(s,List.of(p.getUUID()));
            Mob d=boss(p,DUKE,13824.5,-7,-2847.5,list);
            invoke(d,"reset");check(attempts().isEmpty(),"reset before any real hit opens no attempt");
            begin(p,d,DUKE);reset(d,"reset");
            check(d.getHealth()==d.getMaxHealth(),"actual Malga native reset restored full HP");
            begin(p,d,DUKE);strike(p,d,20000);check(d.isDeadOrDying(),"real damage killed Malga");MatchStats.boundary(s);
            check(!attempts().containsKey(d.getUUID()),"confirmed lethal event closed Malga attempt");
            // White Night/Titan both use their actual native damage and reset methods. No AI ticks needed.
            Mob n=boss(p,KNIGHT,14861.5,177,-3147.5,list);
            begin(p,n,KNIGHT);reset(n,"resetToDormant");check(n.getHealth()==n.getMaxHealth(),"white knight returns full HP");
            begin(p,n,KNIGHT);strike(p,n,20000);check(n.isDeadOrDying(),"real damage killed white knight");MatchStats.boundary(s);
            Mob z=boss(p,TITAN,14334.5,68,-1515.5,list);
            begin(p,z,TITAN);reset(z,"exitCombatToHome"); // natural reset is not a full immediate heal
            begin(p,z,TITAN);reset(z,"resetToDormant");check(z.getHealth()==z.getMaxHealth(),"Titan explicit reset full HP");
            begin(p,z,TITAN);z.discard();check(!attempts().containsKey(z.getUUID()),"Titan live removal closes as abandoned");
            // A boss still alive at match finish is unfinished (not killed or abandoned).
            Mob z2=boss(p,TITAN,14334.5,68,-1515.5,list);begin(p,z2,TITAN);
            var session=(MatchMetrics.Session)field(MatchStats.class,"session").get(null);
            var snapshot=session.finish(System.currentTimeMillis(),MatchMetrics.Outcome.ABORTED,Set.of());
            Map<String,MatchMetrics.Boss> rows=new HashMap<>();for(var row:snapshot.bosses())rows.put(row.id(),row);
            check(rows.get(DUKE).engagements()==2&&rows.get(DUKE).killed()==1&&rows.get(DUKE).abandoned()==1&&rows.get(DUKE).unfinished()==0,"Malga first hit/reset/re-engage/kill counts");
            check(rows.get(KNIGHT).engagements()==2&&rows.get(KNIGHT).killed()==1&&rows.get(KNIGHT).abandoned()==1,"White Night native counters");
            check(rows.get(TITAN).engagements()==4&&rows.get(TITAN).killed()==0&&rows.get(TITAN).abandoned()==3&&rows.get(TITAN).unfinished()==1,"Titan leave/home reset/full reset/match end remain distinct");
            check(rows.get(DUKE).completedTicks()==0&&rows.get(KNIGHT).completedTicks()==0,"same-game-tick kills have correct zero elapsed ticks");
        }finally{
            var clear=MatchStats.class.getDeclaredMethod("clear");clear.setAccessible(true);clear.invoke(null); // discard only the dedicated QA session; no extra JSON
            for(Mob m:list)if(!m.isRemoved())m.discard();
            BossAnnounce.reset();roster.clear();roster.putAll(before);mode.setInt(null,oldMode);
            if(!hadTag)p.removeTag("al_t1");p.setGameMode(oldGame);
            p.moveTo(oldPos.x,oldPos.y,oldPos.z,oldY,oldX);p.setHealth(oldHp);p.setAbsorptionAmount(oldGold);p.invulnerableTime=0;
        }
        System.out.println("[STATS_BOSS_COMPLETE] "+checks);
    }
}