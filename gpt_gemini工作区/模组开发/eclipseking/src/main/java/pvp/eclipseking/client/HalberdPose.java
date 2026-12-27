package pvp.eclipseking.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;

/** Authored offsets (degrees): spine twist/pitch, weapon shoulder pitch/roll, wrist yaw, left guard. */
final class HalberdPose {
    static final float[][][] TRACKS={ {},
        {{0,0,0,0,0,0,0},{4,-29,6,-43,-36,-34,27},{6,31,-6,40,47,34,39},{12,0,0,0,0,0,0}},
        {{0,0,0,0,0,0,0},{5,19,-12,-38,25,18,17},{8,-17,12,83,-26,-17,28},{15,0,0,0,0,0,0}},
        {{0,0,0,0,0,0,0},{8,-13,15,107,-22,-14,74},{12,-14,19,125,-17,-18,85},{14,14,-24,-32,22,12,-25},{18,12,-21,-29,16,6,-18},{24,0,0,0,0,0,0}},
        {{0,0,0,0,0,0,0},{3,12,-5,44,-9,38,70},{60,12,-5,44,-9,38,70}},
        {{0,12,-5,44,-9,38,70},{4,17,-10,18,-18,44,52},{6,-19,2,69,28,-15,91},{13,0,0,0,0,0,0}}
    };
    static float sample(int move,float frame,int channel){
        if(move<=0||move>=TRACKS.length)return 0;
        var a=TRACKS[move];for(int i=1;i<a.length;i++)if(frame<=a[i][0]){
            float t=Mth.clamp((frame-a[i-1][0])/(a[i][0]-a[i-1][0]),0,1);t=t*t*(3-2*t);
            return Mth.lerp(t,a[i-1][channel],a[i][channel])*Mth.DEG_TO_RAD;
        }return a[a.length-1][channel]*Mth.DEG_TO_RAD;
    }
    static void bone(PoseStack s,String name,int m,float t){
        if(m<=0)return;
        switch(name){
            case "body"->{KingPose.y(s,sample(m,t,1));KingPose.x(s,sample(m,t,2));}
            case "arm_r"->{KingPose.x(s,sample(m,t,3));KingPose.z(s,sample(m,t,4));}
            case "red_grip"->KingPose.y(s,sample(m,t,5));
            case "arm_l"->KingPose.x(s,sample(m,t,6));
            case "cape"->KingPose.x(s,sample(m,t,2)*-.4f);
            case "head"->KingPose.y(s,sample(m,t,1)*-.55f);
        }
    }
    static void first(PoseStack s,int m,float t){
        if(m==0)return;
        s.translate(sample(m,t,1)*.095,sample(m,t,3)*.055,-.035);
        KingPose.y(s,sample(m,t,5)*.24f);KingPose.z(s,sample(m,t,4)*.40f);KingPose.x(s,-sample(m,t,3)*.20f);
    }
}