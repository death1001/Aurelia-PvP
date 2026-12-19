package pvp.spiderman;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pvp.spiderman.entity.SpiderManEntity;
import pvp.spiderman.item.LatiaoItem;
import pvp.spiderman.item.SpiderArmor;

import java.util.UUID;

/**
 * 世界内行为校验：招募/回血/跟随/低血逃跑/死亡清理/友伤过滤。
 * 使用 FakePlayer 夹具，避免依赖真实玩家与对局。
 */
@GameTestHolder("spiderman")
@PrefixGameTestTemplate(false)
public final class WorldChecks {

    private static final String TEMPLATE = "spiderman_smoke";

    private static final class Actor extends FakePlayer {
        Actor(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            setGameMode(GameType.SURVIVAL);
        }
        @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player foe) {
            var team = getTeam();
            return team == null || team != foe.getTeam() || team.isAllowFriendlyFire();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 80)
    public static void tameHealAndFlee(GameTestHelper g) {
        ServerLevel level = g.getLevel();
        var at = g.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)).getCenter();
        Actor owner = new Actor(level, "SpiderOwner");
        owner.moveTo(at.x, at.y, at.z, 0, 0);
        SpiderManEntity sp = SpidermanMod.SPIDERMAN.get().create(level);
        sp.moveTo(at.x + 2, at.y, at.z, 0, 0);
        level.addFreshEntity(sp);
        try {
            // 手持辣条右键招募（给 3 个：招募消耗 1 个，回血消耗 1 个，避免招募后手为空）
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpidermanMod.LATIAO.get(), 3));
            var result = sp.mobInteract(owner, InteractionHand.MAIN_HAND);
            g.assertTrue(result.consumesAction(), "right-click with latiao tames");
            g.assertTrue(sp.isTamed(), "spider-man is tamed");

            // 回血：先扣血再喂
            sp.setHealth(10F);
            int before = owner.getMainHandItem().getCount();
            sp.mobInteract(owner, InteractionHand.MAIN_HAND);
            g.assertTrue(sp.getHealth() > 10F, "latiao heals tamed spider-man");
            g.assertTrue(owner.getMainHandItem().getCount() == before - 1, "heal consumes one latiao");

            // 低血逃跑：血量低于 20% 触发脱离
            sp.setHealth(2F);
            sp.aiStep();
            g.assertTrue(!sp.isTamed(), "low HP untames spider-man");
            g.assertTrue(sp.isFleeing(), "low HP triggers flee");
            g.succeed();
        } finally {
            sp.discard();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void forcedArmorAndRemoval(GameTestHelper g) {
        ServerLevel level = g.getLevel();
        var at = g.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)).getCenter();
        Actor p = new Actor(level, "ArmorOwner");
        p.moveTo(at.x, at.y, at.z, 0, 0);
        try {
            // 先前穿着钻石头盔：变身强制换全套蜘蛛侠战甲，旧头盔退回背包
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            SpiderArmor.equipFull(p);
            g.assertTrue(SpiderArmor.isWearingFullSet(p), "transform force-equips full spider-man armor set");

            int diamondHelmets = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (p.getInventory().getItem(i).getItem() == Items.DIAMOND_HELMET) diamondHelmets++;
            }
            g.assertTrue(diamondHelmets == 1, "old armor returned to inventory");

            // 试图脱下头盔：enforce 立刻补回（无法脱下/替换）
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            SpiderArmor.enforce(p);
            g.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getItem() == SpidermanMod.HELMET.get(),
                    "helmet locked by enforce");

            // 试图换成钻石头盔：同样被强制换回
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            SpiderArmor.enforce(p);
            g.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).getItem() == SpidermanMod.CHESTPLATE.get(),
                    "chestplate cannot be replaced while transformed");

            // 解除变身：卸下本套盔甲
            SpiderArmor.removeAll(p);
            for (EquipmentSlot slot : SpiderArmor.SLOTS) {
                g.assertTrue(p.getItemBySlot(slot).isEmpty(), "untransform removes armor from " + slot);
            }
            g.succeed();
        } finally {
            p.discard();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void allyFilterAndCleanup(GameTestHelper g) {
        ServerLevel level = g.getLevel();
        var at = g.absolutePos(new net.minecraft.core.BlockPos(3, 3, 2)).getCenter();
        Actor caster = new Actor(level, "CasterA");
        Actor ally = new Actor(level, "AllyA");
        Actor enemy = new Actor(level, "EnemyA");
        caster.moveTo(at); ally.moveTo(at); enemy.moveTo(at);
        try {
            // 队伍标签：同队友军受保护，敌人不受保护
            caster.addTag("al_t1");
            ally.addTag("al_t1");
            enemy.addTag("al_t2");
            g.assertTrue(AllyCheck.isFriendly(caster, ally), "same team tag is friendly");
            g.assertTrue(!AllyCheck.isFriendly(caster, enemy), "different team is hostile");
            g.assertTrue(AllyCheck.isFriendly(caster, caster), "self is friendly");

            // 死亡清理：影子实体随玩家死亡被清除
            net.minecraft.world.entity.EntityType<SpiderManEntity> type = SpidermanMod.SPIDERMAN.get();
            SpiderManEntity shadow = type.create(level);
            shadow.setOwner(caster);
            level.addFreshEntity(shadow);
            g.assertTrue(shadow.isPlayerControlled(), "shadow bound to player");
            LifecycleCleanup.cleanup(caster);
            g.assertTrue(shadow.isRemoved(), "cleanup discards shadow on death/dimension change");
            g.succeed();
        } finally {
            ally.discard(); enemy.discard();
        }
    }
}
