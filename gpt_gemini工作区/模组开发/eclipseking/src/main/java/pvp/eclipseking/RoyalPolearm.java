package pvp.eclipseking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.fml.ModList;

/** Optional boundary: the no-Epic-Fight/trial path must load without linkage to that mod. */
public final class RoyalPolearm {
    public static boolean battle(Player p){return p!=null && ModList.get().isLoaded("epicfight") && Link.battle(p);}
    static boolean nativeStrike(ServerPlayer p){return battle(p) && Link.striking(p);}
    static boolean finisher(DamageSource s){return nativeDamage(s)&&Link.finisher(s);}
    static boolean nativeDamage(DamageSource s){return ModList.get().isLoaded("epicfight") && Link.basic(s);}
    static boolean canSwing(ServerPlayer p){
        var r=Regalia.of(p);return Halberd.valid(p) && !r.down() && !r.shifting() && !r.active("weak")
            && !Halberd.guarding(p) && !r.active("action");
    }
    static void credit(ServerPlayer p){
        var r=Regalia.of(p); long tick=p.level().getGameTime();
        if(r.d.contains("efStrikeAt") && r.d.getLong("efStrikeAt")==tick)return;
        r.d.putLong("efStrikeAt",tick);r.strike();
    }
    static void register(net.minecraftforge.eventbus.api.IEventBus bus){
        if(ModList.get().isLoaded("epicfight"))Link.register(bus);
    }
    private static final class Link {
        static void register(net.minecraftforge.eventbus.api.IEventBus bus){
            bus.addListener(Link::preset);
        }
        static void preset(yesman.epicfight.api.forgeevent.WeaponCapabilityPresetRegistryEvent e){
            // Exact Epic Fight spear preset, including native combo duration/windows, running,
            // hitboxes and hand style. The King has its own six abilities; suppress only
            // the additional long-press weapon innate supplied by otherwise stock spears.
            e.getTypeEntry().put(new net.minecraft.resources.ResourceLocation(EclipseKing.ID,"royal_spear"),item->{
                var b=(yesman.epicfight.world.capabilities.item.WeaponCapability.Builder)
                    yesman.epicfight.world.capabilities.item.WeaponCapabilityPresets.SPEAR.apply(item);
                // The stock spear has only two ground normals. Use the complete native double-handed
                // longsword cutting chain for this bladed halberd, retaining SPEAR collider/style,
                // dash, aerial and mounting clips. The last two entries are dash and air, not combo hits.
                b.newStyleCombo(yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.TWO_HAND,
                    yesman.epicfight.gameasset.Animations.LONGSWORD_AUTO1,
                    yesman.epicfight.gameasset.Animations.LONGSWORD_AUTO2,
                    yesman.epicfight.gameasset.Animations.LONGSWORD_AUTO3,
                    yesman.epicfight.gameasset.Animations.SPEAR_DASH,
                    yesman.epicfight.gameasset.Animations.SPEAR_TWOHAND_AIR_SLASH);
                b.innateSkill(yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.ONE_HAND,s->null);
                b.innateSkill(yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.TWO_HAND,s->null);
                b.innateSkill(yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.COMMON,s->null);
                return b;
            });
        }
        static yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> patch(Player p){
            return yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(p,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
        }
        static boolean battle(Player p){var v=patch(p);return v!=null && v.isEpicFightMode();}
        static boolean striking(Player p){var v=patch(p);return v!=null && basic(v.getEpicFightDamageSource());}
        static boolean finisher(DamageSource s){
            return ((yesman.epicfight.world.damagesource.EpicFightDamageSource)s).getAnimation().get()==yesman.epicfight.gameasset.Animations.LONGSWORD_AUTO3.get();
        }
        static boolean basic(DamageSource s){return s instanceof yesman.epicfight.world.damagesource.EpicFightDamageSource e && e.isBasicAttack();}
    }
}
