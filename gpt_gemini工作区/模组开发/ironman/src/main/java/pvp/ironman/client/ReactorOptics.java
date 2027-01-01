package pvp.ironman.client;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static pvp.ironman.client.IronManDraw.*;

/** Purely visual armour optics. Geometry is batched with the existing world pass. */
final class ReactorOptics {
    static final int ICE=0x86F9FE, INK=0x19466F, AMBER=0xF5AC39, SCARLET=0xDF412E;
    private ReactorOptics() {}

    // Ring sectors with a visible metal-coloured leading edge; never a billboard filling the center.
    static void band(IronManDraw d, Vec3 origin, Vec3 axis, double radius,
                     double width,double twist,int n,double fill,int color,double alpha) {
        if (radius<.025 || width<=0 || alpha<.015 || !d.near(origin)) return;
        Vec3 norm=axis.lengthSqr()<1e-8?UP:axis.normalize();
        Vec3 u=norm.cross(abs(norm.y)>.92?new Vec3(1,0,0):UP).normalize(), v=norm.cross(u);
        double inner=max(.005,radius-width);
        int seg=d.detail(origin)?3:2;
        for(int i=0;i<n;i++){
            double a=twist+TAU*i/n;
            Vec3 last=u.scale(cos(a)).add(v.scale(sin(a)));
            for(int j=1;j<=seg;j++){
                double phi=a+TAU*fill*j/(n*seg);
                Vec3 next=u.scale(cos(phi)).add(v.scale(sin(phi)));
                d.panel(origin.add(last.scale(inner)),origin.add(last.scale(radius)),
                        origin.add(next.scale(radius)),origin.add(next.scale(inner)),
                        color,alpha*(j==seg?.7:1));last=next;
            }
        }
    }
    static void pulseBolt(IronManDraw d,Vec3 head,Vec3 dir,double time) {
        if(dir.lengthSqr()<1e-7 || !d.detail(head) || head.distanceToSqr(d.eye)<5)return;
        Vec3 axis=dir.normalize();
        // Two separated pulse collars stay on the moving bolt, not a fake hitscan beam.
        for(int k=0;k<2;k++){
            Vec3 o=head.subtract(axis.scale(.16+.48*k));
            band(d,o,axis,.17+.06*k,.043,time*.23+k,3,.63,k==0?WHITE:ICE,(1-.28*k)*.85);
        }
    }
    static void iris(IronManDraw d,Vec3 muzzle,Vec3 dir,double t,double s) {
        double fade=1-t;
        for(int i=0;i<2;i++)
            band(d,muzzle.add(dir.scale((.18+.42*i)*t)),dir,
                    (.19+.36*t+.12*i)*s,(.063-.02*i)*s,t*(i==0?2.1:-1.6),5,.57,
                    i==0?ARC_CYAN:GOLD,fade*(i==0?.94:.67));
    }
    static void impact(IronManDraw d,Vec3 pos,double t,long seed,boolean heavy) {
        double dist=pos.distanceToSqr(d.eye);
        double visibility=d.firstPerson?min(1,max(0,(dist-.81)/6.25)):1;
        if(visibility<.015)return;
        double inv=1-t,ease=1-pow(inv,2.5);
        double r=(heavy?1.95:1.04)*ease+.09;
        Vec3 face=d.eye.subtract(pos).normalize();
        if(face.lengthSqr()<1e-6)return;
        int warm=heavy?AMBER:ICE, dark=heavy?SCARLET:ARC_DEEP;
        // Contact flare lasts two ticks; the center then empties, revealing the target.
        double flash=max(0,1-t*(heavy?6:4))*visibility;
        d.billboard(T_FLARE,pos,.64*flash+.09,seed*.18,heavy?FIRE_CORE:WHITE,flash*.93);
        d.billboard(T_GLOW,pos,.32+ease*.23,0,dark,inv*inv*.37*visibility);
        band(d,pos,face,r,(heavy?.19:.1)*inv+.02,seed*.21+t*.65,heavy?6:4,.68,warm,.94*inv*visibility);
        band(d,pos,face,r*.81,.035+t*.012,seed*.21-t*1.1,heavy?3:4,.5,dark,.82*inv*visibility);
        if(!d.detail(pos))return;
        // Four short arcs of shrapnel. Ends narrow; time/rotation derive from event tick, no RNG.
        int count=heavy?7:4;
        for(int i=0;i<count;i++){
            double a=TAU*i/count+seed*.53;
            Vec3 radial=new Vec3(cos(a),.12+((i*7)%5)*.13,sin(a)).normalize();
            Vec3 h=pos.add(radial.scale(r*(1.10+.13*(i%3)))).add(0,-.38*t*t,0);
            Vec3 tail=h.subtract(radial.scale((.11+.28*inv)*(heavy?1.5:1)));
            d.ribbonSegment(tail,h,.006,.025*inv+.004, i%3==0?WHITE:warm,0,.91*inv*visibility);
        }
    }
    static void sweepDial(IronManDraw d,Vec3 center,double reach,double age,double env) {
        if(!d.near(center)||reach<.3)return;
        // Outer datum never goes beyond the server radius. Crawling amber sectors charge
        // through the 10-tick cycle; the contracting white rim marks its discharge.
        double phase=(age%10)/10, discharge=age<9?0:max(0,1-phase*3);
        Vec3 foot=center.add(0,.10,0);
        band(d,foot,UP,reach,.12,PI/16,12,.76,SCARLET,.82*env);
        band(d,foot.add(0,.025,0),UP,reach-.17,.09,PI/16,12,.10+.62*phase,AMBER,.84*env);
        if(discharge>0)
            band(d,foot.add(0,.04,0),UP,reach*(.92+.08*discharge),.12,PI/16,6,.82,WHITE,.78*discharge*env);
    }

    record WakeSample(Vec3 center,Vec3 side){}
    static void sample(ArrayDeque<WakeSample> wake,Vec3 center,float yaw) {
        if(!wake.isEmpty() && wake.getLast().center().distanceToSqr(center)>9)wake.clear();
        double a=toRadians(yaw);
        wake.addLast(new WakeSample(center,new Vec3(cos(a)*.18,0,sin(a)*.18)));
        while(wake.size()>8)wake.removeFirst();
    }
    static void wake(IronManDraw d,ArrayDeque<WakeSample> wake,Vec3 end,Vec3 side, int hand) {
        if(wake.size()<2 || !d.detail(end) || d.local)return;
        List<Vec3> pts=new ArrayList<>(9);
        for(WakeSample p:wake) {
            Vec3 spot=p.center().add(p.side().scale(hand)).add(0,-.24,0);
            if(d.firstPerson && d.eye.distanceToSqr(spot)<3){pts.clear();continue;}
            pts.add(spot);
        }
        Vec3 tip=end.add(side.scale(hand)).add(0,-.24,0);
        if(d.firstPerson && d.eye.distanceToSqr(tip)<3)return;
        pts.add(tip);
        if(pts.size()<2||pts.get(0).distanceToSqr(tip)<.15)return;
        d.ribbonTrail(pts,.068,ICE,ARC_DEEP,.86);
    }
}
