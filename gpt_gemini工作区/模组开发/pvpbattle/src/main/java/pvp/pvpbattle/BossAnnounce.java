package pvp.pvpbattle;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Official arena bosses only. Attribution uses the fatal source, never a stale combat tracker. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID)
public final class BossAnnounce {
    private BossAnnounce(){}
    record Boss(String id,String name,int rgb,double x,double y,double z,double radius,double vertical){
        boolean at(Entity e){return Math.hypot(e.getX()-x,e.getZ()-z)<=radius && Math.abs(e.getY()-y)<=vertical;}
    }
    private static final Map<String,Boss> BOSSES=Map.of(
        "zulan_titan:zulan_titan",new Boss("zulan_titan:zulan_titan","祖蓝泰坦 · 断线守卫",0x64B8FF,14334.5,68,-1515.5,53,40),
        "white_night:vesper_cantor",new Boss("white_night:vesper_cantor","白夜 · 圣骸骑士",0xE5D6FF,14861.5,177,-3147.5,47,45),
        "malga:ashen_grand_duke",new Boss("malga:ashen_grand_duke","灰烬大公 · 玛尔迦",0xFF9A4D,13824.5,-7,-2847.5,64,15)
    );
    record Credit(String label,int rgb){}
    record Notice(Boss boss,Credit credit){}
    private record Pending(LivingDeathEvent event,LivingEntity entity,Notice notice,long epoch,long time,boolean bellCredit){}
    private static final Map<UUID,Pending> pending=new LinkedHashMap<>();
    private static final Set<UUID> announced=new HashSet<>();
    private static final ArrayDeque<Notice> queued=new ArrayDeque<>();
    private static long busyUntil;
    static void reset(){pending.clear();announced.clear();queued.clear();busyUntil=0;}
    static void systemTitle(MinecraftServer s){if(s!=null)busyUntil=Math.max(busyUntil,s.overworld().getGameTime()+72);}
    static Boss identify(LivingEntity e){
        var key=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());if(key==null)return null;
        Boss b=BOSSES.get(key.toString());if(b==null||!b.at(e))return null;
        if("zulan_titan:zulan_titan".equals(b.id())&&e.saveWithoutId(new CompoundTag()).getBoolean("MiniAlly"))return null;
        return b;
    }
    static UUID ownerOf(DamageSource source){UUID cause=ownerOf(source.getEntity());return cause==null?ownerOf(source.getDirectEntity()):cause;}
    private static UUID ownerOf(Entity entity){
        Set<Entity> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for(int i=0;entity!=null&&i<8&&seen.add(entity);i++){
            if(entity instanceof ServerPlayer p)return p.getUUID();
            if(entity instanceof OwnableEntity owned){
                LivingEntity next=owned.getOwner();
                if(next==null){return owned.getOwnerUUID();}entity=next;continue;
            }
            if(entity instanceof Projectile projectile){entity=projectile.getOwner();continue;}
            if(entity instanceof TraceableEntity trace){entity=trace.getOwner();continue;}
            return null;
        }
        return null;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel l)||l!=l.getServer().overworld()||!BattleManager.bossKillActive())return;
        LivingEntity v=e.getEntity();UUID id=v.getUUID();if(e.isCanceled()||announced.contains(id))return;
        Pending prior=pending.get(id);
        if(prior!=null&&!prior.event.isCanceled())return;
        if(prior!=null)pending.remove(id);
        Boss boss=identify(v);if(boss==null)return;
        UUID killer=ownerOf(e.getSource());Credit credit=BattleManager.bossCredit(l.getServer(),killer);if(credit==null)return;
        boolean bellCredit=boss.id().equals("white_night:vesper_cantor")&&HolyBell.qualifiesKiller(l,killer);
        pending.put(id,new Pending(e,v,new Notice(boss,credit),BattleManager.raidRoundId(),l.getGameTime(),bellCredit));
    }
    static Component title(Notice n){return Component.literal("✦ "+n.boss.name()+" ✦")
        .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(n.boss.rgb())).withBold(true));}
    static Component subtitle(Notice n){return Component.literal(n.credit.label()).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(n.credit.rgb())).withBold(true))
        .append(Component.literal("  完成击杀").withStyle(ChatFormatting.WHITE));}
    private static List<ServerPlayer> audience(MinecraftServer s){return s.getPlayerList().getPlayers().stream().filter(BattleManager::bossAudience).toList();}
    static void tick(MinecraftServer s){
        long t=s.overworld().getGameTime();long round=BattleManager.raidRoundId();
        if(!BattleManager.bossAnnouncementActive()){if(!pending.isEmpty()||!queued.isEmpty())reset();return;}
        for(var entry:new ArrayList<>(pending.entrySet())){
            Pending p=entry.getValue();if(p.epoch!=round||p.event.isCanceled()||p.entity.isAlive()||p.entity.isRemoved()&&p.entity.getRemovalReason()!=Entity.RemovalReason.KILLED){pending.remove(entry.getKey());continue;}
            if(t<=p.time)continue;pending.remove(entry.getKey());
            // Full previous game tick has finished. A canceled death/phase transition that restored health is rejected.
            if(!p.entity.isDeadOrDying()||!announced.add(entry.getKey()))continue;
            Notice n=p.notice;queued.addLast(n);
            if(p.bellCredit)HolyBell.award(s,p.entity);
            Component chat=Component.literal("§6[BOSS击杀] ").append(subtitle(n)).append(Component.literal("　·　")).append(title(n));
            for(ServerPlayer player:audience(s))player.sendSystemMessage(chat);
        }
        if(queued.isEmpty()||t<busyUntil)return;
        Notice n=queued.removeFirst();
        for(ServerPlayer p:audience(s)){
            p.connection.send(new ClientboundSetTitlesAnimationPacket(8,48,12));
            p.connection.send(new ClientboundSetTitleTextPacket(title(n)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle(n)));
        }
        busyUntil=t+72;
    }
}