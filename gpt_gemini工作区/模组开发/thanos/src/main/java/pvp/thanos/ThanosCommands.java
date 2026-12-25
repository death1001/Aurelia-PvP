package pvp.thanos;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.thanos.ability.ThanosAbilities;
import pvp.thanos.entity.ThanosEntity;
import pvp.thanos.network.ThanosStatePacket;

import java.util.List;

/**
 * OP 调试与验收指令（严格保持权限 >= 2）：
 *  - /thanos spawn
 *  - /thanos transform on|off
 *  - /thanos cooldown reset
 *  - /thanos anim <attack|beam|blink|snap>
 */
@Mod.EventBusSubscriber(modid = ThanosMod.MODID)
public final class ThanosCommands {
    private ThanosCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("thanos")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel sl = sp.serverLevel();
                    ThanosEntity entity = ThanosMod.THANOS.get().create(sl);
                    if (entity == null) return 0;
                    var pos = sp.position().add(sp.getLookAngle().multiply(3.5D, 0.0D, 3.5D));
                    entity.moveTo(pos.x, sp.getY(), pos.z, sp.getYRot() + 180.0F, 0.0F);
                    sl.addFreshEntity(entity);
                    ctx.getSource().sendSuccess(() -> Component.literal("§d已生成野生灭霸（3 格 Boss）。"), false);
                    return 1;
                }))
                .then(Commands.literal("transform")
                        .then(Commands.literal("on").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            ThanosAbilities.setCommandTransformed(sp, true);
                            ctx.getSource().sendSuccess(() -> Component.literal("§d已开启灭霸宝石形态（调试模式）。"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            ThanosAbilities.setCommandTransformed(sp, false);
                            ctx.getSource().sendSuccess(() -> Component.literal("§e已立即解除灭霸变身并还原物品。"), false);
                            return 1;
                        })))
                .then(Commands.literal("cooldown")
                        .then(Commands.literal("reset").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            ThanosAbilities.resetCooldowns(sp);
                            ctx.getSource().sendSuccess(() -> Component.literal("§a已重置全部 6 颗无限宝石技能冷却。"), false);
                            return 1;
                        })))
                .then(Commands.literal("anim")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            String name = StringArgumentType.getString(ctx, "name").toLowerCase();
                            int playerAct;
                            int mobAct;
                            int dur;
                            switch (name) {
                                case "attack" -> { playerAct = ThanosStatePacket.ACTION_ATTACK; mobAct = ThanosEntity.ACT_ATTACK; dur = 10; }
                                case "beam"   -> { playerAct = ThanosStatePacket.ACTION_BEAM;   mobAct = ThanosEntity.ACT_BEAM;   dur = 30; }
                                case "blink"  -> { playerAct = ThanosStatePacket.ACTION_BLINK;  mobAct = ThanosEntity.ACT_BLINK;  dur = 10; }
                                case "snap"   -> { playerAct = ThanosStatePacket.ACTION_SNAP;   mobAct = ThanosEntity.ACT_SNAP;   dur = 20; }
                                default -> {
                                    ctx.getSource().sendFailure(Component.literal("支持动作: attack / beam / blink / snap"));
                                    return 0;
                                }
                            }
                            if (ThanosAbilities.isTransformed(sp)) {
                                ThanosAbilities.triggerSkillAnim(sp, playerAct, dur);
                            } else {
                                List<ThanosEntity> nearby = sp.serverLevel().getEntitiesOfClass(
                                        ThanosEntity.class, sp.getBoundingBox().inflate(18.0D));
                                for (ThanosEntity t : nearby) t.startAction(mobAct, dur);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("§d已触发灭霸动作：" + name), false);
                            return 1;
                        }))));
    }
}
