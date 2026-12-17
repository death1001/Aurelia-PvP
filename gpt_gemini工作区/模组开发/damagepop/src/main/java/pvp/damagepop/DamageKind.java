package pvp.damagepop;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

public enum DamageKind {
    PHYSICAL(0xF8FAFC),
    CRITICAL(0xFFD166),
    MAGIC(0xC4B5FD),
    FIRE(0xFDBA74),
    LIGHTNING(0xFDE047),
    FREEZE(0x67E8F9),
    POISON(0x86EFAC),
    WITHER(0xA78BFA),
    TRUE_DAMAGE(0xFDA4AF),
    HEAL(0x4ADE80),
    BLOCK(0x93C5FD);

    private static final DamageKind[] VALUES = values();
    private final int rgb;

    DamageKind(int rgb) {
        this.rgb = rgb;
    }

    public int rgb() {
        return rgb;
    }

    public int displayRgb(boolean critical) {
        if (critical && this == PHYSICAL) {
            return CRITICAL.rgb;
        }
        return rgb;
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
