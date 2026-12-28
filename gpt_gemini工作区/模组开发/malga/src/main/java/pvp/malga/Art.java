package pvp.malga;

import net.minecraft.nbt.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
enum Art {
    REST("idle",0,0,-1), ALERT("alert",20,0,-1), READY("engage",18,0,-1),
    A1("sweep_1",16,6,0), A2("sweep_2",18,7,0), A3("sweep_3",24,10,0),
    CHAIN("chain_capture",32,16,1), QUAKE("abyss_hammer",40,16,2),
    RUSH("execution",48,28,3), BLAST("furnace_burst",34,12,4), DEATH("death",60,0,-1),
    PILLARS("eight_pillars",144,32,5), OVERLOAD("phase2_transition",40,24,-1),
    STAR("inferno_star",110,72,6);
    final String clip;
    final int duration,hit,slot;
    Art(String clip,int duration,int hit,int slot){this.clip=clip;this.duration=duration;this.hit=hit;this.slot=slot;}
    static final Art[] ALL=values(),CHOICES={A1,CHAIN,QUAKE,RUSH,BLAST,PILLARS,STAR};
    static Art of(CompoundTag tag){return ALL[Mth.clamp(tag.getInt("skill"),0,ALL.length-1)];}
    static void put(CompoundTag tag,String k,Vec3 p){
        tag.putDouble(k+"x",p.x);tag.putDouble(k+"y",p.y);tag.putDouble(k+"z",p.z);
    }
    static Vec3 vec(CompoundTag t,String k){return new Vec3(t.getDouble(k+"x"),t.getDouble(k+"y"),t.getDouble(k+"z"));}
    static Vec3 flat(Vec3 v){return new Vec3(v.x,0,v.z);}
    static double along(Vec3 p,Vec3 a,Vec3 b){Vec3 v=b.subtract(a);return Mth.clamp(p.subtract(a).dot(v)/Math.max(1e-6,v.lengthSqr()),0,1);}
    static boolean strip(Vec3 p,Vec3 a,Vec3 b,double half){
        Vec3 d=flat(b.subtract(a)),v=flat(p.subtract(a));
        double u=v.dot(d);
        return d.lengthSqr()>1e-5&&u>=0&&u<=d.lengthSqr()&&Math.abs(d.x*v.z-d.z*v.x)<=half*d.length();
    }
    static boolean sector(Vec3 p,Vec3 from,Vec3 dir,double range,double angle){
        Vec3 d=flat(p.subtract(from));
        return d.lengthSqr()<=range*range && d.dot(dir)>=d.length()*Math.cos(Math.toRadians(angle));
    }
}
