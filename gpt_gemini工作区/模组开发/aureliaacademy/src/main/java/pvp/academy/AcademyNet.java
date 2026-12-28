package pvp.academy;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Stage changes are server-owned. Clients may attest only to the listed presentation facts. */
public final class AcademyNet {
    private AcademyNet() {}
    private static final String VERSION = "1";
    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation("aureliaacademy", "lessons"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Set<String> UI = Set.of("camera","combat_mode","target_lock","skill_tree",
        "class_target_cancel","class_selector_released","loot_inventory","team_map","team_roster");
    public record View(String hall,int step,String expected,String hint,long nonce,int completeMask,int skipMask) {
        public boolean active(){return !hall.isEmpty();}
        public boolean expects(String id){return active() && expected.equals(id);}
    }
    private record Proof(String id,long nonce,int witness) {}
    private static boolean registered;
    public static synchronized void register(){
        if (registered) return;
        registered=true;
        NET.registerMessage(0, View.class, (v,b)->{
            b.writeUtf(v.hall,32); b.writeVarInt(v.step); b.writeUtf(v.expected,48); b.writeUtf(v.hint,512);
            b.writeLong(v.nonce); b.writeVarInt(v.completeMask); b.writeVarInt(v.skipMask);
        }, b->new View(b.readUtf(32),b.readVarInt(),b.readUtf(48),b.readUtf(512),b.readLong(),b.readVarInt(),b.readVarInt()),
            AcademyNet::client,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, Proof.class,(v,b)->{b.writeUtf(v.id,48); b.writeLong(v.nonce); b.writeVarInt(v.witness);},
            b->new Proof(b.readUtf(48),b.readLong(),b.readVarInt()),AcademyNet::server,Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    private static final Map<ServerPlayer,View> CURRENT = new WeakHashMap<>(); // server main thread only
    public static void snapshot(ServerPlayer p,String hall,int step,String expected,String hint,long nonce,int completeMask,int skipMask){
        View v=new View(hall,step,expected,hint,nonce,completeMask,skipMask);
        if(v.active())CURRENT.put(p,v); else CURRENT.remove(p);
        NET.send(PacketDistributor.PLAYER.with(()->p),v);
    }
    private static void client(View v,Supplier<NetworkEvent.Context> supplier){
        NetworkEvent.Context ctx=supplier.get();
        if(ctx.getDirection()==NetworkDirection.PLAY_TO_CLIENT)
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->pvp.academy.client.AcademyClient.receive(v)));
        ctx.setPacketHandled(true);
    }
    /** One tiny, bounded entry per live connection; malformed and excess requests never enter server work queue. */
    private static final Map<Connection,Budget> BUDGETS=new WeakHashMap<>();
    private static final class Budget { double tokens=6; long at=System.nanoTime(); }
    private static synchronized boolean allow(Connection connection){
        Budget b=BUDGETS.computeIfAbsent(connection,c->new Budget());
        long now=System.nanoTime(); b.tokens=Math.min(6,b.tokens+Math.max(0,now-b.at)/250_000_000D); b.at=now;
        if(b.tokens<1)return false; --b.tokens; return true;
    }
    private static void server(Proof msg,Supplier<NetworkEvent.Context> supplier){
        NetworkEvent.Context ctx=supplier.get();
        if(ctx.getDirection()==NetworkDirection.PLAY_TO_SERVER && UI.contains(msg.id) && allow(ctx.getNetworkManager())){
            ctx.enqueueWork(()->{
                ServerPlayer p=ctx.getSender();
                if(p==null || !p.isAlive() || !ctx.getNetworkManager().isConnected()) return;
                boolean release="class_selector_released".equals(msg.id);
                View v=CURRENT.get(p);
                if(v==null || v.nonce()!=msg.nonce || !v.expects(release?"class_target_release":msg.id))return;
                if(release || "target_lock".equals(msg.id)){
                    if(!(p.serverLevel().getEntity(msg.witness) instanceof LivingEntity e) || !e.isAlive()
                        || p.distanceToSqr(e)>32*32 || !e.getTags().contains("academy.owner."+p.getUUID()))return;
                    if(release){CombatLessons.released(p,e.getUUID()); return;}
                }else if(msg.witness!=-1)return;
                Academy.ui(p,msg.id,msg.nonce); // Core rechecks hall, expected step, session token and region.
            });
        }
        ctx.setPacketHandled(true);
    }
    public static void report(String id,long nonce,int witness){
        if(UI.contains(id)) NET.sendToServer(new Proof(id,nonce,witness));
    }
}