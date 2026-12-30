package abyss;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.*;

final class GazeSkills {
    static final int[] CD={160,240,2400};
    static final String[] KEYS={"thegaze.eye_until","thegaze.ring_until","thegaze.until"};
    record Press(int slot) {}
    record Sync(int z,int x,int c) {}
    record Effect(int kind,int entity,Vec3 pos) {}
    record Link(UUID caster, UUID target) {}
    record Charge(ServerLevel world,long due) {}
    record Hold(LivingEntity entity,long until) {}
    static final Map<UUID,Charge> charging=new HashMap<>();
    static final Map<Link,Long> marks=new HashMap<>();
    static final Map<UUID,Hold> locks=new HashMap<>();
    static Consumer<Sync> syncClient=v->{};
    static Consumer<Effect> fxClient=v->{};

    static void register(){
        Gaze.NET.messageBuilder(Press.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeByte(m.slot)).decoder(b->new Press(b.readUnsignedByte()))
            .consumerMainThread((m,ctx)->{var p=ctx.get().getSender();if(p!=null)cast(p,m.slot);}).add();
        Gaze.NET.messageBuilder(Sync.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeVarInt(m.z);b.writeVarInt(m.x);b.writeVarInt(m.c);})
            .decoder(b->new Sync(b.readVarInt(),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((m,c)->syncClient.accept(m)).add();
        Gaze.NET.messageBuilder(Effect.class,4,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeByte(m.kind);b.writeVarInt(m.entity);b.writeDouble(m.pos.x);b.writeDouble(m.pos.y);b.writeDouble(m.pos.z);})
            .decoder(b->new Effect(b.readUnsignedByte(),b.readVarInt(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble())))
            .consumerMainThread((m,c)->fxClient.accept(m)).add();
    }
    static boolean holding(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(Gaze.STAFF.get());}
    static int left(ServerPlayer p,int i){return (int)Math.max(0,Math.min(CD[i],p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(KEYS[i])-Gaze.now(p)));}
    static void sync(ServerPlayer p){Gaze.NET.send(PacketDistributor.PLAYER.with(()->p),new Sync(left(p,0),left(p,1),left(p,2)));}
    static void spent(ServerPlayer p,int i){
        var store=p.getPersistentData();var saved=store.getCompound(Player.PERSISTED_NBT_TAG);
        saved.putLong(KEYS[i],Gaze.now(p)+CD[i]);store.put(Player.PERSISTED_NBT_TAG,saved);sync(p);
    }
    static boolean can(ServerPlayer p,LivingEntity t){return t.isAlive()&&!t.isRemoved()&&t.level()==p.level()&&!AllyCheck.isFriendly(p,t);}
    static LivingEntity aim(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().normalize().scale(24));
        Vec3 hit=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        double best=eye.distanceToSqr(hit)+1e-7;LivingEntity first=null;
        for(var t:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,hit).inflate(.3),t->can(p,t))){
            var box=t.getBoundingBox().inflate(.20);
            var pt=box.contains(eye)?Optional.of(eye):box.clip(eye,hit);
            if(pt.isEmpty()||!p.hasLineOfSight(t))continue;double dist=pt.get().distanceToSqr(eye);
            if(dist<best){best=dist;first=t;}
        }return first;
    }
    static boolean hurt(ServerPlayer p,LivingEntity t,float amount){
        int inv=t.invulnerableTime;t.invulnerableTime=0;
        try{return GazeDamageContext.run(t,p,false,()->t.hurt(t.damageSources().indirectMagic(p,p),amount));}
        finally{t.invulnerableTime=Math.max(t.invulnerableTime,inv);}
    }
    static void fx(ServerLevel w,int kind,LivingEntity t){
        var pos=t.position();var packet=new Effect(kind,t.getId(),pos);
        for(var viewer:w.players())if(viewer.distanceToSqr(t)<=48*48)Gaze.NET.send(PacketDistributor.PLAYER.with(()->viewer),packet);
    }
    static void cast(ServerPlayer p,int i){
        if(i<0||i>2||!holding(p)||left(p,i)>0||charging.containsKey(p.getUUID()))return;
        var w=p.serverLevel();var now=Gaze.now(p);
        if(i==0){
            var t=aim(p);if(t==null)return;
            spent(p,0);if(hurt(p,t,10)&&t.isAlive()){marks.put(new Link(p.getUUID(),t.getUUID()),now+80);fx(w,0,t);}
        }else if(i==1){
            spent(p,1);fx(w,1,p);
            for(var t:w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(12),t->can(p,t)&&p.distanceToSqr(t)<=144)){
                boolean marked=marks.getOrDefault(new Link(p.getUUID(),t.getUUID()),0L)>now;
                if(hurt(p,t,marked?18f:12f)&&t.isAlive()){locks.put(t.getUUID(),new Hold(t,now+20));t.setSprinting(false);
                    if(t instanceof ServerPlayer client)Gaze.NET.send(PacketDistributor.PLAYER.with(()->client),new Effect(2,t.getId(),t.position()));}
            }
        }else{charging.put(p.getUUID(),new Charge(w,now+Gaze.CHARGE));Gaze.send(p,S2CGazeEclipsePacket.START);}
    }
    static void tick(MinecraftServer s){
        long now=s.overworld().getGameTime();
        marks.values().removeIf(v->now>=v);
        locks.values().removeIf(v->{if(now>=v.until||!v.entity.isAlive()||v.entity.isRemoved())return true;v.entity.setSprinting(false);return false;});
        for(var entry:List.copyOf(charging.entrySet())){
            var p=s.getPlayerList().getPlayer(entry.getKey());var c=entry.getValue();
            if(p==null||p.serverLevel()!=c.world||!holding(p)){charging.remove(entry.getKey());if(p!=null)Gaze.send(p,S2CGazeEclipsePacket.CANCEL);}
            else if(now>=c.due){charging.remove(entry.getKey());spent(p,2);Gaze.release(p);}
        }
    }
    static void leave(LivingEntity t){
        UUID id=t.getUUID(); if(charging.remove(id)!=null&&t instanceof ServerPlayer p)Gaze.send(p,S2CGazeEclipsePacket.CANCEL);
        marks.keySet().removeIf(k->k.caster.equals(id)||k.target.equals(id));locks.remove(id);
    }
    static void clear(){marks.clear();charging.clear();locks.clear();}
}