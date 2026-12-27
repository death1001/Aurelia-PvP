package pvp.whitenight;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.whitenight.entity.VesperCantorEntity;

import java.util.Comparator;
import java.util.List;

/**
 * /whitenight 召唤与调试命令（OP 权限 2）：
 * - /whitenight summon
 * - /whitenight aggro
 * - /whitenight reset
 * - /whitenight phase2
 * - /whitenight skill <sword_attack|holy_verdict|guard|guard_counter|guard_fail|sword_prison|sword_hunt|sword_convergence|phase_transition|stagger|death>
 */
public final class WhiteNightCommands {
    private WhiteNightCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("whitenight")
            .requires(src -> src.hasPermission(2))
            .then(Commands.literal("summon").executes(WhiteNightCommands::summon))
            .then(Commands.literal("aggro").executes(WhiteNightCommands::aggroNearest))
            .then(Commands.literal("reset").executes(WhiteNightCommands::resetNearest))
            .then(Commands.literal("phase2").executes(WhiteNightCommands::forcePhase2))
            .then(Commands.literal("skill")
                .then(Commands.argument("name", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String s : new String[]{
                            "rift","step","six_flash","sword_attack", "holy_verdict", "guard", "guard_counter", "guard_fail",
                            "sword_prison", "sword_hunt", "sword_convergence",
                            "phase_transition", "stagger", "death"
                        }) {
                            builder.suggest(s);
                        }
                        return builder.buildFuture();
                    })
                    .executes(WhiteNightCommands::triggerSkill)))
        );
    }

    private static int summon(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        VesperCantorEntity boss = WhiteNightMod.VESPER_CANTOR.get().create(level);
        if (boss == null) return 0;
        boss.moveTo(pos.x, pos.y, pos.z, src.getRotation().y, 0.0F);
        boss.yBodyRot = src.getRotation().y;
        boss.yHeadRot = src.getRotation().y;
        boss.setHomePos(pos);
        level.addFreshEntity(boss);
        src.sendSuccess(() -> Component.literal("[WhiteNight] 已在当前位置召唤沉眠中立态「白夜·圣骸骑士」（玩家攻击后进入敌对状态）"), true);
        return 1;
    }

    private static VesperCantorEntity findNearest(CommandSourceStack src) {
        Vec3 p = src.getPosition();
        AABB box = new AABB(p.x - 64, p.y - 32, p.z - 64, p.x + 64, p.y + 32, p.z + 64);
        List<VesperCantorEntity> list = src.getLevel().getEntitiesOfClass(VesperCantorEntity.class, box);
        return list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private static int aggroNearest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VesperCantorEntity boss = findNearest(src);
        if (boss == null) {
            src.sendFailure(Component.literal("[WhiteNight] 附近 64 格内未找到白夜·圣骸骑士"));
            return 0;
        }
        LivingEntity target = src.getEntity() instanceof LivingEntity le ? le : null;
        boss.forceAwakenAndAggro(target);
        src.sendSuccess(() -> Component.literal("[WhiteNight] 已唤醒白夜·圣骸骑士并进入敌对警戒态"), true);
        return 1;
    }

    private static int resetNearest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VesperCantorEntity boss = findNearest(src);
        if (boss == null) {
            src.sendFailure(Component.literal("[WhiteNight] 附近 64 格内未找到白夜·圣骸骑士"));
            return 0;
        }
        boss.resetToDormant();
        src.sendSuccess(() -> Component.literal("[WhiteNight] 已重置白夜·圣骸骑士为满血一阶段沉眠中立态"), true);
        return 1;
    }

    private static int forcePhase2(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VesperCantorEntity boss = findNearest(src);
        if (boss == null) {
            src.sendFailure(Component.literal("[WhiteNight] 附近 64 格内未找到白夜·圣骸骑士"));
            return 0;
        }
        boss.debugTriggerSkill("phase_transition", src.getEntity() instanceof LivingEntity le ? le : null);
        src.sendSuccess(() -> Component.literal("[WhiteNight] 已触发二阶段「无冕圣骸」转换"), true);
        return 1;
    }

    private static int triggerSkill(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VesperCantorEntity boss = findNearest(src);
        if (boss == null) {
            src.sendFailure(Component.literal("[WhiteNight] 附近 64 格内未找到白夜·圣骸骑士"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        LivingEntity target = src.getEntity() instanceof LivingEntity le ? le : null;
        boolean ok = boss.debugTriggerSkill(name, target);
        if (!ok) {
            src.sendFailure(Component.literal("[WhiteNight] 未知或当前条件下无法执行的技能: " + name));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("[WhiteNight] 已触发: " + name), true);
        return 1;
    }
}
