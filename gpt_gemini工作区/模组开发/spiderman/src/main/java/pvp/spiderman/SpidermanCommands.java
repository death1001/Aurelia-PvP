package pvp.spiderman;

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
import pvp.spiderman.entity.SpiderManEntity;

import java.util.List;

@Mod.EventBusSubscriber(modid = SpidermanMod.MODID)
public final class SpidermanCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("spiderman")
                .then(Commands.argument("action", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            b.suggest("taunt");
                            b.suggest("victory");
                            b.suggest("dance");
                            b.suggest("angry");
                            b.suggest("confused");
                            b.suggest("webshoot");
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

        List<SpiderManEntity> shadows = player.level().getEntitiesOfClass(
                SpiderManEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e.isPlayerControlled() && player.getUUID().equals(e.getOwnerUUID()));

        if ("reset".equals(action)) {
            for (SpiderManEntity e : shadows) {
                e.discard();
            }
            player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
            src.sendSuccess(() -> Component.literal("§a已解除蜘蛛侠变身。"), true);
            return 1;
        }

        if (shadows.isEmpty()) {
            src.sendFailure(Component.literal("§c你尚未变身（先用蜘蛛侠面具右键）"));
            return 0;
        }

        String anim = "dance".equals(action) ? "victory" : action;
        if (!"taunt".equals(anim) && !"victory".equals(anim)
                && !"angry".equals(anim) && !"confused".equals(anim)
                && !"webshoot".equals(anim)) {
            src.sendFailure(Component.literal(Component.translatable("command.spiderman.usage").getString()));
            return 0;
        }
        for (SpiderManEntity e : shadows) {
            e.emote(anim);
        }
        src.sendSuccess(() -> Component.literal("§a蜘蛛侠：" + anim), false);
        return 1;
    }
}
