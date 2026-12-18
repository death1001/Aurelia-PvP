package pvp.infinitygauntlet;

import java.util.Locale;

public enum Stone {
    POWER(0xa454ff,140), SPACE(0x448aff,240), REALITY(0xf04767,200),
    SOUL(0xffa33b,360), TIME(0x4de99a,220), MIND(0xffdc56,180);
    public final int rgb, defaultCooldown;
    Stone(int rgb,int cooldown){this.rgb=rgb;this.defaultCooldown=cooldown;}
    public String id(){return name().toLowerCase(Locale.ROOT)+"_stone";}
}
