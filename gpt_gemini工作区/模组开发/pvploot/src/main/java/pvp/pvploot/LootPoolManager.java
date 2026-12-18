package pvp.pvploot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class LootPoolManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record PoolItem(String itemId, int weight, int minCount, int maxCount, String nbt) {}
    public record PoolDef(int minRolls, int maxRolls, List<PoolItem> guaranteed, List<PoolItem> entries, int totalWeight) {}

    private static final Map<LootTier, PoolDef> POOLS = new EnumMap<>(LootTier.class);

    private LootPoolManager() {}

    public static Path poolsDir() {
        return FMLPaths.CONFIGDIR.get().resolve("pvploot").resolve("pools");
    }

    public static void reloadAll() {
        Path dir = poolsDir();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            LOGGER.error("[pvploot] Failed to create pools directory {}", dir, e);
        }

        for (LootTier tier : LootTier.values()) {
            Path file = dir.resolve(tier.id + ".json");
            if (!Files.exists(file)) {
                writeDefaultTemplate(tier, file);
            }
            POOLS.put(tier, loadPoolFile(tier, file));
        }
        LOGGER.info("[pvploot] Loaded {} loot pools from {}", POOLS.size(), dir);
    }

    private static PoolDef loadPoolFile(LootTier tier, Path file) {
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = GSON.fromJson(raw, JsonObject.class);
            if (root == null) throw new IllegalStateException("Empty JSON object");

            int minRolls = Math.max(0, root.has("minRolls") ? root.get("minRolls").getAsInt() : 2);
            int maxRolls = Math.max(minRolls, root.has("maxRolls") ? root.get("maxRolls").getAsInt() : minRolls + 2);

            List<PoolItem> guaranteed = parseItemList(root.getAsJsonArray("guaranteed"), false);
            List<PoolItem> entries = parseItemList(root.getAsJsonArray("entries"), true);
            int totalWeight = 0;
            for (PoolItem pi : entries) totalWeight += pi.weight();

            return new PoolDef(minRolls, maxRolls, guaranteed, entries, totalWeight);
        } catch (Exception e) {
            LOGGER.error("[pvploot] Failed to load pool {}: {}", file, e.getMessage());
            return new PoolDef(1, 2, List.of(), List.of(), 0);
        }
    }

    private static List<PoolItem> parseItemList(JsonArray arr, boolean requireWeight) {
        List<PoolItem> out = new ArrayList<>();
        if (arr == null) return out;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("item")) continue;
            String itemId = o.get("item").getAsString().trim();
            if (itemId.isEmpty()) continue;
            if (BonusScrollRoll.IDS.contains(itemId)) {
                LOGGER.warn("[pvploot] {} belongs to the dedicated one-scroll bonus; ignoring duplicate pool entry.",itemId);
                continue;
            }
            int weight = o.has("weight") ? Math.max(1, o.get("weight").getAsInt()) : 10;
            int minC = o.has("minCount") ? Math.max(1, o.get("minCount").getAsInt()) : 1;
            int maxC = o.has("maxCount") ? Math.max(minC, o.get("maxCount").getAsInt()) : minC;
            String nbt = (o.has("nbt") && !o.get("nbt").isJsonNull()) ? o.get("nbt").getAsString() : null;
            if (!requireWeight || weight > 0) {
                out.add(new PoolItem(itemId, weight, minC, maxC, nbt));
            }
        }
        return out;
    }

    public static void populateContainer(LootTier tier, Container container, RandomSource rng) {
        container.clearContent();
        if (POOLS.isEmpty()) reloadAll();
        PoolDef pool = POOLS.get(tier);
        if (pool == null) return;

        List<ItemStack> generated = new ArrayList<>();
        // 1. 保底物品
        for (PoolItem pi : pool.guaranteed()) {
            ItemStack st = buildStack(pi, rng);
            if (!st.isEmpty()) generated.add(st);
        }

        // 2. 权重随机物品
        if (!pool.entries().isEmpty() && pool.totalWeight() > 0) {
            int rolls = pool.minRolls() == pool.maxRolls()
                ? pool.minRolls()
                : pool.minRolls() + rng.nextInt(pool.maxRolls() - pool.minRolls() + 1);
            for (int r = 0; r < rolls; r++) {
                PoolItem picked = pickWeighted(pool.entries(), pool.totalWeight(), rng);
                if (picked != null) {
                    ItemStack st = buildStack(picked, rng);
                    if (!st.isEmpty()) generated.add(st);
                }
            }
        }

        // 3. 随机打散放入 27 格容器
        int size = container.getContainerSize();
        List<Integer> slots = new ArrayList<>(size);
        for (int i = 0; i < size; i++) slots.add(i);
        // Fisher-Yates shuffle using MC RandomSource
        for (int i = size - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Integer tmp = slots.get(i);
            slots.set(i, slots.get(j));
            slots.set(j, tmp);
        }

        int placed = Math.min(generated.size(), size);
        for (int i = 0; i < placed; i++) {
            container.setItem(slots.get(i), generated.get(i));
        }
        // Only AFTER ordinary rolls & slot shuffle: preserve every old item and its placement
        // for the same RNG state. An edited pool filling all 27 slots gets no bonus.
        String bonus=BonusScrollRoll.pick(tier,placed < size,rng::nextInt);
        if (bonus != null) {
            Item drop=ForgeRegistries.ITEMS.getValue(new ResourceLocation(bonus));
            if (drop!=null && drop!=Items.AIR) container.setItem(slots.get(placed),new ItemStack(drop,1));
        }
        container.setChanged();
    }

    private static PoolItem pickWeighted(List<PoolItem> entries, int totalWeight, RandomSource rng) {
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (PoolItem pi : entries) {
            acc += pi.weight();
            if (roll < acc) return pi;
        }
        return entries.get(entries.size() - 1);
    }

    private static ItemStack buildStack(PoolItem pi, RandomSource rng) {
        ResourceLocation rl = ResourceLocation.tryParse(pi.itemId());
        if (rl == null) {
            LOGGER.warn("[pvploot] Invalid item id '{}', skipped.", pi.itemId());
            return ItemStack.EMPTY;
        }
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) {
            LOGGER.warn("[pvploot] Unknown item '{}' not found in registry, skipped.", pi.itemId());
            return ItemStack.EMPTY;
        }
        int count = pi.minCount() == pi.maxCount()
            ? pi.minCount()
            : pi.minCount() + rng.nextInt(pi.maxCount() - pi.minCount() + 1);
        count = Math.min(count, item.getMaxStackSize());
        ItemStack stack = new ItemStack(item, Math.max(1, count));
        if (pi.nbt() != null && !pi.nbt().isBlank()) {
            try {
                stack.setTag(TagParser.parseTag(pi.nbt()));
            } catch (Exception e) {
                LOGGER.warn("[pvploot] Invalid NBT for '{}': {}", pi.itemId(), e.getMessage());
            }
        }
        return stack;
    }

    private static void writeDefaultTemplate(LootTier tier, Path file) {
        String content = switch (tier) {
            case COMMON -> """
                {
                  "_comment": "普通物资箱战利品池：修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 3,
                  "maxRolls": 5,
                  "guaranteed": [
                    { "item": "kubejs:skill_point_crystal", "minCount": 1, "maxCount": 1 }
                  ],
                  "entries": [
                    { "item": "minecraft:cooked_beef", "weight": 28, "minCount": 4, "maxCount": 8 },
                    { "item": "minecraft:golden_carrot", "weight": 20, "minCount": 3, "maxCount": 6 },
                    { "item": "minecraft:arrow", "weight": 24, "minCount": 8, "maxCount": 20 },
                    { "item": "minecraft:iron_sword", "weight": 14, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:iron_axe", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:bow", "weight": 14, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:shield", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:iron_chestplate", "weight": 10, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:iron_leggings", "weight": 10, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:ender_pearl", "weight": 10, "minCount": 1, "maxCount": 2 },
                    { "item": "minecraft:golden_apple", "weight": 8, "minCount": 1, "maxCount": 1 },
                    { "item": "kubejs:skill_point_crystal", "weight": 10, "minCount": 1, "maxCount": 1 }
                  ]
                }
                """;
            case RARE -> """
                {
                  "_comment": "稀有物资箱战利品池：修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 3,
                  "maxRolls": 5,
                  "guaranteed": [
                    { "item": "kubejs:skill_point_crystal", "minCount": 1, "maxCount": 2 }
                  ],
                  "entries": [
                    { "item": "minecraft:diamond_sword", "weight": 16, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:diamond_axe", "weight": 14, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:crossbow", "weight": 14, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:spectral_arrow", "weight": 20, "minCount": 12, "maxCount": 24 },
                    { "item": "minecraft:diamond_chestplate", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:diamond_helmet", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:golden_apple", "weight": 18, "minCount": 1, "maxCount": 3 },
                    { "item": "minecraft:ender_pearl", "weight": 16, "minCount": 2, "maxCount": 4 },
                    { "item": "minecraft:potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}" },
                    { "item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_swiftness\\"}" },
                    { "item": "swordmagic:lan_dao", "weight": 6, "minCount": 1, "maxCount": 1 },
                    { "item": "alexweapon:alex_axe", "weight": 6, "minCount": 1, "maxCount": 1 },
                    { "item": "thegaze:gaze_staff", "weight": 5, "minCount": 1, "maxCount": 1 },
                    { "item": "kubejs:skill_point_crystal", "weight": 14, "minCount": 1, "maxCount": 2 }
                  ]
                }
                """;
            case LEGENDARY -> """
                {
                  "_comment": "传说物资箱战利品池：修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 3,
                  "maxRolls": 5,
                  "guaranteed": [
                    { "item": "kubejs:skill_point_crystal", "minCount": 2, "maxCount": 3 }
                  ],
                  "entries": [
                    { "item": "swordmagic:lan_dao", "weight": 18, "minCount": 1, "maxCount": 1 },
                    { "item": "alexweapon:alex_axe", "weight": 18, "minCount": 1, "maxCount": 1 },
                    { "item": "thegaze:gaze_staff", "weight": 16, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:netherite_sword", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:netherite_chestplate", "weight": 12, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:totem_of_undying", "weight": 14, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:enchanted_golden_apple", "weight": 10, "minCount": 1, "maxCount": 1 },
                    { "item": "minecraft:golden_apple", "weight": 16, "minCount": 2, "maxCount": 4 },
                    { "item": "minecraft:ender_pearl", "weight": 12, "minCount": 3, "maxCount": 6 },
                    { "item": "kubejs:skill_point_crystal", "weight": 16, "minCount": 1, "maxCount": 2 }
                  ]
                }
                """;
        };
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("[pvploot] Failed to write default pool template {}", file, e);
        }
    }
}
