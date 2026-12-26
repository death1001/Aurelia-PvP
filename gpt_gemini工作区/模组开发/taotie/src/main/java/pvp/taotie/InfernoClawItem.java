package pvp.taotie;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 魔武饕餮自带绑定武器：炼狱爪（taotie:inferno_claw）
 * - 基础面板：攻击力 8.5，高攻速 2.2，永不损坏，防脱防丢。
 * - 魔武混伤普攻：每次普攻命中额外追加 2.5 点炼狱魔焰魔法伤害（吃双伤与暴击，不吃四职业分类加成）。
 * - 拥有 3 个武器技能（Z / X / C）：狱炎裂爪 / 魔爪贯空 / 炼狱乱舞。
 */
public final class InfernoClawItem extends SwordItem {
    private static final Tier CLAW_TIER = new Tier() {
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 8.0F; }
        @Override public float getAttackDamageBonus() { return 4.5F; } // 1(空手) + 3 + 4.5 = 8.5
        @Override public int getLevel() { return 4; }
        @Override public int getEnchantmentValue() { return 0; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };

    public InfernoClawItem() {
        super(CLAW_TIER, 3, -1.8F, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) {
        return !TaotieManager.locked(item);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker instanceof ServerPlayer sp && TaotieManager.isTransformed(sp)) {
            if (!PvpCombatUtil.areAllies(sp, target) && target.isAlive()) {
                // 普攻附加魔焰魔法伤害，完美联动饕餮的双伤成长
                target.invulnerableTime = 0;
                TaotieManager.dealTaotieDamage(sp, target, true, 2.5F);
                TaotieVfx.emit(sp, TaotieVfx.CLAW_BASIC_HIT, target.position().add(0, target.getBbHeight() * 0.5, 0), sp.getLookAngle(), 0);
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("魔武饕餮专属绑定武器（不可丢弃）").withStyle(ChatFormatting.DARK_RED));
        tip.add(Component.literal("普攻附带 +2.5 炼狱魔焰魔法伤害，享受双伤与暴击加成").withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("[Z] 狱炎裂爪 (6s)：突进撕裂，造成物理+魔法混伤并减速").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("[X] 魔爪贯空 (9s)：发射三道穿透魔爪剑气波并点燃目标").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("[C] 炼狱乱舞 (14s)：四段高速连爪 + 重爪地裂斩杀与吸血").withStyle(ChatFormatting.AQUA));
    }
}
