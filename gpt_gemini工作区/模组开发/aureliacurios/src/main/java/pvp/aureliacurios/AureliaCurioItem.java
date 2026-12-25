package pvp.aureliacurios;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Aurelia-PvP 通用 Curios 饰品基类：
 * - 严格绑定唯一 Curios 槽位，禁止跨槽堆叠
 * - 支持手持右键一键快捷穿戴
 * - 自动挂载原版 / playerstats / puffish_attributes 常驻属性
 * - 提供高度结构化、分层清晰的中文物品栏详细 Tooltip
 */
public class AureliaCurioItem extends Item implements ICurioItem {
    private final CurioSpec spec;

    public AureliaCurioItem(CurioSpec spec) {
        super(new Item.Properties()
            .stacksTo(1)
            .rarity(spec.tier().mcRarity)
            .fireResistant());
        this.spec = spec;
    }

    public CurioSpec getSpec() {
        return spec;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(spec.tier().nameColor + spec.zhName());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return spec.tier() == CurioSpec.Tier.LEGENDARY;
    }

    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack) {
        return spec.slotId().equals(slotContext.identifier());
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        return true;
    }

    @Override
    public ICurio.SoundInfo getEquipSound(SlotContext slotContext, ItemStack stack) {
        return new ICurio.SoundInfo(
            spec.tier() == CurioSpec.Tier.LEGENDARY
                ? SoundEvents.ARMOR_EQUIP_NETHERITE
                : SoundEvents.ARMOR_EQUIP_GOLD,
            0.9f,
            spec.tier() == CurioSpec.Tier.LEGENDARY ? 1.15f : 1.05f
        );
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext slotContext, UUID uuid, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> map = HashMultimap.create();
        if (!spec.slotId().equals(slotContext.identifier())) {
            return map;
        }
        int idx = 0;
        for (CurioSpec.AttrEntry entry : spec.attributes()) {
            ResourceLocation rl = ResourceLocation.tryParse(entry.attributeId());
            if (rl == null) continue;
            Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
            if (attr == null) continue;
            String key = "aureliacurios:" + spec.id() + ":" + slotContext.identifier() + ":" + slotContext.index() + ":" + idx;
            UUID modId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
            map.put(attr, new AttributeModifier(modId, "AureliaCurio:" + spec.id() + "_" + idx, entry.amount(), entry.operation()));
            idx++;
        }
        return map;
    }

    @Override
    public List<Component> getAttributesTooltip(List<Component> tooltips, ItemStack stack) {
        // 由 appendHoverText 统一呈现结构化中文面板，避免 Curios 默认英文/重复属性行干扰阅读
        return Collections.emptyList();
    }

    @Override
    public List<Component> getSlotsTooltip(List<Component> tooltips, ItemStack stack) {
        return Collections.emptyList();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        // 1. 头部定位栏：稀有度 · 佩戴槽位 · 流派标签
        String badge = spec.tier() == CurioSpec.Tier.LEGENDARY ? "§6★ 传说饰品" : "§d◆ 稀有饰品";
        tooltip.add(Component.literal(badge + " §8| §b栏位：" + spec.slotZh() + " §8| §7" + spec.styleTag()));
        tooltip.add(Component.literal("§8────────────────────────────"));

        // 2. 常驻属性加成区
        if (!spec.attributes().isEmpty() || !spec.summaryLines().isEmpty()) {
            tooltip.add(Component.literal("§a▸ 常驻加成"));
            for (CurioSpec.AttrEntry entry : spec.attributes()) {
                tooltip.add(Component.literal("  §a+ §f" + entry.displayLine()));
            }
            for (String line : spec.summaryLines()) {
                tooltip.add(Component.literal("  §a+ §f" + line));
            }
        }

        // 3. 核心战斗/地图机制区
        if (!spec.mechanismLines().isEmpty()) {
            tooltip.add(Component.literal(spec.tier().nameColor + "▸ 核心机制"));
            for (String line : spec.mechanismLines()) {
                tooltip.add(Component.literal("  §f" + line));
            }
        }

        // 4. 动态状态展示（例如猩红赏金符实时层数）
        if ("crimson_bounty_charm".equals(spec.id()) && stack.hasTag() && stack.getTag().contains("AureliaBountyStacks")) {
            int stacks = stack.getTag().getInt("AureliaBountyStacks");
            tooltip.add(Component.literal("  §c● 当前赏金层数：§e" + stacks + " / 5 §7(全伤 +" + (stacks * 3) + "%，移速 +" + (stacks * 2) + "%)"));
        }

        // 5. 冷却与平衡边界
        if (spec.cooldownLine() != null && !spec.cooldownLine().isEmpty()) {
            tooltip.add(Component.literal("§e⏱ " + spec.cooldownLine()));
        }

        // 6. 按住 Shift 展开详细机制说明与职业/战术联动建议
        tooltip.add(Component.literal("§8────────────────────────────"));
        if (FMLEnvironment.dist.isClient() && ClientTooltipUtil.isShiftDown()) {
            tooltip.add(Component.literal("§b▸ 机制细则与战术搭配"));
            for (String detail : spec.shiftDetailLines()) {
                tooltip.add(Component.literal("  §7" + detail));
            }
        } else {
            tooltip.add(Component.literal("§8按住 §f[Shift] §8查看详细机制、克制关系与搭配建议"));
        }
        tooltip.add(Component.literal("§8右键快捷穿戴至【" + spec.slotZh() + "】饰品栏（对局结束自动清空）"));
    }
}
