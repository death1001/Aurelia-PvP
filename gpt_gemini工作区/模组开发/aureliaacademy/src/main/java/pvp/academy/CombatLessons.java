package pvp.academy;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;
import yesman.epicfight.world.entity.eventlistener.TakeDamageEvent;

/** Personal targets, ephemeral exercises. No real-player damage is ever submitted by a lesson. */
public final class CombatLessons {
    static final String TARGET="aurelia_academy_target", DODGE="AureliaAfterstepCastCount";
    private static final Map<UUID,Session> active=new HashMap<>();
    static final class Session {
        final ServerPlayer p;
        final String hall;
        Villager bot;
        Vec3 home,prev,dashOrigin;
        long nextSpawn,guardAt=-1,lastAttempt=-40,deadline,dashUntil=-1,credited=-1;
        String dashTask="";
        final long[] cds=new long[3];
        String pendingHit=""; Villager hitBot; float beforeHp; long hitAt=-1;
        long castR=-100,sawR=-100;
        UUID rBot,seenBot;
        boolean loadout,overrideFailed;
        Session(ServerPlayer p,String hall){this.p=p;this.hall=hall;prev=p.position();deadline=p.getPersistentData().getLong(DODGE);}
    }
    static boolean recognized(String h){return "combat".equals(h)||"weapon".equals(h)||"professions".equals(h);}
    static boolean within(ServerPlayer p,String h){
        return "aurelia:training_ground".equals(p.level().dimension().location().toString()) && Coursebook.inHall(Coursebook.index(h),p.getX(),p.getY(),p.getZ());
    }
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static void msg(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    static Session get(ServerPlayer p){
        var s=active.get(p.getUUID());
        return s!=null && s.p==p && s.hall.equals(Academy.hall(p)) && within(p,s.hall) && p.isAlive() && !p.isSpectator()?s:null;
    }
    static boolean wants(Session s,String id){
        int i=Coursebook.index(s.hall),n=Academy.step(s.p);
        if(i<0||n<0||n>=Coursebook.HALLS.get(i).tasks().size())return false;
        return id.equals(Coursebook.HALLS.get(i).tasks().get(n).id());
    }
    static void prove(Session s,String id){
        if(get(s.p)!=s||!wants(s,id)||s.credited==now(s.p))return;
        s.credited=now(s.p);Academy.proof(s.p,id);
    }
    static boolean bot(Session s){return s.bot!=null && s.bot.isAlive() && !s.bot.isRemoved() && s.bot.level()==s.p.level();}
    static void summon(Session s){
        var p=s.p;long t=now(p);
        if(bot(s)||t<s.nextSpawn)return;
        s.nextSpawn=t+20;
        var w=p.serverLevel();var h=Coursebook.HALLS.get(Coursebook.index(s.hall));
        var m=EntityType.VILLAGER.create(w);
        if(m==null)return;
        // Four private sparring lanes plus fallbacks, never in a wall, on another student or in the aisle.
        int offset=Math.floorMod(p.getUUID().hashCode(),4);
        for(int k=0;k<12;k++){
            int row=(k+offset)%4;double x=h.x()+(k<4?0:k<8?-4:4);
            double z=h.z()+new double[]{-4,4,-7,7}[row];
            m.moveTo(x,231,z,0,0);
            if(!w.hasChunkAt(m.blockPosition())||!w.noCollision(m,m.getBoundingBox())||!w.getEntities(m,m.getBoundingBox().inflate(.65),e->e instanceof LivingEntity).isEmpty())continue;
            if(w.getBlockState(BlockPos.containing(x,230.9,z)).getCollisionShape(w,BlockPos.containing(x,230.9,z)).isEmpty())continue;
            m.setNoAi(true);m.setNoGravity(true);m.setSilent(true);m.setPersistenceRequired();m.setCanPickUpLoot(false);
            m.addTag(TARGET);m.addTag("academy.owner."+p.getUUID());m.getPersistentData().putUUID("academyTrainer",p.getUUID());
            m.setCustomName(Component.literal("§e"+p.getScoreboardName()+" §f· "+(s.hall.equals("professions")?"职业陪练":"训练教官")));
            m.setCustomNameVisible(true);m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(128);
            m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);m.setHealth(115);
            if(w.addFreshEntity(m)){s.bot=m;s.home=m.position();}return;
        }
        msg(p,"§e靶位被占用，稍后重试。");
    }
    public static boolean canEnter(ServerPlayer p){return CombatProfession.free(p);}
    public static void captureMode(ServerPlayer p){
        var n=Journey.session(p);if(n==null||n.contains("epicModeAtStart"))return;
        var pp=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
        if(pp!=null)n.putBoolean("epicModeAtStart",pp.isEpicFightMode());
    }
    public static void restoreMode(ServerPlayer p){
        var n=Journey.session(p);if(n==null||!n.contains("epicModeAtStart"))return;
        var pp=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
        if(pp!=null && pp.isEpicFightMode()!=n.getBoolean("epicModeAtStart")){
            if(n.getBoolean("epicModeAtStart"))pp.toEpicFightMode(true);else pp.toVanillaMode(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void realClassCast(pvp.classskills.ClassSkillCastEvent e){
        // Actual class spells may pull, buff or teleport others even if HP damage is cancelled.
        // Stop before gameplay or cooldown; the managed teaching override uses a separate callback.
        if(Academy.active(e.getPlayer()))e.setCanceled(true);
    }
    public static void prepare(ServerPlayer p){
        String hall=Academy.hall(p);
        if(!recognized(hall)||!within(p,hall))return;
        var s=active.get(p.getUUID());
        if(s!=null && (s.p!=p||!s.hall.equals(hall))){leave(s.p);s=null;}
        if(s!=null)return;
        s=new Session(p,hall);active.put(p.getUUID(),s);summon(s);
        if("professions".equals(hall))CombatProfession.open(s);
    }
    public static void leave(ServerPlayer p){
        var s=active.get(p.getUUID());if(s==null||s.p!=p)return;
        active.remove(p.getUUID());
        if(s.bot!=null)s.bot.discard();
        if(s.loadout)CombatProfession.close(s);
    }
    public static void tick(ServerPlayer p){
        var s=active.get(p.getUUID());
        if(s!=null&&(s.p!=p||!s.hall.equals(Academy.hall(p))||!p.isAlive()||p.isSpectator()||!within(p,s.hall))){leave(s.p);s=null;}
        if(s==null){if(recognized(Academy.hall(p))&&within(p,Academy.hall(p))&&p.isAlive()&&!p.isSpectator())prepare(p);s=get(p);}
        if(s==null)return;
        // LivingDamageEvent precedes setHealth. Confirm actual HP loss on the next server tick.
        if(s.hitBot!=null){
            var victim=s.hitBot;var proof=s.pendingHit;s.hitBot=null;s.pendingHit="";
            if(victim==s.bot && now(p)-s.hitAt<=2 && victim.getHealth()<s.beforeHp)prove(s,proof);
            if(get(p)!=s)return;
        }
        if(!bot(s)){summon(s);if(!bot(s))return;}
        long t=now(p);
        if(t%8==0){
            var b=s.bot;
            if(b.distanceToSqr(s.home)>.2 || b.getDeltaMovement().lengthSqr()>.001){b.teleportTo(s.home.x,s.home.y,s.home.z);b.setDeltaMovement(Vec3.ZERO);}
            b.getLookControl().setLookAt(p,40,40);
            b.setYRot((float)Math.toDegrees(Math.atan2(-(p.getX()-b.getX()),p.getZ()-b.getZ())));b.setYHeadRot(b.getYRot());b.yBodyRot=b.getYRot();
            if(b.getHealth()<40)b.setHealth(100);
        }
        if(s.hall.equals("combat")){
            long d=p.getPersistentData().getLong(DODGE);
            if(d>s.deadline&&(wants(s,"dodge1")||wants(s,"dodge2"))){
                s.dashTask=wants(s,"dodge1")?"dodge1":"dodge2";s.dashOrigin=s.prev;s.dashUntil=t+10;
            }
            if(t<=s.dashUntil && s.dashOrigin!=null){
                var v=p.position().subtract(s.dashOrigin);double ds=v.horizontalDistanceSqr();
                if(ds>=.36&&ds<30){var proof=s.dashTask;s.dashUntil=-1;s.dashOrigin=null;prove(s,proof);}
            }
            s.deadline=d;s.prev=p.position();
            if(s.guardAt>=0&&t>=s.guardAt){s.guardAt=-1;guard(s);}
        }else if(s.hall.equals("professions"))CombatProfession.tick(s);
    }
    static boolean near(Session s,double dist){return bot(s)&&s.p.distanceToSqr(s.bot)<=dist*dist&&s.p.hasLineOfSight(s.bot);}
    static boolean facing(Session s){var p=s.p;return p.getLookAngle().dot(s.bot.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize())>.66;}
    static void guard(Session s){
        if(!wants(s,"guard")||!near(s,4.5))return;
        var p=s.p;var m=s.bot;m.swing(InteractionHand.MAIN_HAND,true);
        p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,m.getX(),m.getY()+1.1,m.getZ(),1,0,0,0,0);
        var source=p.damageSources().mobAttack(m);
        // Never call p.hurt(): a missed parry is harmless. Evaluate against *the actual direction of the bot*.
        boolean ok=p.isDamageSourceBlocked(source);
        if(!ok && facing(s)){
            var pp=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            if(pp!=null && pp.isEpicFightMode()){
                var event=new TakeDamageEvent.Attack(pp,source,1);
                var stopped=pp.getEventListener().triggerEvents(PlayerEventListener.EventType.TAKE_DAMAGE_EVENT_ATTACK,event);
                ok=stopped&&event.getResult()==AttackResult.ResultType.BLOCKED;
            }
        }
        if(ok){
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.6f,1.15f);prove(s,"guard");
        }else msg(p,"§e未格挡。面向教官，发起试探后持续举盾或使用史诗战斗格挡。");
    }
    public static boolean interact(ServerPlayer p){
        var s=get(p);if(s==null)return false;summon(s);
        if(wants(s,"guard")){
            if(!near(s,4.5)){msg(p,"§e先走到自己的教官面前（4 格内）。");return true;}
            if(s.guardAt<0 && now(p)-s.lastAttempt>=15){
                s.lastAttempt=now(p);s.guardAt=now(p)+25;
                p.serverLevel().playSound(null,s.bot.blockPosition(),SoundEvents.NOTE_BLOCK_HAT.value(),SoundSource.PLAYERS,.8f,1);
                msg(p,"§6教官准备试探！现在面向教官按住格挡。");
            }
        }else if(s.hall.equals("professions")&&!s.loadout){
            CombatProfession.open(s);
        }else msg(p,"§7请对带有自己名字的陪练完成当前动作，指令本身不计分。");
        return true;
    }
    public static void released(ServerPlayer p,UUID seen){
        var s=get(p);if(s==null||!s.loadout||!wants(s,"class_target_release")||!near(s,16)||!s.bot.getUUID().equals(seen))return;
        s.sawR=now(p);s.seenBot=seen;resolveRelease(s);
    }
    static void resolveRelease(Session s){
        if(s.rBot!=null&&s.rBot.equals(s.seenBot)&&Math.abs(s.sawR-s.castR)<=8&&now(s.p)-Math.min(s.sawR,s.castR)<=8){
            s.seenBot=s.rBot=null;prove(s,"class_target_release");
        }
    }
    static boolean tagged(Entity e){return e!=null && e.getTags().contains(TARGET);}
    static ServerPlayer source(Entity e){return e instanceof ServerPlayer p?p:e instanceof net.minecraft.world.entity.projectile.Projectile pr&&pr.getOwner() instanceof ServerPlayer p?p:null;}
    static boolean validHit(Entity target,ServerPlayer p){
        var s=p==null?null:get(p);
        return s!=null && bot(s) && s.bot==target;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void protect(LivingAttackEvent e){
        if(e.getEntity().level().isClientSide)return;
        var actor=e.getSource().getEntity();var p=source(actor);
        if(tagged(e.getEntity())&&!validHit(e.getEntity(),p)){e.setCanceled(true);return;}
        if(e.getEntity() instanceof Player && (tagged(actor)||p!=null&&get(p)!=null)){e.setCanceled(true);return;}
        if(p!=null && get(p)!=null && !tagged(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void hit(LivingDamageEvent e){
        if(e.getAmount()<=0||!(e.getSource().getEntity() instanceof ServerPlayer p)||!validHit(e.getEntity(),p))return;
        var s=get(p);
        String key="";
        if(s.hall.equals("combat") && p.getMainHandItem().is(Items.IRON_SWORD) && e.getSource().getDirectEntity()==p){key="hit";}
        if(s.hall.equals("weapon")&&e.getSource().getDirectEntity()==p){
            int k=Weapon.slot(p);
            if(k>=1&&k<=3)key=k==1?"weapon_z":k==2?"weapon_x":"weapon_c";
        }
        if(!key.isEmpty()&&wants(s,key)&&s.hitBot==null){
            s.hitBot=s.bot;s.pendingHit=key;s.beforeHp=s.bot.getHealth();s.hitAt=now(p);
        }
    }
    static final class Weapon {
        // guandao 1.3 uses ordinary PLAYER_ATTACK for spells AND melee. Only the native skill damage frame counts.
        static final Field[] fields=bind();
        static Field[] bind(){try{
            var state=Class.forName("pvp.guandao.Magic$State");
            var fs=new Field[]{Class.forName("pvp.guandao.Magic").getDeclaredField("states"),state.getDeclaredField("hurting"),state.getDeclaredField("action"),state.getDeclaredField("weapon")};
            for(var f:fs)f.setAccessible(true);return fs;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}}
        static int slot(ServerPlayer p){try{
            if(fields==null||!"guandao:guandao".equals(String.valueOf(ForgeRegistries.ITEMS.getKey(p.getMainHandItem().getItem()))))return 0;
            var st=((Map<?,?>)fields[0].get(null)).get(p);
            if(st==null||!fields[1].getBoolean(st)||fields[3].get(st)!=p.getMainHandItem())return 0;
            return fields[2].getInt(st);
        }catch(ReflectiveOperationException|RuntimeException e){return 0;}}
    }
    @SubscribeEvent public void disk(EntityJoinLevelEvent e){if(!e.getLevel().isClientSide&&e.loadedFromDisk()&&tagged(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent public void trading(PlayerInteractEvent.EntityInteract e){if(tagged(e.getTarget())){e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}}
    @SubscribeEvent public void drops(LivingDropsEvent e){if(tagged(e.getEntity()))e.getDrops().clear();}
    @SubscribeEvent public void xp(LivingExperienceDropEvent e){if(tagged(e.getEntity()))e.setDroppedExperience(0);}
    @SubscribeEvent public void stop(ServerStoppedEvent e){active.clear();}
}
