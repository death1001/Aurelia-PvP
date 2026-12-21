package pvp.pvploot;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class PlayerCompass extends Item {
    static final String TARGET="pvploot_target", UNTIL="pvploot_until", CD="pvploot_cd";
    public PlayerCompass(){super(new Properties().stacksTo(1).rarity(Rarity.RARE));}
    public void appendHoverText(ItemStack stack, Level level,List<Component> lines,TooltipFlag flags){
        lines.add(Component.literal("§c右键 · 全图锁定最近敌人 10 秒（超远距离穿墙可见） §7| 冷却 60 秒"));
        lines.add(Component.literal("§b同维度队友始终可见，无需手持"));
    }
    static boolean ally(ServerPlayer a,ServerPlayer b){
        int ta=0,tb=0;
        for(int i=1;i<=4;i++){
            if(a.getTags().contains("al_t"+i))ta=i;
            if(b.getTags().contains("al_t"+i))tb=i;
        }
        return ta!=0 || tb!=0 ? ta==tb : a.isAlliedTo(b) || b.isAlliedTo(a);
    }
    static boolean valid(ServerPlayer a,ServerPlayer b){
        return b!=a && b.isAlive() && !b.isSpectator() && !b.isCreative() && b.level()==a.level();
    }
    static boolean enabled(ServerPlayer p){
        var board=p.getScoreboard();
        var obj=board.getObjective("alba");
        return obj==null || !board.hasPlayerScore("#state",obj) || board.getOrCreatePlayerScore("#state",obj).getScore()==2;
    }
    public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer a){
            var data=a.getPersistentData();long now=level.getGameTime();
            if(!enabled(a))a.displayClientMessage(Component.literal("§e启程后才可侦察"),true);
            else if(data.getLong(CD)>now)a.displayClientMessage(Component.literal("§7冷却剩余 "+((data.getLong(CD)-now+19)/20)+" 秒"),true);
            else {
                var target=a.serverLevel().players().stream().filter(b->valid(a,b)&&!ally(a,b)).min(Comparator.comparingDouble(b->a.distanceToSqr(b))).orElse(null);
                if(target==null)a.displayClientMessage(Component.literal("§7当前维度没有可锁定的敌人"),true);
                else {
                    data.putUUID(TARGET,target.getUUID());data.putLong(UNTIL,now+200);data.putLong(CD,now+1200);
                    a.getCooldowns().addCooldown(this,1200);
                    update(a);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    public record Mark(int id,double x,double y,double z,boolean friend){}
    public record Radar(List<Mark> marks){
        static void encode(Radar r,FriendlyByteBuf b){
            b.writeVarInt(r.marks.size());
            for(var m:r.marks){b.writeVarInt(m.id);b.writeFloat((float)m.x);b.writeFloat((float)m.y);b.writeFloat((float)m.z);b.writeBoolean(m.friend);}
        }
        static Radar decode(FriendlyByteBuf b){
            List<Mark> list=new ArrayList<>();
            for(int i=b.readVarInt();i>0;i--)list.add(new Mark(b.readVarInt(),b.readFloat(),b.readFloat(),b.readFloat(),b.readBoolean()));
            return new Radar(list);
        }
    }
    private static final Map<ServerPlayer,Boolean> LAST_EMPTY=new WeakHashMap<>();
    static void update(ServerPlayer a){
        var data=a.getPersistentData();long now=a.level().getGameTime();
        boolean scan=enabled(a)&&data.hasUUID(TARGET)&&now<data.getLong(UNTIL);
        List<Mark> list=new ArrayList<>();
        if(!a.isSpectator())for(var b:a.serverLevel().players()){
            if(!valid(a,b))continue;
            boolean friend=ally(a,b);
            if(!friend&&(!scan||!data.getUUID(TARGET).equals(b.getUUID())))continue;
            list.add(new Mark(b.getId(),b.getX(),b.getY(),b.getZ(),friend));
            if(!friend){
                double angle=Math.toDegrees(Math.atan2(a.getX()-b.getX(),b.getZ()-a.getZ()))-a.getYRot();
                String arrow="↑↗→↘↓↙←↖".substring(Math.floorMod((int)Math.round(angle/45),8),Math.floorMod((int)Math.round(angle/45),8)+1);
                a.displayClientMessage(Component.literal("§c"+arrow+" "+b.getScoreboardName()+"  "+Math.round(a.distanceTo(b))+" 格  §e"+((data.getLong(UNTIL)-now+19)/20)+"s"),true);
            }
        }
        boolean empty=list.isEmpty();
        if(empty && Boolean.TRUE.equals(LAST_EMPTY.get(a)))return;
        LAST_EMPTY.put(a,empty);
        PvpLootMod.NET.send(PacketDistributor.PLAYER.with(()->a),new Radar(list));
    }
    @SubscribeEvent public static void clonePlayer(net.minecraftforge.event.entity.player.PlayerEvent.Clone e){
        var old=e.getOriginal().getPersistentData();
        var data=e.getEntity().getPersistentData();
        data.putLong(CD,old.getLong(CD));
        data.putBoolean("pvploot_pending",old.getBoolean("pvploot_pending"));
        for(String tag:e.getOriginal().getTags())if(tag.matches("al_t[1-4]"))e.getEntity().addTag(tag);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer a){
            if(a.tickCount%20==0 && a.getPersistentData().getBoolean("pvploot_pending"))PvpLootMod.kit(a);
            if(a.tickCount%8==0 || a.level().getGameTime()==a.getPersistentData().getLong(UNTIL))update(a);
        }
    }
}
