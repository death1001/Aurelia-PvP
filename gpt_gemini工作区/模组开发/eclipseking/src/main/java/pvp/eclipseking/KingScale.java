package pvp.eclipseking;

/** The authored mesh uses 48 pixel (three block) body height. Preserve proportions at 1.8 blocks. */
public final class KingScale {
    private KingScale(){}
    public static final float BODY = 0.6f;
    public static double body(double authored){return authored * BODY;}
}
