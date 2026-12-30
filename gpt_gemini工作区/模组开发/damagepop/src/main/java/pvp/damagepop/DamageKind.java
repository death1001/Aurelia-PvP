package pvp.damagepop;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

public enum DamageKind {
    PHYSICAL(0xFFFFFF, 0xCBD5E1, "physical"),
    CRITICAL(0xFFD43B, 0xFFD43B, "physical"),
    MAGIC(0xC084FC, 0xA855F7, "magic"),
    FIRE(0xFF922B, 0xF97316, "fire"),
    LIGHTNING(0xFFE066, 0xFACC15, "lightning"),
    FREEZE(0x38BDF8, 0x0EA5E9, "freeze"),
    POISON(0x4ADE80, 0x22C55E, "poison"),
    WITHER(0xA855F7, 0x9333EA, "wither"),
    TRUE_DAMAGE(0xFB7185, 0xF43F5E, "true_damage"),
    HEAL(0x4ADE80, 0x22C55E, "heal"),
    BLOCK(0x93C5FD, 0x60A5FA, "block"),
    ABSORPTION(0xFFD76A,0xE6B945,"absorption");

    private static final DamageKind[] VALUES = values();
    private static final int MAGIC_CRIT_RGB = 0xF0ABFC;

    private final int rgb;
    private final int accentRgb;
    private final String keySlug;

    DamageKind(int rgb, int accentRgb, String keySlug) {
        this.rgb = rgb;
        this.accentRgb = accentRgb;
        this.keySlug = keySlug;
    }

    public int rgb() {
        return rgb;
    }

    public int displayRgb(boolean critical) {
        if (critical) {
            if (this == PHYSICAL) {
                return CRITICAL.rgb;
            }
            if (this == MAGIC) {
                return MAGIC_CRIT_RGB;
            }
        }
        return rgb;
    }

    public int feedAccentRgb(boolean critical) {
        if (critical && this == PHYSICAL) {
            return CRITICAL.accentRgb;
        }
        if (critical && this == MAGIC) {
            return MAGIC_CRIT_RGB;
        }
        return accentRgb;
    }

    public boolean isDamage() {
        return this != HEAL && this != BLOCK;
    }

    public String feedTagKey(boolean critical) {
        return "damagepop.kind." + keySlug + (critical ? "_crit" : "");
    }

    public String fallbackSourceKey() {
        return "damagepop.source." + keySlug;
    }

    public static DamageKind byOrdinal(int ordinal) {
        if (ordinal < 0 || ordinal >= VALUES.length) {
            return PHYSICAL;
        }
        return VALUES[ordinal];
    }

    public static DamageKind classify(DamageSource source) {
        if (source == null) {
            return PHYSICAL;
        }
        String msgId = source.getMsgId();
        if ("wither".equals(msgId) || "witherSkull".equals(msgId)) {
            return WITHER;
        }
        if ("poison".equals(msgId) || "thorns".equals(msgId)
            || "sweetBerryBush".equals(msgId) || "sting".equals(msgId)) {
            return POISON;
        }
        if (source.is(DamageTypeTags.IS_FREEZING)) {
            return FREEZE;
        }
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            return LIGHTNING;
        }
        if (source.is(DamageTypeTags.IS_FIRE)) {
            return FIRE;
        }
        if (source.is(DamageTypeTags.WITCH_RESISTANT_TO)
            || "magic".equals(msgId)
            || "indirectMagic".equals(msgId)
            || "sonic_boom".equals(msgId)
            || "dragonBreath".equals(msgId)) {
            return MAGIC;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || (source.is(DamageTypeTags.BYPASSES_ARMOR)
                && ("starve".equals(msgId) || "outOfWorld".equals(msgId) || "genericKill".equals(msgId)))) {
            return TRUE_DAMAGE;
        }
        return PHYSICAL;
    }
}

