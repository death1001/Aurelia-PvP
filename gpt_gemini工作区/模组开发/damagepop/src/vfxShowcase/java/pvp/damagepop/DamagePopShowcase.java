package pvp.damagepop;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Opt-in QA showcase harness (-PdamagepopShowcase). Never included in release builds.
@Mod.EventBusSubscriber(modid = DamagePopMod.MOD_ID, value = Dist.CLIENT)
public final class DamagePopShowcase {
    private static final String OUT_DIR = System.getProperty("taotie.vfx.capture", "");
    private static volatile String pendingShot;
    private static volatile boolean firstPerson = true;
    private static volatile boolean finished = false;
    private static volatile boolean injectPvpSidebar = false;
    private static volatile boolean clearPvpSidebar = false;

    private static int tick = -60;
    private static Husk targetWarrior;
    private static Zombie targetMage;

    private DamagePopShowcase() {}

    private static void place(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
    }

    private static void sendHit(
        ServerPlayer player,
        int targetId,
        double x,
        double y,
        double z,
        float amount,
        DamageKind kind,
        boolean crit,
        String source,
        String target
    ) {
        DamagePopNetwork.sendToPlayer(player, new DamagePopNetwork.S2CPopupPacket(
            targetId, x, y, z, amount, (byte) kind.ordinal(), crit, false, true, source, target
        ));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (OUT_DIR.isBlank() || event.phase != TickEvent.Phase.END || event.getServer().getPlayerCount() == 0) {
            return;
        }
        ServerPlayer p = event.getServer().getPlayerList().getPlayers().get(0);
        var w = p.serverLevel();
        tick++;

        switch (tick) {
            case 20 -> {
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.setHoverName(Component.literal("青龙偃月刀"));
                p.getInventory().selected = 0;
                p.getInventory().setItem(0, sword);
                p.inventoryMenu.broadcastChanges();

                w.setDayTime(6000);
                w.setWeatherParameters(12000, 0, false, false);
                for (int x = -14; x <= 14; x++) {
                    for (int z = -10; z <= 20; z++) {
                        w.setBlockAndUpdate(new BlockPos(x, 159, z), Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
                place(p, 0.5, 160.0, 0.5, 0.0f, 3.0f);

                targetWarrior = EntityType.HUSK.create(w);
                if (targetWarrior != null) {
                    targetWarrior.setPos(0.5, 160.0, 6.0);
                    targetWarrior.setNoAi(true);
                    targetWarrior.setCustomName(Component.literal("敌方战士"));
                    targetWarrior.setCustomNameVisible(true);
                    var maxHp = targetWarrior.getAttribute(Attributes.MAX_HEALTH);
                    if (maxHp != null) maxHp.setBaseValue(500.0D);
                    targetWarrior.setHealth(500.0f);
                    w.addFreshEntity(targetWarrior);
                }

                targetMage = EntityType.ZOMBIE.create(w);
                if (targetMage != null) {
                    targetMage.setPos(-1.6, 160.0, 6.6);
                    targetMage.setNoAi(true);
                    targetMage.setCustomName(Component.literal("敌方法师"));
                    targetMage.setCustomNameVisible(true);
                    var maxHp = targetMage.getAttribute(Attributes.MAX_HEALTH);
                    if (maxHp != null) maxHp.setBaseValue(500.0D);
                    targetMage.setHealth(500.0f);
                    w.addFreshEntity(targetMage);
                }
                firstPerson = true;
            }
            case 110 -> {
                // Real server-side melee damage event (triggers DamageTrackerEvents -> packet -> 3D + Feed)
                if (targetWarrior != null) {
                    targetWarrior.hurt(w.damageSources().playerAttack(p), 8.5f);
                }
            }
            case 114 -> {
                // Big physical crit right beside it
                if (targetWarrior != null) {
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        24.6f, DamageKind.PHYSICAL, true, "青龙偃月刀", "敌方战士");
                }
            }
            case 118 -> pendingShot = "01_physical_and_crit.png";

            case 145 -> {
                // Magic, Magic Crit, Fire, and 3-hit rapid combo
                if (targetMage != null) {
                    sendHit(p, targetMage.getId(), targetMage.getX(), targetMage.getY() + targetMage.getBbHeight() * 0.92D, targetMage.getZ(),
                        16.4f, DamageKind.MAGIC, false, "贯穿长杖", "敌方法师");
                }
            }
            case 147 -> {
                if (targetMage != null) {
                    sendHit(p, targetMage.getId(), targetMage.getX(), targetMage.getY() + targetMage.getBbHeight() * 0.92D, targetMage.getZ(),
                        28.5f, DamageKind.MAGIC, true, "贯穿长杖", "敌方法师");
                }
            }
            case 149 -> {
                if (targetWarrior != null) {
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        6.2f, DamageKind.FIRE, false, "炎阳法印", "敌方战士");
                }
            }
            case 151, 153, 155 -> {
                // 3 rapid hits from 逐星连弩 -> should merge into x3 combo row!
                if (targetWarrior != null) {
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        7.5f, DamageKind.PHYSICAL, false, "逐星连弩", "敌方战士");
                }
            }
            case 159 -> pendingShot = "02_magic_and_combo.png";

            case 185 -> {
                // Add BOTH beneficial and harmful potion effects -> 2 rows of icons in top-right!
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
                if (targetWarrior != null) {
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        19.2f, DamageKind.LIGHTNING, false, "雷霆法杖", "敌方战士");
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        31.0f, DamageKind.PHYSICAL, true, "誓约胜利之剑", "敌方战士");
                }
            }
            case 191 -> pendingShot = "03_potion_avoidance.png";

