package pvp.captainamerica;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pvp.captainamerica.entity.CaptainAmericaEntity;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import pvp.captainamerica.item.CaptainAmericaArmor;

import java.util.UUID;

/** 世界内行为校验：招募/回血/逃跑、近战属性、远距投盾、战甲不可破坏、友伤与清理。 */
@GameTestHolder("captainamerica")
@PrefixGameTestTemplate(false)
public final class WorldChecks {
    private static final String TEMPLATE = "captain_america_smoke";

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
        Actor owner = new Actor(level, "CapOwner");
        owner.moveTo(at.x, at.y, at.z, 0, 0);
        CaptainAmericaEntity mob = CaptainAmericaMod.CAPTAIN.get().create(level);
        mob.moveTo(at.x + 2, at.y, at.z, 0, 0);
        level.addFreshEntity(mob);
        try {
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CaptainAmericaMod.RATION.get(), 3));
            g.assertTrue(mob.mobInteract(owner, InteractionHand.MAIN_HAND).consumesAction(),
                    "energy tames captain america");
            g.assertTrue(mob.isTamed(), "captain is tamed");
            mob.setHealth(10F);
            int before = owner.getMainHandItem().getCount();
            mob.mobInteract(owner, InteractionHand.MAIN_HAND);
            g.assertTrue(mob.getHealth() > 10F, "energy heals tamed captain");
            g.assertTrue(owner.getMainHandItem().getCount() == before - 1, "heal consumes one ration");
            mob.setHealth(2F);
            mob.aiStep();
            g.assertTrue(!mob.isTamed() && mob.isFleeing(), "low HP untames and triggers flee");
            g.succeed();
        } finally {
            mob.discard();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void meleeAttributeAndDistantShieldThrow(GameTestHelper g) {
        ServerLevel level = g.getLevel();
        var at = g.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)).getCenter();
        CaptainAmericaEntity mob = CaptainAmericaMod.CAPTAIN.get().create(level);
        mob.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(mob);
        Zombie far = EntityType.ZOMBIE.create(level);
        far.moveTo(at.x + 8, at.y, at.z, 0, 0);
        level.addFreshEntity(far);
        try {
            g.assertTrue(mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5.0D,
                    "NPC has ATTACK_DAMAGE (no melee crash)");
            int before = level.getEntitiesOfClass(CaptainShieldProjectile.class,
                    mob.getBoundingBox().inflate(32)).size();
            for (int i = 0; i < 40; i++) mob.aiStep(); // 无目标不投盾
            g.assertTrue(level.getEntitiesOfClass(CaptainShieldProjectile.class,
                    mob.getBoundingBox().inflate(32)).size() == before,
                    "idle NPC does not throw shield without target");
            mob.setTarget(far);
            for (int i = 0; i < 70; i++) mob.aiStep(); // 远距目标触发投盾
            g.assertTrue(level.getEntitiesOfClass(CaptainShieldProjectile.class,
                    mob.getBoundingBox().inflate(32)).size() > before,
                    "NPC throws shield at distant target");
            g.succeed();
        } finally {
            mob.discard();
            far.discard();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void forcedUnbreakableArmor(GameTestHelper g) {
        ServerLevel level = g.getLevel();
        var at = g.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)).getCenter();
        Actor p = new Actor(level, "CapArmorOwner");
        p.moveTo(at.x, at.y, at.z, 0, 0);
        try {
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            CaptainAmericaArmor.equipFull(p);
            g.assertTrue(CaptainAmericaArmor.isWearingFullSet(p), "force-equips full captain armor");
            g.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getOrCreateTag().getBoolean("Unbreakable"),
                    "forced armor is Unbreakable");
            CaptainAmericaArmor.removeAll(p);
            for (EquipmentSlot slot : CaptainAmericaArmor.SLOTS) {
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
        Actor caster = new Actor(level, "CapCaster");
        Actor ally = new Actor(level, "CapAlly");
        Actor enemy = new Actor(level, "CapEnemy");
        caster.moveTo(at); ally.moveTo(at); enemy.moveTo(at);
        try {
            caster.addTag("al_t1"); ally.addTag("al_t1"); enemy.addTag("al_t2");
            g.assertTrue(AllyCheck.isFriendly(caster, ally), "same team tag is friendly");
            g.assertTrue(!AllyCheck.isFriendly(caster, enemy), "different team is hostile");
            CaptainAmericaEntity shadow = CaptainAmericaMod.CAPTAIN.get().create(level);
            shadow.setOwner(caster);
            level.addFreshEntity(shadow);
            g.assertTrue(shadow.isPlayerControlled(), "shadow bound to player");
            LifecycleCleanup.cleanup(caster);
            g.assertTrue(shadow.isRemoved(), "cleanup discards shadow");
            g.succeed();
        } finally {
            ally.discard(); enemy.discard();
        }
    }
}
