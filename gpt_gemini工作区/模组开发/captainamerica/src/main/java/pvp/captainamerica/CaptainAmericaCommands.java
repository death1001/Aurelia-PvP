package pvp.captainamerica;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.ability.CaptainAmericaAbilities;
import pvp.captainamerica.entity.CaptainAmericaEntity;

import java.util.List;

/** 调试指令：仅 OP 可用，动画与实弹解耦，只作用于自己招募的实体。 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class CaptainAmericaCommands {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("captainamerica")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("action", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            b.suggest("taunt"); b.suggest("victory");
                            b.suggest("angry"); b.suggest("confused");
                            b.suggest("throw"); b.suggest("reset");
                            return b.buildFuture();
                        })
                        .executes(ctx -> execute(ctx.getSource(),
                                StringArgumentType.getString(ctx, "action")))));
    }

    private static int execute(CommandSourceStack src, String action) {
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            src.sendFailure(Component.literal("该指令只能由玩家执行"));
            return 0;
        }
        List<CaptainAmericaEntity> owned = player.level().getEntitiesOfClass(
                CaptainAmericaEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e.isTamed() && player.getUUID().equals(e.getOwnerUUID()));
        if ("reset".equals(action)) {
            CaptainAmericaAbilities.setTransformed(player, false);
            src.sendSuccess(() -> Component.literal("§a已解除美国队长变身并卸下战甲。"), true);
            return 1;
        }
        if (!"taunt".equals(action) && !"victory".equals(action) && !"angry".equals(action)
                && !"confused".equals(action) && !"throw".equals(action)) {
            src.sendFailure(Component.literal("§c用法：/captainamerica taunt|victory|angry|confused|throw|reset"));
            return 0;
        }
        if (owned.isEmpty()) {
            src.sendFailure(Component.literal("§c附近没有你招募的美国队长"));
            return 0;
        }
        for (CaptainAmericaEntity e : owned) {
            if ("throw".equals(action) && e.getTarget() != null) e.throwShield(e.getTarget());
            else e.emote(action);
        }
        src.sendSuccess(() -> Component.literal("§a美国队长：" + action), false);
        return 1;
    }
}
