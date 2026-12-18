package pvp.infinitygauntlet;

import java.util.*;
import java.util.function.IntUnaryOperator;

/** Side-effect-free selection and transaction preflight shared by production and tests. */
final class Rules {
    private Rules() {}
    static <T> List<T> chooseHalf(Collection<T> eligible,IntUnaryOperator below){
        var list=new ArrayList<>(new LinkedHashSet<>(eligible));
        int n=list.size()/2;
        for(int i=0;i<n;i++)Collections.swap(list,i,i+below.applyAsInt(list.size()-i));
        return List.copyOf(list.subList(0,n));
    }
    static int[] paymentSlots(int[] ids){
        int[] slot=new int[Stone.values().length]; Arrays.fill(slot,-1);
        for(int i=0;i<Math.min(ids.length,36);i++){
            int s=ids[i];if(s>=0&&s<slot.length&&slot[s]<0)slot[s]=i;
        }
        return slot;
    }
    static boolean eligible(boolean living,boolean spectator,boolean sameDimension,boolean online,long casterScope,long targetScope){
        return living && !spectator && sameDimension && online && casterScope>=0 && casterScope==targetScope;
    }
    static boolean cone(double dx,double dy,double dz,double fx,double fy,double fz,double range,double cosine){
        double d2=dx*dx+dy*dy+dz*dz;
        return d2>1e-8 && d2<=range*range && dx*fx+dy*fy+dz*fz>=Math.sqrt(d2)*cosine;
    }
    static boolean enter(boolean near,boolean alreadyInside,long now,long blockedUntil){
        return near && !alreadyInside && now>=blockedUntil;
    }
}
