package pvp.whitenight.entity;

public final class SwordTiming {
    private SwordTiming() {}
    private static final int[] NODES={0,3,1,4,2,5};
    public static int node(int index) { return NODES[index]; }
    public static int flight(int t,int slot) { return t-10*slot; }
    public static boolean detached(int t,int slot) {
        return slot<5 && flight(t,slot)>=0 && flight(t,slot)<18;
    }
}