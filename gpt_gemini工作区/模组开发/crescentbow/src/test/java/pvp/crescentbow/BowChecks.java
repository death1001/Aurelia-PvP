package pvp.crescentbow;

import net.minecraft.world.phys.Vec3;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;

public class BowChecks {
    private static int count;
    static void check(boolean valid){
        if(!valid)throw new AssertionError("Check "+(count+1));
        count++;
    }
    public static void main(String[] args) throws Exception {
        pvp.crescentbow.client.MeshChecks.verify();
        Rhythm r = new Rhythm(10,14,22,28);
        check(r.phase(13,false)==2);
        check(r.phase(14,false)==3);
        check(r.phase(22,false)==3);
        check(r.phase(23,false)==4);
        check(r.phase(10,true)==3);
        check(r.phase(9,true)!=3);
        check(new Rhythm(19,20,24,30).phase(10,true)!=3);
        for(int i=1;i<81;i++){
            Rhythm bad = new Rhythm(40,50,60,i);
            check(bad.full()<=bad.start() && bad.start()<=bad.end() && bad.end()<=bad.max());
        }
        HoldInput h=new HoldInput();
        check(h.sample(true,true,0)==1);
        check(h.sample(true,true,3)==0);
        check(h.sample(true,true,4)==1);
        check(h.sample(true,false,5)==2);
        check(h.sample(true,false,6)==0);
        Vec3 v=new Vec3(7.8,0,0);
        Vec3 w=HomingMath.steerVelocity(v,new Vec3(1,.2,0),4.2,18);
        check(Math.abs(w.length()-7.8)<1e-6);
        check(Math.abs(Math.toDegrees(Math.atan2(w.y,w.x))-4.2)<1e-6);
        check(HomingMath.steerVelocity(v,new Vec3(0,1,0),4,18).equals(v));
        check(HomingMath.reflect(new Vec3(3,-4,1),new Vec3(0,2,0)).equals(new Vec3(3,4,1)));
        check(HomingMath.computeLeapVelocity(v,0,0,2,1).x==-2);
        FriendlyByteBuf b=new FriendlyByteBuf(Unpooled.buffer());
        var fx=new CrescentNet.Fx(6,120,new Vec3(14,55,18),Vec3.ZERO,5,12,-1);
        fx.encode(b);
        check(fx.equals(CrescentNet.Fx.decode(b)) && !b.isReadable());
        var hud=new CrescentNet.S2CHudPacket(15,28,10,14,22,true,3,0,30,0,50,1,180,2,200,3,360);
        hud.encode(b);
        check(hud.equals(CrescentNet.S2CHudPacket.decode(b)) && !b.isReadable());
        b.release();
        for(int i=0;i<=30;i++){
            double t=i/10.0;
            double draw=pvp.crescentbow.client.LunarMotion.pull(2,.2,.8,t,3);
            check(Math.abs(draw-(.2+.2*t))<1e-6);
            check(pvp.crescentbow.client.LunarMotion.bend(2,draw)>pvp.crescentbow.client.LunarMotion.bend(1,draw));
        }
        check(pvp.crescentbow.client.LunarMotion.pull(0,1,0,0,1)==1);
        check(pvp.crescentbow.client.LunarMotion.pull(0,1,0,1,1)<0);
        check(Math.abs(pvp.crescentbow.client.LunarMotion.pull(0,1,0,8,1))<.001);
        check(pvp.crescentbow.client.LunarMotion.kick(1,1)==1);
        System.out.println("Crescent checks passed: "+count);
    }
}
