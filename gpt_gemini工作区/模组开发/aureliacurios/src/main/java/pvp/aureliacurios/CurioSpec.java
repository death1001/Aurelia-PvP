package pvp.aureliacurios;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.List;

/**
 * 单个饰品的完整元数据与展示配置。
 */
public record CurioSpec(
    String id,
    String zhName,
    String enName,
    String slotId,
    String slotZh,
    Tier tier,
    String styleTag,
    List<AttrEntry> attributes,
    List<String> summaryLines,
    List<String> mechanismLines,
    String cooldownLine,
    List<String> shiftDetailLines
) {
    public enum Tier {
        RARE("稀有", "§d", "§5", net.minecraft.world.item.Rarity.RARE),
        LEGENDARY("传说", "§6", "§e", net.minecraft.world.item.Rarity.EPIC);

        public final String zhLabel;
        public final String nameColor;
        public final String accentColor;
        public final net.minecraft.world.item.Rarity mcRarity;

        Tier(String zhLabel, String nameColor, String accentColor, net.minecraft.world.item.Rarity mcRarity) {
            this.zhLabel = zhLabel;
            this.nameColor = nameColor;
            this.accentColor = accentColor;
            this.mcRarity = mcRarity;
        }
    }

    public record AttrEntry(
        String attributeId,
        double amount,
        AttributeModifier.Operation operation,
        String displayLine
    ) {}
}
