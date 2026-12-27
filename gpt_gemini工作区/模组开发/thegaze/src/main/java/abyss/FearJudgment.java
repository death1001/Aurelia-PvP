package abyss;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.network.PacketDistributor;

final class FearJudgment {
    static final int FEAR_TICKS=40, REQUIRED=16, OPEN=15, CLOSE=112;
    static final UUID SPEED_ID=UUID.fromString("ac4db4f7-73bc-4e6f-aa8c-ad7bcda20708");
    // Keep in exact agreement with the world-space sphere's eclipse_sky.fsh STAR.
    static final Vec3 EYE=new Vec3(.240,.555,.796).normalize();
    static final double CONE=Math.cos(Math.toRadians(18));
    static float extra(float primary){return Math.max(0,Math.min(8f,primary*.25f));}
    static int advance(int amount,boolean viewing){return Math.min(REQUIRED,Math.max(0,amount+(viewing?1:-2)));}

    record Cast(Gaze.Strike strike, Map<UUID,Integer> progress, Set<UUID> judged, Set<UUID> recipients) {
        Cast(Gaze.Strike strike){this(strike,new HashMap<>(),new HashSet<>(),new HashSet<>());
            for(ServerPlayer p:strike.level().players())recipients.add(p.getUUID());
        }
    }
    record Pressure(LivingEntity target, Map<UUID,Long> sources) {}
    private final Map<UUID,Pressure> fear=new HashMap<>();
    private final List<Cast> casts=new ArrayList<>();
    private final Map<UUID,PressurePacket> sent=new HashMap<>();

    void start(Gaze.Strike s){casts.add(new Cast(s));}

