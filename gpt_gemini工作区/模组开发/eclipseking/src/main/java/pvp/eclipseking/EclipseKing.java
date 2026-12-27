package pvp.eclipseking;

import com.mojang.brigadier.Command;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import java.util.List;

@Mod(EclipseKing.ID)
public final class EclipseKing {
    public static final String ID = "eclipseking";
    static final ForgeConfigSpec.BooleanValue ENABLED, OP_ONLY, CONSUME;
    static final ForgeConfigSpec.IntValue MIN_HUNTERS;
    private static final ForgeConfigSpec CONFIG;
    static {
        var b = new ForgeConfigSpec.Builder();
        ENABLED = b.comment("Allow right click outside PvPBattle.").define("allowTrial", true);
        OP_ONLY = b.comment("Limit trial item to permission level 2.").define("operatorOnly", true);
        CONSUME = b.comment("Spend one authority on successful survival activation.").define("consumeAuthority", true);
        MIN_HUNTERS=b.comment("Required online opponents for an in-match coronation.").defineInRange("minHunters",4,1,128);
        CONFIG = b.build();
    }
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final RegistryObject<Item> AUTHORITY = ITEMS.register("authority", Authority::new);
    static final RegistryObject<Item> WEAPON = ITEMS.register("halberd", Blade::new);
    static final List<RegistryObject<Item>> ARMOR = List.of(
        armor("boots", ArmorItem.Type.BOOTS), armor("leggings", ArmorItem.Type.LEGGINGS),
        armor("chestplate", ArmorItem.Type.CHESTPLATE), armor("helmet", ArmorItem.Type.HELMET));

    private static RegistryObject<Item> armor(String id, ArmorItem.Type type) {
        return ITEMS.register(id, () -> new Plate(type));
    }

    public EclipseKing() {
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
        KingSync.register();
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Guards());
    }

    public static final class Plate extends ArmorItem {
        Plate(Type type) { super(ArmorMaterials.NETHERITE, type, new Properties().fireResistant()); }
        @Override public boolean onDroppedByPlayer(ItemStack s, Player p) { return false; }
    }

    public static final class Blade extends Item {
        Blade() { super(new Properties().stacksTo(1).fireResistant()); }
        @Override public boolean onDroppedByPlayer(ItemStack s, Player p) { return false; }
    }

    static final class Authority extends Item {
        Authority() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
        @Override public int getUseDuration(ItemStack stack) { return 80; }
        @Override public void onUseTick(Level level,net.minecraft.world.entity.LivingEntity entity,ItemStack stack,int left) {
            if(entity instanceof ServerPlayer p) RaidLink.channel(p,left);
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,net.minecraft.world.entity.LivingEntity entity) {
            if(entity instanceof ServerPlayer p) return RaidLink.finish(p);
            return stack;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if(player instanceof ServerPlayer sp && Bridges.match()) return RaidLink.start(sp,hand);
            if (player instanceof ServerPlayer p) {
                String error = !ENABLED.get() || (OP_ONLY.get() && !p.hasPermissions(2))
                    ? "当前仅开放管理员试用" : Transformation.begin(p, hand, CONSUME.get() && !p.isCreative());
                if (error != null) {
                    p.displayClientMessage(Component.literal(error), true);
                    return InteractionResultHolder.fail(p.getItemInHand(hand));
                }
                p.displayClientMessage(Component.literal("已加冕 · /eclipseking off 解除"), true);
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent e) {
        var root = Commands.literal(ID);
        for (String action : List.of("on","off","status","give")) {
            boolean admin = action.equals("on") || action.equals("give");
            root.then(Commands.literal(action).requires(s -> !admin || s.hasPermission(2))
                .executes(c -> run(c.getSource(), c.getSource().getPlayerOrException(), action))
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                    .executes(c -> run(c.getSource(), EntityArgument.getPlayer(c,"player"), action))));
        }
        e.getDispatcher().register(root);
    }

    private int run(CommandSourceStack s, ServerPlayer p, String action) {
        String error = switch (action) {
            case "on" -> Transformation.begin(p, null, false);
            case "off" -> Transformation.end(p);
            case "give" -> !Transformation.pending(p) && p.getInventory().getFreeSlot() >= 0
                && p.addItem(new ItemStack(AUTHORITY.get())) ? null : "请先解除变身并留出空位";
            default -> null;
        };
        if (error != null) { s.sendFailure(Component.literal(error)); return 0; }
        s.sendSuccess(() -> Component.literal(p.getScoreboardName()+" · "+action+" · "+
            (Transformation.active(p) ? "蚀日君王" : Transformation.pending(p) ? "恢复待处理" : "普通状态")), false);
        return Command.SINGLE_SUCCESS;
    }
}
