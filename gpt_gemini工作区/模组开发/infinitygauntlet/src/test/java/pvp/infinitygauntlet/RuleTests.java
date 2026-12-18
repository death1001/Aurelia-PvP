package pvp.infinitygauntlet;

import java.util.*;

public final class RuleTests {
    private static int n;
    private static void check(boolean x,String msg){n++;if(!x)throw new AssertionError(msg);}
    private static void fair(List<Integer> list,int k,int step,int[] choices,Map<Set<Integer>,Integer> tally){
        if(step==k){int[] ix={0};var r=Rules.chooseHalf(list,bound->{int next=choices[ix[0]++];check(next<bound,"bounded draw");return next;});
            check(r.size()==k && Set.copyOf(r).size()==k,"distinct victims");tally.merge(new HashSet<>(r),1,Integer::sum);return;}
        for(int i=0;i<list.size()-step;i++){choices[step]=i;fair(list,k,step+1,choices,tally);}
    }
    public static void main(String[] ignored){
        for(int size=0;size<=9;size++){
            var list=new ArrayList<Integer>();for(int i=0;i<size;i++)list.add(i);
            int k=size/2;var hist=new HashMap<Set<Integer>,Integer>();fair(list,k,0,new int[k],hist);
            int combinations=1;for(int i=1;i<=k;i++)combinations=combinations*(size-i+1)/i;
            check(hist.size()==combinations && new HashSet<>(hist.values()).size()==1,"uniform under every RNG path");
            if(k>0)check(hist.keySet().stream().anyMatch(s->s.contains(0)),"caster can be selected");
        }
        check(Rules.chooseHalf(List.of(1,1,2),i->0).size()==1,"duplicate input does not create multiple victims");
        for(long c:new long[]{-1,0,1,334})for(long t:new long[]{-1,0,1,334})
            for(int flags=0;flags<16;flags++){
                boolean live=(flags&1)!=0,spec=(flags&2)!=0,dim=(flags&4)!=0,online=(flags&8)!=0;
                check(Rules.eligible(live,spec,dim,online,c,t)==(flags==13 && c==t && c>=0),"eligibility matrix");
            }
        var ids=new int[41];Arrays.fill(ids,-1);
        for(int i=0;i<6;i++)ids[22+i]=i;ids[2]=4;ids[36]=3;
        var picks=Rules.paymentSlots(ids);check(Arrays.equals(picks,new int[]{22,23,24,25,2,27}),"deterministic one slot per type, hotbar accepted");
        ids[25]=-1;check(Rules.paymentSlots(ids)[3]==-1,"armor/offhand not counted");
        Arrays.fill(ids,0);check(Arrays.stream(Rules.paymentSlots(ids)).filter(i->i>=0).count()==1,"duplicate six is not diversity");
        check(Rules.enter(true,false,10,10) && !Rules.enter(true,true,11,10) && !Rules.enter(true,false,9,10) && !Rules.enter(false,false,15,10),"portal edge and reentry grace");
        check(Rules.cone(0,0,3,0,0,1,7,.72)&&!Rules.cone(0,0,-2,0,0,1,7,.72)&&!Rules.cone(8,0,0,1,0,0,7,.72),"shockwave directional and range");
        System.out.println("PASS "+n+" individual assertions (exhaustive random subset permutations, including 0..9 populations).");
    }
}
