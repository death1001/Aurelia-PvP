package pvp.starbolt;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(StarboltMod.ID)
@PrefixGameTestTemplate(false)
public final class StarboltGameTests {
    private static ServerPlayer makePlayer(GameTestHelper h, String name, Vec3 pos) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name));
        sp.setPos(pos.x, pos.y, pos.z);
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarboltMod.STARBOLT_CROSSBOW.get()));
        return sp;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lightAndHeavyShotsConsumeAmmo(GameTestHelper h) {
        Vec3 origin = h.absoluteVec(new Vec3(1.5, 2.0, 1.5));
        ServerPlayer shooter = makePlayer(h, "sb_shooter", origin);
        int startAmmo = StarboltEngine.ammoOf(shooter);
        h.assertTrue(startAmmo == Tuning.MAX_AMMO.get(), "should start with full magazine");

        StarboltEngine.onHoldPacket(shooter, true);
        h.assertTrue(StarboltEngine.ammoOf(shooter) == startAmmo - 1, "light shot consumes 1 ammo");
        StarboltEngine.onHoldPacket(shooter, false);

        boolean heavyOk = StarboltEngine.tryFireHeavy(shooter);
        h.assertTrue(heavyOk, "heavy shot should succeed with remaining ammo");
        h.assertTrue(StarboltEngine.ammoOf(shooter) == startAmmo - 1 - Tuning.HEAVY_AMMO_COST.get(),
            "heavy shot consumes configured ammo");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void skillsExecuteCleanly(GameTestHelper h) {
        Vec3 origin = h.absoluteVec(new Vec3(1.5, 2.0, 1.5));
        ServerPlayer shooter = makePlayer(h, "sb_skills", origin);

        // Drain 3 ammo first then slide restores 3
        StarboltEngine.tryFireHeavy(shooter);
        int afterHeavy = StarboltEngine.ammoOf(shooter);
        StarboltEngine.onSkillPacket(shooter, (byte) 1, (byte) 0, (byte) 1);
        h.assertTrue(StarboltEngine.ammoOf(shooter) > afterHeavy, "slide restores magazine ammo");

        // Overdrive activates state
        StarboltEngine.onSkillPacket(shooter, (byte) 3, (byte) 0, (byte) 0);
        h.assertTrue(StarboltEngine.isOverdrive(shooter), "overdrive should activate");

        // Tether field spawns cleanly on impact
        StarboltEngine.spawnTetherField(h.getLevel(), shooter, origin.add(3, 0, 0));
        h.assertTrue(StarboltEngine.activeFieldCount() >= 1, "tether field should be registered");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boltTargetsHostileOnly(GameTestHelper h) {
        Vec3 origin = h.absoluteVec(new Vec3(1.5, 2.0, 1.5));
        ServerPlayer shooter = makePlayer(h, "sb_pve", origin);
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "zombie created");
        zombie.setPos(origin.x, origin.y, origin.z + 6.0);
        h.getLevel().addFreshEntity(zombie);
        h.assertTrue(BattleAccess.validTarget(shooter, zombie), "hostile mob must be valid target");
        h.assertFalse(BattleAccess.validTarget(shooter, shooter), "self must never be valid target");
        h.succeed();
    }
}
