package pvp.hud.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Set;

/** Handheld transformation items have a use action but no weapon skill HUD of their own.
 * Exact IDs work even on dedicated servers which do not install this client HUD.
 * Do not treat a whole namespace (its actual weapons/armor) as transformation devices. */
final class MorpherItems {
    private MorpherItems() {}
    private static final Set<String> IDS = Set.of(
        "eclipseking:authority", "eclipseking:authority_replica", "thanos:morpher", "taotie:taotie_morpher",
        "saiyan:saiyan_morpher", "captainamerica:morpher", "ironman:transformer",
        "hulk:morpher", "spiderman:transform_item", "joker:transformer",
        "joker:joker_mask", "witherstorm:wither_storm_morpher"
    );
    static boolean isDevice(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && IDS.contains(id.toString());
    }
}
