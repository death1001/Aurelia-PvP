package pvp.saiyan;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import pvp.saiyan.ability.SaiyanManager;
import pvp.saiyan.ability.SaiyanPlayerData;

/**
 * 赛亚人模组调试与验收指令（严格权限等级 2，不绕过正式服权限）：
 *  - /saiyan give               发放赛亚人变身器与月光
 *  - /saiyan form <0..5>        直接切换形态（0=普通, 1=基础, 2=超一, 3=超二, 4=超三, 5=超四）
 *  - /saiyan rage <0..100>      设置当前怒气百分比
 *  - /saiyan resetcd            清空所有冷却并重置超四 X 次数
 *  - /saiyan cast <v|b|r|z|x|c> 触发当前形态对应键位技能（用于自动化/单人验收）
 *  - /saiyan status             输出当前形态、动作、怒气、Buff 状态
 */
public final class SaiyanCommands {
    private SaiyanCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("saiyan")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("give").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    sp.getInventory().add(new ItemStack(SaiyanMod.SAIYAN_MORPHER.get()));
                    sp.getInventory().add(new ItemStack(SaiyanMod.MOONLIGHT.get(), 4));
                    ctx.getSource().sendSuccess(() -> Component.literal("§6已发放【赛亚人变身器】与 4 个【月光】"), false);
                    return 1;
                }))
                .then(Commands.literal("form")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 5))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    int lvl = IntegerArgumentType.getInteger(ctx, "level");
                                    SaiyanForm target = SaiyanForm.byLevel(lvl);
                                    SaiyanManager.adminSetForm(sp, target);
                                    ctx.getSource().sendSuccess(() -> Component.literal("§e已切换至形态：" + target.displayName), false);
                                    return 1;
                                })))
                .then(Commands.literal("rage")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    int pct = IntegerArgumentType.getInteger(ctx, "percent");
                                    SaiyanManager.adminSetRage(sp, pct);
                                    ctx.getSource().sendSuccess(() -> Component.literal("§6已设置怒气为 " + pct + "%"), false);
                                    return 1;
                                })))
                .then(Commands.literal("resetcd").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    SaiyanManager.adminResetCooldowns(sp);
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已清空所有赛亚人技能冷却"), false);
                    return 1;
                }))
                .then(Commands.literal("cast")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    String k = StringArgumentType.getString(ctx, "key").toLowerCase();
                                    int slot = switch (k) {
                                        case "v" -> 0;
                                        case "b" -> 1;
                                        case "r" -> 2;
                                        case "z" -> 3;
                                        case "x" -> 4;
                                        case "c" -> 5;
                                        default -> -1;
                                    };
                                    if (slot < 0) {
                                        ctx.getSource().sendFailure(Component.literal("无效键位，请使用 v/b/r/z/x/c"));
                                        return 0;
                                    }
                                    boolean ok = SaiyanManager.tryCastSlot(sp, slot);
                                    return ok ? 1 : 0;
                                })))
                .then(Commands.literal("status").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    SaiyanPlayerData d = SaiyanManager.getData(sp);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "§6[Saiyan] 形态=%s 动作=%s 怒气=%d%%(half=%d) seq=%d fly=%s",
                            d.form.displayName, d.action.name(),
                            SaiyanMath.rageDisplayPercent(d.rageHalf), d.rageHalf, d.seq, d.flying)), false);
                    return 1;
                })));
    }
}
