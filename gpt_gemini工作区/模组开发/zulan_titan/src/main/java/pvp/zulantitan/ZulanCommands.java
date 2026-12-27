package pvp.zulantitan;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.zulantitan.entity.ZulanTitanEntity;

import java.util.Comparator;
import java.util.List;

/**
 * /zulantitan 召唤与调试命令（OP 权限 2）：
 * - /zulantitan summon
 * - /zulantitan aggro
 * - /zulantitan reset
 * - /zulantitan give (给予微型召唤器 + 祖蓝反应核，便于测试)
 * - /zulantitan skill <charge_dash|ground_punch|light_sweep|gravity_pull|deploy_orbs|overload|exposed|adaptive|death>
 */
public final class ZulanCommands {
    private ZulanCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("zulantitan")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("summon").executes(ZulanCommands::summon))
            .then(Commands.literal("aggro").executes(ZulanCommands::aggroNearest))
            .then(Commands.literal("reset").executes(ZulanCommands::resetNearest))
            .then(Commands.literal("give").executes(ZulanCommands::giveRewards))
            .then(Commands.literal("skill")
                .then(Commands.argument("name", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String s : new String[]{
                            "charge_dash", "ground_punch", "light_sweep", "gravity_pull",
                            "deploy_orbs", "overload", "exposed", "adaptive", "death"
                        }) {
                            builder.suggest(s);
                        }
                        return builder.buildFuture();
                    })
                    .executes(ZulanCommands::triggerSkill)))
        );
    }

    private static int summon(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        ZulanTitanEntity titan = ZulanTitanMod.ZULAN_TITAN.get().create(level);
        if (titan == null) return 0;
        titan.moveTo(pos.x, pos.y, pos.z, src.getRotation().y, 0.0F);
        titan.yBodyRot = src.getRotation().y;
        titan.yHeadRot = src.getRotation().y;
        titan.setHomePos(pos);
        level.addFreshEntity(titan);
        src.sendSuccess(() -> Component.literal("[ZulanTitan] 已在当前位置召唤沉眠态祖蓝泰坦（攻击后进入敌对状态）"), true);
        return 1;
    }

    private static int giveRewards(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        if (!(src.getEntity() instanceof ServerPlayer player)) {
            src.sendFailure(Component.literal("[ZulanTitan] 该指令需要由玩家执行"));
            return 0;
        }
        player.getInventory().add(new ItemStack(ZulanTitanMod.ZULAN_MINI_SUMMONER.get()));
        player.getInventory().add(new ItemStack(ZulanTitanMod.ZULAN_REACTOR_CORE.get()));
        src.sendSuccess(() -> Component.literal("[ZulanTitan] 已发放：祖蓝微型召唤器 + 祖蓝反应核"), true);
        return 1;
    }

    private static ZulanTitanEntity findNearest(CommandSourceStack src) {
        Vec3 p = src.getPosition();
        AABB box = new AABB(p.x - 64, p.y - 32, p.z - 64, p.x + 64, p.y + 32, p.z + 64);
        List<ZulanTitanEntity> list = src.getLevel().getEntitiesOfClass(ZulanTitanEntity.class, box);
        return list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private static int aggroNearest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ZulanTitanEntity titan = findNearest(src);
        if (titan == null) {
            src.sendFailure(Component.literal("[ZulanTitan] 附近 64 格内未找到祖蓝泰坦"));
            return 0;
        }
        LivingEntity target = src.getEntity() instanceof LivingEntity le ? le : null;
        titan.forceAwakenAndAggro(target);
        src.sendSuccess(() -> Component.literal("[ZulanTitan] 已唤醒祖蓝泰坦并进入敌对警戒态"), true);
        return 1;
    }

    private static int resetNearest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ZulanTitanEntity titan = findNearest(src);
        if (titan == null) {
            src.sendFailure(Component.literal("[ZulanTitan] 附近 64 格内未找到祖蓝泰坦"));
            return 0;
        }
        titan.resetToDormant();
        src.sendSuccess(() -> Component.literal("[ZulanTitan] 已重置祖蓝泰坦为满血沉眠中立态"), true);
        return 1;
    }

    private static int triggerSkill(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ZulanTitanEntity titan = findNearest(src);
        if (titan == null) {
            src.sendFailure(Component.literal("[ZulanTitan] 附近 64 格内未找到祖蓝泰坦"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        LivingEntity target = src.getEntity() instanceof LivingEntity le ? le : null;
        boolean ok = titan.debugTriggerSkill(name, target);
        if (!ok) {
            src.sendFailure(Component.literal("[ZulanTitan] 未知技能或状态名: " + name));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("[ZulanTitan] 已触发: " + name), true);
        return 1;
    }
}
