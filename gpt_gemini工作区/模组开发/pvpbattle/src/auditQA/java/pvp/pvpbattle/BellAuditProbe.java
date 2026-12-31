package pvp.pvpbattle;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

/** Central disposable world only. All assertions execute on the actual server's transformed classes. */
public final class BellAuditProbe {
    private BellAuditProbe(){}
    private static Class<?> k(String n)throws Exception{return Class.forName("pvp.eclipseking."+n);}
    private static Field field(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    private static Object invoke(Class<?> c,String n,Class<?>[] sig,Object... args)throws Exception{
        Method m=c.getDeclaredMethod(n,sig);m.setAccessible(true);return m.invoke(null,args);
    }
    private static void ok(boolean cond,String label){if(!cond)throw new AssertionError("bell: "+label);System.out.println("[AUDIT_PASS] Bell: "+label);}
    @SuppressWarnings("unchecked")
    public static void run(MinecraftServer s,ServerPlayer p)throws Exception{
        final Class<?> P=ServerPlayer.class, trans=k("Transformation"), royal=k("RoyalSkills"), hal=k("Halberd"), reg=k("Regalia"),sync=k("KingSync");
        final Class<?>[] one={P}, equip={P,InteractionHand.class,boolean.class,UUID.class,int.class}, input={P,UUID.class,int.class,int.class};
        Field af=field(HolyBell.class,"active"); Object original=af.get(null);
        if(original!=null||p.getPersistentData().contains("eclipseking:trial_v1")||!HolyBell.eligible(p))throw new AssertionError("Bell fixture needs an eligible active match actor and no prior crown or bell");
        HolyBellEntity bell=HolyBell.TYPE.get().create(p.serverLevel());Objects.requireNonNull(bell);bell.moveTo(p.getX(),p.getY(),p.getZ());bell.arm();
        var feedback=(Map<UUID,Object>)field(CombatFeedback.class,"last").get(null);Object oldFeed=feedback.remove(p.getUUID());
        float oldHp=p.getHealth(),oldAbs=p.getAbsorptionAmount();boolean oldLock=p.getTags().contains("aureliadodge.disabled");
        boolean equipped=false;
        try{
            ok(!KingCompatibility.supports("1.0.4")&&KingCompatibility.supports("1.0.8")&&!KingCompatibility.supports("1.0.9")&&!KingCompatibility.supports("1.0.7-dev"),"unknown releases stay unhooked");
            final String denied="白夜圣钟 · 禁术领域";
            af.set(null,bell);ok(HolyBell.blocksActiveSkill(p),"inside the real radius and eligible");
            ok(denied.equals(invoke(k("Crowning"),"eligible",one,p)),"actual crown eligibility denied");
            ok(denied.equals(invoke(trans,"begin",new Class<?>[]{P,InteractionHand.class,boolean.class},p,null,false))
                &&denied.equals(invoke(trans,"equip",equip,p,null,false,null,2))&&!p.getPersistentData().contains("eclipseking:trial_v1"),"crown and match commit both denied before transaction");
            af.set(null,null);
            Object reason=invoke(trans,"equip",equip,p,null,false,null,2);
            equipped=reason==null;ok(equipped,"same actor can equip outside (reason="+reason+")");
            UUID sess=(UUID)invoke(hal,"session",one,p);Object r=invoke(reg,"of",one,p);
            CompoundTag data=(CompoundTag)field(reg,"d").get(r);
            invoke(hal,"input",input,p,sess,1,3);
            Object cast=invoke(royal,"view",one,p);
            ok(cast!=null&&data.getInt("cdQ")>0,"actual halberd server input starts Q outside");
            int spent=data.getInt("sun"),cd=data.getInt("cdQ");
            af.set(null,bell);
            invoke(royal,"update",new Class<?>[]{P,reg},p,r);
            ok(invoke(royal,"view",one,p)==null&&!data.contains("move")&&data.getInt("sun")==spent&&data.getInt("cdQ")==cd,"ongoing cast interrupted; resource/cooldown not refunded");
            ok(oldLock||!p.getTags().contains("aureliadodge.disabled"),"interrupted cast released its ordinary-dodge lock");
            // Six physical input operations, after authority/session checks, unchanged skill state and no queued receipt.
            Object move=invoke(hal,"view",one,p);Class<?> mc=move.getClass();
            for(int op=3;op<=8;op++){CompoundTag before=data.copy();invoke(hal,"input",input,p,sess,op+1,op);
                ok(data.equals(before)&&invoke(royal,"view",one,p)==null&&field(mc,"pending").getInt(move)==0,"slot "+op+" denied before cooldown, energy, queue and V summon");}
            // An already-issued V reaches its native spawn frame; no new retainer or refund; detached units untouched.
            var actors=(Map<Object,Object>)field(royal,"casts").get(null);
            var ctor=k("RoyalSkills$Cast").getDeclaredConstructor(P,int.class,reg);ctor.setAccessible(true);
            Object pending=ctor.newInstance(p,field(royal,"V").getInt(null),r);
            actors.put(p,pending);int tick=data.getInt("tick");data.putInt("tick",tick+12);
            var groups=(Map<?,?>)field(k("Retainers"),"groups").get(null);Object oldGroup=groups.get(p.getUUID());
            invoke(royal,"update",new Class<?>[]{P,reg},p,r);
            ok(!actors.containsKey(p)&&groups.get(p.getUUID())==oldGroup,"already winding-up V never spawns at its commit tick");
            data.putInt("tick",tick);
            field(mc,"pending").setInt(move,8);invoke(hal,"update",new Class<?>[]{P,reg},p,r);
            ok(field(mc,"pending").getInt(move)==0,"skill buffered outside seal is discarded inside");
            invoke(hal,"input",input,p,sess,20,1);
            ok((boolean)invoke(hal,"guarding",one,p),"actual normal shield raise remains functional");
            invoke(hal,"input",input,p,sess,21,0);
            ok((boolean)invoke(hal,"guarding",one,p)&&!data.contains("cdRIPOSTE")&&data.getInt("sun")==spent,"paid counter blocked, guard and resource preserved");
            invoke(hal,"input",input,p,sess,22,2);
            ok(!(boolean)invoke(hal,"guarding",one,p),"normal guard release remains functional");
            ok(Boolean.TRUE.equals(invoke(k("RoyalPolearm"),"canSwing",one,p)),"real Epic Fight native basic swing gate remains open inside seal");
            for(int basic:new int[]{1,2,3}){field(mc,"type").setInt(move,basic);HolyBellSkillState.cancelKingHalberd(p);
                ok(field(mc,"type").getInt(move)==basic,"native/fallback basic sword stage "+basic+" not erased by silence");}
            field(mc,"type").setInt(move,field(hal,"COUNTER").getInt(null));HolyBellSkillState.cancelKingHalberd(p);
            ok(field(mc,"type").getInt(move)==0,"in-flight paid counter stops without clearing ordinary combat");
            // A genuine positive server attack cancellation must set the feedback state; ordinary/zero damage must not.
            var imm=k("KingCombat");for(var source:List.of(p.damageSources().fall(),p.damageSources().inFire())){
                feedback.remove(p.getUUID());var hit=new LivingAttackEvent(p,source,2f);invoke(imm,"immune",new Class<?>[]{LivingAttackEvent.class},hit);
                Object result=feedback.get(p.getUUID());
                ok(hit.isCanceled()&&result!=null&&field(result.getClass(),"result").get(result)==CombatReadability.Result.IMMUNE,"positive fire/fall immunity emits a real result");}
            feedback.remove(p.getUUID());
            for(var hit:List.of(new LivingAttackEvent(p,p.damageSources().generic(),2f),new LivingAttackEvent(p,p.damageSources().fall(),0f)))invoke(imm,"immune",new Class<?>[]{LivingAttackEvent.class},hit);
            ok(!feedback.containsKey(p.getUUID()),"no false immunity feedback on generic or zero damage");
            BossReadabilityAdapters.tick(s);
            var kinds=(Map<?,?>)field(CombatReadability.class,"damageKinds").get(null);
            for(String id:List.of("retainer_bolt","retainer_melee","domain_burn")){var key=new ResourceLocation("eclipseking",id);ok(key.equals(kinds.get(key)),"real King attribution registered: "+id);}
            af.set(null,null);invoke(hal,"input",input,p,sess,30,4);
            ok(invoke(royal,"view",one,p)!=null,"new active input works again immediately outside seal");
        }finally{
            af.set(null,original);bell.discard();
            if(equipped){Object reason=invoke(trans,"end",one,p);if(reason!=null)throw new AssertionError("Could not restore test crown: "+reason);}
            p.setHealth(Math.min(p.getMaxHealth(),oldHp));p.setAbsorptionAmount(oldAbs);
            if(oldLock)p.addTag("aureliadodge.disabled");
            if(oldFeed!=null)feedback.put(p.getUUID(),oldFeed);else feedback.remove(p.getUUID());
        }
    }
}
