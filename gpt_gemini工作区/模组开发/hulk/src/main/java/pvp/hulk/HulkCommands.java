package pvp.hulk;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hulk.ability.HulkAbilities;
import pvp.hulk.entity.HulkEntity;
import pvp.hulk.network.HulkStatePacket;

import java.util.List;

/**
 * OP 调试与验收指令：
 *  - /hulk spawn                      生成一只野生浩克
 *  - /hulk transform on|off           快速切换浩克变身状态
 *  - /hulk anim <attack|smash|roar|jump>  预览自身（变身时）或附近浩克实体的技能动作
 *  - /hulk cooldown reset             重置浩克技能冷却
 */
@Mod.EventBusSubscriber(modid = HulkMod.MODID)
public final class HulkCommands {
    private HulkCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hulk")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel sl = sp.serverLevel();
                    HulkEntity entity = HulkMod.HULK.get().create(sl);
                    if (entity == null) return 0;
                    var pos = sp.position().add(sp.getLookAngle().multiply(3.0D, 0.0D, 3.0D));
                    entity.moveTo(pos.x, sp.getY(), pos.z, sp.getYRot() + 180.0F, 0.0F);
                    sl.addFreshEntity(entity);
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已生成野生成体浩克。"), false);
                    return 1;
                }))
                .then(Commands.literal("transform")
                        .then(Commands.literal("on").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            HulkAbilities.setCommandTransformed(sp, true);
                            ctx.getSource().sendSuccess(() -> Component.literal("§a已开启浩克变身（调试模式）。"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            HulkAbilities.setCommandTransformed(sp, false);
                            ctx.getSource().sendSuccess(() -> Component.literal("§e已解除浩克变身。"), false);
                            return 1;
                        })))
                .then(Commands.literal("cooldown")
                        .then(Commands.literal("reset").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            HulkAbilities.resetCooldowns(sp);
                            ctx.getSource().sendSuccess(() -> Component.literal("§a已重置浩克技能冷却。"), false);
                            return 1;
                        })))
                .then(Commands.literal("anim")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            String name = StringArgumentType.getString(ctx, "name").toLowerCase();
                            int act;
                            int dur;
                            switch (name) {
                                case "attack" -> { act = HulkStatePacket.ACTION_ATTACK; dur = 18; }
                                case "smash"  -> { act = HulkStatePacket.ACTION_SMASH; dur = 30; }
                                case "roar"   -> { act = HulkStatePacket.ACTION_ROAR; dur = 43; }
                                case "jump"   -> { act = HulkStatePacket.ACTION_SUPER_JUMP; dur = 30; }
                                default -> {
                                    ctx.getSource().sendFailure(Component.literal("支持动作: attack / smash / roar / jump"));
                                    return 0;
                                }
                            }
                            if (HulkAbilities.isTransformed(sp)) {
                                HulkAbilities.triggerSkillAnim(sp, act, dur);
                            } else {
                                List<HulkEntity> nearby = sp.serverLevel().getEntitiesOfClass(
                                        HulkEntity.class, sp.getBoundingBox().inflate(16.0D));
                                for (HulkEntity h : nearby) h.startAction(act, dur);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("§a已触发动作：" + name), false);
                            return 1;
                        }))));
    }
}
