package pvp.pvpbattle;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import java.util.*;

/** One server-owned, one-use relic and one immutable pair per match. */
final class Cupid {
    private static final String SEAL="aurelia_cupid_seal";
    static UUID seal, first, second, resolving;
    static Arrow arrow;
    static long expiry;
    static boolean denied, spent, finalLoss,statusHidden;
    static final Map<UUID,Boolean> debt=new HashMap<>();
    // Only a delayed, already-earned revivable partner loss receives its original respawn right.
    static final Set<UUID> delayedRespawn=new HashSet<>();
    static boolean revivableEcho(UUID id){return id.equals(resolving)&&Boolean.FALSE.equals(debt.get(id));}
    static void confirmedRespawn(UUID id){Boolean loss=observedDead.remove(id);if(loss!=null)died(id,loss);}
    static final Map<UUID,Boolean> observedDead=new HashMap<>();
    static final Map<UUID,Long> retryAt=new HashMap<>();
    static final Map<UUID,Integer> retries=new HashMap<>();
    static void reset(){clearArrow();seal=first=second=resolving=null;denied=spent=finalLoss=statusHidden=false;debt.clear();delayedRespawn.clear();observedDead.clear();retryAt.clear();retries.clear();}
    static void reset(MinecraftServer s){notifyPair(s,false);reset();}
    record Status(boolean active){}
    private static void send(ServerPlayer p,boolean active){PvpBattleMod.NET.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->p),new Status(active));}
    static void sync(ServerPlayer p){send(p,member(p.getUUID())&&!finalLoss);}
    private static void notifyPair(MinecraftServer s,boolean active){if(!paired())return;for(UUID id:List.of(first,second)){var p=s.getPlayerList().getPlayer(id);if(p!=null)send(p,active);}}
    static void disable(MinecraftServer s){if(first!=null&&!denied){tell(s,first,"君王即位，恋人契约已解除。");tell(s,second,"君王即位，恋人契约已解除。");}
        reset(s);denied=true;}
    private static void clearArrow(){if(arrow!=null){arrow.discard();arrow=null;}}
    static boolean paired(){return !denied&&first!=null&&second!=null;}
    static boolean member(UUID id){return paired()&&(id.equals(first)||id.equals(second));}
    static boolean lockedRevival(UUID id){return member(id)&&finalLoss;}
    static boolean pending(UUID id){return debt.containsKey(id);}
    static UUID mate(UUID id){return id.equals(first)?second:first;}
    static ItemStack bonus(MinecraftServer s){
        if(denied||spent||seal!=null||!BattleManager.airWindow()||s.overworld().random.nextDouble()>=PvpBattleConfig.CUPID_CHANCE.get())return ItemStack.EMPTY;
        seal=UUID.randomUUID();ItemStack st=new ItemStack(BattleScrolls.CUPID.get());st.getOrCreateTag().putUUID(SEAL,seal);return st;
    }
    static boolean validSeal(ItemStack st){return !denied&&!spent&&seal!=null&&st.hasTag()&&st.getTag().hasUUID(SEAL)&&seal.equals(st.getTag().getUUID(SEAL));}
    static class Relic extends Item{
        Relic(){super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));}
        @Override public void appendHoverText(ItemStack st,Level l,List<Component> ls,TooltipFlag f){
            for(int i=1;i<=6;i++)ls.add(Component.translatable("item.pvpbattle.cupid_arrow.tip"+i).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player user,InteractionHand hand){
            ItemStack st=user.getItemInHand(hand);
            if(level.isClientSide)return InteractionResultHolder.sidedSuccess(st,true);
            if(!(user instanceof ServerPlayer p)||!validSeal(st)||!eligible(p)||!BattleManager.cupidWindow()){
                user.displayClientMessage(Component.translatable("item.pvpbattle.cupid_arrow.invalid"),true);return InteractionResultHolder.fail(st);}
            var shot=new Arrow(level,p){
                @Override public boolean shouldBeSaved(){return false;}
                @Override protected void onHit(HitResult result){Cupid.impact(this,result);}
            };
            shot.pickup=AbstractArrow.Pickup.DISALLOWED;shot.setBaseDamage(0);shot.shootFromRotation(p,p.getXRot(),p.getYRot(),0,2.8f,0.0f);
            if(!level.addFreshEntity(shot))return InteractionResultHolder.fail(st);
            arrow=shot;expiry=p.server.overworld().getGameTime()+100;spent=true;st.shrink(1);
            level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.ARROW_SHOOT,net.minecraft.sounds.SoundSource.PLAYERS,.7f,1.3f);
            return InteractionResultHolder.consume(st);
        }
    }
    static boolean eligible(ServerPlayer p){
        return p!=null&&BattleManager.cupidCanAct(p)&&BattleManager.scrollView(p).team().matches("t[1-4]")&&!p.hasDisconnected();
    }
    static boolean blocked(ServerPlayer t,Vec3 motion){Vec3 horizontal=new Vec3(motion.x,0,motion.z).normalize();
        Vec3 look=t.getViewVector(1);return t.isBlocking()&&new Vec3(look.x,0,look.z).normalize().dot(horizontal)<0;}
    private static void impact(Arrow a,HitResult h){
        if(arrow!=a){a.discard();return;}arrow=null;a.discard();
        if(!(a.getOwner() instanceof ServerPlayer source))return;
        if(!denied&&h instanceof EntityHitResult hit&&hit.getEntity() instanceof ServerPlayer target
            &&!blocked(target,a.getDeltaMovement())&&bind(source,target))return;
        tell(source.server,source.getUUID(),"命运之箭消散，未建立契约。");
    }
    static boolean bind(ServerPlayer a,ServerPlayer b){if(denied||paired()||!spent||!BattleManager.cupidWindow()||!eligible(a)||!eligible(b)||!BattleScrolls.enemy(a,b)
            ||b.isInvulnerable()||b.isInvulnerableTo(b.damageSources().playerAttack(a))||b.getAbilities().invulnerable||b.isSpectator())return false;
        first=a.getUUID();second=b.getUUID();
        send(a,true);send(b,true);
        tell(a.server,first,"命运已与你和 "+b.getName().getString()+" 相连。");
        tell(a.server,second,"命运已与你和 "+a.getName().getString()+" 相连。");
        return true;
    }
    private static void tell(MinecraftServer s,UUID id,String msg){if(id==null)return;var p=s.getPlayerList().getPlayer(id);if(p!=null)p.sendSystemMessage(Component.literal("§d[命运契约] §f"+msg));}
    static void deathEvent(ServerPlayer victim,boolean permanent){UUID id=victim.getUUID();
        if(!member(id)||id.equals(resolving))return;observedDead.merge(id,permanent,(a,b)->a||b);}
    static void died(UUID victim,boolean permanent){if(!member(victim))return;
        if(permanent){finalLoss=true;delayedRespawn.clear();}
        debt.remove(victim);
        if(victim.equals(resolving))return;
        UUID other=mate(victim);debt.merge(other,permanent,(a,b)->a||b);
    }
    static void login(ServerPlayer p){if(member(p.getUUID())){
        UUID other=mate(p.getUUID());var peer=p.server.getPlayerList().getPlayer(other);
        tell(p.server,p.getUUID(),finalLoss?"同生共死契约已进入成对淘汰，不可单方复活。":"命运契约仍然有效，恋人："+(peer==null?"暂离战局":peer.getName().getString()));}}
    static boolean wantsPause(){return paired();}
    static boolean forcedFinal(UUID id){return id.equals(resolving)&&Boolean.TRUE.equals(debt.get(id));}
    static void finished(MinecraftServer s){reset(s);denied=true;}
    static void tick(MinecraftServer s){
        if(arrow!=null){
            if(arrow.isRemoved()||!BattleManager.cupidWindow()||s.overworld().getGameTime()>=expiry||!(arrow.getOwner() instanceof ServerPlayer owner)||!eligible(owner)){clearArrow();}
            else if(arrow.tickCount%2==0)s.overworld().sendParticles(new DustParticleOptions(new Vector3f(1f,.39f,.72f),1.15f),arrow.getX(),arrow.getY(),arrow.getZ(),2,.06,.06,.06,0);
        }
        if(!paired())return;
        if(BattleManager.raidActive()||!BattleManager.isRunning()){disable(s);return;}
        // A temporary echo delivered late must not turn into permanent elimination just because its
        // network/tick delivery crossed the phase cutoff. Respawn it via the vanilla server path.
        for(UUID id:new ArrayList<>(delayedRespawn)){
            ServerPlayer p=s.getPlayerList().getPlayer(id);
            if(BattleManager.isEliminated(id)||finalLoss){delayedRespawn.remove(id);continue;}
            if(p!=null&&!p.isAlive()&&p.connection!=null)
                p.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                    net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
        for(var e:new ArrayList<>(observedDead.entrySet())){
            var actual=s.getPlayerList().getPlayer(e.getKey());
            if(actual==null||!actual.isAlive()||BattleManager.isEliminated(e.getKey()))died(e.getKey(),e.getValue());
        }observedDead.clear();
        // A partner who disappeared before the cutoff may have exhausted the ordinary
        // grace without a death event. At the non-respawn stage such a seat is forfeited.
        if(!BattleManager.isRespawnAllowed())for(UUID id:List.of(first,second)){
            if(s.getPlayerList().getPlayer(id)==null&&!BattleManager.cupidReserved(id)&&!BattleManager.isEliminated(id)){
                BattleManager.cupidOfflineLoss(s,id);died(id,true);
            }
        }
        // An ordinary death still awaiting respawn at the cutoff no longer has a legal return.
        // Resolve that fact before victory, not only when somebody finally clicks Respawn.
        if(!BattleManager.isRespawnAllowed()&&!finalLoss)for(UUID id:List.of(first,second)){
            if(BattleManager.cupidNaturallyPending(id)&&!delayedRespawn.contains(id)){died(id,true);break;}
        }
        if(finalLoss && !(BattleManager.isEliminated(first)&&BattleManager.isEliminated(second))){if(!statusHidden){notifyPair(s,false);statusHidden=true;}debt.put(first,true);debt.put(second,true);}
        for(var e:new ArrayList<>(debt.entrySet())){
            UUID id=e.getKey();boolean permanent=e.getValue();if(permanent)finalLoss=true;
            var p=s.getPlayerList().getPlayer(id);
            if(BattleManager.isEliminated(id)){debt.remove(id);continue;}
            if(p==null){if(permanent){BattleManager.cupidOfflineLoss(s,id);debt.remove(id);}continue;}
            if(permanent)debt.put(id,true);
            if(BattleManager.cupidNaturallyPending(id)&&!permanent){debt.remove(id);continue;}
            if(!p.isAlive()){
                if(permanent)BattleManager.cupidOfflineLoss(s,id);debt.remove(id);continue;
            }
            long now=s.overworld().getGameTime();
            if(retryAt.getOrDefault(id,0L)>now)continue;
            retryAt.put(id,now+20);
            if(permanent&&retries.getOrDefault(id,0)>=3){
                BattleManager.cupidOfflineLoss(s,id);debt.remove(id);continue;
            }
            retries.merge(id,1,Integer::sum);
            resolving=id;
            try{tell(s,id,permanent?"恋人已淘汰，契约引发共同终局。":"恋人已阵亡，契约引发共同死亡。");
                if(permanent&&p.isSpectator()){BattleManager.cupidOfflineLoss(s,id);debt.remove(id);}
                else{p.kill();if(!p.isAlive()){if(permanent&&!BattleManager.isEliminated(id))BattleManager.cupidOfflineLoss(s,id);debt.remove(id);retryAt.remove(id);retries.remove(id);}}
            }finally{resolving=null;}
        }
        // All deaths (including simultaneous hits and global snap batches) have now been processed.
        BattleManager.cupidEndTick(s);
    }
    static boolean validSide(String side,UUID id){return side!=null&&(side.matches("t[1-4]")||side.equals("solo:"+id));}
    static boolean win(Map<UUID,String> living,UUID a,UUID b){
        if(a==null||b==null||a.equals(b)||!living.containsKey(a)||!living.containsKey(b))return false;
        String x=living.get(a),y=living.get(b);if(x==null||y==null||x.equals(y)||!validSide(x,a)||!validSide(y,b))return false;
        Map<String,Integer> counts=new HashMap<>();living.values().forEach(k->counts.merge(k,1,Integer::sum));
        return counts.size()==2&&(counts.get(x)==1||counts.get(y)==1);
    }
}