package pvp.crescentbow.client;

import static java.lang.Math.*;

public final class LunarMotion {
    private LunarMotion(){}
    public static double pull(int phase,double from,double to,double age,double duration){
        double t=max(0,age);
        if(phase==0)return from*exp(-t*1.32)*cos(t*2.75);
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
