package pvp.pvpbattle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** One server-owned contest at a time. No blocks, forced chunks or persistent entities left in the map. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID)
public final class AirDrops {
    private AirDrops(){}
    public record Marker(boolean active,BlockPos pos,long announce,long land,long unlock,long end){
        static final Marker OFF=new Marker(false,BlockPos.ZERO,0,0,0,0);
        static Marker read(FriendlyByteBuf b){return b.readBoolean()?new Marker(true,b.readBlockPos(),b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readVarLong()):OFF;}
        void write(FriendlyByteBuf b){b.writeBoolean(active);if(active){b.writeBlockPos(pos);b.writeVarLong(announce);b.writeVarLong(land);b.writeVarLong(unlock);b.writeVarLong(end);}}
    }
    static final ResourceLocation TABLE=new ResourceLocation("pvpbattle","chests/airdrop");
    static Marker marker=Marker.OFF;
    static long round=Long.MIN_VALUE, due, retry;
    static SimpleContainer inventory;
    static Interaction handle;
    static boolean opened, landed, unlocked;
    private static CompletableFuture<Optional<CompoundTag>> read;
    private static BlockPos checking;
    private static List<BlockPos> choices=List.of(); private static int attempt;
    private static final int[] OFF={2,-2,0,3,-3,1,-1};
    static void sync(ServerPlayer p){PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(()->p),p.serverLevel()==p.server.overworld()?marker:Marker.OFF);}
    static void publish(MinecraftServer s){for(ServerPlayer p:s.getPlayerList().getPlayers())sync(p);}
    private static void notice(MinecraftServer s,String body,SoundEvent sound){for(ServerPlayer p:s.getPlayerList().getPlayers())if(p.serverLevel()==s.overworld()){
        p.sendSystemMessage(Component.literal("§6[星港空投] §f"+body));p.playNotifySound(sound,SoundSource.PLAYERS,.7f,1.1f);}}
    private static long now(MinecraftServer s){return s.overworld().getGameTime();}
    private static int warning(){return 20*PvpBattleConfig.AIR_NOTICE.get();}
    private static void erase(MinecraftServer s){var old=inventory;
        if(handle!=null){handle.discard();handle=null;}marker=Marker.OFF;inventory=null;landed=false;unlocked=false;opened=false;
        if(old!=null) for(var p:s.getPlayerList().getPlayers()) if(p.containerMenu instanceof ChestMenu c && c.getContainer()==old)p.closeContainer();
        if(old!=null)old.clearContent();publish(s);}
    static void stop(MinecraftServer s){if(marker.active)erase(s);round=Long.MIN_VALUE;due=retry=0;choices=List.of();attempt=0;read=null;checking=null;}
    static void tick(MinecraftServer s){if(!BattleManager.airWindow()){if(round!=Long.MIN_VALUE || marker.active)stop(s);return;}
        long id=BattleManager.raidRoundId(),t=now(s);
        if(round!=id){stop(s);round=id;due=t+Math.max(1,PvpBattleConfig.AIR_FIRST.get()*20-warning());}
        if(marker.active){if(!BattleManager.airSafe(marker.pos)||t>=marker.end || (opened && inventory!=null && inventory.isEmpty())){erase(s);return;}
            if(t>=marker.land&&!landed){landed=true;notice(s,"补给舱已落地，封条即将解除。",SoundEvents.ANVIL_LAND);}
            if(t>=marker.unlock&&!unlocked){unlocked=true;notice(s,"封条解除！右键补给舱领取共享物资。",SoundEvents.BEACON_ACTIVATE);}
            if(t>=marker.land && s.overworld().hasChunkAt(marker.pos) && (handle==null||handle.isRemoved()))makeHandle(s.overworld());
            return;
        }
        if(t<due || t<retry)return;
        if(choices.isEmpty()){var pool=new ArrayList<>(ArenaBounds.airdropRoads());pool.removeIf(p->!BattleManager.airSafe(p));
            Collections.shuffle(pool,new Random(s.overworld().random.nextLong()));pool.sort(Comparator.comparingInt(p->s.overworld().hasChunkAt(p)?0:1));
            choices=pool;attempt=0;}
        if(read!=null){if(!read.isDone())return;var saved=read.getNow(Optional.empty());read=null;
            if(saved.isPresent() && ("minecraft:full".equals(saved.get().getString("Status")) || "full".equals(saved.get().getString("Status")))){
                s.overworld().getChunkAt(checking);if(tryAnchor(s,checking))return;}
            retry=t+10;return;}
        if(attempt>=Math.min(choices.size(),40)){retry=t+200;choices=List.of();return;}
        BlockPos p=choices.get(attempt++);
        if(s.overworld().hasChunkAt(p)) {if(!tryAnchor(s,p))retry=t+2;}
        else {checking=p;read=s.overworld().getChunkSource().chunkMap.read(new ChunkPos(p)).exceptionally(e->Optional.empty());}
    }
    static boolean tryAnchor(MinecraftServer s,BlockPos seed){
        for(int dx:OFF)for(int dz:OFF){if(dx==0&&dz==0)continue;for(int dy:new int[]{0,-1,1}){
            BlockPos p=seed.offset(dx,dy,dz);if(validGround(s.overworld(),p)){begin(s,p);return true;}}}
        return false;
    }
    static boolean validGround(ServerLevel l,BlockPos p){
        if(!BattleManager.airSafe(p) || p.getY()+12>=l.getMaxBuildHeight() || p.getY()<=l.getMinBuildHeight()+2) return false;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){BlockPos q=p.offset(x,0,z);
            if(!l.hasChunkAt(q) || l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,q.getX(),q.getZ())!=q.getY()||!l.canSeeSky(q)||!l.isEmptyBlock(q)||!l.isEmptyBlock(q.above()))return false;
            var floor=l.getBlockState(q.below()); if(!floor.isFaceSturdy(l,q.below(),Direction.UP) || !floor.getFluidState().isEmpty()
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE)||floor.is(Blocks.CACTUS)||floor.is(Blocks.BARRIER)||floor.is(Blocks.BEDROCK)||floor.is(net.minecraft.tags.BlockTags.LEAVES))return false;
        }return true;
    }
    static void begin(MinecraftServer s,BlockPos p){long t=now(s),land=t+warning(),unlock=land+PvpBattleConfig.AIR_LOCK.get()*20L;
        marker=new Marker(true,p,t,land,unlock,unlock+PvpBattleConfig.AIR_LIFE.get()*20L);
        int min=PvpBattleConfig.AIR_MIN.get(),max=Math.max(min,PvpBattleConfig.AIR_MAX.get());due=t+(min+s.overworld().random.nextInt(max-min+1))*20L;
        choices=List.of();attempt=0;retry=0;publish(s);
        notice(s,"补给舱将在 "+PvpBattleConfig.AIR_NOTICE.get()+" 秒后降落：§e"+p.getX()+" / "+p.getY()+" / "+p.getZ()+" §7（M 地图已标记）",SoundEvents.NOTE_BLOCK_BELL.value());}
    private static void makeHandle(ServerLevel l){
        Interaction e=new Interaction(EntityType.INTERACTION,l){@Override public boolean shouldBeSaved(){return false;}};
        var n=new CompoundTag();e.saveWithoutId(n);n.putFloat("width",1.55f);n.putFloat("height",1.45f);n.putBoolean("Invulnerable",true);
        e.load(n);e.setPos(marker.pos.getX()+.5,marker.pos.getY(),marker.pos.getZ()+.5);
        if(l.addFreshEntity(e))handle=e;
    }
    static boolean eligible(ServerPlayer p){return marker.active && p.server!=null && p.serverLevel()==p.server.overworld()
        && BattleManager.raidRoundId()==round && BattleManager.airSafe(marker.pos) && BattleManager.canCast(p)
        && p.distanceToSqr(Vec3.atCenterOf(marker.pos))<=36;}
    static boolean open(ServerPlayer p){
        if(!eligible(p))return false;long t=now(p.server);if(t<marker.unlock){p.displayClientMessage(Component.literal("§6封条解除还有 "+((marker.unlock-t+19)/20)+" 秒"),true);return false;}
        if(t>=marker.end)return false;
        if(!opened){
            var bag=new SimpleContainer(27){@Override public boolean canPlaceItem(int i,ItemStack st){return false;}};
            var params=new LootParams.Builder(p.serverLevel()).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(marker.pos)).create(LootContextParamSets.CHEST);
            var rolled=p.server.getLootData().getLootTable(TABLE).getRandomItems(params);
            if(rolled.isEmpty())rolled.add(new ItemStack(Items.GOLDEN_CARROT,4));
            for(ItemStack st:rolled)if(!st.is(BattleScrolls.CUPID.get()))bag.addItem(st);
            ItemStack love=Cupid.bonus(p.server);if(!love.isEmpty())bag.addItem(love);
            if(bag.isEmpty())bag.addItem(new ItemStack(Items.GOLDEN_CARROT,4));
            inventory=bag;opened=true;
        }
        final SimpleContainer bag=inventory;
        if(bag==null||bag.isEmpty())return false;
        return p.openMenu(new SimpleMenuProvider((id,inv,pl)->lootMenu(id,inv,bag),Component.literal("星港空投 · 争夺补给"))).isPresent();
    }
    static ChestMenu lootMenu(int id,net.minecraft.world.entity.player.Inventory inv,SimpleContainer bag){
        return new ChestMenu(MenuType.GENERIC_9x3,id,inv,bag,3){
            {for(int i=0;i<27;i++){Slot before=slots.get(i); Slot take=new Slot(bag,i,before.x,before.y){@Override public boolean mayPlace(ItemStack item){return false;}};take.index=i;slots.set(i,take);}}
            @Override public boolean stillValid(Player pl){return pl instanceof ServerPlayer sp && bag==inventory&&eligible(sp)&&now(sp.server)<marker.end;}
            @Override public ItemStack quickMoveStack(Player pl,int slot){return slot>=27?ItemStack.EMPTY:super.quickMoveStack(pl,slot);}
        };
    }
    static void interact(PlayerInteractEvent e,Entity target){if(e.getEntity() instanceof ServerPlayer sp && target==handle){
        if(e.getHand()==InteractionHand.MAIN_HAND)open(sp);e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}}
    @SubscribeEvent public static void onSpecific(PlayerInteractEvent.EntityInteractSpecific e){interact(e,e.getTarget());}
    @SubscribeEvent public static void onGeneral(PlayerInteractEvent.EntityInteract e){interact(e,e.getTarget());}
}
