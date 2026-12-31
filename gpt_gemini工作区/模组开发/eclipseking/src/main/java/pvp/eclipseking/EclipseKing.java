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
    public static final double PHYSICAL_BONUS=.50, BASE_DAMAGE_REDUCTION=.15, LIFESTEAL=.15, MOVE_BONUS=.40;
    /** Server-authoritative external Qinggong eligibility. Trials and formal live royalty use the same transition token. */
    public static boolean hasRoyalQinggong(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&Halberd.valid(p)&&!CrownVitality.duel(p)&&!Regalia.of(p).active("action")&&!Regalia.of(p).shifting();
    }
    static final ForgeConfigSpec.BooleanValue ENABLED, OP_ONLY, CONSUME;
    static final ForgeConfigSpec.IntValue MIN_HUNTERS;
    private static final ForgeConfigSpec CONFIG;
    static {
        var b = new ForgeConfigSpec.Builder();
        ENABLED = b.comment("Allow right click outside PvPBattle.").define("allowTrial", true);
        OP_ONLY = b.comment("Limit trial item to permission level 2.").define("operatorOnly", true);
        CONSUME = b.comment("Spend one authority on successful survival activation.").define("consumeAuthority", true);
        MIN_HUNTERS=b.comment("Required online opponents for an in-match coronation.").defineInRange("minHunters",1,1,128);
        CONFIG = b.build();
    }
    static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<net.minecraft.world.entity.EntityType<RoyalRetainer>> RETAINER=ENTITIES.register("royal_retainer",()->net.minecraft.world.entity.EntityType.Builder.<RoyalRetainer>of(RoyalRetainer::new,net.minecraft.world.entity.MobCategory.MISC).sized(.70f,2.02f).clientTrackingRange(8).updateInterval(2).noSave().noSummon().build("royal_retainer"));
    public static final RegistryObject<net.minecraft.world.entity.EntityType<RoyalBolt>> RETAINER_BOLT=ENTITIES.register("royal_bolt",()->net.minecraft.world.entity.EntityType.Builder.<RoyalBolt>of(RoyalBolt::new,net.minecraft.world.entity.MobCategory.MISC).sized(.28f,.28f).clientTrackingRange(5).updateInterval(2).noSave().noSummon().build("royal_bolt"));
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final RegistryObject<Item> AUTHORITY = ITEMS.register("authority", Authority::new);
    static final RegistryObject<Item> AUTHORITY_REPLICA = ITEMS.register("authority_replica", AuthorityReplica::new);
    public static final RegistryObject<Item> WEAPON = ITEMS.register("halberd", Blade::new);
    static final List<RegistryObject<Item>> ARMOR = List.of(
        armor("boots", ArmorItem.Type.BOOTS), armor("leggings", ArmorItem.Type.LEGGINGS),
        armor("chestplate", ArmorItem.Type.CHESTPLATE), armor("helmet", ArmorItem.Type.HELMET));

    private static RegistryObject<Item> armor(String id, ArmorItem.Type type) {
        return ITEMS.register(id, () -> new Plate(type));
    }

    public EclipseKing() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(EclipseKing::tab);
        FMLJavaModLoadingContext.get().getModEventBus().addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent e)->
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_accepted_v1",()->{
                RoyalSkills.afterstepHook=true;
                return (java.util.function.Consumer<ServerPlayer>) RoyalSkills::afterstep;
            }));
        FMLJavaModLoadingContext.get().getModEventBus().addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent e)->
            net.minecraftforge.fml.InterModComms.sendTo("aureliadodge","afterstep_permitted_v1",()->(java.util.function.Predicate<ServerPlayer>)p->!Transformation.pending(p)||Transformation.active(p)&&!RoyalSkills.hardDodgeLock(p)));
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e)->e.put(RETAINER.get(),RoyalRetainer.attributes().build()));
        KingSounds.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HudLayout.SPEC);
        KingSync.register();
        RoyalPolearm.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Guards());
    }

    public static final class Plate extends ArmorItem {
        Plate(Type type) { super(ArmorMaterials.NETHERITE, type, new Properties().fireResistant()); }
        @Override public boolean onDroppedByPlayer(ItemStack s, Player p) { return false; }
    }

    public static final class Blade extends Item {
        private final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> nativeStats;
        Blade() {
            super(new Properties().stacksTo(1).fireResistant());
            var b=com.google.common.collect.ImmutableMultimap.<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier>builder();
            var add=net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION;
            b.put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Royal polearm",19,add));
            b.put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_UUID,"Spear cadence",-2.8,add));
            nativeStats=b.build();
        }
        @Override public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot slot){
            return slot==net.minecraft.world.entity.EquipmentSlot.MAINHAND?nativeStats:super.getDefaultAttributeModifiers(slot);
        }
        @Override public boolean onDroppedByPlayer(ItemStack s, Player p) { return false; }
    }

    static final class Authority extends Item implements Equipable {
        Authority() {super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
        @Override public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot() {
            return net.minecraft.world.entity.EquipmentSlot.HEAD;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            return swapWithEquipmentSlot(this,level,player,hand);
        }
        private static final String GLITCH="（#（%@（&）";
        private static String cipher(long frame) {
            if((frame&7)==0)return GLITCH;
            var chars=GLITCH.toCharArray();
            String glyphs="#%@$&*!?~^";
            for(int i:new int[]{1,3,4,6}) chars[i]=glyphs.charAt(Math.floorMod(frame*(i+1)+i*3,glyphs.length()));
            return new String(chars);
        }
        @Override public void appendHoverText(ItemStack stack,Level world,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.literal("加冕，当你戴上它之后，你将和全世界").withStyle(net.minecraft.ChatFormatting.GOLD)
                .append(Component.literal(cipher(net.minecraft.Util.getMillis()/105)).withStyle(net.minecraft.ChatFormatting.RED)));
        }
    }
    /** Deliberately not Equipable; identity is never accepted by a coronation check. */
    static final class AuthorityReplica extends Item {
        AuthorityReplica() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
        @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flag) {
            for (int i=1;i<=3;i++) lines.add(Component.translatable("item.eclipseking.authority_replica.lore."+i)
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
    static void tab(net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.COMBAT) { e.accept(AUTHORITY.get()); e.accept(AUTHORITY_REPLICA.get()); }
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
        if(action.equals("status") && Transformation.active(p)) {
            Regalia r=Regalia.of(p);
            s.sendSuccess(()->Component.literal("生命 "+Math.ceil(r.hp())+"/"+Math.round(p.getMaxHealth())+" · 日权 "+r.sun()+"/8"
                +(r.open()?" · 开甲":"")),false);
            return 1;
        }
        s.sendSuccess(() -> Component.literal(p.getScoreboardName()+" · "+action+" · "+
            (Transformation.active(p) ? "蚀日君王" : Transformation.pending(p) ? "恢复待处理" : "普通状态")), false);
        return Command.SINGLE_SUCCESS;
    }
}
