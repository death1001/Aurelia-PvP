package pvp.classskills.qa;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.api.SkillsAPI;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.TrainingSkillTrial;

import java.util.List;
import java.util.Locale;

/**
 * Opt-in QA probe for training-ground class trial skill points & restoration.
 * Never included in release JARs (only built with -PclassskillsQA).
 */
@Mod.EventBusSubscriber(modid = "classskills", value = Dist.CLIENT)
public final class ClassTrialQA {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final String FLAG = "classskills.trialqa";
    private static final ResourceKey<Level> TRAINING_DIM =
        ResourceKey.create(Registries.DIMENSION, new ResourceLocation("aurelia", "training_ground"));
    private static final List<String> CLASSES = List.of("warrior", "mage", "archer", "support");
    private static final ResourceLocation CMD_SOURCE = new ResourceLocation("puffish_skills", "commands");
    private static final ResourceLocation PRACTICE_SOURCE = new ResourceLocation("aurelia_training", "practice");

    private static volatile boolean armed, finished, passed;
    private static int tick, checks, grace, stage, stageAt;

    private static void check(String name, boolean ok) {
        if (!ok) throw new IllegalStateException("CLASSSKILLS_TRIAL_QA failed: " + name);
        checks++;
        LOG.info("CLASSSKILLS_TRIAL_QA_CHECK {} {}", checks, name);
    }

