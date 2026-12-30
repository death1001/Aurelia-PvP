package pvp.pvpbattle;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

/** Authoritative single timed seal. No world scan, no disk writes or tick-by-tick field packets. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID)
public final class HolyBell {
    public static final int API_VERSION=1;
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,PvpBattleMod.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,PvpBattleMod.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,PvpBattleMod.MOD_ID);
    public static final RegistryObject<Item> ITEM=ITEMS.register("holy_bell",Relic::new);
    public static final RegistryObject<EntityType<HolyBellEntity>> TYPE=ENTITIES.register("holy_bell",()->EntityType.Builder.of(HolyBellEntity::new,MobCategory.MISC)
        .sized(1.1f,1.5f).clientTrackingRange(12).updateInterval(20).noSave().build("pvpbattle:holy_bell"));
    static final RegistryObject<SoundEvent> RING=SOUNDS.register("holy_bell_ring",()->SoundEvent.createVariableRangeEvent(new ResourceLocation(PvpBattleMod.MOD_ID,"holy_bell_ring")));
    static final RegistryObject<SoundEvent> BREAK=SOUNDS.register("holy_bell_break",()->SoundEvent.createVariableRangeEvent(new ResourceLocation(PvpBattleMod.MOD_ID,"holy_bell_break")));
    private static final String TOKEN="aurelia_bell_token",ROUND="aurelia_bell_round",CHARGES="aurelia_bell_charges";
    private static final HolyBellRules.Ledger LEDGER=new HolyBellRules.Ledger();
    private static final Set<ResourceLocation> ACTIVE_ITEMS=new HashSet<>();
    private static final Map<UUID,HolyBellRules.Point> captured=new HashMap<>();
    private static final Set<UUID> entered=new HashSet<>();
    private static HolyBellEntity active;
    private static UUID owner;
    private static long nextPlacement,epoch=Long.MIN_VALUE;
    private static MinecraftServer server;
    private HolyBell(){}
    static {
        for(String item:List.of("minecraft:ender_pearl","minecraft:chorus_fruit","pvpbattle:teleport_scroll","pvpbattle:revival_scroll","pvpbattle:binding_scroll","pvpbattle:demon_scroll","pvpbattle:swap_scroll","pvpbattle:cupid_arrow"))
            ACTIVE_ITEMS.add(new ResourceLocation(item));
    }
    static void register(IEventBus bus){ITEMS.register(bus);ENTITIES.register(bus);SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event)->event.put(TYPE.get(),HolyBellEntity.attributes().build()));}
    /** For future confirmed active-use-only items. Do not register ordinary weapon attacks/guard/dodge. */
    public static synchronized boolean registerActiveItem(ResourceLocation id){return id!=null&&(ACTIVE_ITEMS.contains(id)||ACTIVE_ITEMS.size()<512&&ACTIVE_ITEMS.add(id));}
    static boolean itemActive(ItemStack stack){var key=ForgeRegistries.ITEMS.getKey(stack.getItem());return key!=null&&ACTIVE_ITEMS.contains(key);}
    static void reset(MinecraftServer s,long round){finish(false);server=s;epoch=round;nextPlacement=0;LEDGER.reset(round);}
    static void stop(MinecraftServer s){if(server==s){finish(false);server=null;epoch=Long.MIN_VALUE;LEDGER.reset(epoch);nextPlacement=0;}}
    private static boolean present(){return active!=null&&!active.isRemoved()&&active.isAlive()&&active.getRemainingTicks()>0;}
    private static boolean stateEligible(ServerPlayer p){
        return p!=null&&server==p.server&&p.serverLevel()==server.overworld()&&!p.hasDisconnected()
            &&BattleManager.bossKillActive()&&BattleManager.scrollView(p).actor()&&!Judgment.participant(p.getUUID());
    }
    static boolean eligible(ServerPlayer p){return stateEligible(p)&&BattleManager.inCombatArea(p);}
    private static HolyBellRules.Point point(Vec3 v){return new HolyBellRules.Point(v.x,v.y,v.z);}
    private static Vec3 vec(HolyBellRules.Point v){return new Vec3(v.x(),v.y(),v.z());}
    private static boolean inside(Player p,HolyBellEntity bell){return HolyBellRules.inside(point(bell.position()),point(p.position()));}
    /** Server must gate actual execution; client convenience cannot bypass this method. */
    public static boolean blocksActiveSkill(ServerPlayer p){
        return present()&&p!=null&&p.level()==active.level()&&stateEligible(p)
            &&(captured.containsKey(p.getUUID())||inside(p,active)&&BattleManager.inCombatArea(p));
    }
    public static boolean blocksActiveSkill(Player p){
        if(p instanceof ServerPlayer sp)return blocksActiveSkill(sp);
        if(p==null||!p.level().isClientSide||p.isSpectator()||p.isCreative()||!p.isAlive())return false;
        for(HolyBellEntity bell:p.level().getEntitiesOfClass(HolyBellEntity.class,p.getBoundingBox().inflate(HolyBellRules.RADIUS+2)))
            if(bell.getRemainingTicks()>0&&inside(p,bell))return true;
        return false;
    }
    static boolean qualifiesKiller(ServerLevel w,UUID id){
        if(id==null||server!=w.getServer()||epoch!=BattleManager.raidRoundId()||!PvpBattleConfig.HOLY_BELL_ENABLED.get())return false;
        return eligible(w.getServer().getPlayerList().getPlayer(id));
    }
    /** Invoked by the existing confirmed White Night boss death, not raw LivingDeathEvent. */
    static boolean award(MinecraftServer s,LivingEntity boss){
        if(server!=s||epoch!=BattleManager.raidRoundId()||!BattleManager.bossKillActive()||LEDGER.awarded(epoch)||!PvpBattleConfig.HOLY_BELL_ENABLED.get()||boss.level()!=s.overworld()||!boss.isDeadOrDying())return false;
        var kind=BossAnnounce.identify(boss);if(kind==null||!kind.id().equals("white_night:vesper_cantor"))return false;
        UUID id=UUID.randomUUID();ItemStack stack=new ItemStack(ITEM.get());
        var tag=stack.getOrCreateTag();tag.putUUID(TOKEN,id);tag.putLong(ROUND,epoch);tag.putInt(CHARGES,HolyBellRules.CHARGES);
        ItemEntity item=new ItemEntity(s.overworld(),boss.getX(),boss.getY()+.75,boss.getZ(),stack);
        item.setDefaultPickUpDelay();
        if(!s.overworld().addFreshEntity(item))return false;
        if(!LEDGER.grant(epoch,id)){item.discard();return false;}
        return true;
    }
    private static UUID token(ItemStack st){return st.hasTag()&&st.getTag().hasUUID(TOKEN)&&st.getTag().getLong(ROUND)==epoch?st.getTag().getUUID(TOKEN):null;}
    private static InteractionResult fail(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("holy_bell.pvpbattle."+key),true);return InteractionResult.FAIL;}
    static InteractionResult place(ServerPlayer p,ItemStack stack,BlockPos pos){
        if(!PvpBattleConfig.HOLY_BELL_ENABLED.get()||!eligible(p)||!p.server.isSameThread()||stack.getCount()!=1||!stack.is(ITEM.get())||(p.getMainHandItem()!=stack&&p.getOffhandItem()!=stack))return fail(p,"unavailable");
        UUID token=token(stack);int remaining=LEDGER.remaining(epoch,token);
        if(remaining<=0)return fail(p,"invalid");
        if(active!=null){if(!present())finish(false);return fail(p,"busy");}
        if(p.serverLevel().getGameTime()<nextPlacement)return fail(p,"busy");
        ServerLevel w=p.serverLevel();double x=pos.getX()+.5,y=pos.getY(),z=pos.getZ()+.5;
        if(!ArenaBounds.insideXZ(pos.getX(),pos.getZ())||ArenaBounds.insideCathedral(x,z)||p.distanceToSqr(x,y,z)>36||!w.hasChunkAt(pos)
            ||pos.getY()<w.getMinBuildHeight()+1||pos.getY()+2>=w.getMaxBuildHeight()||!w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),Direction.UP))return fail(p,"space");
        HolyBellEntity bell=TYPE.get().create(w);if(bell==null)return fail(p,"space");
        bell.moveTo(x,y,z,p.getYRot(),0);
        if(!w.noCollision(bell,bell.getBoundingBox())||!w.getWorldBorder().isWithinBounds(bell.getBoundingBox())){bell.discard();return fail(p,"space");}
        bell.arm();
        if(!w.addFreshEntity(bell)){bell.discard();return fail(p,"space");}
        int left=LEDGER.spend(epoch,token);if(left<0){bell.discard();return fail(p,"invalid");}
        active=bell;owner=p.getUUID();entered.clear();captured.clear();
        if(left==0)stack.shrink(1);else stack.getOrCreateTag().putInt(CHARGES,left);
        p.inventoryMenu.broadcastChanges();
        w.playSound(null,bell.blockPosition(),RING.get(),SoundSource.BLOCKS,2f,1f);
        tick(p.server);return InteractionResult.CONSUME;
    }
    static boolean canDamage(HolyBellEntity bell,DamageSource src){
        if(active!=bell||server==null||bell.isRemoved()||!BattleManager.bossKillActive())return false;
        UUID id=RaidDamage.responsible(src);ServerPlayer attacker=id==null?null:server.getPlayerList().getPlayer(id);
        return eligible(attacker)&&attacker.level()==bell.level();
    }
    static void broken(HolyBellEntity bell){if(active==bell)finish(true);}
    static void entityLeft(Entity e){if(e==active)finish(false);}
    public static void releasePlayer(ServerPlayer p){if(p!=null){captured.remove(p.getUUID());entered.remove(p.getUUID());}}
    public static void confirmPlayerDeath(ServerPlayer p){playerLeft(p);}
    static void playerLeft(ServerPlayer p){if(p==null||server!=p.server)return;releasePlayer(p);if(p.getUUID().equals(owner))finish(false);}
    private static void finish(boolean broken){
        HolyBellEntity old=active;active=null;owner=null;
        if(old!=null&&old.level() instanceof ServerLevel w){
            nextPlacement=w.getGameTime()+HolyBellRules.RECOVERY;
            for(UUID id:entered){var p=w.getServer().getPlayerList().getPlayer(id);if(p!=null)p.displayClientMessage(Component.translatable("holy_bell.pvpbattle.clear"),true);}
            if(broken){
                w.playSound(null,old.blockPosition(),BREAK.get(),SoundSource.BLOCKS,2f,1f);
                w.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,old.getX(),old.getY()+.85,old.getZ(),12,.40,.55,.40,.12);
                w.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,old.getX(),old.getY()+.65,old.getZ(),8,.45,.42,.45,.1);
            }
            if(!old.isRemoved())old.discard();
        }
        entered.clear();captured.clear();
    }
    private static boolean enemy(ServerPlayer a,ServerPlayer b){
        if(a==b||a.isAlliedTo(b)||b.isAlliedTo(a)||Cupid.member(a.getUUID())&&b.getUUID().equals(Cupid.mate(a.getUUID())))return false;
        return BattleManager.raidActive()?BattleManager.raidRelation(a.getUUID(),b.getUUID())==-1:!BattleManager.scrollView(a).team().equals(BattleManager.scrollView(b).team());
    }
    private static boolean free(ServerPlayer p,HolyBellRules.Point at){
        Vec3 v=vec(at);ServerLevel w=p.serverLevel();BlockPos block=BlockPos.containing(v);
        if(!w.hasChunkAt(block)||at.y()<w.getMinBuildHeight()+1||at.y()+p.getBbHeight()>=w.getMaxBuildHeight())return false;
        AABB box=p.getBoundingBox().move(v.subtract(p.position()));
        return w.getWorldBorder().isWithinBounds(box)&&w.noCollision(p,box);
    }
    static void tick(MinecraftServer s){
        if(active==null)return;
        if(server!=s||epoch!=BattleManager.raidRoundId()||!present()||!PvpBattleConfig.HOLY_BELL_ENABLED.get()||!BattleManager.bossKillActive()){finish(false);return;}
        ServerPlayer caster=s.getPlayerList().getPlayer(owner);if(!eligible(caster)){finish(false);return;}
        var c=point(active.position());var seen=new HashSet<UUID>();
        // Existing server player list only; no blocks/entities scanned except an attempted correction.
        for(ServerPlayer p:s.getPlayerList().getPlayers()){
            UUID id=p.getUUID();seen.add(id);
            boolean valid=stateEligible(p)&&p.level()==active.level();
            boolean in=valid&&inside(p,active)&&BattleManager.inCombatArea(p);
            boolean was=captured.containsKey(id);
            boolean hostile=valid&&enemy(caster,p);
            if(in&&entered.add(id)){
                try{HolyBellSkillState.cancelContinuous(p);}catch(RuntimeException|LinkageError ex){CombatReadability.failure(new ResourceLocation("pvpbattle","holy_bell_cancel"),ex);}
                p.displayClientMessage(Component.translatable(hostile?"holy_bell.pvpbattle.captured":"holy_bell.pvpbattle.silenced"),true);
            }
            switch(HolyBellRules.classify(valid,hostile,in,was)){
                case CAPTURE,HOLD -> {
                    var current=point(p.position());var last=captured.get(id);
                    if((last==null||last.sqr(current)>.04)&&free(p,current))captured.put(id,current);
                    else if(!was)captured.put(id,null);
                }
                case RETURN -> {
                    var previous=captured.get(id);var target=HolyBellRules.safeReturn(c,previous,point(p.position()),v->free(p,v));
                    if(target==null){ // collision safety before prison: never put somebody inside newly built blocks
                        captured.remove(id);entered.remove(id);break;
                    }
                    if(p.isPassenger())p.stopRiding();
                    Vec3 v=vec(target);p.connection.teleport(v.x,v.y,v.z,p.getYRot(),p.getXRot());p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;captured.put(id,target);
                }
                case RELEASE -> captured.remove(id);
                default -> {}
            }
            if(!in&&!captured.containsKey(id)&&entered.remove(id))p.displayClientMessage(Component.translatable("holy_bell.pvpbattle.clear"),true);
        }
        captured.keySet().removeIf(id->!seen.contains(id));entered.removeIf(id->!seen.contains(id));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void teleport(EntityTeleportEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!blocksActiveSkill(p))return;
        if(e instanceof EntityTeleportEvent.TeleportCommand||e instanceof EntityTeleportEvent.SpreadPlayersCommand){releasePlayer(p);return;}
        // Real ender pearl/chorus fruit activation or mod-hook teleport inside the seal.
        e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickItem e){
        if(e.getEntity() instanceof ServerPlayer p&&blocksActiveSkill(p)&&itemActive(e.getItemStack())){e.setCanceled(true);e.setCancellationResult(InteractionResult.FAIL);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void useOnBlock(PlayerInteractEvent.RightClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&blocksActiveSkill(p)&&itemActive(e.getItemStack()))e.setUseItem(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }
    static final class Relic extends Item {
        Relic(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC));}
        @Override public InteractionResult useOn(UseOnContext c){
            if(c.getLevel().isClientSide)return InteractionResult.SUCCESS;
            if(!(c.getPlayer() instanceof ServerPlayer p))return InteractionResult.FAIL;
            return place(p,c.getItemInHand(),c.getClickedPos().relative(c.getClickedFace()));
        }
        @Override public void appendHoverText(ItemStack st,Level world,List<Component> lines,TooltipFlag flag){
            int left=st.hasTag()?Math.max(0,Math.min(HolyBellRules.CHARGES,st.getTag().getInt(CHARGES))):0;
            lines.add(Component.translatable("holy_bell.pvpbattle.charges",left,HolyBellRules.CHARGES).withStyle(net.minecraft.ChatFormatting.GOLD));
            lines.add(Component.translatable("holy_bell.pvpbattle.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable("holy_bell.pvpbattle.tip2").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
