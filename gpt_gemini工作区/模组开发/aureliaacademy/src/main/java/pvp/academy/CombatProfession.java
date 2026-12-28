package pvp.academy;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.network.PacketDistributor;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsMod;
import static pvp.academy.CombatLessons.*;

/**
 * Scoped teaching loadout on ClassSkills' original V/B/R input, HUD, cancel/hold/release and packets.
 * These clearly named academy exercises are NOT permanent skill-tree skills. No dummy skill ownership,
 * class tag, formal cooldown, skill point, ally HP, or existing player's effects are rewritten.
 */
final class CombatProfession {
    private static final String ID="aurelia_academy_practice";
    private static final String[] IDS={"academy_strike","academy_bind","academy_aid"};
    private static final String[] NAMES={"练习·精准打击","练习·定身标记","练习·定向援护"};
    private static final String[] ICONS={"minecraft:iron_sword","minecraft:chain","minecraft:golden_apple"};
    private static final int[] TOTAL={20,35,30};
    private static final Field OVERRIDES=lookup();
    private static Field lookup(){try{
        Field f=ClassSkillsMod.class.getDeclaredField("OVERRIDES");f.setAccessible(true);return f;
    }catch(ReflectiveOperationException|RuntimeException|LinkageError err){return null;}}
    static boolean free(ServerPlayer p){try{
        return OVERRIDES!=null && !((Map<?,?>)OVERRIDES.get(null)).containsKey(p.getUUID());
    }catch(IllegalAccessException|RuntimeException e){return false;}}
    static void open(Session s){
        ServerPlayer p=s.p;if(s.loadout)return;
        if(!free(p)){msg(p,"§e已有临时职业栏，未覆盖。结束变身或其他试炼后 /academy practice 重试。");return;}
        var slots=new ArrayList<ClassSkillsAPI.OverrideSlot>();
        for(int i=0;i<3;i++)slots.add(new ClassSkillsAPI.OverrideSlot(IDS[i],NAMES[i],ICONS[i],0,TOTAL[i]));
        s.loadout=true;ClassSkillsAPI.setOverride(p,new ClassSkillsAPI.OverrideLoadout(ID,slots,CombatProfession::cast));
        sync(s);msg(p,"§b试用 V 打击、B 定身、R 援护；不会写入正式职业树。");
    }
    static void close(Session s){
        s.loadout=false;
        // ClassSkillsAPI guards by its owner id and never writes to real slots or wipes another override.
        ClassSkillsAPI.clearOverride(s.p,ID);
    }
    static void sync(Session s){
        var p=s.p;if(!s.loadout || !ClassSkillsAPI.hasOverride(p,ID) || p.connection==null)return;
        int[] remain={0,0,0};
        for(int i=0;i<3;i++)remain[i]=(int)Math.max(0,s.cds[i]-now(p));
        ClassSkillsMod.NET.send(PacketDistributor.PLAYER.with(()->p),new ClassSkillsMod.S2CSyncSlotsPacket(ID,IDS,NAMES,ICONS,new int[]{0,0,2},remain,TOTAL));
    }
    static void tick(Session s){
        if(!s.loadout)return;
        if(!ClassSkillsAPI.hasOverride(s.p,ID)){s.loadout=false;return;} // someone else took the slot, do not reclaim
        long t=now(s.p);
        if(t%10==0)sync(s);
        if(t%3!=0||s.p.connection==null)return;
        List<ClassSkillsMod.TargetEntry> ls=near(s,16)?List.of(new ClassSkillsMod.TargetEntry(s.bot.getUUID(),"练习陪练 · "+s.p.getScoreboardName(),s.bot.getHealth()/s.bot.getMaxHealth(),(int)Math.ceil(s.bot.distanceTo(s.p)),false)):List.of();
        ClassSkillsMod.NET.send(PacketDistributor.PLAYER.with(()->s.p),new ClassSkillsMod.S2CTargetListPacket(2,ls));
    }
    static void cast(ServerPlayer p,int slot){
        var s=get(p);
        if(s==null || !s.hall.equals("professions") || !s.loadout || !ClassSkillsAPI.hasOverride(p,ID) || slot<0 || slot>2)return;
        long t=now(p);
        if(t<s.cds[slot]||!near(s,slot==2?16:9)){msg(p,"§e技能尚在冷却，或请靠近可见的专属训练靶。");return;}
        if(slot!=2&&!facing(s)){msg(p,"§e先瞄准带有自己名字的陪练。");return;}
        var m=s.bot;
        boolean ok=false;
        if(slot==0){
            float before=m.getHealth();
            ok=m.hurt(p.damageSources().indirectMagic(p,p),4)&&m.getHealth()<before;
        }else if(slot==1){
            ok=m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,3,false,true),p);
            if(ok){m.setTicksFrozen(Math.max(m.getTicksFrozen(),30));}
        }else{
            float before=m.getHealth();m.heal(3);ok=m.getHealth()>before;
            if(!ok)msg(p,"§e陪练已满血，先用 V 击中它，再练习援护。");
        }
        if(!ok)return;
        s.cds[slot]=t+TOTAL[slot];
        p.serverLevel().sendParticles(slot==0?ParticleTypes.CRIT:slot==1?ParticleTypes.SNOWFLAKE:ParticleTypes.HEART,m.getX(),m.getY()+1.3,m.getZ(),8,.33,.32,.33,.025);
        p.serverLevel().playSound(null,m.blockPosition(),slot==0?SoundEvents.PLAYER_ATTACK_STRONG:slot==1?SoundEvents.CHAIN_PLACE:SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.55f,1.15f);
        sync(s);
        if(slot==2){
            if(wants(s,"class_target_release")){s.rBot=m.getUUID();s.castR=t;resolveRelease(s);}
        }else prove(s,slot==0?"class_v":"class_b");
    }
}