            case 210 -> {
                // Activate PvpBattle sidebar simultaneously with potions & damage feed!
                injectPvpSidebar = true;
                if (targetMage != null) {
                    sendHit(p, targetMage.getId(), targetMage.getX(), targetMage.getY() + targetMage.getBbHeight() * 0.92D, targetMage.getZ(),
                        22.8f, DamageKind.MAGIC, true, "凝视法杖", "敌方法师");
                }
            }
            case 216 -> pendingShot = "04_pvpbattle_sidebar_avoidance.png";

            case 238 -> {
                clearPvpSidebar = true;
                p.removeAllEffects();
                firstPerson = false;
                place(p, 0.5, 160.0, -1.5, 0.0f, 5.0f);
            }
            case 252 -> {
                if (targetWarrior != null && targetMage != null) {
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        12.0f, DamageKind.PHYSICAL, false, "青龙偃月刀", "敌方战士");
                    sendHit(p, targetWarrior.getId(), targetWarrior.getX(), targetWarrior.getY() + targetWarrior.getBbHeight() * 0.92D, targetWarrior.getZ(),
                        29.5f, DamageKind.PHYSICAL, true, "青龙偃月刀", "敌方战士");
                    sendHit(p, targetMage.getId(), targetMage.getX(), targetMage.getY() + targetMage.getBbHeight() * 0.92D, targetMage.getZ(),
                        18.4f, DamageKind.MAGIC, false, "贯穿长杖", "敌方法师");
                }
            }
            case 257 -> pendingShot = "05_third_person_scale.png";
            case 270 -> finished = true;
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (OUT_DIR.isBlank() || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        if (injectPvpSidebar) {
            injectPvpSidebar = false;
            trySyncPvpBattle(true);
        }
        if (clearPvpSidebar) {
            clearPvpSidebar = false;
            trySyncPvpBattle(false);
        }

        CameraType desired = firstPerson ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
        if (mc.options.getCameraType() != desired) {
            mc.options.setCameraType(desired);
        }

        String shot = pendingShot;
        if (shot != null) {
            pendingShot = null;
            Screenshot.grab(
                new File(OUT_DIR),
                shot,
                mc.getMainRenderTarget(),
                msg -> System.out.println("[DamagePopShowcase] Captured " + shot + " mode=" + mc.options.graphicsMode().get())
            );
        }
        if (finished) {
            mc.stop();
        }
    }

    private static void trySyncPvpBattle(boolean active) {
        try {
            Class<?> clientCls = Class.forName("pvp.pvpbattle.PvpBattleClient");
            Class<?> pktCls = Class.forName("pvp.pvpbattle.PvpBattleMod$S2CSyncBattlePacket");
            Method handleSync = clientCls.getMethod("handleSync", pktCls);
            Constructor<?> ctor = pktCls.getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            Object pkt = ctor.newInstance(
                active ? 3 : 0,   // MODE_SHRINKING vs MODE_IDLE
                2, 5, 1800,
                true,
                0.0D, 0.0D, 180.0D,
                0.0D, 0.0D, 90.0D,
                2.0D,
                12, 3, 3, 3, 3,
                4,
                "",
                List.of(),
                List.of(),
                0,
                List.of()
            );
            handleSync.invoke(null, pkt);
        } catch (Throwable t) {
            System.out.println("[DamagePopShowcase] PvpBattle sync skipped: " + t.getMessage());
        }
    }
}
