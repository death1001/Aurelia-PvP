package pvp.eclipseking;

/** The action gate is shared by server mechanics and the client pose; cast FX clocks remain untouched. */
public final class RoyalRecovery {
    private RoyalRecovery(){}
    public static int ticks(int kind,int chargeEnd){
        return switch(kind){
            case 6 -> 12;
            case 7 -> chargeEnd<0?32:chargeEnd+3;
            case 8 -> 27;
            case 9 -> 17;
            case 10 -> 12;
            case 11 -> 140;
            default -> 0;
        };
    }
    public static boolean active(int kind,int end,float age){return age>=0&&age<ticks(kind,end);}
}
