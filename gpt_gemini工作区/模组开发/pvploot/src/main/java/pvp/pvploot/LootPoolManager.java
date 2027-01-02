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

    public record PoolItem(String itemId, int weight, int minCount, int maxCount, String nbt, PoolItem paired) {
        public PoolItem(String itemId, int weight, int minCount, int maxCount, String nbt) {
            this(itemId, weight, minCount, maxCount, nbt, null);
        }
    }
    public record BonusGroup(double chance, int minRolls, int maxRolls, boolean unique, List<PoolItem> entries, int totalWeight) {}
    public record PoolDef(int minRolls, int maxRolls, List<PoolItem> guaranteed, List<BonusGroup> bonusGroups, List<PoolItem> entries, int totalWeight) {}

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
            List<BonusGroup> bonusGroups = parseBonusGroups(root.getAsJsonArray("bonusGroups"));
            List<PoolItem> entries = parseItemList(root.getAsJsonArray("entries"), true);
            int totalWeight = 0;
            for (PoolItem pi : entries) totalWeight += pi.weight();

            return new PoolDef(minRolls, maxRolls, guaranteed, bonusGroups, entries, totalWeight);
        } catch (Exception e) {
            LOGGER.error("[pvploot] Failed to load pool {}: {}", file, e.getMessage());
            return new PoolDef(1, 2, List.of(), List.of(), List.of(), 0);
        }
    }

    private static List<BonusGroup> parseBonusGroups(JsonArray arr) {
        List<BonusGroup> out = new ArrayList<>();
        if (arr == null) return out;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            double chance = o.has("chance") ? Math.max(0.0, Math.min(1.0, o.get("chance").getAsDouble())) : 1.0;
            int minR = Math.max(1, o.has("minRolls") ? o.get("minRolls").getAsInt() : 1);
            int maxR = Math.max(minR, o.has("maxRolls") ? o.get("maxRolls").getAsInt() : minR);
            boolean unique = !o.has("unique") || o.get("unique").getAsBoolean();
            List<PoolItem> items = parseItemList(o.getAsJsonArray("entries"), true);
            int tw = 0;
            for (PoolItem pi : items) tw += pi.weight();
            if (!items.isEmpty() && tw > 0 && chance > 0.0) {
                out.add(new BonusGroup(chance, minR, maxR, unique, items, tw));
            }
        }
        return out;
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
            int weight = o.has("weight") ? Math.max(1, o.get("weight").getAsInt()) : 10;
            int minC = o.has("minCount") ? Math.max(1, o.get("minCount").getAsInt()) : 1;
            int maxC = o.has("maxCount") ? Math.max(minC, o.get("maxCount").getAsInt()) : minC;
            String nbt = (o.has("nbt") && !o.get("nbt").isJsonNull()) ? o.get("nbt").getAsString() : null;
            if (!requireWeight || weight > 0) {
                PoolItem paired = null;
                if (o.has("paired")) {
                    JsonElement companion = o.get("paired");
                    if (!companion.isJsonObject() || !companion.getAsJsonObject().has("item")) {
                        LOGGER.warn("[pvploot] Ignored incomplete paired entry for {}", itemId);
                        continue;
                    }
                    JsonObject part = companion.getAsJsonObject();
                    String pairedId = part.get("item").getAsString();
                    String pairedNbt = part.has("nbt") ? part.get("nbt").getAsString() : null;
                    int pairedMin = part.has("minCount") ? Math.max(1, part.get("minCount").getAsInt()) : 1;
                    int pairedMax = part.has("maxCount") ? Math.max(pairedMin, part.get("maxCount").getAsInt()) : pairedMin;
                    paired = new PoolItem(pairedId, 1, pairedMin, pairedMax, pairedNbt);
                }
                out.add(new PoolItem(itemId, weight, minC, maxC, nbt, paired));
            }
        }
        return out;
    }

    public static void populateContainer(LootTier tier, Container container, RandomSource rng) {
        container.clearContent();
        if (POOLS.isEmpty()) reloadAll();
        PoolDef pool = POOLS.get(tier);
        if (pool == null) return;

        List<List<ItemStack>> generated = new ArrayList<>();

        // 1. 固定保底物品（如技能结晶）
        for (PoolItem pi : pool.guaranteed()) {
            addEntry(generated, pi, rng);
        }

        // 2. 分组保底/概率随机抽取（如：紫/金箱 100% 必刷带技能武器法杖，绿箱概率刷带技能武器与卷轴）
        for (BonusGroup grp : pool.bonusGroups()) {
            if (grp.chance() < 1.0 && rng.nextDouble() >= grp.chance()) {
                continue;
            }
            int rolls = grp.minRolls() == grp.maxRolls()
                ? grp.minRolls()
                : grp.minRolls() + rng.nextInt(grp.maxRolls() - grp.minRolls() + 1);
            if (grp.unique()) {
                List<PoolItem> remaining = new ArrayList<>(grp.entries());
                int remWeight = grp.totalWeight();
                for (int r = 0; r < rolls && !remaining.isEmpty() && remWeight > 0; r++) {
                    PoolItem picked = pickWeighted(remaining, remWeight, rng);
                    if (picked == null) break;
                    addEntry(generated, picked, rng);
                    remaining.remove(picked);
                    remWeight -= picked.weight();
                }
            } else {
                for (int r = 0; r < rolls; r++) {
                    PoolItem picked = pickWeighted(grp.entries(), grp.totalWeight(), rng);
                    if (picked != null) {
                        addEntry(generated, picked, rng);
                    }
                }
            }
        }

        // 3. 常规权重随机物品
        if (!pool.entries().isEmpty() && pool.totalWeight() > 0) {
            int rolls = pool.minRolls() == pool.maxRolls()
                ? pool.minRolls()
                : pool.minRolls() + rng.nextInt(pool.maxRolls() - pool.minRolls() + 1);
            for (int r = 0; r < rolls; r++) {
                PoolItem picked = pickWeighted(pool.entries(), pool.totalWeight(), rng);
                if (picked != null) {
                    addEntry(generated, picked, rng);
                }
            }
        }

        // 4. 随机打散放入 27 格容器
        int size = container.getContainerSize();
        List<Integer> slots = new ArrayList<>(size);
        for (int i = 0; i < size; i++) slots.add(i);
        for (int i = size - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Integer tmp = slots.get(i);
            slots.set(i, slots.get(j));
            slots.set(j, tmp);
        }

        int used = 0;
        for (List<ItemStack> group : generated) {
            if (group.size() > size - used) continue; // Full pair or nothing. A later single can still fit.
            for (ItemStack stack : group) container.setItem(slots.get(used++), stack);
        }
        container.setChanged();
    }

    private static void addEntry(List<List<ItemStack>> rolls, PoolItem item, RandomSource rng) {
        boolean bundled = item.paired() != null;
        ItemStack first = buildStack(item, rng, bundled);
        if (first.isEmpty()) return;
        if (!bundled) {
            rolls.add(List.of(first));
        } else {
            ItemStack second = buildStack(item.paired(), rng, true);
            if (!second.isEmpty()) rolls.add(List.of(first, second));
        }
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

    private static ItemStack buildStack(PoolItem pi, RandomSource rng, boolean strict) {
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
                if (strict) return ItemStack.EMPTY;
            }
        }
        return stack;
    }

    private static void writeDefaultTemplate(LootTier tier, Path file) {
        String content = switch (tier) {
            case COMMON -> """
                {
                  "_comment": "普通物资箱（绿箱）战利品池：含技能结晶保底、食物/护甲/药水独立分组与 25% 技能武器机会；修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 4,
                  "maxRolls": 6,
                  "guaranteed": [
                    {"item": "kubejs:skill_point_crystal", "minCount": 1, "maxCount": 1}
                  ],
                  "bonusGroups": [
                    {
                      "_comment": "绿箱 25% 概率额外刷出 1 把随机带技能武器/法杖/连弩（8 把等权）",
                      "chance": 0.25,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "swordmagic:lan_dao", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "alexweapon:alex_axe", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "excalibur:excalibur", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "thegaze:gaze_staff", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "lumenstaff:piercer", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "eastaff:ea", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "starbolt:starbolt_crossbow", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "guandao:guandao", "weight": 20, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6A. 自制道具 - 战术道具] 绿箱 55% 概率刷出 1 件常规战术卷轴/药丸/闪光蛋",
                      "chance": 0.55,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:teleport_scroll", "weight": 21, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:binding_scroll", "weight": 21, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:demon_scroll", "weight": 18, "minCount": 1, "maxCount": 1},
                        {"item": "geminiitems:pill", "weight": 18, "minCount": 1, "maxCount": 1},
                        {"item": "flashbang:flashbang", "weight": 10, "minCount": 1, "maxCount": 2}
                      ]
                    },
                    {
                      "_comment": "[6B. 自制道具 - 稀有战术道具] 绿箱独立 7.5% 概率刷出 1 件（复活卷轴/交换卷轴等权，各 3.75%）",
                      "chance": 0.075,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:revival_scroll", "weight": 10, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:swap_scroll", "weight": 10, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6D. 自制道具 - 伙伴组合] 绿箱 9% 概率刷出 1 组对应刷怪蛋及驯服道具（小丑/蜘蛛侠/钢铁侠/美国队长各 2.0%，浩克 1.0%，绿箱不刷灭霸）",
                      "chance": 0.09,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {
                          "item": "joker:spawn_egg",
                          "weight": 20,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "joker:chocolate",
                            "minCount": 1,
                            "maxCount": 2
                          }
                        },
                        {
                          "item": "spiderman:spawn_egg",
                          "weight": 20,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "spiderman:latiao",
                            "minCount": 1,
                            "maxCount": 2
                          }
                        },
                        {
                          "item": "ironman:spawn_egg",
                          "weight": 20,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "ironman:energy",
                            "minCount": 1,
                            "maxCount": 2
                          }
                        },
                        {
                          "item": "captainamerica:spawn_egg",
                          "weight": 20,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "captainamerica:ration",
                            "minCount": 1,
                            "maxCount": 2
                          }
                        },
                        {
                          "item": "hulk:spawn_egg",
                          "weight": 10,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "hulk:buffet_fried_rice",
                            "minCount": 3,
                            "maxCount": 3
                          }
                        }
                      ]
                    },
                    {
                      "_comment": "绿箱 100% 必出 1~2 种不重复实用食物（原版高饱食 + 农夫乐事快吃便携餐）",
                      "chance": 1.0,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:cooked_beef", "weight": 18, "minCount": 4, "maxCount": 8},
                        {"item": "minecraft:cooked_porkchop", "weight": 16, "minCount": 4, "maxCount": 8},
                        {"item": "minecraft:cooked_mutton", "weight": 14, "minCount": 4, "maxCount": 8},
                        {"item": "minecraft:golden_carrot", "weight": 16, "minCount": 4, "maxCount": 8},
                        {"item": "minecraft:cooked_salmon", "weight": 12, "minCount": 4, "maxCount": 8},
                        {"item": "minecraft:baked_potato", "weight": 10, "minCount": 6, "maxCount": 10},
                        {"item": "farmersdelight:hamburger", "weight": 16, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:bacon_sandwich", "weight": 14, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:chicken_sandwich", "weight": 14, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:mutton_wrap", "weight": 14, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:barbecue_stick", "weight": 14, "minCount": 3, "maxCount": 5},
                        {"item": "farmersdelight:apple_pie_slice", "weight": 12, "minCount": 3, "maxCount": 6},
                        {"item": "farmersdelight:sweet_berry_cheesecake_slice", "weight": 12, "minCount": 3, "maxCount": 6},
                        {"item": "farmersdelight:melon_juice", "weight": 10, "minCount": 1, "maxCount": 2}
                      ]
                    },
                    {
                      "_comment": "绿箱 85% 概率刷出 1~2 件不重复护甲（全四部位铁甲 + 轻附魔铁甲 + 少量钻石散件惊喜）",
                      "chance": 0.85,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:iron_helmet", "weight": 16, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:iron_chestplate", "weight": 16, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:iron_leggings", "weight": 16, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:iron_boots", "weight": 16, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:iron_helmet", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:1s}]}"},
                        {"item": "minecraft:iron_chestplate", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:1s}]}"},
                        {"item": "minecraft:iron_leggings", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:1s}]}"},
                        {"item": "minecraft:iron_boots", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:feather_falling\\",lvl:2s}]}"},
                        {"item": "minecraft:diamond_helmet", "weight": 4, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:diamond_boots", "weight": 4, "minCount": 1, "maxCount": 1},
                        {"item": "qinggong:eagle_chestplate", "weight": 3, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:1s}]}"},
                        {"item": "spiderman:transform_item", "weight": 3, "minCount": 1, "maxCount": 1},
                        {"item": "joker:joker_mask", "weight": 3, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "绿箱 80% 概率刷出 1~2 瓶不重复基础战斗药水（恢复/机动/防御/软控）",
                      "chance": 0.8,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:potion", "weight": 18, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:healing\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:healing\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:swiftness\\"}"},
                        {"item": "minecraft:potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:regeneration\\"}"},
                        {"item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:leaping\\"}"},
                        {"item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:fire_resistance\\"}"},
                        {"item": "minecraft:potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:slow_falling\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:weakness\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:slowness\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:harming\\"}"}
                      ]
                    }
                  ],
                  "entries": [
                    {"item": "minecraft:iron_sword", "weight": 12, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:iron_sword", "weight": 8, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:sharpness\\",lvl:1s}]}"},
                    {"item": "minecraft:iron_axe", "weight": 10, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:bow", "weight": 12, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:bow", "weight": 7, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:power\\",lvl:1s}]}"},
                    {"item": "minecraft:crossbow", "weight": 10, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:shield", "weight": 12, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:arrow", "weight": 20, "minCount": 12, "maxCount": 24},
                    {"item": "minecraft:spectral_arrow", "weight": 10, "minCount": 6, "maxCount": 12},
                    {"item": "minecraft:tipped_arrow", "weight": 8, "minCount": 4, "maxCount": 8, "nbt": "{Potion:\\"minecraft:slowness\\"}"},
                    {"item": "minecraft:tipped_arrow", "weight": 8, "minCount": 4, "maxCount": 8, "nbt": "{Potion:\\"minecraft:poison\\"}"},
                    {"item": "minecraft:ender_pearl", "weight": 12, "minCount": 1, "maxCount": 2},
                    {"item": "minecraft:golden_apple", "weight": 10, "minCount": 1, "maxCount": 2},
                    {"item": "minecraft:milk_bucket", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:cobweb", "weight": 8, "minCount": 2, "maxCount": 4},
                    {"item": "minecraft:cooked_beef", "weight": 12, "minCount": 3, "maxCount": 6},
                    {"item": "farmersdelight:apple_cider", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "kubejs:skill_point_crystal", "weight": 12, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:teleport_scroll", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:binding_scroll", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:demon_scroll", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:swap_scroll", "weight": 5, "minCount": 1, "maxCount": 1},
                    {"item": "geminiitems:pill", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:power_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:space_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:reality_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:soul_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:time_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:mind_stone", "weight": 1, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:infinity_gauntlet", "weight": 1, "minCount": 1, "maxCount": 1}
                  ]
                }
                """;
            case RARE -> """
                {
                  "_comment": "稀有物资箱（紫箱）战利品池：100% 必刷 1 把带技能武器/法杖 + 高阶料理/全部位钻石附魔甲/强效 II 阶药水；修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 4,
                  "maxRolls": 6,
                  "guaranteed": [
                    {"item": "kubejs:skill_point_crystal", "minCount": 1, "maxCount": 2}
                  ],
                  "bonusGroups": [
                    {
                      "_comment": "紫箱 100% 必刷 1 把随机带技能武器/法杖/连弩（8 把等权）",
                      "chance": 1.0,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "swordmagic:lan_dao", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "alexweapon:alex_axe", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "excalibur:excalibur", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "thegaze:gaze_staff", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "lumenstaff:piercer", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "eastaff:ea", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "starbolt:starbolt_crossbow", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "guandao:guandao", "weight": 20, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6A. 自制道具 - 战术道具] 紫箱 85% 概率刷出 1~2 件不重复常规战术卷轴/药丸/闪光蛋",
                      "chance": 0.85,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:teleport_scroll", "weight": 21, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:binding_scroll", "weight": 21, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:demon_scroll", "weight": 18, "minCount": 1, "maxCount": 1},
                        {"item": "geminiitems:pill", "weight": 18, "minCount": 1, "maxCount": 1},
                        {"item": "flashbang:flashbang", "weight": 6, "minCount": 1, "maxCount": 3}
                      ]
                    },
                    {
                      "_comment": "[6B. 自制道具 - 稀有战术道具] 紫箱独立 15.0% 概率刷出 1 件（复活卷轴/交换卷轴等权，各 7.5%）",
                      "chance": 0.15,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:revival_scroll", "weight": 10, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:swap_scroll", "weight": 10, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6D. 自制道具 - 伙伴组合] 紫箱 20% 概率刷出 1 组对应刷怪蛋及驯服道具（小丑/蜘蛛侠/钢铁侠/美国队长各 3.6%，浩克 3.2%，灭霸 2.4%）",
                      "chance": 0.2,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {
                          "item": "joker:spawn_egg",
                          "weight": 18,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "joker:chocolate",
                            "minCount": 1,
                            "maxCount": 3
                          }
                        },
                        {
                          "item": "spiderman:spawn_egg",
                          "weight": 18,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "spiderman:latiao",
                            "minCount": 1,
                            "maxCount": 3
                          }
                        },
                        {
                          "item": "ironman:spawn_egg",
                          "weight": 18,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "ironman:energy",
                            "minCount": 1,
                            "maxCount": 3
                          }
                        },
                        {
                          "item": "captainamerica:spawn_egg",
                          "weight": 18,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "captainamerica:ration",
                            "minCount": 1,
                            "maxCount": 3
                          }
                        },
                        {
                          "item": "hulk:spawn_egg",
                          "weight": 16,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "hulk:buffet_fried_rice",
                            "minCount": 3,
                            "maxCount": 3
                          }
                        },
                        {
                          "item": "thanos:spawn_egg",
                          "weight": 12,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "thanos:raccoon_driftwood",
                            "minCount": 3,
                            "maxCount": 4
                          }
                        }
                      ]
                    },
                    {
                      "_comment": "紫箱 100% 必出 2 种不重复高阶食物与增益料理（金苹果/农夫乐事大餐/苹果酒）",
                      "chance": 1.0,
                      "minRolls": 2,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:golden_apple", "weight": 20, "minCount": 1, "maxCount": 3},
                        {"item": "minecraft:golden_carrot", "weight": 18, "minCount": 6, "maxCount": 12},
                        {"item": "minecraft:chorus_fruit", "weight": 10, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:steak_and_potatoes", "weight": 16, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:roasted_mutton_chops", "weight": 14, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:beef_stew", "weight": 14, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:chicken_soup", "weight": 14, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:pasta_with_meatballs", "weight": 14, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:grilled_salmon", "weight": 12, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:apple_cider", "weight": 14, "minCount": 1, "maxCount": 2},
                        {"item": "farmersdelight:melon_juice", "weight": 12, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:chocolate_pie_slice", "weight": 12, "minCount": 3, "maxCount": 6}
                      ]
                    },
                    {
                      "_comment": "紫箱 100% 必出 1~2 件不重复全四部位钻石/附魔护甲（少量下界合金散件惊喜）",
                      "chance": 1.0,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:diamond_helmet", "weight": 14, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:diamond_chestplate", "weight": 14, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:diamond_leggings", "weight": 14, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:diamond_boots", "weight": 14, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:diamond_helmet", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:diamond_chestplate", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:diamond_leggings", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:diamond_boots", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s},{id:\\"minecraft:feather_falling\\",lvl:3s}]}"},
                        {"item": "minecraft:diamond_helmet", "weight": 8, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:projectile_protection\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_boots", "weight": 4, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:netherite_helmet", "weight": 4, "minCount": 1, "maxCount": 1},
                        {"item": "qinggong:eagle_chestplate", "weight": 8, "minCount": 1, "maxCount": 1},
                        {"item": "qinggong:eagle_chestplate", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "spiderman:transform_item", "weight": 8, "minCount": 1, "maxCount": 1},
                        {"item": "joker:joker_mask", "weight": 8, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "紫箱 100% 必出 2~3 瓶不重复强效 PvP 药水（治疗 II / 迅捷 II / 力量 / 再生 II / 攻防喷溅）",
                      "chance": 1.0,
                      "minRolls": 2,
                      "maxRolls": 3,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:potion", "weight": 18, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 18, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_swiftness\\"}"},
                        {"item": "minecraft:potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strength\\"}"},
                        {"item": "minecraft:potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_regeneration\\"}"},
                        {"item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:long_fire_resistance\\"}"},
                        {"item": "minecraft:potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_leaping\\"}"},
                        {"item": "minecraft:potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:invisibility\\"}"},
                        {"item": "minecraft:potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:turtle_master\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_harming\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_poison\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_slowness\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:long_weakness\\"}"}
                      ]
                    }
                  ],
                  "entries": [
                    {"item": "minecraft:diamond_sword", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:sharpness\\",lvl:2s}]}"},
                    {"item": "minecraft:diamond_axe", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:sharpness\\",lvl:2s}]}"},
                    {"item": "minecraft:bow", "weight": 11, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:power\\",lvl:2s}]}"},
                    {"item": "minecraft:crossbow", "weight": 11, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:quick_charge\\",lvl:2s},{id:\\"minecraft:multishot\\",lvl:1s}]}"},
                    {"item": "minecraft:trident", "weight": 7, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:loyalty\\",lvl:2s}]}"},
                    {"item": "minecraft:shield", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:unbreaking\\",lvl:2s}]}"},
                    {"item": "minecraft:spectral_arrow", "weight": 14, "minCount": 12, "maxCount": 24},
                    {"item": "minecraft:tipped_arrow", "weight": 12, "minCount": 6, "maxCount": 12, "nbt": "{Potion:\\"minecraft:strong_harming\\"}"},
                    {"item": "minecraft:tipped_arrow", "weight": 10, "minCount": 6, "maxCount": 12, "nbt": "{Potion:\\"minecraft:strong_poison\\"}"},
                    {"item": "minecraft:tipped_arrow", "weight": 10, "minCount": 6, "maxCount": 12, "nbt": "{Potion:\\"minecraft:strong_slowness\\"}"},
                    {"item": "minecraft:ender_pearl", "weight": 16, "minCount": 2, "maxCount": 4},
                    {"item": "minecraft:milk_bucket", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:cobweb", "weight": 8, "minCount": 3, "maxCount": 5},
                    {"item": "kubejs:skill_point_crystal", "weight": 14, "minCount": 1, "maxCount": 2},
                    {"item": "pvpbattle:teleport_scroll", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:binding_scroll", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:demon_scroll", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:swap_scroll", "weight": 6, "minCount": 1, "maxCount": 1},
                    {"item": "geminiitems:pill", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:power_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:space_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:reality_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:soul_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:time_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:mind_stone", "weight": 2, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:infinity_gauntlet", "weight": 1, "minCount": 1, "maxCount": 1}
                  ]
                }
                """;
            case LEGENDARY -> """
                {
                  "_comment": "传说物资箱（金箱）战利品池：100% 必刷 1~2 把不重复带技能武器/法杖 + 顶级盛宴/全部位合金高附魔甲/顶配与滞留药水；修改后输入 /pvploot reload 或 /reload 立即热生效",
                  "minRolls": 4,
                  "maxRolls": 6,
                  "guaranteed": [
                    {"item": "kubejs:skill_point_crystal", "minCount": 2, "maxCount": 3}
                  ],
                  "bonusGroups": [
                    {
                      "_comment": "金箱 100% 必刷 1~2 把不重复带技能武器/法杖/连弩（8 把等权）",
                      "chance": 1.0,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "swordmagic:lan_dao", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "alexweapon:alex_axe", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "excalibur:excalibur", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "thegaze:gaze_staff", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "lumenstaff:piercer", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "eastaff:ea", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "starbolt:starbolt_crossbow", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "guandao:guandao", "weight": 20, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6A. 自制道具 - 战术道具] 金箱 100% 必出 1~2 件不重复常规战术卷轴/药丸/闪光蛋",
                      "chance": 1.0,
                      "minRolls": 1,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:teleport_scroll", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:binding_scroll", "weight": 20, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:demon_scroll", "weight": 18, "minCount": 1, "maxCount": 1},
                        {"item": "geminiitems:pill", "weight": 20, "minCount": 1, "maxCount": 2},
                        {"item": "flashbang:flashbang", "weight": 5, "minCount": 2, "maxCount": 3}
                      ]
                    },
                    {
                      "_comment": "[6B. 自制道具 - 稀有战术道具] 金箱独立 16.0% 概率刷出 1 件（复活卷轴/交换卷轴等权，各 8.0%，机动装备由开局发放）",
                      "chance": 0.16,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {"item": "pvpbattle:revival_scroll", "weight": 50, "minCount": 1, "maxCount": 1},
                        {"item": "pvpbattle:swap_scroll", "weight": 50, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "[6D. 自制道具 - 伙伴组合] 金箱 28% 概率刷出 1 组对应刷怪蛋及驯服道具（小丑/蜘蛛侠/钢铁侠/美国队长/浩克各 4.8%，灭霸 4.0%）",
                      "chance": 0.28,
                      "minRolls": 1,
                      "maxRolls": 1,
                      "unique": true,
                      "entries": [
                        {
                          "item": "joker:spawn_egg",
                          "weight": 24,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "joker:chocolate",
                            "minCount": 2,
                            "maxCount": 4
                          }
                        },
                        {
                          "item": "spiderman:spawn_egg",
                          "weight": 24,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "spiderman:latiao",
                            "minCount": 2,
                            "maxCount": 4
                          }
                        },
                        {
                          "item": "ironman:spawn_egg",
                          "weight": 24,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "ironman:energy",
                            "minCount": 2,
                            "maxCount": 4
                          }
                        },
                        {
                          "item": "captainamerica:spawn_egg",
                          "weight": 24,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "captainamerica:ration",
                            "minCount": 2,
                            "maxCount": 4
                          }
                        },
                        {
                          "item": "hulk:spawn_egg",
                          "weight": 24,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "hulk:buffet_fried_rice",
                            "minCount": 3,
                            "maxCount": 4
                          }
                        },
                        {
                          "item": "thanos:spawn_egg",
                          "weight": 20,
                          "minCount": 1,
                          "maxCount": 1,
                          "paired": {
                            "item": "thanos:raccoon_driftwood",
                            "minCount": 4,
                            "maxCount": 5
                          }
                        }
                      ]
                    },
                    {
                      "_comment": "金箱 100% 必出 2~3 种不重复顶级食物与团战盛宴（附魔金苹果/金苹果/农夫乐事盛宴）",
                      "chance": 1.0,
                      "minRolls": 2,
                      "maxRolls": 3,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:enchanted_golden_apple", "weight": 14, "minCount": 1, "maxCount": 1},
                        {"item": "minecraft:golden_apple", "weight": 22, "minCount": 2, "maxCount": 5},
                        {"item": "minecraft:golden_carrot", "weight": 18, "minCount": 10, "maxCount": 16},
                        {"item": "minecraft:chorus_fruit", "weight": 12, "minCount": 3, "maxCount": 6},
                        {"item": "farmersdelight:honey_glazed_ham", "weight": 16, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:roast_chicken", "weight": 16, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:shepherds_pie", "weight": 14, "minCount": 2, "maxCount": 4},
                        {"item": "farmersdelight:steak_and_potatoes", "weight": 14, "minCount": 3, "maxCount": 4},
                        {"item": "farmersdelight:apple_cider", "weight": 16, "minCount": 2, "maxCount": 3},
                        {"item": "farmersdelight:bone_broth", "weight": 12, "minCount": 2, "maxCount": 3}
                      ]
                    },
                    {
                      "_comment": "金箱 100% 必出 2 件不重复全四部位下界合金/高附魔护甲",
                      "chance": 1.0,
                      "minRolls": 2,
                      "maxRolls": 2,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:netherite_helmet", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_chestplate", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_leggings", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_boots", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:2s},{id:\\"minecraft:feather_falling\\",lvl:3s}]}"},
                        {"item": "minecraft:netherite_helmet", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:thorns\\",lvl:1s}]}"},
                        {"item": "minecraft:netherite_chestplate", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:unbreaking\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_leggings", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:unbreaking\\",lvl:2s}]}"},
                        {"item": "minecraft:netherite_boots", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:feather_falling\\",lvl:4s}]}"},
                        {"item": "minecraft:diamond_chestplate", "weight": 8, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:unbreaking\\",lvl:3s}]}"},
                        {"item": "minecraft:diamond_leggings", "weight": 8, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:unbreaking\\",lvl:3s}]}"},
                        {"item": "qinggong:eagle_chestplate", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:unbreaking\\",lvl:3s}]}"},
                        {"item": "qinggong:eagle_chestplate", "weight": 6, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:protection\\",lvl:3s},{id:\\"minecraft:thorns\\",lvl:1s}]}"},
                        {"item": "spiderman:transform_item", "weight": 10, "minCount": 1, "maxCount": 1},
                        {"item": "joker:joker_mask", "weight": 10, "minCount": 1, "maxCount": 1}
                      ]
                    },
                    {
                      "_comment": "金箱 100% 必出 2~3 瓶不重复顶配 PvP 药水与滞留药水",
                      "chance": 1.0,
                      "minRolls": 2,
                      "maxRolls": 3,
                      "unique": true,
                      "entries": [
                        {"item": "minecraft:splash_potion", "weight": 20, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_strength\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_swiftness\\"}"},
                        {"item": "minecraft:potion", "weight": 16, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_regeneration\\"}"},
                        {"item": "minecraft:potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_turtle_master\\"}"},
                        {"item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:long_invisibility\\"}"},
                        {"item": "minecraft:potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:long_fire_resistance\\"}"},
                        {"item": "minecraft:lingering_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_healing\\"}"},
                        {"item": "minecraft:lingering_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_regeneration\\"}"},
                        {"item": "minecraft:lingering_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_harming\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 14, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_harming\\"}"},
                        {"item": "minecraft:splash_potion", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Potion:\\"minecraft:strong_slowness\\"}"}
                      ]
                    }
                  ],
                  "entries": [
                    {"item": "witherstorm:wither_storm_morpher", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:netherite_sword", "weight": 12, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:sharpness\\",lvl:3s}]}"},
                    {"item": "minecraft:netherite_axe", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:sharpness\\",lvl:3s}]}"},
                    {"item": "minecraft:bow", "weight": 11, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:power\\",lvl:3s},{id:\\"minecraft:punch\\",lvl:1s}]}"},
                    {"item": "minecraft:crossbow", "weight": 11, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:quick_charge\\",lvl:3s},{id:\\"minecraft:multishot\\",lvl:1s}]}"},
                    {"item": "minecraft:trident", "weight": 8, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:loyalty\\",lvl:3s},{id:\\"minecraft:impaling\\",lvl:3s}]}"},
                    {"item": "minecraft:shield", "weight": 10, "minCount": 1, "maxCount": 1, "nbt": "{Enchantments:[{id:\\"minecraft:unbreaking\\",lvl:3s}]}"},
                    {"item": "minecraft:totem_of_undying", "weight": 15, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:tipped_arrow", "weight": 14, "minCount": 8, "maxCount": 16, "nbt": "{Potion:\\"minecraft:strong_harming\\"}"},
                    {"item": "minecraft:tipped_arrow", "weight": 12, "minCount": 8, "maxCount": 16, "nbt": "{Potion:\\"minecraft:strong_poison\\"}"},
                    {"item": "minecraft:tipped_arrow", "weight": 12, "minCount": 8, "maxCount": 16, "nbt": "{Potion:\\"minecraft:strong_slowness\\"}"},
                    {"item": "minecraft:spectral_arrow", "weight": 12, "minCount": 16, "maxCount": 32},
                    {"item": "minecraft:ender_pearl", "weight": 16, "minCount": 3, "maxCount": 6},
                    {"item": "minecraft:enchanted_golden_apple", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "minecraft:milk_bucket", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "kubejs:skill_point_crystal", "weight": 16, "minCount": 1, "maxCount": 2},
                    {"item": "pvpbattle:teleport_scroll", "weight": 9, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:binding_scroll", "weight": 9, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:demon_scroll", "weight": 8, "minCount": 1, "maxCount": 1},
                    {"item": "pvpbattle:swap_scroll", "weight": 7, "minCount": 1, "maxCount": 1},
                    {"item": "geminiitems:pill", "weight": 9, "minCount": 1, "maxCount": 2},
                    {"item": "infinitygauntlet:power_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:space_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:reality_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:soul_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:time_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:mind_stone", "weight": 3, "minCount": 1, "maxCount": 1},
                    {"item": "infinitygauntlet:infinity_gauntlet", "weight": 2, "minCount": 1, "maxCount": 1}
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
