package pvp;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 轻功模组物品与数据驱动标签注册中心。
 * 后续若需扩展更多轻功装备，只需追加注册并写入对应 ItemTag 即可。
 */
public final class QinggongItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "qinggong");

    /** 穿戴于胸甲槽即可解锁 1 段基础轻功跳跃的物品标签 */
    public static final TagKey<Item> GRANTS_BASIC_JUMP =
        ItemTags.create(new ResourceLocation("qinggong", "grants_basic_jump"));

    /** 穿戴于胸甲槽且由轻功起跳后，当次落地免疫摔落伤害的物品标签 */
    public static final TagKey<Item> GRANTS_SOFT_LANDING =
        ItemTags.create(new ResourceLocation("qinggong", "grants_soft_landing"));

    public static final RegistryObject<Item> EAGLE_CHESTPLATE = ITEMS.register(
        "eagle_chestplate",
        EagleChestplateItem::new
    );

    private QinggongItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(QinggongItems::onBuildCreativeTab);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(EAGLE_CHESTPLATE);
        }
    }
}
