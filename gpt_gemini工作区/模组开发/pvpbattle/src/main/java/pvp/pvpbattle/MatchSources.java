package pvp.pvpbattle;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Stable weapon identities from actual damage source/authoritative native call sites, not
 * from the attacker's currently visible equipment after a projectile was launched.
 * The consumer alone decides match admission, enemy relation, effective damage and victory.
 */
public final class MatchSources {
    private MatchSources(){}
    public static final int API_VERSION=1;
    private record CallSite(String clazz,String method){}
    private record Transform(String mod,String version,String clazz,String id){}
    private static final Map<ResourceLocation,ResourceLocation> PROJECTILES=new HashMap<>();
    private static final Map<ResourceLocation,ResourceLocation> DAMAGE=new HashMap<>();
    private static final Map<ResourceLocation,ResourceLocation> SKILLS=new HashMap<>();
    private static final Map<CallSite,ResourceLocation> CALLS=new HashMap<>();
    private static final Set<ResourceLocation> ITEMS=new HashSet<>();
    private static final Map<Transform,Optional<Method>> FORM_METHODS=new HashMap<>();
    private static final StackWalker STACK=StackWalker.getInstance();
    private static final List<Transform> FORMS=List.of(
        new Transform("saiyan","1.0.0","pvp.saiyan.ability.SaiyanManager","saiyan:saiyan_morpher"),
        new Transform("thanos","1.0.0","pvp.thanos.ability.ThanosAbilities","thanos:morpher"),
        new Transform("hulk","1.0.0","pvp.hulk.ability.HulkAbilities","hulk:morpher"),
        new Transform("ironman","1.2.0","pvp.ironman.ability.IronManAbilities","ironman:transformer"),
        new Transform("captainamerica","1.0.0","pvp.captainamerica.ability.CaptainAmericaAbilities","captainamerica:morpher"),
        new Transform("joker","1.1.1","pvp.joker.ability.JokerAbilities","joker:transformer"),
        new Transform("taotie","1.1.0","pvp.taotie.TaotieManager","taotie:taotie_morpher"),
        new Transform("witherstorm","1.0.0","pvp.witherstorm.WitherStormManager","witherstorm:wither_storm_morpher"),
        new Transform("spiderman","1.2.1","pvp.spiderman.ability.SpiderAbilities","spiderman:transform_item"));
    private static final Map<String,String> FORM_IDS=new HashMap<>();
    static{
        for(var form:FORMS)FORM_IDS.put(form.mod(),form.id());
        for(String item:List.of("guandao:guandao","eastaff:ea","excalibur:excalibur","lumenstaff:piercer",
                "thegaze:gaze_staff","crescentbow:crescent_bow","starbolt:starbolt_crossbow",
                "swordmagic:lan_dao","alexweapon:alex_axe","taotie:inferno_claw",
                "captainamerica:shield","eclipseking:halberd","arcanegrapple:grapple"))
            registerItem(new ResourceLocation(item));
        projectile("eastaff:gate_sword","eastaff:ea");projectile("crescentbow:crescent_arrow","crescentbow:crescent_bow");
        projectile("starbolt:starbolt_arrow","starbolt:starbolt_crossbow");projectile("taotie:claw_wave","taotie:inferno_claw");
        projectile("captainamerica:shield_projectile","captainamerica:shield");
        projectile("minecraft:trident","minecraft:trident");
        damage("eastaff:gate_sword","eastaff:ea");
        registerSkill(new ResourceLocation("eastaff","gate_sword"),new ResourceLocation("eastaff","ea"));
        registerSkill(new ResourceLocation("lumenstaff","seal"),new ResourceLocation("lumenstaff","piercer"));
        registerSkill(new ResourceLocation("thegaze","sky"),new ResourceLocation("thegaze","gaze_staff"));
        call("pvp.guandao.Magic","hit","guandao:guandao");
        call("swordmagic.LanDaoTasks$Task","hit","swordmagic:lan_dao");
        call("com.alexweapon.skill.SkillExecutor","lambda$executeSkill1$2","alexweapon:alex_axe");
        call("com.alexweapon.skill.SkillExecutor","lambda$executeSkill2$4","alexweapon:alex_axe");
        call("com.alexweapon.event.SkillCombatEvents","lambda$drainPendingCoopSlashes$0","alexweapon:alex_axe");
        call("pvp.eastaff.BattleAccess","damage","eastaff:ea");
        call("pvp.excalibur.BattleAccess","damage","excalibur:excalibur");
        call("pvp.lumenstaff.BattleAccess","damage","lumenstaff:piercer");
        call("pvp.crescentbow.BattleAccess","dealBowSkillDamage","crescentbow:crescent_bow");
        call("pvp.starbolt.BattleAccess","dealBowSkillDamage","starbolt:starbolt_crossbow");
        // TaotieManager.dealTaotieDamage also handles innate transformation effects; do not globally map it.
        // The transformation's own beams, cards and body attacks are not another ordinary weapon.
    }
    private static boolean valid(ResourceLocation id){return id!=null&&id.toString().length()<=160;}
    public static synchronized boolean registerItem(ResourceLocation id){
        return valid(id)&&(ITEMS.contains(id)||ITEMS.size()<1024&&ITEMS.add(id));
    }
    private static boolean add(Map<ResourceLocation,ResourceLocation> map,ResourceLocation source,ResourceLocation weapon){
        if(!valid(source)||!valid(weapon)||!map.containsKey(source)&&map.size()>=1024)return false;
        ResourceLocation old=map.putIfAbsent(source,weapon);return old==null||old.equals(weapon);
    }
    /** Only for a unique final damage type that cannot originate from unrelated skills. */
    public static synchronized boolean registerDamageType(ResourceLocation source,ResourceLocation weapon){return add(DAMAGE,source,weapon);}
    /** Associates a stable, authoritative CombatReadability skill identity with its weapon. */
    public static synchronized boolean registerSkill(ResourceLocation skillId,ResourceLocation weaponId){return add(SKILLS,skillId,weaponId);}
    /** Only for an exclusive projectile/entity type actually carrying this documented weapon's damage. */
    public static synchronized boolean registerProjectile(ResourceLocation source,ResourceLocation weapon){return add(PROJECTILES,source,weapon);}
    private static void projectile(String s,String w){registerProjectile(new ResourceLocation(s),new ResourceLocation(w));}
    private static void damage(String s,String w){registerDamageType(new ResourceLocation(s),new ResourceLocation(w));}
    private static synchronized void call(String cls,String method,String item){CALLS.put(new CallSite(cls,method),new ResourceLocation(item));}
    private static String item(ItemStack stack){
        if(stack==null||stack.isEmpty())return null;
        ResourceLocation key=ForgeRegistries.ITEMS.getKey(stack.getItem());if(key==null)return null;
        synchronized(MatchSources.class){
            if(ITEMS.contains(key)||stack.getItem() instanceof SwordItem||stack.getItem() instanceof AxeItem
                    ||stack.getItem() instanceof TridentItem||stack.getItem() instanceof BowItem
                    ||stack.getItem() instanceof CrossbowItem)return key.toString();
        }
        return null;
    }
    private static boolean directOwner(DamageSource src,ServerPlayer owner){
        return src.getEntity()==owner&&src.getDirectEntity()==owner;
    }
    public static String weapon(CombatReadability.Settlement s){
        return s==null?null:weapon(s.source(),s.target(),s.owner());
    }
    public static String weapon(DamageSource src,LivingEntity target,ServerPlayer owner){
        if(src==null||owner==null||target==null||!owner.server.isSameThread()
                ||owner.serverLevel()!=target.level()||owner==target)return null;
        ResourceLocation skill=CombatReadability.damageSkillId(src,target);
        synchronized(MatchSources.class){ResourceLocation k=SKILLS.get(skill);if(k!=null)return k.toString();}
        ResourceLocation key=src.typeHolder().unwrapKey().map(k->k.location()).orElse(null);
        Entity direct=src.getDirectEntity();
        synchronized(MatchSources.class){
            ResourceLocation known=DAMAGE.get(key);if(known!=null)return known.toString();
            if(direct!=null&&direct!=owner){
                ResourceLocation type=ForgeRegistries.ENTITY_TYPES.getKey(direct.getType());
                known=PROJECTILES.get(type);if(known!=null)return known.toString();
                // Vanilla arrows have no exact firing ItemStack (crossbow flag alone is not the item's identity).
                // This game mod's native projectile, unlike vanilla arrows, carries the actual fired item ID.
                if(direct.getClass().getName().equals("com.tacz.guns.entity.EntityKineticBullet"))return gameGunId(direct);
                // Never attribute unknown projectiles to the stack held at impact.
                return null;
            }
        }
        if(target instanceof ServerPlayer victim){
            String label=MagicReadabilityAdapters.contextLabel(src,victim);
            if("天穹凝视".equals(label)||"凝视法杖".equals(label))return "thegaze:gaze_staff";
        }
        if(!directOwner(src,owner))return null;
        if(src.getClass().getName().equals("yesman.epicfight.world.damagesource.EpicFightDamageSource"))
            return epicItem(src); // authoritative usedItem, including offhand and native multi-hit animation
        if(src.getClass()!=DamageSource.class)return null;
        if(!src.is(DamageTypes.PLAYER_ATTACK)&&!src.is(DamageTypes.INDIRECT_MAGIC))return null;
        // The first non-hurt frame after the native hurt chain is the actual synchronous caller.
        // Never search arbitrarily far up the stack: nested damage, thorns, other listeners are unrelated.
        CallSite site=STACK.walk(s->{
            var it=s.limit(32).iterator();boolean hurt=false;
            while(it.hasNext()){
                var f=it.next();String cls=f.getClassName(),m=f.getMethodName();
                boolean nativeHurt=cls.startsWith("net.minecraft.")&&(m.equals("hurt")||m.equals("m_6469_"));
                if(nativeHurt){hurt=true;continue;}
                if(hurt)return new CallSite(cls,m);
            }return null;
        });
        if(site==null)return null;
        synchronized(MatchSources.class){
            ResourceLocation resolved=CALLS.get(site);if(resolved!=null)return resolved.toString();
        }
        if(src.is(DamageTypes.PLAYER_ATTACK)&&site.clazz().equals("net.minecraft.world.entity.player.Player")
                &&(site.method().equals("attack")||site.method().equals("m_5706_")))return item(owner.getMainHandItem());
        return null;
    }
    private static Method gameGunId;
    private static boolean gunBridgeFailed;
    private static String gameGunId(Entity projectile){
        if(gunBridgeFailed)return null;
        try{
            if(gameGunId==null){
                var m=ModList.get().getModContainerById("tacz");
                if(m.isEmpty()||!m.get().getModInfo().getVersion().toString().equals("1.2.0-hotfix2")){gunBridgeFailed=true;return null;}
                gameGunId=projectile.getClass().getMethod("getGunId");
            }
            ResourceLocation gun=(ResourceLocation)gameGunId.invoke(projectile);
            if(!valid(gun))return null;
            // Distinguish game-specific weapon records from the generic item or another mod's item id.
            String result="tacz:weapon/"+gun.getNamespace()+"/"+gun.getPath();
            return result.length()<=160?result:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            gunBridgeFailed=true;CombatReadability.failure(new ResourceLocation("tacz","match_source"),ex);return null;
        }
    }
    private static Class<?> epicClass;
    private static Method epicUsedItem;
    private static boolean epicFailed;
    private static String epicItem(DamageSource src){
        if(epicFailed)return null;
        try{
            if(epicClass==null){epicClass=src.getClass();epicUsedItem=epicClass.getMethod("getUsedItem");}
            if(epicClass!=src.getClass())return null;
            return item((ItemStack)epicUsedItem.invoke(src));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            epicFailed=true;CombatReadability.failure(new ResourceLocation("epicfight","match_source"),ex);return null;
        }
    }
    private static final ThreadLocal<Map<String,UUID>> BEFORE=ThreadLocal.withInitial(HashMap::new);
    public static void beginTransformation(ServerPlayer p,String mod,boolean legitimate){
        var before=BEFORE.get();before.remove(mod);
        if(legitimate&&p!=null&&MatchStats.collecting(p)&&!transformed(p,mod))before.put(mod,p.getUUID());
        if(before.isEmpty())BEFORE.remove();
    }
    public static void finishTransformation(ServerPlayer p,String mod){
        var before=BEFORE.get();UUID candidate=before.remove(mod);if(before.isEmpty())BEFORE.remove();
        if(p==null||candidate==null||!candidate.equals(p.getUUID())||!MatchStats.collecting(p)||!transformed(p,mod))return;
        String id=transformationId(mod);if(id!=null)MatchStats.transformation(p,id);
    }
    /** Read one participant only, on known success-event boundaries (never by tick scanning). */
    public static Set<String> observeActivated(ServerPlayer p){
        if(p==null||!p.server.isSameThread())return Set.of();
        Set<String> forms=new HashSet<>();
        for(var f:FORMS)if(transformed(p,f.mod()))forms.add(f.id());
        return Set.copyOf(forms);
    }
    public static String transformationId(String mod){return FORM_IDS.get(mod);}
    public static boolean transformed(ServerPlayer p,String mod){
        if(p==null||!p.server.isSameThread()||!p.isAlive()||p.isSpectator())return false;
        Transform x=null;for(Transform f:FORMS)if(f.mod().equals(mod)){x=f;break;}if(x==null)return false;
        try{
            Optional<Method> m=FORM_METHODS.get(x);
            if(m==null){
                var container=ModList.get().getModContainerById(mod);
                String ver=container.map(v->v.getModInfo().getVersion().toString()).orElse("");
                if(!ver.equals(x.version())&&!("spiderman".equals(mod)&&"1.3.0".equals(ver))){
                    FORM_METHODS.put(x,Optional.empty());return false;
                }
                if("witherstorm".equals(mod))return HolyBellSkillState.transformed(p,mod);
                m=Optional.of(Class.forName(x.clazz(),false,MatchSources.class.getClassLoader()).getMethod("isTransformed",Player.class));
                FORM_METHODS.put(x,m);
            }
            return m.isPresent()&&Boolean.TRUE.equals(m.get().invoke(null,p));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            FORM_METHODS.put(x,Optional.empty());CombatReadability.failure(new ResourceLocation(mod,"match_form"),ex);return false;
        }
    }
}
