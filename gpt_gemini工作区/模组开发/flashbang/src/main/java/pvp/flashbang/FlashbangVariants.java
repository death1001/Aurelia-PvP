package pvp.flashbang;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.RandomSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads the active PNG + OGG pair indices declared in resources (assets/flashbang/variants.json).
 * Each variant index i maps to:
 *   - Texture: flashbang:textures/overlay/variant_<i>.png
 *   - SoundEvent: flashbang:variant_<i>
 */
public final class FlashbangVariants {
    private static final String MANIFEST_PATH = "/assets/flashbang/variants.json";
    private static volatile List<Integer> availableVariants = List.of(0, 1, 2);

    public static void reloadFromClasspath() {
        List<Integer> loaded = new ArrayList<>();
        try (InputStream is = FlashbangVariants.class.getResourceAsStream(MANIFEST_PATH)) {
            if (is != null) {
                JsonObject root = new Gson().fromJson(new InputStreamReader(is, StandardCharsets.UTF_8), JsonObject.class);
                if (root != null && root.has("variants") && root.get("variants").isJsonArray()) {
                    JsonArray arr = root.getAsJsonArray("variants");
                    for (JsonElement el : arr) {
                        int idx = el.getAsInt();
                        if (idx >= 0 && idx < FlashbangSounds.MAX_VARIANTS && !loaded.contains(idx)) {
                            loaded.add(idx);
                        }
                    }
                }
            }
        } catch (Exception e) {
            FlashbangMod.LOGGER.warn("Failed to read {}: {}", MANIFEST_PATH, e.getMessage());
        }
        if (loaded.isEmpty()) {
            loaded.add(0);
        }
        availableVariants = Collections.unmodifiableList(loaded);
        FlashbangMod.LOGGER.info("Loaded {} flashbang PNG+OGG variants: {}", availableVariants.size(), availableVariants);
    }

    public static List<Integer> getAvailableVariants() {
        return availableVariants;
    }

    public static int pickRandomVariant(RandomSource random) {
        List<Integer> pool = availableVariants;
        if (pool.isEmpty()) {
            return 0;
        }
        return pool.get(random.nextInt(pool.size()));
    }

    private FlashbangVariants() {}
}
