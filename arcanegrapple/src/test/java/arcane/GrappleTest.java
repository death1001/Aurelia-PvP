package arcane;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.*;
import static arcane.Mechanics.*;

public final class GrappleTest {
    private static int count;
    private static void check(boolean result){
        if(!result)throw new AssertionError("check "+(count+1));
        count++;
    }
    public static void main(String[] args){
        double travelled=0;
        int ticks=0;
        while(travelled<RANGE&&ticks<20){
            double step=step(travelled);
            check(step<=10&&step>0);
            travelled+=step;
            ticks++;
        }
        check(ticks==13&&travelled==128&&step(128)==0);
        for(int y=-90;y<=90;y+=10){
            Vec3 axis=Vec3.directionFromRotation(y,37).normalize();
            Vec3 v=Vec3.ZERO,pos=Vec3.ZERO,end=axis.scale(128);
            for(int n=0;n<100&&end.distanceTo(pos)>=RELEASE;n++){
                v=pull(v,end.subtract(pos));
                check(v.length()<=2.500001);
                pos=pos.add(v);
            }
            check(end.distanceTo(pos)<2.3);
        }
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            for(var state:S2CCablePacket.State.values()){
                var frame=new S2CCablePacket(10,255,state,new Vec3(1.25,89,-32),new Vec3(0,0,-1),true);
                frame.encode(buf);
                check(frame.equals(S2CCablePacket.decode(buf))&&!buf.isReadable());
            }
            var msg=new C2SGrapplePullPacket(2026);
            msg.encode(buf);
            check(msg.equals(C2SGrapplePullPacket.decode(buf))&&!buf.isReadable());
        }finally{buf.release();}
        System.out.println("Passed "+count+" range, pull and packet checks.");
    }
}