    private static void sys(MinecraftServer s, String cmd) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
    }

    private static void runTrainSkills(ServerPlayer p, String sub) {
        p.server.getCommands().performPrefixedCommand(
            p.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
            "trainskills " + sub
        );
    }

    private static Category cat(String cls) {
        return SkillsAPI.getCategory(new ResourceLocation("pvp_skills", cls))
            .orElseThrow(() -> new IllegalStateException("Missing category pvp_skills:" + cls));
    }

    private static boolean rootUnlocked(ServerPlayer p, String cls) {
        return cat(cls).getSkill("root_" + cls)
            .map(sk -> sk.getState(p) == Skill.State.UNLOCKED)
            .orElse(false);
    }

    private static void clickSkill(ServerPlayer p, String cls, String skillId) {
        SkillsMod.getInstance().tryUnlockSkill(p, new ResourceLocation("pvp_skills", cls), skillId, false);
    }

    private static String findUnlockableChild(ServerPlayer p, String cls) {
        Category c = cat(cls);
        return c.streamSkills()
            .filter(sk -> !sk.getId().equals("root_" + cls))
            .filter(sk -> {
                Skill.State st = sk.getState(p);
                return st == Skill.State.AFFORDABLE || st == Skill.State.AVAILABLE;
            })
            .map(Skill::getId)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No unlockable child skill for " + cls));
    }

    private static void assertCleanUnclassed(ServerPlayer p, String label) {
        for (String cls : CLASSES) {
            Category c = cat(cls);
            check(label + " category unlocked " + cls, c.isUnlocked(p));
            check(label + " root locked " + cls, !rootUnlocked(p, cls));
            check(label + " points total==1 " + cls + " actual=" + c.getPointsTotal(p), c.getPointsTotal(p) == 1);
            check(label + " points left==1 " + cls + " actual=" + c.getPointsLeft(p), c.getPointsLeft(p) == 1);
            check(label + " practice==0 " + cls, c.getPoints(p, PRACTICE_SOURCE) == 0);
            check(label + " no class tag " + cls, !p.getTags().contains("pvp_class_" + cls));
        }
        check(label + " no trial snapshot", !TrainingSkillTrial.hasSnapshot(p));
    }

    private static void assertSingleClass(ServerPlayer p, String expected, int expectedTotal, int expectedLeft, String label) {
        for (String cls : CLASSES) {
            Category c = cat(cls);
            if (cls.equals(expected)) {
                check(label + " active category visible " + cls, c.isUnlocked(p));
                check(label + " active root unlocked " + cls, rootUnlocked(p, cls));
                check(label + " active class tag " + cls, p.getTags().contains("pvp_class_" + cls));
                check(label + " total==" + expectedTotal + " actual=" + c.getPointsTotal(p), c.getPointsTotal(p) == expectedTotal);
                check(label + " left==" + expectedLeft + " actual=" + c.getPointsLeft(p), c.getPointsLeft(p) == expectedLeft);
            } else {
                check(label + " other category locked " + cls, !c.isUnlocked(p));
                check(label + " other root locked " + cls, !rootUnlocked(p, cls));
                check(label + " no other class tag " + cls, !p.getTags().contains("pvp_class_" + cls));
            }
        }
    }

    private static void pad(ServerLevel w, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                w.setBlockAndUpdate(new BlockPos(x + dx, y - 1, z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int h = 0; h < 4; h++) {
                    w.setBlockAndUpdate(new BlockPos(x + dx, y + h, z + dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !Boolean.getBoolean(FLAG)) return;
        Minecraft mc = Minecraft.getInstance();
        if (finished) {
            if (++grace == 4 && passed) {
                try (var pic = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    pic.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"), "classtrial-qa-final.png"));
                } catch (Exception ex) {
                    LOG.error("CLASSSKILLS_TRIAL_QA_FAIL screenshot", ex);
                }
            }
            if (grace >= 10) mc.stop();
            return;
        }
        if (armed || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (!"VfxTester".equals(mc.player.getScoreboardName())) return;
        String dir = mc.gameDirectory.getAbsolutePath().replace('\\', '/').toLowerCase(Locale.ROOT);
        String out = System.getProperty("taotie.vfx.capture", "");
        if (!dir.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-") || out.isBlank()) return;
        if (mc.getSingleplayerServer().getPlayerList().getPlayerCount() == 1) armed = true;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (!armed || finished || e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        if (!s.isSingleplayer() || s.getPlayerList().getPlayerCount() != 1) return;
        ServerPlayer p = s.getPlayerList().getPlayers().get(0);
        if (!"VfxTester".equals(p.getScoreboardName())) return;

        try {
            int n = ++tick;
            ServerLevel train = s.getLevel(TRAINING_DIM);
            ServerLevel lobby = s.overworld();

            if (stage == 0 && n == 10) {
                check("training_ground dim loaded", train != null);
                check("pvp_skills categories loaded", CLASSES.stream().allMatch(c -> SkillsAPI.getCategory(new ResourceLocation("pvp_skills", c)).isPresent()));
                check("KubeJS resetskills command loaded", s.getCommands().getDispatcher().getRoot().getChild("resetskills") != null);
                sys(s, "gamemode adventure @a");
                sys(s, "gamerule doMobSpawning false");
                sys(s, "scoreboard objectives add alba dummy");
                sys(s, "scoreboard players set #state alba 0");
                pad(lobby, 0, 81, 0);
                pad(train, 0, 81, 0);
                p.teleportTo(lobby, 0.5, 81, 0.5, 0, 0);
                sys(s, "resetskills VfxTester");
                assertCleanUnclassed(p, "initial");
                stage = 1;
                stageAt = n;
                return;
            }

            // Stage 1: Exact user bug repro (unclassed + stale pvp_class_warrior tag -> points first -> click Mage)
            // PLUS all 4 classes: points first -> pick class (both set 30 and add 5)
            if (stage == 1 && n - stageAt >= 4) {
                p.teleportTo(train, 0.5, 81, 0.5, 0, 0);

                // Exact repro: stale pvp_class_warrior tag without root_warrior -> set 30 -> click root_mage
                p.addTag("pvp_class_warrior");
                runTrainSkills(p, "set 30");
                check("stale tag cleaned on unclassed set 30", !p.getTags().contains("pvp_class_warrior"));
                clickSkill(p, "mage", "root_mage");
                assertSingleClass(p, "mage", 30, 29, "repro-stale-warrior-then-mage");
                String mageChild = findUnlockableChild(p, "mage");
                clickSkill(p, "mage", mageChild);
                assertSingleClass(p, "mage", 30, 28, "repro-mage-child");
                // Leave training dim -> exact restore to clean unclassed 1 pt
                p.teleportTo(lobby, 0.5, 81, 0.5, 0, 0);
                assertCleanUnclassed(p, "restore-after-repro");

                // All 4 classes: points first -> pick class (both add 5 and set 30)
                for (String cls : CLASSES) {
                    p.teleportTo(train, 0.5, 81, 0.5, 0, 0);
                    runTrainSkills(p, "add 5");
                    check("points-first add 5 total==6 " + cls, cat(cls).getPointsTotal(p) == 6 && cat(cls).getPointsLeft(p) == 6);
                    clickSkill(p, cls, "root_" + cls);
                    assertSingleClass(p, cls, 6, 5, "points-first-add5-" + cls);
                    runTrainSkills(p, "set 30");
                    assertSingleClass(p, cls, 30, 29, "points-first-upgrade30-" + cls);
                    String child = findUnlockableChild(p, cls);
                    clickSkill(p, cls, child);
                    assertSingleClass(p, cls, 30, 28, "points-first-child-" + cls);
                    p.teleportTo(lobby, 0.5, 81, 0.5, 0, 0);
                    assertCleanUnclassed(p, "points-first-restore-" + cls);
                }

                stage = 2;
                stageAt = n;
                return;
            }

            // Stage 2: All 4 classes — pick class FIRST (with real crystal points!) -> enter training -> add/set -> switch via reset -> leave restores EXACT real class & crystal points!
            if (stage == 2 && n - stageAt >= 4) {
                for (String cls : CLASSES) {
                    sys(s, "resetskills VfxTester");
                    clickSkill(p, cls, "root_" + cls);
                    // Simulate 2 real skill crystal points (puffish_skills:commands)
                    cat(cls).addPoints(p, CMD_SOURCE, 2);
                    assertSingleClass(p, cls, 3, 2, "pre-real-" + cls);

                    p.teleportTo(train, 0.5, 81, 0.5, 0, 0);
                    // Verify set 30 yields EXACT 30 total (not 30+2=32!)
                    runTrainSkills(p, "set 30");
                    assertSingleClass(p, cls, 30, 29, "class-first-set30-exact-" + cls);
                    runTrainSkills(p, "add 5");
                    assertSingleClass(p, cls, 35, 34, "class-first-add5-" + cls);
                    String child = findUnlockableChild(p, cls);
                    clickSkill(p, cls, child);
                    assertSingleClass(p, cls, 35, 33, "class-first-child-" + cls);

                    // Trial another class via in-training reset (mage if not mage, else warrior)
                    String alt = "mage".equals(cls) ? "warrior" : "mage";
                    runTrainSkills(p, "reset");
                    runTrainSkills(p, "set 11");
                    clickSkill(p, alt, "root_" + alt);
                    assertSingleClass(p, alt, 11, 10, "class-first-switch-" + cls + "-to-" + alt);

                    // Leave training ground -> MUST restore exact pre-trial class + 2 crystal points (total 3, left 2)
                    p.teleportTo(lobby, 0.5, 81, 0.5, 0, 0);
                    assertSingleClass(p, cls, 3, 2, "class-first-restore-" + cls);
                    check("crystal source preserved " + cls, cat(cls).getPoints(p, CMD_SOURCE) == 2);
                    check("practice source zeroed " + cls, cat(cls).getPoints(p, PRACTICE_SOURCE) == 0);
                    check("child skill reverted " + cls, cat(cls).getSkill(child).orElseThrow().getState(p) != Skill.State.UNLOCKED);
                    check("snapshot cleared " + cls, !TrainingSkillTrial.hasSnapshot(p));
                }

                // Set up real Warrior (with 2 crystal pts) for lifecycle tests (stages 3..6)
                sys(s, "resetskills VfxTester");
                clickSkill(p, "warrior", "root_warrior");
                cat("warrior").addPoints(p, CMD_SOURCE, 2);
                assertSingleClass(p, "warrior", 3, 2, "lifecycle-baseline-warrior");

                stage = 3;
                stageAt = n;
                return;
            }

            // Stage 3: Disconnect / unclean crash relog inside training_ground & clean logout
            if (stage == 3 && n - stageAt >= 4) {
                p.teleportTo(train, 0.5, 81, 0.5, 0, 0);
                runTrainSkills(p, "reset");
                runTrainSkills(p, "set 30");
                clickSkill(p, "mage", "root_mage");
                assertSingleClass(p, "mage", 30, 29, "pre-crash-relog-mage");

                // Unclean crash relog WHILE STILL INSIDE training_ground: fire PlayerLoggedInEvent
                MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
                assertSingleClass(p, "warrior", 3, 2, "unclean-relog-in-training-restores-warrior");
                check("unclean relog cleared snapshot", !TrainingSkillTrial.hasSnapshot(p));

                // Clean logout while in trial: fire PlayerLoggedOutEvent, then simulate reconnect via PlayerLoggedInEvent
                runTrainSkills(p, "reset");
                runTrainSkills(p, "set 30");
                clickSkill(p, "archer", "root_archer");
                assertSingleClass(p, "archer", 30, 29, "pre-clean-logout-archer");
                MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
                check("clean logout cleared snapshot", !TrainingSkillTrial.hasSnapshot(p));
                check("clean logout restored warrior root & points before save",
                    cat("warrior").isUnlocked(p) && rootUnlocked(p, "warrior")
                    && cat("warrior").getPointsTotal(p) == 3 && cat("warrior").getPointsLeft(p) == 2
                    && cat("warrior").getPoints(p, PRACTICE_SOURCE) == 0);
                MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
                assertSingleClass(p, "warrior", 3, 2, "clean-logout-relog-restores-warrior");

                // Re-entry after logout/restore works cleanly
                runTrainSkills(p, "add 5");
                assertSingleClass(p, "warrior", 8, 7, "reentry-after-logout-add5");
                runTrainSkills(p, "reset silent");
                assertSingleClass(p, "warrior", 3, 2, "reset-silent-restores-real-warrior");
                // Second reset silent without snapshot must NOT wipe real Warrior!
                runTrainSkills(p, "reset silent");
                assertSingleClass(p, "warrior", 3, 2, "second-reset-silent-preserves-warrior");

                stage = 4;
                stageAt = n;
                return;
            }

            // Stage 4: Match start (#state alba = 1) restores trial automatically
            if (stage == 4 && n - stageAt >= 4) {
                runTrainSkills(p, "reset");
                runTrainSkills(p, "set 30");
                clickSkill(p, "support", "root_support");
                assertSingleClass(p, "support", 30, 29, "pre-match-start-support");
                sys(s, "scoreboard players set #state alba 1");
                stage = 5;
                stageAt = n;
                return;
            }

            if (stage == 5 && n - stageAt >= 25) {
                assertSingleClass(p, "warrior", 3, 2, "match-start-restores-warrior");
                check("match-start cleared snapshot", !TrainingSkillTrial.hasSnapshot(p));
                sys(s, "scoreboard players set #state alba 0");
                stage = 6;
                stageAt = n;
                return;
            }

            // Stage 6: Real death & respawn inside training_ground restores pre-trial Warrior
            if (stage == 6 && n - stageAt >= 4) {
                p.teleportTo(train, 0.5, 81, 0.5, 0, 0);
                runTrainSkills(p, "reset");
                runTrainSkills(p, "set 30");
                clickSkill(p, "mage", "root_mage");
                assertSingleClass(p, "mage", 30, 29, "pre-death-mage");
                // Trigger real lethal damage; if aureliatraining cancels death in training_ground,
                // stage 7 still exercises real PlayerList.respawn (Clone + Respawn events).
                p.setHealth(1.0f);
                p.hurt(p.damageSources().genericKill(), 1000.0f);
                stage = 7;
                stageAt = n;
                return;
            }

            if (stage == 7) {
                if (n - stageAt == 5) {
                    if (p.isDeadOrDying()) {
                        ServerPlayer respawned = s.getPlayerList().respawn(p, false);
                        check("player respawned alive after death", respawned.isAlive());
                    } else if (TrainingSkillTrial.hasSnapshot(p)) {
                        // Death was canceled by aureliatraining protection; exercise real Clone + Respawn restoration.
                        ServerPlayer respawned = s.getPlayerList().respawn(p, false);
                        check("player respawned alive via clone/respawn", respawned.isAlive());
                    }
                    return;
                }
                if (p.isDeadOrDying() || n - stageAt < 8) return;
                assertSingleClass(p, "warrior", 3, 2, "death-respawn-restores-warrior");
                check("death-respawn cleared snapshot", !TrainingSkillTrial.hasSnapshot(p));
                stage = 8;
                stageAt = n;
                return;
            }

            // Stage 8: /resetskillsall discards obsolete trial snapshot & stale tag login cleanup
            if (stage == 8 && n - stageAt >= 4) {
                p.teleportTo(train, 0.5, 81, 0.5, 0, 0);
                runTrainSkills(p, "set 30");
                check("snapshot present before resetskillsall", TrainingSkillTrial.hasSnapshot(p));
                sys(s, "resetskillsall");
                check("resetskillsall discarded snapshot", !TrainingSkillTrial.hasSnapshot(p));
                p.teleportTo(lobby, 0.5, 81, 0.5, 0, 0);
                assertCleanUnclassed(p, "post-resetskillsall-no-resurrection");

                // Stale tag login cleanup (no /trainskills involved)
                p.addTag("pvp_class_warrior");
                MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
                check("login cleans orphaned pvp_class_warrior tag", !p.getTags().contains("pvp_class_warrior"));
                clickSkill(p, "mage", "root_mage");
                assertSingleClass(p, "mage", 1, 0, "post-orphan-login-mage-unlocks");

                // Verify ClassSkillsAPI slots stay clean
                check("active slots clean", ClassSkillsAPI.getEquippedCount(p) == 0);

                passed = true;
                LOG.info("CLASSSKILLS_TRIAL_QA_PASS checks={} scope=integrated-kubejs-puffish-datapack", checks);
                finished = true;
            }
        } catch (Throwable ex) {
            LOG.error("CLASSSKILLS_TRIAL_QA_FAIL stage={} tick={} checks={}", stage, tick, checks, ex);
            finished = true;
        }
    }
}
