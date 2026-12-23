package pvp.ironman;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.ability.IronManAbilities;
import pvp.ironman.entity.IronManEntity;

import java.util.List;

@Mod.EventBusSubscriber(modid = IronManMod.MODID)
public final class IronManCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("ironman")
                .requires(src -> src.hasPermission(2)) // 调试指令仅 OP 可用，防止普通玩家无限刷动画/实体
                .then(Commands.argument("action", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            b.suggest("taunt");
                            b.suggest("victory");
                            b.suggest("dance");
                            b.suggest("angry");
                            b.suggest("confused");
                            b.suggest("repulsor");
                            b.suggest("reset");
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

        List<IronManEntity> shadows = player.level().getEntitiesOfClass(
                IronManEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e.isPlayerControlled() && player.getUUID().equals(e.getOwnerUUID()));

        if ("reset".equals(action)) {
            for (IronManEntity e : shadows) {
                e.discard();
            }
            IronManAbilities.setTransformed(player, false);
            src.sendSuccess(() -> Component.literal("§a已解除钢铁侠变身并卸下战甲。"), true);
            return 1;
        }

        if (shadows.isEmpty()) {
            // 变身已改为强制穿盔甲，不再生成影子实体；只对自己招募的钢铁侠播放纯动画，避免影响他人 NPC
            shadows = player.level().getEntitiesOfClass(
                    IronManEntity.class, player.getBoundingBox().inflate(16.0),
                    e -> e.isTamed() && player.getUUID().equals(e.getOwnerUUID()));
            if (shadows.isEmpty()) {
                src.sendFailure(Component.literal("§c附近没有你招募的钢铁侠（先用能量棒招募）"));
                return 0;
            }
        }

        String anim = "dance".equals(action) ? "victory" : action;
        if (!"taunt".equals(anim) && !"victory".equals(anim)
                && !"angry".equals(anim) && !"confused".equals(anim)
                && !"repulsor".equals(anim)) {
            src.sendFailure(Component.literal(Component.translatable("command.ironman.usage").getString()));
            return 0;
        }
        for (IronManEntity e : shadows) {
            e.emote(anim);
        }
        src.sendSuccess(() -> Component.literal("§a钢铁侠：" + anim), false);
        return 1;
    }
}
