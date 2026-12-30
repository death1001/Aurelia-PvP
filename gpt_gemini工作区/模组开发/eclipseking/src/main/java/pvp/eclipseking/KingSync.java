package pvp.eclipseking;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only server snapshots. Item use and commands already travel over vanilla C2S. */
public record KingSync(UUID id, boolean transformed,int sun,int guard,int limit,float hp,int max,boolean open,boolean down,boolean protection,UUID session,int melee,long meleeStart,float meleeYaw,long shieldFade,long flash,long qReady,long eReady,long rReady,long fReady,long vReady,long gReady,int form,int formGoal,long shiftStart) {
    public float meleeFrame(float tick){return form==3&&melee>=1&&melee<=3?tick*1.2f:tick;}
    private static final Map<UUID,KingSync> CLIENT = new HashMap<>();
    public static KingSync get(UUID id){return CLIENT.get(id);}
    public static double[] clientAttributeBonuses(UUID id){return clientActive(id)?new double[]{EclipseKing.PHYSICAL_BONUS,EclipseKing.BASE_DAMAGE_REDUCTION,EclipseKing.LIFESTEAL,EclipseKing.MOVE_BONUS}:new double[0];}
    static long ready(ServerPlayer p,Regalia r,String name){int left=r.d.getInt("cd"+name)-r.time();return left<=0?0:p.level().getGameTime()+left;}
    public long ready(int n){return switch(n){case 0->qReady;case 1->eReady;case 2->rReady;case 3->fReady;case 4->vReady;default->gReady;};}
    static KingSync snapshot(ServerPlayer p,boolean on) {
        Regalia r=Regalia.of(p);
        var m=Halberd.view(p);
        return new KingSync(p.getUUID(),on,r.sun(),r.guard(),r.limit(),on?p.getHealth():0,on?Math.round(p.getMaxHealth()):0,r.open(),r.down(),false,Halberd.session(p),m==null?0:m.type,m==null||m.type==0?0:m.anchor,m==null||m.type==0?0:m.yaw,m==null?-999:m.shieldFade,m==null?-999:m.flash,ready(p,r,"Q"),ready(p,r,"E"),ready(p,r,"R"),ready(p,r,"F"),ready(p,r,"V"),ready(p,r,"G"),r.phase(),r.target(),r.shifting()?p.level().getGameTime()-r.shiftAge():-1L);
    }
    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(EclipseKing.ID,"state"), () -> "14", "14"::equals, "14"::equals);
    public record Intent(UUID session,int seq,int op) {}
    public enum Contact { NORMAL, FINISH, SKILL, PARRY, DOMAIN, GUARD, COUNTER }
    public record Impact(UUID actor,long tick,Contact kind,boolean incoming) {}
    private static final Map<UUID,Impact> IMPACTS=new HashMap<>();
    public static Impact latest(UUID id){return IMPACTS.get(id);}
    public static long lastImpact(UUID id){var hit=latest(id);return hit==null?-999L:hit.tick;}
    static void impact(ServerPlayer p,Contact kind,boolean incoming){
        if(p.connection!=null && !(p instanceof net.minecraftforge.common.util.FakePlayer))
            NET.send(PacketDistributor.PLAYER.with(()->p),new Impact(p.getUUID(),p.level().getGameTime(),kind,incoming));
    }
    public enum Result { PRESS, QUEUED, ACCEPT, RECAST, BUSY, COOLING, EMPTY, LOCKED }
    public record Receipt(UUID session,int seq,int op,Result result) {}
    public static Receipt receipt;
    static void reply(ServerPlayer p,int seq,int op,Result result){
        if(p.connection!=null && !(p instanceof net.minecraftforge.common.util.FakePlayer))
            NET.send(PacketDistributor.PLAYER.with(()->p),new Receipt(Halberd.session(p),seq,op,result));
    }
    public static void request(UUID session,int seq,int op){NET.sendToServer(new Intent(session,seq,op));}
    public record SkillView(UUID id,UUID actor,int kind,long start,net.minecraft.world.phys.Vec3 origin,net.minecraft.world.phys.Vec3 position,float yaw,int end,int form,List<net.minecraft.world.phys.Vec3> points,boolean remove,String dimension) {}
    static final Map<UUID,SkillView> SKILLS=new HashMap<>();
    // Kind 14 is a transient pulse keyed by domain, independent of its periodic snapshot.
    private static final Map<UUID,SkillView> PULSES=new HashMap<>();
    public static SkillView pulseOf(UUID domain){return PULSES.get(domain);}
    public static Collection<SkillView> skills(){return Collections.unmodifiableCollection(SKILLS.values());}
    public static void expireSkills(String dim,long now){SKILLS.values().removeIf(s->!s.dimension.equals(dim)||now-s.start>=300||s.kind==13&&now-s.start>=s.end);
        PULSES.values().removeIf(s->!s.dimension.equals(dim)||now-s.start>=20);
    }
    static void skill(ServerPlayer p,RoyalSkills.Cast c,boolean remove){

        var msg=new SkillView(c.id,p.getUUID(),c.type,c.anchor,c.origin,c.pos,c.yaw,c.end,c.form,remove?List.of():c.points,remove,c.level.dimension().location().toString());
        // A locked domain must be visible also to late arrivals not tracking the monarch.
        for(var watcher:c.level.players())if(watcher.connection!=null){
            if(remove){if(!c.audience.contains(watcher.getUUID()))continue;}
            else {if(CrownVitality.duel(p)&&p!=watcher&&RaidLink.split(p,watcher))continue;c.audience.add(watcher.getUUID());}
            NET.send(PacketDistributor.PLAYER.with(()->watcher),msg);
        }
    }
    // One short-lived set of visible embers per viewer and pulse. Never publish hidden player coordinates.
    static void pulse(ServerPlayer p,RoyalSkills.Cast c,List<ServerPlayer> targets){
        for(var watcher:c.level.players()){
            if(watcher.connection==null||watcher.distanceToSqr(c.origin)>64*64||CrownVitality.duel(p)&&p!=watcher&&RaidLink.split(p,watcher))continue;c.audience.add(watcher.getUUID());
            var visible=targets.stream().filter(q->q==watcher||watcher.hasLineOfSight(q))
                .sorted(java.util.Comparator.comparingDouble(q->watcher.distanceToSqr(q)))
                .limit(4).map(q->q.position()).toList();
            var msg=new SkillView(c.id,p.getUUID(),14,c.level.getGameTime(),c.origin,c.pos,c.yaw,-1,c.form,
                visible,false,c.level.dimension().location().toString());
            NET.send(PacketDistributor.PLAYER.with(()->watcher),msg);
        }
    }
    static void vec(net.minecraft.network.FriendlyByteBuf b,net.minecraft.world.phys.Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
    static net.minecraft.world.phys.Vec3 vec(net.minecraft.network.FriendlyByteBuf b){return new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    static void register() {
        Crowning.register(NET);
        HudChannel.register(NET);
        NET.messageBuilder(Receipt.class,6,NetworkDirection.PLAY_TO_CLIENT)
          .encoder((m,b)->{b.writeUUID(m.session);b.writeVarInt(m.seq);b.writeByte(m.op);b.writeEnum(m.result);})
          .decoder(b->new Receipt(b.readUUID(),b.readVarInt(),b.readUnsignedByte(),b.readEnum(Result.class)))
          .consumerMainThread((m,c)->{if(receipt==null||!m.session.equals(receipt.session)||m.seq>=receipt.seq)receipt=m;c.get().setPacketHandled(true);}).add();
        NET.messageBuilder(Impact.class,5,NetworkDirection.PLAY_TO_CLIENT)
          .encoder((m,b)->{b.writeUUID(m.actor);b.writeLong(m.tick);b.writeEnum(m.kind);b.writeBoolean(m.incoming);})
          .decoder(b->new Impact(b.readUUID(),b.readLong(),b.readEnum(Contact.class),b.readBoolean()))
          .consumerMainThread((m,c)->{var prev=IMPACTS.get(m.actor);
              if(prev==null||m.tick>prev.tick||m.tick==prev.tick&&m.kind==Contact.PARRY)IMPACTS.put(m.actor,m);c.get().setPacketHandled(true);}).add();
        NET.messageBuilder(SkillView.class,2,NetworkDirection.PLAY_TO_CLIENT)
          .encoder((m,b)->{b.writeUUID(m.id);b.writeUUID(m.actor);b.writeByte(m.kind);b.writeLong(m.start);vec(b,m.origin);vec(b,m.position);b.writeFloat(m.yaw);b.writeVarInt(m.end);b.writeByte(m.form);b.writeByte(m.points.size());for(var p:m.points)vec(b,p);b.writeBoolean(m.remove);b.writeUtf(m.dimension);})
          .decoder(b->{UUID id=b.readUUID(),actor=b.readUUID();int kind=b.readUnsignedByte();long start=b.readLong();var origin=vec(b);var pos=vec(b);float yaw=b.readFloat();int end=b.readVarInt(), form=b.readUnsignedByte();int n=b.readUnsignedByte();if(n>(kind==7||kind==13?13:kind==10?8:4))throw new IllegalArgumentException("locks");var points=new ArrayList<net.minecraft.world.phys.Vec3>();for(int i=0;i<n;i++)points.add(vec(b));return new SkillView(id,actor,kind,start,origin,pos,yaw,end,form,List.copyOf(points),b.readBoolean(),b.readUtf());})
          .consumerMainThread((m,c)->{if(m.remove){SKILLS.remove(m.id);PULSES.remove(m.id);}
              else if(m.kind==14)PULSES.put(m.id,m);
              else SKILLS.put(m.id,m);
              c.get().setPacketHandled(true);}).add();
        NET.messageBuilder(Intent.class,1,NetworkDirection.PLAY_TO_SERVER)
           .encoder((m,b)->{b.writeUUID(m.session);b.writeVarInt(m.seq);b.writeByte(m.op);})
           .decoder(b->new Intent(b.readUUID(),b.readVarInt(),b.readUnsignedByte()))
           .consumerMainThread((m,c)->{Halberd.input(c.get().getSender(),m.session,m.seq,m.op);c.get().setPacketHandled(true);}).add();
        NET.messageBuilder(KingSync.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg,b) -> { b.writeUUID(msg.id); b.writeBoolean(msg.transformed); b.writeByte(msg.sun); b.writeVarInt(msg.guard); b.writeVarInt(msg.limit); b.writeFloat(msg.hp); b.writeVarInt(msg.max); b.writeBoolean(msg.open); b.writeBoolean(msg.down); b.writeBoolean(msg.protection); b.writeUUID(msg.session); b.writeByte(msg.melee); b.writeLong(msg.meleeStart); b.writeFloat(msg.meleeYaw);b.writeLong(msg.shieldFade);b.writeLong(msg.flash);for(int i=0;i<6;i++)b.writeLong(msg.ready(i));b.writeByte(msg.form);b.writeByte(msg.formGoal);b.writeLong(msg.shiftStart); })
            .decoder(b -> new KingSync(b.readUUID(),b.readBoolean(),b.readByte(),b.readVarInt(),b.readVarInt(),b.readFloat(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readUUID(),b.readUnsignedByte(),b.readLong(),b.readFloat(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readUnsignedByte(),b.readUnsignedByte(),b.readLong()))
            .consumerMainThread((msg,ctx) -> {
                if (msg.transformed) CLIENT.put(msg.id,msg); else {CLIENT.remove(msg.id);SKILLS.values().removeIf(v->v.actor.equals(msg.id));PULSES.values().removeIf(v->v.actor.equals(msg.id));IMPACTS.remove(msg.id);}
                ctx.get().setPacketHandled(true);
            }).add();
    }
    public static boolean clientActive(UUID id) { return CLIENT.containsKey(id); }
    static KingSync visual(KingSync s){return new KingSync(s.id,s.transformed,s.sun,0,0,0,0,s.open,s.down,s.protection,new UUID(0,0),s.melee,s.meleeStart,s.meleeYaw,s.shieldFade,s.flash,0,0,0,0,0,0,s.form,s.formGoal,s.shiftStart);}
    static void broadcast(ServerPlayer p, boolean on) {
        if (!(p instanceof net.minecraftforge.common.util.FakePlayer) && p.connection != null)
            {var s=snapshot(p,on);NET.send(PacketDistributor.TRACKING_ENTITY.with(() -> p),visual(s));NET.send(PacketDistributor.PLAYER.with(() -> p),s);}
    }
    static void send(ServerPlayer watcher, ServerPlayer subject, boolean on) {
        var s=snapshot(subject,on);NET.send(PacketDistributor.PLAYER.with(() -> watcher),watcher==subject?s:visual(s));
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="eclipseking",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
    public static class Reset {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
            Crowning.scenes.clear();CLIENT.clear();SKILLS.clear();PULSES.clear();IMPACTS.clear();receipt=null;HudChannel.clear();
        }
    }
}
