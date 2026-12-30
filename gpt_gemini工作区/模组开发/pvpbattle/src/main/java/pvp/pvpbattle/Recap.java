package pvp.pvpbattle;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Server-thread only; vanilla private system messages need no new login protocol. */
public final class Recap {
    private Recap(){}
    private record Pending(String cause, RecapBook.Report report,long tick){}
    private static final Map<UUID,RecapBook> books=new HashMap<>();
    private static final Map<UUID,Pending> pending=new HashMap<>(), history=new HashMap<>();
    public static boolean active(ServerPlayer v){return BattleManager.recapParticipant(v);}
    static long now(ServerPlayer v){return v.server.overworld().getGameTime();}
    public static void settled(ServerPlayer v,DamageSource src,float hp,float gold){
        if(!active(v)||!Float.isFinite(hp)||!Float.isFinite(gold)||hp<=0&&gold<=0)return;
        books.computeIfAbsent(v.getUUID(),k->new RecapBook()).add(now(v),label(v,src),hp,gold);
    }
    private static String safe(String s){s=s.replaceAll("[\\p{Cntrl}§]","").strip();return s.length()>48?s.substring(0,48):s;}
    static String kind(String id){return switch(id){
        case "eastaff:gate_sword"->"王之财宝·追击光剑";
        case "eclipseking:domain_burn"->"王域灼烧"; case "eclipseking:solar_edict"->"日蚀裁决";
        case "eclipseking:retainer_bolt"->"近卫远击";case "eclipseking:retainer_melee"->"近卫挥剑";
        case "minecraft:player_attack","minecraft:mob_attack","minecraft:mob_attack_no_aggro"->"近战";
        case "minecraft:arrow","minecraft:trident","minecraft:mob_projectile","minecraft:thrown"->"投射物";
        case "minecraft:magic","minecraft:indirect_magic"->"魔法";case "minecraft:explosion","minecraft:player_explosion"->"爆炸";
        case "minecraft:fall","minecraft:stalagmite"->"坠落";case "minecraft:falling_block","minecraft:falling_anvil","minecraft:falling_stalactite"->"落物";
        case "minecraft:on_fire","minecraft:in_fire","minecraft:hot_floor"->"灼烧";case "minecraft:lava"->"熔岩";case "minecraft:drown"->"溺水";
        case "minecraft:out_of_world"->"虚空";case "minecraft:outside_border"->"世界边界";case "minecraft:starve"->"饥饿";
        case "minecraft:in_wall"->"窒息";case "minecraft:wither"->"凋零";case "minecraft:lightning_bolt"->"落雷";case "minecraft:freeze"->"冰冻";
        case "minecraft:generic_kill"->"强制死亡";case "minecraft:generic"->"普通伤害";default->"其他伤害";
    };}
    static String label(ServerPlayer v,DamageSource src){
        String key=src.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("");
        Entity attacker=src.getEntity(),direct=src.getDirectEntity();
        UUID owner=RaidDamage.responsible(src);
        Player player=owner==null?null:v.server.getPlayerList().getPlayer(owner);if(player==null)player=MagicReadabilityAdapters.contextOwner(src,v);
        String kind=CombatReadability.damageLabel(src,v);if(kind==null)kind=kind(key);
        if(attacker instanceof CastIdentity c){String spell=c.aurelia$knownHit();if(spell!=null)kind=spell;}
        if(player!=null)return (player==v?"自己":safe(player.getGameProfile().getName()))+" · "+kind;
        Entity actor=attacker!=null?attacker:direct;
        if(actor!=null){
            var type=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(actor.getType());
            String name=actor.hasCustomName()||type==null?safe(actor.getName().getString()):switch(type.toString()){
                case "malga:ashen_grand_duke" -> "灰烬大公·玛尔迦"; case "white_night:vesper_cantor"->"白夜·圣骸骑士";
                case "zulan_titan:zulan_titan" ->"祖蓝泰坦"; default -> safe(actor.getName().getString());};
            return name+" · "+kind;
        }
        return kind;
    }
    static void stage(ServerPlayer v,DamageSource src){
        if(!active(v))return;
        long t=now(v); RecapBook b=books.get(v.getUUID());
        String special=BattleManager.recapCause(v);
        pending.put(v.getUUID(),new Pending(special==null?label(v,src):special,b==null?new RecapBook().finish(t):b.finish(t),t));
    }
    /** The final return of ServerPlayer.die, not an early return from a vetoed death event. */
    public static void commit(ServerPlayer v){
        var id=v.getUUID();var h=pending.remove(id);
        if(h==null||h.tick()!=now(v)||v.getHealth()>0)return;
        books.remove(id);history.put(id,h);String text=message(h);v.sendSystemMessage(Component.literal(text));
        PvpBattleMod.NET.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->v),new PrivateRecap(text));
    }
    private static String fmt(double x){return String.format(Locale.ROOT,"%.1f",x);}
    private static String message(Pending h){
        var r=h.report();double total=r.hp()+r.shield();
        StringBuilder s=new StringBuilder("§6【死亡回顾】§f").append(h.cause());
        if(total>0){
            s.append("\n§7近8秒").append(r.partial()?"（最近256次）":"").append("：生命 −").append(fmt(r.hp()));
            if(r.shield()>0)s.append("，§e吸收 −").append(fmt(r.shield())).append("§7");
            int i=0;for(var row:r.rows())s.append("\n§8").append(++i).append(". §f").append(row.label()).append(" §7").append(fmt(row.amount())).append("（").append(Math.round(100*row.amount()/total)).append("%）");
        }else s.append("\n§7近8秒无可核实的扣血记录");
        return s.toString();
    }
    static int replay(ServerPlayer p){var h=history.get(p.getUUID());if(h==null||now(p)-h.tick()>2400){history.remove(p.getUUID());p.sendSystemMessage(Component.literal("没有近两分钟的死亡回顾。"));return 0;}p.sendSystemMessage(Component.literal(message(h)));return 1;}
    static void abandonLife(UUID id){books.remove(id);pending.remove(id);}
    static void respawn(ServerPlayer p){UUID id=p.getUUID();abandonLife(id);Pending h=history.get(id);if(h!=null&&now(p)-h.tick()<=2400)p.sendSystemMessage(Component.literal("§7输入 /recap 可重看刚才的死亡回顾。"));}
    static void leave(UUID id){CombatFeedback.clear(id);books.remove(id);pending.remove(id);history.remove(id);}
    static void tick(long t){var it=pending.entrySet().iterator();while(it.hasNext()){var e=it.next();if(e.getValue().tick()<t){books.remove(e.getKey());it.remove();}}if(t%100==0)history.values().removeIf(h->t-h.tick()>2400);}
    static void reset(){CombatFeedback.reset();CombatReadability.reset();books.clear();pending.clear();history.clear();}
}

