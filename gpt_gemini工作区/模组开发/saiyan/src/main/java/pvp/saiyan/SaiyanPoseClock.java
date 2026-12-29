package pvp.saiyan;

/** Sample original Gecko keyframes against server time. All values are ticks at 20 Hz.
 * Split each clip into anticipation / impact (or sustained fire) / recovery.
 * Negative means use the stock Gecko clock for this animation. */
public final class SaiyanPoseClock {
    private SaiyanPoseClock() {}
    private static double ramp(double u, double a, double b, double c, double d) {
        return c + (d - c) * Math.max(0, Math.min(1, (u-a)/Math.max(0.001,b-a)));
    }
    public static double at(String clip, double t, int charge, int active, long total) {
        if (SaiyanAction.CLIP_TRIPLE_COMBO.equals(clip)) {
            // First contact 5->3t; keep following strike intervals 8/9t, original queue gates and total duration.
            return t<=3 ? ramp(t,0,3,0,5) : t<=20 ? t+2 : ramp(t,20,27,22,26.999);
        }
        if (charge < 1 || active < 1 || total < 1 || t < 0) return -1;
        double hit, exit, length;
        switch (clip) {
            case SaiyanAction.CLIP_KI_BLAST -> { hit=8; exit=9.4; length=21; }
            case SaiyanAction.CLIP_KAMEHAMEHA -> { hit=34.4; exit=53.8; length=64; }
            case SaiyanAction.CLIP_SUPER_KAMEHAMEHA -> { hit=58.67; exit=81.2; length=96; }
            case SaiyanAction.CLIP_PALM_SUN -> { hit=76.8; exit=79; length=84; }
            case SaiyanAction.CLIP_GENKI_DAMA -> { hit=91.6; exit=95.2; length=120; }
            case SaiyanAction.CLIP_KAIOKEN -> { hit=37; exit=40; length=48; }
            case SaiyanAction.CLIP_SSJ2_RADIAL_BURST -> { hit=42.4; exit=45.6; length=96; }
            case SaiyanAction.CLIP_AZURE_VOLLEY -> { hit=18.5; exit=62; length=71; }
            case SaiyanAction.CLIP_DRAGON_FIST -> {
                int fire=SaiyanMath.windup(34);
                // This is the second clip, starting after thunder_idle. The dragon leaves at fire.
                return Math.min(71.999, t<=fire ? ramp(t,0,fire,0,34) : 34+t-fire);
            }
            case SaiyanAction.CLIP_THUNDER_IDLE -> { return t*2 % 40; }
            case SaiyanAction.CLIP_KI_BARRAGE -> {
                // Accelerated ready pose followed by one hand recoil per server 5-tick shot.
                return t<charge ? ramp(t,0,charge,0,4.8) : (4.8+(t-charge)*2.4)%24;
            }
            default -> { return -1; }
        }
        double end=charge+active;
        double sample=t<=charge ? ramp(t,0,charge,0,hit)
                : t<end ? ramp(t,charge,end,hit,exit) : ramp(t,end,total,exit,length);
        return Math.min(length-0.001,sample);
    }
}
