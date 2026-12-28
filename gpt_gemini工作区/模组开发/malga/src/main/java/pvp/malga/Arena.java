package pvp.malga;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import java.util.Random;
import static pvp.malga.Art.*;

record Arena(Vec3 center,Vec3[] pillars,double angle,boolean physical,boolean court) {
    Arena(Vec3 o,Vec3[] p,double a,boolean real){this(o,p,a,real,false);}
    boolean solid(int i){return physical&&(!court||(i&1)==1);}
    boolean inside(Vec3 p){
        if(!court)return true;
        if(Math.abs(p.y-center.y)>5)return false;
        if(flat(p.subtract(center)).length()<=51)return true;
        for(int i=1;i<8;i+=2){
            Vec3 d=p.subtract(pillars[i]);
            if(Math.abs(d.x)<=5.49&&Math.abs(d.z)<=5.49)return true;
        }
        return false;
    }
    static Vec3 ledge(Vec3 c,Vec3 post){
        return post.add(5*Math.signum(post.x-c.x),0,5*Math.signum(post.z-c.z));
    }
    static final double STEP=Math.PI/4;
    static final int[] IMPACT={32,56,80,104};
    static Vec3 ray(double angle){return new Vec3(Math.cos(angle),0,Math.sin(angle));}
    static Arena virtual(Vec3 o,double r){
        Vec3[] p=new Vec3[8];
        for(int i=0;i<8;i++)p[i]=o.add(ray(i*STEP).scale(r));
        return new Arena(o,p,0,false);
    }
    private static Vec3 parse(String part){
        String[] fields=part.trim().split(",");
        if(fields.length!=3)throw new IllegalArgumentException("expected x,y,z");
        Vec3 v=new Vec3(Double.parseDouble(fields[0]),Double.parseDouble(fields[1]),Double.parseDouble(fields[2]));
        if(!(Math.abs(v.x)<3e7&&Math.abs(v.z)<3e7&&Math.abs(v.y)<4096))throw new IllegalArgumentException("invalid coordinates");
        return v;
    }
    static Arena resolve(String layout,String dimension,Vec3 spawn,double r){
        if(layout.isBlank())return virtual(spawn,r);
        String[] fields=layout.split(";",-1);
        if(!fields[0].equals(dimension))return virtual(spawn,r);
        boolean hybrid=fields.length==11&&fields[10].equals("court");
        if(!hybrid&&fields.length!=10)throw new IllegalArgumentException("expected dimension, center and eight pillars");
        Vec3 o=parse(fields[1]);
        if(o.distanceTo(spawn)>r)return virtual(spawn,r);
        Vec3[] p=new Vec3[8];
        double angle=0;
        for(int i=0;i<8;i++){
            Vec3 anchor=p[i]=parse(fields[i+2]),d=flat(anchor.subtract(o));
            if(i==0)angle=Math.atan2(d.z,d.x);
            if(d.length()<r*.65||d.length()>r*1.2||d.normalize().dot(ray(angle+i*STEP))<.98||Math.abs(o.y-anchor.y)>12)
                throw new IllegalArgumentException("invalid pillar "+i);
        }
        return new Arena(o,p,angle,true,hybrid);
    }
    static int[] safe(int seed){
        Random rng=new Random(seed*0x9e3779b97f4a7c15L);
        int keep=rng.nextInt(8),side=rng.nextBoolean()?1:-1;
        int[] masks=new int[4];
        for(int i=0;i<4;i++){
            masks[i]=(1<<keep)|(1<<((keep+side)&7));side=-side;
        }
        return masks;
    }
    void write(CompoundTag t,double radius){
        t.putBoolean("court",court);t.putBoolean("physical",physical);put(t,"center",center);t.putDouble("r",radius);t.putDouble("axis",angle);
        for(int i=0;i<8;i++)put(t,"pillar"+i,pillars[i]);
        t.putIntArray("safe",safe(t.getInt("seed")));
    }
    static int sectorOf(CompoundTag t,Vec3 p){
        Vec3 d=p.subtract(vec(t,"center"));
        return (int)Math.floor((Math.atan2(d.z,d.x)-t.getDouble("axis"))/STEP+.5)&7;
    }
    static boolean danger(CompoundTag t,int wave,Vec3 p){
        return flat(p.subtract(vec(t,"center"))).length()<=t.getDouble("r")
            &&(t.getIntArray("safe")[wave]&(1<<sectorOf(t,p)))==0;
    }
}
