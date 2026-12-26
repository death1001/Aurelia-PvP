package pvp.saiyan;

import net.minecraft.resources.ResourceLocation;

/**
 * 赛亚人五形态阶梯与基础属性配置（数值由 SaiyanConfig 覆盖，此处保留默认基线与资源真值）。
 */
public enum SaiyanForm {
    NORMAL(0, "normal", "普通形态", 0xFFFFFFFF, 1.00D, 1.00D, 0.00D, 0, null),
    BASE  (1, "base",   "基础赛亚人", 0xFFD9ECFF, 1.00D, 1.00D, 0.00D, 60, "base"),
    SSJ1  (2, "ssj1",   "超级赛亚人 1", 0xFFFFD84D, 1.12D, 1.05D, 0.05D, 60, "ssj1"),
    SSJ2  (3, "ssj2",   "超级赛亚人 2", 0xFFFFE66D, 1.25D, 1.10D, 0.08D, 70, "ssj2"),
    SSJ3  (4, "ssj3",   "超级赛亚人 3", 0xFFFFC933, 1.38D, 1.15D, 0.10D, 80, "ssj3"),
    SSJ4  (5, "ssj4",   "超级赛亚人 4", 0xFFFF4D5A, 1.55D, 1.18D, 0.12D, 80, "ssj4");

    public final int level;
    public final String id;
    public final String displayName;
    public final int accentColor;
    public final double defaultDamageMult;
    public final double defaultSpeedMult;
    public final double defaultDamageReduction;
    public final int defaultFlyTicks;
    public final String assetKey;

    SaiyanForm(int level, String id, String displayName, int accentColor,
               double defaultDamageMult, double defaultSpeedMult, double defaultDamageReduction,
               int defaultFlyTicks, String assetKey) {
        this.level = level;
        this.id = id;
        this.displayName = displayName;
        this.accentColor = accentColor;
        this.defaultDamageMult = defaultDamageMult;
        this.defaultSpeedMult = defaultSpeedMult;
        this.defaultDamageReduction = defaultDamageReduction;
        this.defaultFlyTicks = defaultFlyTicks;
        this.assetKey = assetKey;
    }

    public boolean isTransformed() {
        return this != NORMAL;
    }

    public SaiyanForm next() {
        return switch (this) {
            case NORMAL -> BASE;
            case BASE   -> SSJ1;
            case SSJ1   -> SSJ2;
            case SSJ2   -> SSJ3;
            case SSJ3   -> SSJ4;
            case SSJ4   -> null;
        };
    }

    public static SaiyanForm byLevel(int level) {
        for (SaiyanForm f : values()) {
            if (f.level == level) return f;
        }
        return NORMAL;
    }

    public ResourceLocation geoLocation() {
        return assetKey == null ? null : SaiyanMod.rl("geo/" + assetKey + ".geo.json");
    }

    public ResourceLocation textureLocation() {
        return assetKey == null ? null : SaiyanMod.rl("textures/entity/" + assetKey + ".png");
    }

    public ResourceLocation animationLocation() {
        return assetKey == null ? null : SaiyanMod.rl("animations/" + assetKey + ".animation.json");
    }

    public boolean hasEmbeddedRadialBurst() {
        return this == SSJ2;
    }

    public boolean hasEmbeddedAzureVolley() {
        return this == SSJ2;
    }

    public boolean needsExternalRadialBurstFx() {
        return this == SSJ3;
    }

    public boolean needsExternalAzureVolleyFx() {
        return this == SSJ3 || this == SSJ4;
    }
}
