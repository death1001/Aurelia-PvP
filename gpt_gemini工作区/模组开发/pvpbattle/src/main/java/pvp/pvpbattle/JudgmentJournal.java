package pvp.pvpbattle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Durable return locations. Write before entering; clear only after the restored player has saved. */
final class JudgmentJournal extends SavedData {
    record Return(ResourceKey<Level> dimension, Vec3 pos, float yaw, float pitch, boolean monarch, float hp, float maxHp, float absorption, UUID roundId) {
        static Return from(ServerPlayer p, boolean king) {
            return new Return(p.serverLevel().dimension(),p.position(),p.getYRot(),p.getXRot(),king,p.getHealth(),p.getMaxHealth(),p.getAbsorptionAmount(),BattleManager.judgmentRound());
        }
        CompoundTag write(UUID id) {
            CompoundTag n=new CompoundTag();n.putUUID("id",id);n.putString("dimension",dimension.location().toString());
            n.putDouble("x",pos.x);n.putDouble("y",pos.y);n.putDouble("z",pos.z);n.putFloat("yaw",yaw);n.putFloat("pitch",pitch);
            if(roundId!=null)n.putUUID("round",roundId);
            n.putBoolean("monarch",monarch);n.putFloat("hp",hp);n.putFloat("maxHp",maxHp);n.putFloat("absorption",absorption);return n;
        }
        static Return read(CompoundTag n){
            ResourceKey<Level> dim=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(n.getString("dimension")));
            Vec3 p=new Vec3(n.getDouble("x"),n.getDouble("y"),n.getDouble("z"));
            if(!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)) throw new IllegalArgumentException("nonfinite return position");
            return new Return(dim,p,n.getFloat("yaw"),n.getFloat("pitch"),n.getBoolean("monarch"),n.getFloat("hp"),n.getFloat("maxHp"),n.getFloat("absorption"),n.hasUUID("round")?n.getUUID("round"):null);
        }
    }
    private static final String BACKUP="pvpbattle.royal_judgment_return";
    private final Map<UUID,Return> pending=new LinkedHashMap<>();
    static JudgmentJournal get(MinecraftServer s){return s.overworld().getDataStorage().computeIfAbsent(JudgmentJournal::load,JudgmentJournal::new,"aurelia_royal_judgment");}
    static JudgmentJournal load(CompoundTag root){
        JudgmentJournal j=new JudgmentJournal();for(Tag t:root.getList("returns",Tag.TAG_COMPOUND))try{CompoundTag n=(CompoundTag)t;j.pending.put(n.getUUID("id"),Return.read(n));}catch(RuntimeException e){com.mojang.logging.LogUtils.getLogger().error("Invalid royal judgment return journal entry",e);}return j;
    }
    @Override public CompoundTag save(CompoundTag root){ListTag l=new ListTag();pending.forEach((id,r)->l.add(r.write(id)));root.put("returns",l);return root;}
    Return get(UUID id){return pending.get(id);}
    boolean pending(ServerPlayer p){return pending.containsKey(p.getUUID())||p.getPersistentData().contains(BACKUP,Tag.TAG_COMPOUND);}
    static void invalidateAll(MinecraftServer s){
        JudgmentJournal j=get(s);
        for(ServerPlayer p:s.getPlayerList().getPlayers()){
            p.getPersistentData().remove(BACKUP);
            p.getAttribute(Attributes.MAX_HEALTH).removeModifier(Judgment.HP_TOKEN);
        }
        if(!j.pending.isEmpty()){j.pending.clear();j.setDirty();s.overworld().getDataStorage().save();}
    }
    void begin(MinecraftServer s,ServerPlayer king,ServerPlayer hunter){
        if(pending.containsKey(king.getUUID())||pending.containsKey(hunter.getUUID()))throw new IllegalStateException("unrecovered royal judgment return");
        pending.put(king.getUUID(),Return.from(king,true));pending.put(hunter.getUUID(),Return.from(hunter,false));
        for(ServerPlayer p:List.of(king,hunter))p.getPersistentData().put(BACKUP,pending.get(p.getUUID()).write(p.getUUID()));
        setDirty();s.overworld().getDataStorage().save();s.getPlayerList().saveAll();
    }
    boolean recover(ServerPlayer p){
        Return r=pending.get(p.getUUID());if(r==null&&p.getPersistentData().contains(BACKUP,Tag.TAG_COMPOUND)){try{r=Return.read(p.getPersistentData().getCompound(BACKUP));}catch(RuntimeException e){com.mojang.logging.LogUtils.getLogger().error("Invalid player backup for judgment return",e);}}if(r==null || r.roundId()==null || !r.roundId().equals(BattleManager.judgmentRound()) || BattleManager.isEliminated(p.getUUID()) || p.isSpectator()){
            // Never overwrite a new life, move a spectator camera, or replay pre-crash/pre-upgrade data.
            p.getPersistentData().remove(BACKUP);
            p.getAttribute(Attributes.MAX_HEALTH).removeModifier(Judgment.HP_TOKEN);
            if(pending.remove(p.getUUID())!=null){setDirty();p.server.overworld().getDataStorage().save();}
            return false;
        }
        if(!p.isAlive())return false; // use respawn/login event, never teleport a corpse into live combat
        MinecraftServer s=p.server;
        if(r.monarch){p.getAttribute(Attributes.MAX_HEALTH).removeModifier(Judgment.HP_TOKEN);
            if(Float.isFinite(r.hp)&&r.hp>0)p.setHealth(Math.min(r.hp,p.getMaxHealth()));p.setAbsorptionAmount(Math.max(0,r.absorption));}
        ServerLevel w=s.getLevel(r.dimension);Vec3 origin=r.pos;if(w==null){w=s.overworld();origin=Vec3.atBottomCenterOf(w.getSharedSpawnPos());}
        Vec3 destination=safe(w,p,origin);
        Judgment.teleport(p,w,destination,r.yaw,r.pitch);
        p.getPersistentData().remove(BACKUP);s.getPlayerList().saveAll(); // if crash before journal clear, the saved position/health is still idempotently restored
        pending.remove(p.getUUID());setDirty();s.overworld().getDataStorage().save();return true;
    }
    private static boolean valid(ServerLevel w,ServerPlayer p,Vec3 v){
        BlockPos b=BlockPos.containing(v);if(v.y<w.getMinBuildHeight()+1||v.y>w.getMaxBuildHeight()-2||Judgment.protectedArea(w,v))return false;
        if(!w.getWorldBorder().isWithinBounds(b))return false;
        w.getChunk(b);
        return w.getBlockState(b.below()).isFaceSturdy(w,b.below(),net.minecraft.core.Direction.UP)
            && w.getFluidState(b).isEmpty()&&w.getFluidState(b.below()).isEmpty()&&w.noCollision(p,p.getDimensions(Pose.STANDING).makeBoundingBox(v));
    }
    static Vec3 safe(ServerLevel w,ServerPlayer p,Vec3 origin){
        // Exact coordinates/yaw/pitch if they are still safe. Otherwise find a nearby legal landing.
        if(valid(w,p,origin))return origin;
        BlockPos b=BlockPos.containing(origin);
        for(int r=0;r<=5;r++)for(int dy=0;dy<=8;dy++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            for(int sign:new int[]{-1,1}) {Vec3 v=Vec3.atBottomCenterOf(b.offset(dx,dy*sign,dz));if(valid(w,p,v))return v;}
        }
        // World spawn is used only if the recorded dimension/position has become unusable.
        BlockPos spawn=w.getSharedSpawnPos();for(int r=0;r<6;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            BlockPos xz=spawn.offset(dx,0,dz);w.getChunk(xz);int y=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,xz.getX(),xz.getZ());Vec3 v=new Vec3(xz.getX()+.5,y,xz.getZ()+.5);if(valid(w,p,v))return v;
        }
        return Vec3.atBottomCenterOf(spawn);
    }
}