    void apply(LivingEntity target,UUID caster,long now){
        if(!target.isAlive()||target.isSpectator())return;
        var attr=target.getAttribute(Attributes.MOVEMENT_SPEED);
        if(attr!=null&&attr.getModifier(SPEED_ID)==null)attr.addTransientModifier(new AttributeModifier(
            SPEED_ID,"The Gaze: dread",-.20,AttributeModifier.Operation.MULTIPLY_TOTAL));
        var state=fear.get(target.getUUID());
        if(state!=null&&state.target()!=target){remove(target.getUUID());state=null;
            if(attr!=null&&attr.getModifier(SPEED_ID)==null)attr.addTransientModifier(new AttributeModifier(SPEED_ID,"The Gaze: dread",-.20,AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if(state==null){state=new Pressure(target,new HashMap<>());fear.put(target.getUUID(),state);}
        state.sources().put(caster,now+FEAR_TICKS);
        target.setSprinting(false);
    }
    private void remove(UUID id){
        var state=fear.remove(id);if(state==null)return;
        var attr=state.target().getAttribute(Attributes.MOVEMENT_SPEED);
        if(attr!=null)attr.removeModifier(SPEED_ID);
    }
    void leave(LivingEntity p){
        remove(p.getUUID());sent.remove(p.getUUID());clearSource(p.getUUID());
        for(Cast c:List.copyOf(casts)){
            c.progress().remove(p.getUUID());c.recipients().remove(p.getUUID());
            if(c.strike().caster().equals(p.getUUID())){casts.remove(c);Gaze.abort(c.strike());}
        }
        // Keep judged UUID for active casts even on respawn/rejoin to forbid duplicate hits.
    }
    private void clearSource(UUID source){
        for(var e:new ArrayList<>(fear.entrySet())){
            e.getValue().sources().remove(source);
            if(e.getValue().sources().isEmpty())remove(e.getKey());
        }
    }
    void clear(){
        for(UUID id:new ArrayList<>(fear.keySet()))remove(id);
        casts.clear();sent.clear();
    }
    static boolean engaged(ServerPlayer target){
        Vec3 look=target.getLookAngle();if(look.dot(EYE)<CONE
            ||target.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)||target.isEyeInFluid(net.minecraft.tags.FluidTags.LAVA))return false;
        var level=target.serverLevel();Vec3 start=target.getEyePosition();
        if(level.getBlockState(net.minecraft.core.BlockPos.containing(start)).is(net.minecraft.world.level.block.Blocks.POWDER_SNOW))return false;
        // Walk the sight ray through resident chunks up to the build ceiling.
        // Stop at the first unloaded chunk: nonresident geometry is not drawn to the player.
        // No synchronous chunk load merely to check a sky cosmetic.
        Vec3 end=start.add(EYE.scale(Math.max(1,(level.getMaxBuildHeight()+1-start.y)/EYE.y)));
        return BlockGetter.traverseBlocks(start,end,new ClipContext(start,end,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,target),(ctx,pos)->{
                var ch=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
                if(ch==null)return Boolean.TRUE;
                var state=ch.getBlockState(pos);
                return ctx.getBlockShape(state,level,pos).clip(start,end,pos)==null?null:Boolean.FALSE;
            },ctx->Boolean.TRUE);
    }

    static boolean eligible(Cast c,ServerPlayer caster,ServerPlayer p){
        return c.recipients().contains(p.getUUID())&&p.isAlive()&&p.serverLevel()==c.strike().level()
            &&!AllyCheck.isFriendly(caster,p)&&!c.judged().contains(p.getUUID());
    }
    static int observe(Cast c,ServerPlayer caster,ServerPlayer p){
        UUID id=p.getUUID();
        if(!eligible(c,caster,p)){c.progress().remove(id);return 0;}
        int n=advance(c.progress().getOrDefault(id,0),engaged(p));
        if(n==REQUIRED){
            c.judged().add(id);c.progress().remove(id);
            int prior=p.invulnerableTime;p.invulnerableTime=0;
            try {p.hurt(p.damageSources().magic(),extra(Gaze.DAMAGE));}
            finally {p.invulnerableTime=prior;}
            return -1;
        }
        if(n>0)c.progress().put(id,n);else c.progress().remove(id);
        return n;
    }
    void tick(MinecraftServer server){
        Set<UUID> verdicts=new HashSet<>();Map<UUID,Integer> visible=new HashMap<>();
        for(var entry:new ArrayList<>(fear.entrySet())){
            var state=entry.getValue();var target=state.target();
            state.sources().values().removeIf(until->server.overworld().getGameTime()>=until);
            if(!target.isAlive()||target.isRemoved()||!(target.level() instanceof ServerLevel l)
                ||server.getLevel(l.dimension())!=l||state.sources().isEmpty()){
                remove(entry.getKey());continue;
            }
            if(target.isSprinting())target.setSprinting(false);
        }
        for(Cast c:List.copyOf(casts)){
            var s=c.strike();var level=s.level();var caster=server.getPlayerList().getPlayer(s.caster());
            if(caster==null||!caster.isAlive()||caster.serverLevel()!=level||server.getLevel(level.dimension())!=level){
                casts.remove(c);clearSource(s.caster());Gaze.abort(s);continue;
            }
            long age=level.getGameTime()-(s.due()-Gaze.HIT);
            if(age>=Gaze.DURATION){casts.remove(c);continue;}
            if(age<OPEN||age>=CLOSE)continue;
            Set<UUID> participating=new HashSet<>();
            for(ServerPlayer p:List.copyOf(level.players())){
                UUID id=p.getUUID();
                if(!eligible(c,caster,p))continue;
                participating.add(id);
                int n=observe(c,caster,p);
                if(n<0)verdicts.add(id);
                else if(n>0)visible.merge(id,n,Math::max);
            }
            c.progress().keySet().retainAll(participating);
        }
        for(ServerPlayer p:server.getPlayerList().getPlayers()){
            UUID id=p.getUUID();
            PressurePacket packet=new PressurePacket(visible.getOrDefault(id,0),fear.containsKey(id),verdicts.contains(id));
            if(!packet.equals(sent.getOrDefault(id,new PressurePacket(0,false,false)))){
                Gaze.NET.send(PacketDistributor.PLAYER.with(()->p),packet);
                sent.put(id,packet);
            }
        }
    }
}
