package pvp.crescentbow.client;

import static java.lang.Math.*;

public final class LunarMotion {
    private LunarMotion(){}
    // Uniform cubic keyframes, sampled in normalized server action time.
    private static final float[] FAN={.82f,1,.91f,.63f,.29f,.07f,0};
    private static final float[] BANK={.48f,1,.79f,.24f,-.13f,-.05f,0};
    private static final float[] SUMMON={0,.44f,.93f,1,1,.64f,.16f,0};
    private static final float[] VAULT={0,.94f,1,.85f,.76f,.67f,.28f,0};
    private static final float[] FOLLOW={1,1,.85f,.48f,.19f,.05f,0};
    public static float sample(int kind,double q){
        float[] keys=switch(kind){case 1->VAULT;case 11->SUMMON;case 12->FAN;case 13->BANK;default->FOLLOW;};
        double u=max(0,min(1,q))*(keys.length-1);
        int i=min(keys.length-2,(int)u);
        double v=u-i;
        return (float)(keys[i]+(keys[i+1]-keys[i])*v*v*(3-2*v));
    }

    public static double pull(int phase,double from,double to,double age,double duration){
        double t=max(0,age);
        if(phase==0)return from*exp(-t*1.12)*cos(t*2.95);
        double u=min(1,t/max(.01,duration));
        return from+(to-from)*u;
    }
    public static double kick(double t,double strength){
        return t<=0 ? 0 : strength*t*exp(1-t);
    }
    public static double bend(int segment,double pull){
        return (segment==0?.10:segment==1?.29:.53)*pull;
    }
}
