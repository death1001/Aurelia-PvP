package pvp.eclipseking;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.pvpbattle.BattleManager;

@Mod.EventBusSubscriber(modid="eclipseking")
public final class Crowning {
    // Equip edge only. On interruption the item stays equipped, and must be removed to retry.
    static final class Attempt {
        final Vec3 start;
        final long round;
        final ItemStack crown;
        final String dim;
        int ticks;
        boolean stopped;
        Attempt(ServerPlayer p) {
            start=p.position(); crown=p.getInventory().getItem(39);
            round=round();dim=p.level().dimension().location().toString();
        }
    }
    static long round(){return Bridges.match()?BattleManager.raidRoundId():-1;}
    static final Map<ServerPlayer,Attempt> attempts=new WeakHashMap<>();
    static boolean wearing(ServerPlayer p){return p.getInventory().getItem(39).is(EclipseKing.AUTHORITY.get());}
    static void cancel(ServerPlayer p){
        var a=attempts.get(p);
        if(a==null || a.stopped) return;
        a.stopped=true; emit(p,0);
        p.displayClientMessage(Component.literal("§c加冕中断 · 重新佩戴王冠可再试"),true);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase==TickEvent.Phase.END && event.player instanceof ServerPlayer p) advance(p);
    }
    static void advance(ServerPlayer p) {
        if(Transformation.pending(p)) return;
        if(!wearing(p)){cancel(p);attempts.remove(p);return;}
        var a=attempts.get(p);
        if(a==null){
            a=new Attempt(p);attempts.put(p,a);
            String error=eligible(p);
            if(error!=null){a.stopped=true;p.displayClientMessage(Component.literal(error+" · 重新佩戴后再试"),true);return;}
            emit(p,1);
        }
        if(a.stopped) return;
        if(a.crown!=p.getInventory().getItem(39) || a.round!=round() || !a.dim.equals(p.level().dimension().location().toString())
            || a.start.distanceToSqr(p.position())>.25 || !p.isAlive() || p.isPassenger() || p.isSleeping() || p.isSpectator()) {
            cancel(p);return;
        }
        if(a.ticks%20==0) p.displayClientMessage(Component.literal("§6加冕 · "+(4-a.ticks/20)+" 秒 · 受伤或移动将中断"),true);
        if(++a.ticks<80) return;
        a.stopped=true;
        String error=eligible(p);
        if(error==null) error=Bridges.match()?RaidLink.coronate(p):
            Transformation.begin(p,null,EclipseKing.CONSUME.get() && !p.isCreative());
        if(error!=null) {
            emit(p,0);p.displayClientMessage(Component.literal(error+" · 王冠已保留"),true);
        } else {
            p.displayClientMessage(Component.empty(),true);
            emit(p,2);
            if(!Bridges.match()) p.sendSystemMessage(Component.literal("§6加冕完成 · /eclipseking off 解除"));
        }
    }
    static String eligible(ServerPlayer p){
        if(p.isSpectator() || !p.isAlive()) return "当前无法加冕";
        if(Bridges.match()) return BattleManager.crownError(p,EclipseKing.MIN_HUNTERS.get());
        return !EclipseKing.ENABLED.get() || (EclipseKing.OP_ONLY.get() && !p.hasPermissions(2))?"局外仅开放管理员试用":null;
    }

    // 0 cancel, 1 ritual, 2 commit, 3 death, 4 monarch victory, 5 hunter victory.
    public record Scene(UUID id,int kind,long start,Vec3 at,float yaw,String dimension) {}
    public static final Map<UUID,Scene> scenes=new LinkedHashMap<>();
    private static SimpleChannel net;
    static void register(SimpleChannel channel){
        net=channel;
        net.messageBuilder(Scene.class,4,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((s,b)->{b.writeUUID(s.id);b.writeByte(s.kind);b.writeLong(s.start);KingSync.vec(b,s.at);b.writeFloat(s.yaw);b.writeUtf(s.dimension);})
            .decoder(b->new Scene(b.readUUID(),b.readByte(),b.readLong(),KingSync.vec(b),b.readFloat(),b.readUtf()))
            .consumerMainThread((s,c)->{
                if(s.kind==0) scenes.remove(s.id);
                else {
                    if(scenes.size()>=16) scenes.remove(scenes.keySet().iterator().next());
                    scenes.put(s.id,s);
                }
                c.get().setPacketHandled(true);
            }).add();
    }
    static void emit(ServerPlayer p,int kind){
        switch(kind){
            case 0 -> KingSounds.play(p,KingSounds.CROWN_CANCEL,.50f,1f);
            case 1 -> KingSounds.play(p,KingSounds.CROWN_RITUAL,.80f,1f);
            case 2 -> KingSounds.play(p,KingSounds.CROWN_COMMIT,1f,1f);
            case 3 -> KingSounds.play(p,KingSounds.KING_DEATH,1.05f,1f);
        }
        var scene=new Scene(p.getUUID(),kind,p.level().getGameTime(),p.position(),p.getYRot(),p.level().dimension().location().toString());
        for(var viewer:p.serverLevel().players()) if(viewer.distanceToSqr(p)<48*48 && viewer.connection!=null && !(viewer instanceof FakePlayer))
            net.send(PacketDistributor.PLAYER.with(()->viewer),scene);
    }
    static void victory(MinecraftServer server,int winner) {
        if(winner==0)return;
        for(var p:server.getPlayerList().getPlayers()) {
            if(p instanceof FakePlayer || p.connection==null) continue;
            var scene=new Scene(UUID.randomUUID(),winner==1?4:5,p.level().getGameTime(),p.position(),p.getYRot(),p.level().dimension().location().toString());
            net.send(PacketDistributor.PLAYER.with(()->p),scene);
            KingSounds.privateTo(p,winner==1?KingSounds.KING_VICTORY:KingSounds.HUNTER_VICTORY,.80f);
        }
    }
}
