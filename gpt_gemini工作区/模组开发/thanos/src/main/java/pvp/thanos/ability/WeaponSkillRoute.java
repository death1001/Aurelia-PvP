package pvp.thanos.ability;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Shared item-tag ownership; client input/HUD and authoritative cast packet agree. */
public final class WeaponSkillRoute {
    private WeaponSkillRoute() {}
    public static final TagKey<Item> WEAPON_KEYS = TagKey.create(Registries.ITEM, new ResourceLocation("thanos","owns_weapon_keys"));
    public static boolean owns(Player player) {return player.getMainHandItem().is(WEAPON_KEYS);}
}