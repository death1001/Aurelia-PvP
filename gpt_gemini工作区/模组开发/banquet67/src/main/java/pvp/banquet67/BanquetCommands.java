package pvp.banquet67;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.domain.DomainManager;

import java.util.List;

@Mod.EventBusSubscriber(modid = Banquet67Mod.MODID)
public final class BanquetCommands {
    private BanquetCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("banquet67")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("start")
                        .executes(ctx -> start(ctx.getSource().getPlayerOrException(), BanquetRules.DEFAULT_RADIUS))
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(8.0D, 32.0D))
                                .executes(ctx -> start(ctx.getSource().getPlayerOrException(),
                                        DoubleArgumentType.getDouble(ctx, "radius")))))
                .then(Commands.literal("stop")
                        .executes(ctx -> {
                            DomainManager.clearAll("【领域】管理员强制结束了全部宴席领域。");
                            ctx.getSource().sendSuccess(() -> Component.literal("§d已清理所有 67 会员制餐厅领域。"), true);
                            return 1;
                        }))
                .then(Commands.literal("give")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    giveOrDrop(target, new ItemStack(Banquet67Mod.BANQUET_INVITATION.get(), 1));
                                    ItemStack shell = DomainManager.testItem(target, Banquet67Mod.ARCTIC_SHELL.get(), 2);
                                    giveOrDrop(target, DomainManager.testItem(target, Banquet67Mod.CHOCOLATE_SAUSAGE_NOODLES.get(), 4));
                                    if (DomainManager.itemDomain(shell) == null) {
                                        ctx.getSource().sendSystemMessage(Component.literal("未匹配唯一领域，测试物品没有破域或解除效果。"));
                                    }
                                    giveOrDrop(target, shell);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§d已发放 67 会员制餐厅套装给 " + target.getName().getString()), true);
                                    return 1;
                                }))));
    }

    private static int start(ServerPlayer player, double radius) {
        boolean ok = DomainManager.activate(player.serverLevel(), player.position(), radius, List.of(player));
        if (!ok) {
            player.sendSystemMessage(Component.literal("§c无法开宴，请检查是否已有领域或附近缺少安全空间。"));
            return 0;
        }
        return 1;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
