package pvp.eclipseking;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** One persisted state per transformation. Timers are measured in active server ticks. */
final class Regalia {
    final CompoundTag d;
    final ServerPlayer owner;
    Regalia(CompoundTag d) { this(d,null); } // detached phase simulation only
    private Regalia(CompoundTag d,ServerPlayer owner){this.d=d;this.owner=owner;}
    static Regalia of(ServerPlayer p) {
        return new Regalia(p.getPersistentData().getCompound(Transformation.KEY).getCompound("combat"),p);
    }
    void init(int n) {
        d.putInt("max", switch (n) {
            case 1 -> 100;
            case 2 -> 175;
            case 3 -> 250;
            default -> 300+100*n;
        });
        if(owner==null)d.putFloat("hp",max());
        removeLegacyPosture();
        d.putInt("sun",8);d.putInt("form",1);
    }
    int max(){return d.getInt("max");}
    float hp(){return owner==null?d.getFloat("hp"):max()>0?owner.getHealth():0;}
    int limit(){return 0;} // retained wire compatibility only
    int guard(){return 0;}
    int sun(){return d.getInt("sun");}
    int time(){return d.getInt("tick");}
    int phase(){return Math.max(1,d.getInt("form"));}
    int target(){return Math.max(phase(),d.getInt("formGoal"));}
    // The external transition must not gate inputs on the first duel frame, before either tick callback.
    boolean shifting(){return d.contains("shiftStart") && (owner==null || !CrownVitality.duel(owner));}
    int shiftAge(){return shifting()?time()-d.getInt("shiftStart"):-1;}
    boolean apex(){return phase()>=2;}
    void observe(){
        if(hp()<=0 || max()<=0 || owner!=null&&CrownVitality.duel(owner))return;
        int f=hp()<=Math.nextUp((float)(max()*.30))?3:hp()<=Math.nextUp((float)(max()*.65))?2:1;
        if(f>target())d.putInt("formGoal",f);
    }
    // Returns 2/3 only on the authoritative roar frame. Late tracking never replays announcements.
    int shift(boolean busy){
        if(owner!=null && CrownVitality.duel(owner)){
            // Keep the external goal/current phase; an uncommitted roar restarts normally on exit.
            d.remove("shiftStart");return 0;
        }
        observe();if(hp()<=0){d.remove("shiftStart");return 0;}
        if(!shifting() && !busy && !down() && !active("action") && target()>phase())d.putInt("shiftStart",time());
        if(!shifting())return 0;
        if(shiftAge()==10 && target()>phase()){d.putInt("form",target());return phase();}
        if(shiftAge()>=30)d.remove("shiftStart");
        return 0;
    }
    void settle(){observe();d.putInt("form",target());d.remove("shiftStart");}
    int cd(int ticks){return phase()==3?ticks*4/5:ticks;}
    boolean active(String key){return time()<d.getInt(key);}
    boolean open(){return active("open");}
    boolean down(){return false;} // no independent posture/forced kneeling
    void removeLegacyPosture(){for(String k:new String[]{"guard","limit","down","protected"})d.remove(k);}
    void until(String key,int duration){d.putInt(key,Math.max(d.getInt(key),time()+duration));}
    void expose(int ticks){until("open",ticks);}
    void gain(int amount) {
        if(!open() && !down() && sun()>0 && amount>0) d.putInt("sun",Math.min(8,sun()+amount));
    }
    boolean canDefend(){return !shifting() && !down() && !open() && !active("action") && !active("cdRIPOSTE");}
    void perfectGuard(){if(canDefend()) gain(1);}
    void strike() {
        if(open() || down() || sun()==0) return;
        int n=(d.getInt("hits")+1)%3;
        d.putInt("hits",n);
        if(n==0) gain(1);
    }
    enum Skill {
        RIPOSTE(2,120,13), Q(1,180,24), E(2,240,32), R(2,320,80),
        F(3,440,76), V(4,1200,40), G(8,1500,140);
        final int cost,cd,length;
        Skill(int c,int t,int l){cost=c;cd=t;length=l;}
    }
    boolean begin(Skill skill) {
        if(shifting() || open() || down() || active("action") || active("commitEnd") || active("cd"+skill) || sun()<skill.cost) return false;
        if(skill==Skill.G && (phase()==1 || active("domain"))) return false;
        d.putInt("sun",sun()-skill.cost);
        until("cd"+skill,cd(skill.cd));
        d.putInt("span"+skill,cd(skill.cd)); // capture duration at cast, not current form
        int kind=switch(skill){case Q->6;case E->7;case R->8;case F->9;case V->10;case G->11;default->0;};
        until("action",kind==0?skill.length:RoyalRecovery.ticks(kind,-1));
        d.putInt("commitEnd",time()+skill.length);
        d.putString("move",skill.name());
        return true;
    }
    void interrupt() {
        if(!active("action")&&!active("commitEnd")) return;
        d.remove("action");d.remove("commitEnd");
        d.remove("move");
        if(sun()==0) expose(80);
    }
    void tick() {
        boolean wasOpen=open(),busy=active("commitEnd")||active("action");
        d.putInt("tick",time()+1);
        String move=d.getString("move");
        if(busy) {
            int left=d.getInt(d.contains("commitEnd")?"commitEnd":"action")-time();
            if(move.equals("G") && left==40) {expose(100);until("weak",100);}
            if(move.equals("F") && left==62) expose(50);
            if(left==0) {
                if(sun()==0 && !move.equals("G")) expose(80);
                d.remove("move");d.remove("commitEnd");
            }
        }
        if(wasOpen && !open()) d.putInt("sun",Math.max(1,sun()));
        if(!wasOpen && !open() && !down() && sun()>0 && sun()<8) {
            int elapsed=d.getInt("regen")+1;
            if(elapsed>=(phase()==1?80:phase()==2?60:50)) { gain(1); elapsed=0; }
            d.putInt("regen",elapsed);
        }
        if(sun()==8) d.remove("regen");
    }
    // Record accepted damage only for the existing distinct-enemy pressure mechanic.
    void hit(UUID source,boolean heavy,boolean core,boolean behind) {
        if(source==null) return;
        CompoundTag recent=d.getCompound("recent");
        String key=source.toString();
        recent.putInt(key,time());
        recent.getAllKeys().removeIf(k->time()-recent.getInt(k)>=40);
        d.put("recent",recent);
        if(phase()<3 && !active("pressureCD") && recent.size()>=3) {
            until("pressure",20); until("pressureCD",120);
        }
        // Multi-enemy pressure retained; no posture damage, break or interruption.
    }
    float factor(boolean core) {
        float reduction=phase()!=3 && active("pressure")?.8f:(float)(1-EclipseKing.BASE_DAMAGE_REDUCTION);
        return reduction*(open()?(core?1.75f:1.3f):core && phase()==3?1.25f:1);
    }
    int control(String type,int ticks) {
        String key="cc:"+type;
        if(active(key+"immune")) return 0;
        int n=active(key)?d.getInt(key+"n")+1:1;
        if(n>=3) {until(key+"immune",20);d.remove(key);return 0;}
        until(key,60);
        d.putInt(key+"n",n);
        return Math.max(1,Math.round((ticks<0?200:ticks)*(n==1?.30f:.15f)));
    }
}
