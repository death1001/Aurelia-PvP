package starbroom;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public final class FlightTest {
    private static int count;
    private static void check(boolean condition){
        if(!condition)throw new AssertionError("Failed check "+(count+1));
        count++;
    }
    public static void main(String[] args){
        Vec3 v=Vec3.ZERO;
        for(int i=1;i<=5;i++){
            v=Flight.step(v,0,0,1,0,0);
            check(Math.abs(v.z-i*.436)<1e-6);
        }
        for(int i=0;i<4;i++)v=Flight.step(v,0,0,0,0,0);
        check(v.equals(Vec3.ZERO));
        for(int f=-1;f<=1;f++)for(int s=-1;s<=1;s++)for(int l=-1;l<=1;l++){
            for(int pitch=-90;pitch<=90;pitch+=15){
                for(int i=0;i<12;i++){
                    v=Flight.step(v,37,pitch,f,s,l);
                    check(v.length()<=2.180001);
                }
                if(f==0&&s==0)check(Math.abs(v.y-l*1.6)<1e-6);
                if(f!=0&&s==0&&l==0)check(v.distanceTo(Vec3.directionFromRotation(pitch,37).scale(2.18*f))<.001);
                if(f==0&&s!=0&&l==0)check(Math.abs(v.y)<1e-6);
            }
            var message=new C2SBroomInputPacket(321,(byte)f,(byte)s,(byte)l);
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try{
                message.encode(buf);
                check(message.equals(C2SBroomInputPacket.decode(buf))&&!buf.isReadable());
            } finally {buf.release();}
        }
        System.out.println("Passed "+count+" flight and codec checks.");
    }
}