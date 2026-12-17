package pvp.pvploot;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public enum LootTier {
    COMMON("common", "普通物资箱", "tooltip.pvploot.chest.common", 0.30f, 0.88f, 0.54f, SoundEvents.CHEST_OPEN, ParticleTypes.HAPPY_VILLAGER),
    RARE("rare", "稀有物资箱", "tooltip.pvploot.chest.rare", 0.72f, 0.42f, 1.00f, SoundEvents.ENDER_CHEST_OPEN, ParticleTypes.ENCHANT),
    LEGENDARY("legendary", "传说物资箱", "tooltip.pvploot.chest.legendary", 1.00f, 0.82f, 0.28f, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, ParticleTypes.END_ROD);

    public final String id;
    public final String displayName;
    public final String tooltipKey;
    public final float r;
    public final float g;
    public final float b;
    public final SoundEvent openSound;
    public final ParticleOptions particle;

    LootTier(String id, String displayName, String tooltipKey, float r, float g, float b, SoundEvent openSound, ParticleOptions particle) {
        this.id = id;
        this.displayName = displayName;
        this.tooltipKey = tooltipKey;
        this.r = r;
        this.g = g;
        this.b = b;
        this.openSound = openSound;
        this.particle = particle;
    }

    public static LootTier byId(String id) {
        for (LootTier t : values()) {
            if (t.id.equals(id)) return t;
        }
        return COMMON;
    }

    public static LootTier byOrdinal(int ord) {
        LootTier[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : COMMON;
    }
}
