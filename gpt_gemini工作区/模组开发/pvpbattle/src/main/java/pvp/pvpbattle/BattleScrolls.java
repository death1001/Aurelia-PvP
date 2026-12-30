package pvp.pvpbattle;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import pvp.pvpbattle.ScrollTimers.Kind;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.*;

final class BattleScrolls {
    private BattleScrolls() {}
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,PvpBattleMod.MOD_ID);
    static final RegistryObject<Item> TELEPORT=ITEMS.register("teleport_scroll", () -> new Scroll(Kind.TELEPORT));
    static final RegistryObject<Item> REVIVAL=ITEMS.register("revival_scroll", () -> new Scroll(Kind.REVIVAL));
    static final RegistryObject<Item> BINDING=ITEMS.register("binding_scroll", () -> new Scroll(Kind.BINDING));
    static final RegistryObject<Item> DEMON=ITEMS.register("demon_scroll", () -> new Scroll(Kind.DEMON));
    static final RegistryObject<Item> SWAP=ITEMS.register("swap_scroll", SwapScroll::new);
    static final RegistryObject<Item> CUPID=ITEMS.register("cupid_arrow", Cupid.Relic::new);
    private static final ScrollTimers TIMERS=new ScrollTimers();
    private static final ScrollRules.Book<Menu> MENUS = new ScrollRules.Book<>();
    // A failed terrain search must not debit the item. Bound the cost of repeated input separately
    // from item cooldowns; this is session bookkeeping, never an inventory/world write.
    private record Search(UUID owner, Kind kind) {}
    private static final Map<Search,Long> NEXT_SEARCH=new HashMap<>();
    private static boolean readyToSearch(ServerPlayer p,Kind kind) {
        long t=now(p);
        Search key=new Search(p.getUUID(),kind);
        if (NEXT_SEARCH.getOrDefault(key,Long.MIN_VALUE)>t) return false;
        NEXT_SEARCH.put(key,t+8); return true;
    }
    private static final int MENU_TICKS = 400;
    private record Menu(ScrollRules.Ticket ticket, InteractionHand hand, int slot, ItemStack stack, Level world, String team) implements ScrollRules.Pending {}
    static void register(IEventBus bus) { ITEMS.register(bus); VineParticles.TYPES.register(bus); }
    static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        // A separate player command: /pvpbattle is operator-only, the choice action is not.
        d.register(Commands.literal("aurelia_revive").requires(CommandSourceStack::isPlayer)
            .then(Commands.argument("menu",UuidArgument.uuid()).then(Commands.argument("teammate",UuidArgument.uuid())
                .executes(c -> confirm(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"menu"),UuidArgument.getUuid(c,"teammate"))))));
    }
    static void reset() { MENUS.reset(); NEXT_SEARCH.clear(); TIMERS.clear(); CombatScrolls.clear(); }
    static void invalidate(UUID id) {
        MENUS.invalidate(id); NEXT_SEARCH.keySet().removeIf(k -> k.owner().equals(id)); CombatScrolls.invalidate(id);
    }
    static void tick(MinecraftServer s) {
        CombatScrolls.tick(s);
        long t=s.overworld().getGameTime();
        TIMERS.prune(t); NEXT_SEARCH.values().removeIf(until -> until<=t);
        MENUS.prune((owner,m) -> {
            ServerPlayer p=s.getPlayerList().getPlayer(owner);
            return p==null || !stillHolding(p,m) || now(p)>=m.ticket.expires()
                || !BattleManager.canCast(p) || !BattleManager.scrollView(p).team().equals(m.team);
        });
    }
    private static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    private static boolean stillHolding(ServerPlayer p,Menu m) {
        return p.level()==m.world && (m.hand!=InteractionHand.MAIN_HAND || p.getInventory().selected==m.slot)
            && p.getItemInHand(m.hand)==m.stack && !m.stack.isEmpty() && m.stack.is(REVIVAL.get());
    }
    static void message(ServerPlayer p,String key) {
        p.sendSystemMessage(Component.translatable("scroll.pvpbattle."+key));
    }
    static boolean enemy(ServerPlayer a,ServerPlayer b) {
        return !Judgment.split(a.getUUID(),b.getUUID()) && ScrollRules.opponent(BattleManager.scrollView(a),BattleManager.scrollView(b),a.level()==b.level(),
            a.isAlliedTo(b) || b.isAlliedTo(a));
    }
    private static boolean ally(ServerPlayer a,ServerPlayer b) {
        return !Cupid.lockedRevival(b.getUUID()) && ScrollRules.revivable(BattleManager.scrollView(a),BattleManager.scrollView(b),a.level()==b.level(),BattleManager.isRespawnAllowed());
    }
    private static void charge(ServerPlayer p,ItemStack stack,ScrollTimers.Kind kind) {
        Item item=stack.getItem();
        if (!p.getAbilities().instabuild) {
            stack.shrink(1);
        }
        TIMERS.success(p.getUUID(),kind,now(p));
        p.getCooldowns().addCooldown(item,ScrollTimers.COOLDOWN);
        p.inventoryMenu.broadcastChanges();
    }
    static boolean swapCooldownBlocked(ServerPlayer p) {
        return TIMERS.blocked(p.getUUID(),Kind.SWAP,now(p)) || p.getCooldowns().isOnCooldown(SWAP.get());
    }
    static void chargeSwap(ServerPlayer p,ItemStack stack) {
        int cdTicks=Math.max(20,PvpBattleConfig.SWAP_COOLDOWN_SECONDS.get()*20);
        Item item=stack.getItem();
        if (!p.getAbilities().instabuild) {
            stack.shrink(1);
        }
        TIMERS.success(p.getUUID(),Kind.SWAP,now(p),cdTicks);
        p.getCooldowns().addCooldown(item,cdTicks);
        p.inventoryMenu.broadcastChanges();
    }
    private static boolean teleport(ServerPlayer p,ItemStack stack) {
        if (CombatScrolls.rooted(p)) { message(p,"rooted_cannot_blink"); return false; }
        if (!readyToSearch(p,Kind.TELEPORT)) { message(p,"wait"); return false; }
        var candidates=new ArrayList<ServerPlayer>();
        for (ServerPlayer t : p.server.getPlayerList().getPlayers()) if (enemy(p,t)) candidates.add(t);
        if (candidates.isEmpty()) { message(p,"no_enemy"); return false; }
        for (ServerPlayer t : ScrollRules.shuffled(candidates,p.getRandom()::nextInt)) {
            ScrollRules.Cell to=ScrollLanding.find(t,p);
            if (to==null) continue;
            boolean ok=ScrollRules.commit(() -> { ScrollLanding.move(p,to); return true; },
                () -> charge(p,stack,Kind.TELEPORT));
            if (ok) message(p,"teleported");
            return ok;
        }
        message(p,"unsafe"); return false;
    }
    private static boolean open(ServerPlayer p,InteractionHand hand,ItemStack stack) {
        MENUS.remove(p.getUUID());
        var options=new ArrayList<ServerPlayer>();
        var deaths=new HashMap<UUID,Long>();
        for (ServerPlayer t : p.server.getPlayerList().getPlayers()) if (ally(p,t)) {
            options.add(t); deaths.put(t.getUUID(),BattleManager.scrollView(t).death());
        }
        if (options.isEmpty()) { message(p,"no_ally"); return false; }
        UUID nonce=UUID.randomUUID();
        var ticket=new ScrollRules.Ticket(nonce,BattleManager.scrollRound(),now(p)+MENU_TICKS,deaths);
        MENUS.put(p.getUUID(),new Menu(ticket,hand,p.getInventory().selected,stack,p.level(),BattleManager.scrollView(p).team()));
        message(p,"choose");
        options.sort(Comparator.comparing(a -> a.getGameProfile().getName()));
        for (ServerPlayer t : options) {
            String cmd="/aurelia_revive "+nonce+" "+t.getUUID();
            p.sendSystemMessage(Component.literal("  ▸ "+t.getGameProfile().getName())
                .withStyle(s -> s.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,cmd))));
        }
        return true;
    }
    private static int confirm(ServerPlayer p,UUID nonce,UUID target) {
        Menu m=MENUS.take(p.getUUID(),nonce);
        if (m==null) { message(p,"expired"); return 0; }
        // One use even on failure; reopening is free. A wrong nonce never cancels a newer menu.
        ServerPlayer t=p.server.getPlayerList().getPlayer(target);
        if (t==null || !BattleManager.canCast(p) || !stillHolding(p,m) || TIMERS.blocked(p.getUUID(),Kind.REVIVAL,now(p)) || p.getCooldowns().isOnCooldown(REVIVAL.get())
            || !BattleManager.scrollView(p).team().equals(m.team) || !ally(p,t)
            || !m.ticket.matches(nonce,BattleManager.scrollRound(),now(p),target,BattleManager.scrollView(t).death())) {
            message(p,"expired"); return 0;
        }
        if (!readyToSearch(p,Kind.REVIVAL)) { message(p,"wait"); return 0; }
        ScrollRules.Cell to=ScrollLanding.find(p,t);
        if (to==null) { message(p,"unsafe"); return 0; }
        // Both calls execute inline on the server thread. No asynchronous work can interleave.
        boolean ok=ScrollRules.commit(() -> BattleManager.reviveByScroll(t,to), () -> charge(p,m.stack,Kind.REVIVAL));
        if (!ok) { message(p,"expired"); return 0; }
        invalidate(target);
        message(t,"returned");
        p.sendSystemMessage(Component.translatable("scroll.pvpbattle.revived",t.getGameProfile().getName()));
        BattleManager.syncAll(p.server);
        return 1;
    }
    private static final class Scroll extends Item {
        private final Kind kind;
        Scroll(Kind kind) { super(new Item.Properties().stacksTo(16)); this.kind=kind; }
        private boolean cast(ServerPlayer p,InteractionHand hand,@Nullable ServerPlayer clicked) {
            ItemStack stack=p.getItemInHand(hand);
            if (stack.isEmpty() || !stack.is(this) || !BattleManager.canCast(p)
                    || TIMERS.blocked(p.getUUID(),kind,now(p)) || p.getCooldowns().isOnCooldown(this)) {
                message(p,"unavailable"); return false;
            }
            return switch (kind) {
                case TELEPORT -> teleport(p,stack);
                case REVIVAL -> !BattleManager.raidActive() && open(p,hand,stack);
                case BINDING -> ScrollRules.commit(() -> CombatScrolls.bind(p,clicked), () -> charge(p,stack,kind));
                case DEMON -> ScrollRules.commit(() -> CombatScrolls.demon(p), () -> charge(p,stack,kind));
                case SWAP -> false;
            };
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player user,InteractionHand hand) {
            ItemStack stack=user.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            if (!(user instanceof ServerPlayer p)) return InteractionResultHolder.fail(stack);
            return cast(p,hand,null) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
        }
        @Override public InteractionResult interactLivingEntity(ItemStack stack,Player user,LivingEntity clicked,InteractionHand hand) {
            if (kind!=Kind.BINDING || !(clicked instanceof Player)) return InteractionResult.PASS;
            if (user.level().isClientSide) return InteractionResult.SUCCESS;
            return user instanceof ServerPlayer p && clicked instanceof ServerPlayer t && cast(p,hand,t)
                ? InteractionResult.CONSUME : InteractionResult.FAIL;
        }
        @Override public void appendHoverText(ItemStack stack,@Nullable Level level,List<Component> tips,TooltipFlag flag) {
            tips.add(Component.translatable(getDescriptionId()+".hint").withStyle(ChatFormatting.GRAY));
        }
    }
}
