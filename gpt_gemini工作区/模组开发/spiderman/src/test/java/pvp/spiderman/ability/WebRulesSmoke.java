package pvp.spiderman.ability;
public final class WebRulesSmoke {
    private static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] ignored){
        check(WebRules.inRadius(18,4,0,18));
        check(!WebRules.inRadius(18,4,1,18));
        check(!WebRules.inRadius(0,4.001,0,18));
        check(WebRules.chew(19,true,false,16,true)==0);
        check(WebRules.chew(15,false,false,16,false)==0);
        check(WebRules.chew(15,true,true,16,false)==0);
        check(WebRules.chew(15,true,false,0,false)==0);
        int progress=0;
        for(int i=0;i<4;i++)progress=WebRules.chew(progress,true,false,1,false);
        check(progress==20);
        check(WebRules.NEAR<WebRules.REACH && WebRules.MARK_TICKS==6*20);
    }
}
