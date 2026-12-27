package pvp.eclipseking.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;

/** Pose channels: torso lean, arm reach, left hand, leg pitch, grip pitch. */
final class RoyalPose {
    static final float[][][] frames={
        {{0,0,0,0,0,0},{8,-12,35,20,-56,-10},{9,22,-25,4,7,25},{13,15,-16,5,0,15},{24,0,0,0,0,0}},
        {{0,0,0,0,0,0},{10,-18,68,35,13,-70},{22,-22,70,52,20,-65},{23,22,-24,-14,0,35},{32,0,0,0,0,0}},
        {{0,0,0,0,0,0},{20,-9,16,122,0,-6},{24,-7,15,137,0,-4},{40,-10,18,96,0,0},{68,-4,12,85,0,0},{80,0,0,0,0,0}},
        {{0,0,0,0,0,0},{8,-8,70,35,0,-35},{12,11,-5,42,0,3},{14,9,-5,60,0,0},{63,8,-5,60,0,0},{65,-18,12,110,0,-6},{76,0,0,0,0,0}},
        {{0,0,0,0,0,0},{15,-10,70,65,0,-35},{30,-10,75,75,0,-38},{37,8,-6,15,0,2},{40,2,0,0,0,0}},
        {{0,0,0,0,0,0},{5,-14,62,32,0,-35},{11,12,-12,18,18,3},{26,-8,12,74,8,-22},{45,-15,30,118,5,-35},{68,-20,40,143,8,-42},{93,-12,31,108,5,-31},{100,24,-17,10,19,10},{111,-7,8,45,32,-12},{122,34,-10,10,78,0},{136,26,-8,12,61,0},{140,0,0,0,0,0}}
    };
    static float get(int kind,float t,int c){
        if(kind<6||kind>11)return 0;var a=frames[kind-6];
        for(int i=1;i<a.length;i++)if(t<=a[i][0]){
            float k=Mth.clamp((t-a[i-1][0])/(a[i][0]-a[i-1][0]),0,1);k=k*k*(3-2*k);
            return Mth.lerp(k,a[i-1][c],a[i][c])*Mth.DEG_TO_RAD;
        }return a[a.length-1][c]*Mth.DEG_TO_RAD;
    }
    static float planted(int k,float t){return k==11?Mth.clamp((t-4)/5,0,1)*Mth.clamp((20-t)/8,0,1):k==9?Mth.clamp((t-8)/5,0,1)*Mth.clamp((66-t)/3,0,1):k==10?Mth.clamp((t-31)/5,0,1)*Mth.clamp((40-t)/2,0,1):0;}
    static void bone(PoseStack s,String n,int k,float t){
        if(k<6)return;
        if(k==11&&(n.equals("body")||n.startsWith("leg_"))){double fold=Mth.clamp((t-113)/9,0,1)*Mth.clamp((140-t)/12,0,1);s.translate(0,-.40*fold,0);}
        switch(n){
            case "body"->KingPose.x(s,get(k,t,1));
            case "arm_r"->{float f=planted(k,t);s.translate(0,-.16*f,-.06*f);KingPose.x(s,get(k,t,2));}
            case "arm_l"->KingPose.x(s,get(k,t,3));
            case "leg_r"->KingPose.x(s,get(k,t,4));
            case "leg_l"->KingPose.x(s,-get(k,t,4)*.35f);
            case "red_grip"->KingPose.x(s,get(k,t,5));
            case "sunwheel"->{if(k==9)KingPose.z(s,-t*.20f);}
            case "cape"->KingPose.x(s,get(k,t,1)*.8f);
            default->{if(k==8&&n.startsWith("sun_shard_")){float a=(n.charAt(n.length()-1)-'0')*Mth.PI/4;float q=Mth.clamp(t/20,0,1)*Mth.clamp((80-t)/12,0,1);s.translate(Math.sin(a)*q*.42,Math.cos(a)*q*.42,q*.2);}}
        }
    }
    static void first(PoseStack s,int k,float t){s.translate(.02,get(k,t,2)*.045-.16*planted(k,t),-.04);KingPose.x(s,-get(k,t,2)*.25f);KingPose.z(s,get(k,t,5)*.17f);}
}