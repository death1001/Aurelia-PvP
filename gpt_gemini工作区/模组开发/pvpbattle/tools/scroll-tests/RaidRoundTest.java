package pvp.pvpbattle;

import java.util.*;

public final class RaidRoundTest {
    public static void main(String[] args) {
        UUID k=UUID.randomUUID(), h=UUID.randomUUID(), b=UUID.randomUUID(), outsider=UUID.randomUUID();
        Map<UUID,String> teams=new HashMap<>(Map.of(k,"t1",h,"t1",b,"solo:"+b));
        RaidRound round=new RaidRound(UUID.randomUUID(),k,teams);
        teams.clear();
        assert round.original().size()==3;
        assert round.relation(k,h)==-1 && round.relation(h,k)==-1;
        assert round.relation(h,b)==1;
        assert round.relation(k,outsider)==0;
        assert !RaidRound.expired(899,0,45);
        assert RaidRound.expired(900,0,45);
        assert RaidRound.expired(0,0,0);
        for(int mask=0;mask<8;mask++) {
            Set<UUID> alive=new HashSet<>(Set.of(outsider));
            if((mask&1)!=0) alive.add(k);
            if((mask&2)!=0) alive.add(h);
            if((mask&4)!=0) alive.add(b);
            assert round.result(alive::contains)==switch(mask) {
                case 0 -> RaidRound.Result.DRAW;
                case 1 -> RaidRound.Result.KING;
                case 2,4,6 -> RaidRound.Result.HUNTERS;
                default -> RaidRound.Result.LIVE;
            };
        }
        System.out.println("PASS raid roster, relations, deadline and all eight survivor sets");
    }
}
