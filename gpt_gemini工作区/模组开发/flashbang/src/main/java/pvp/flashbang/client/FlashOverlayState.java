package pvp.flashbang.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import pvp.flashbang.FlashbangMath;
import pvp.flashbang.FlashbangMod;
import pvp.flashbang.FlashbangSounds;
import pvp.flashbang.FlashbangVariants;

import java.util.List;

public final class FlashOverlayState {
    private static int variantIndex = 0;
    private static int totalTicks = 0;
    private static int holdTicks = 0;
    private static int elapsedTicks = 0;
    private static float maxAlpha = 0.0F;
    private static boolean active = false;
    private static SoundInstance currentSound = null;

    private static final ResourceLocation[] TEXTURE_CACHE = new ResourceLocation[FlashbangSounds.MAX_VARIANTS];

    static {
        for (int i = 0; i < TEXTURE_CACHE.length; i++) {
            TEXTURE_CACHE[i] = new ResourceLocation(
                    FlashbangMod.MODID,
                    "textures/overlay/variant_" + i + ".png"
            );
        }
    }

    private FlashOverlayState() {}

    private static int resolveLocalVariant(int requested) {
        List<Integer> localPool = FlashbangVariants.getAvailableVariants();
        if (localPool != null && !localPool.isEmpty()) {
            if (localPool.contains(requested)) {
                return requested;
            }
            return localPool.get(Math.floorMod(requested, localPool.size()));
        }
        return Math.max(0, Math.min(FlashbangSounds.MAX_VARIANTS - 1, requested));
    }

    public static void trigger(int variant, int durationTicks, int holdDurationTicks, float peakAlpha, float soundVolume) {
        int[] merged = FlashbangMath.mergeFlash(
                active, elapsedTicks, totalTicks, holdTicks, maxAlpha,
                durationTicks, holdDurationTicks, peakAlpha
        );
        if (merged == null) {
            // Incoming flash is strictly weaker and shorter than the ongoing strong flash.
            return;
        }

        variantIndex = resolveLocalVariant(variant);
        totalTicks = merged[0];
        holdTicks = merged[1];
        elapsedTicks = 0;
        maxAlpha = merged[2] / 10000.0F;
        active = true;
        FlashbangMod.LOGGER.info("Flashbang overlay triggered: variant={}, texture={}, totalTicks={}, maxAlpha={}",
                variantIndex, TEXTURE_CACHE[variantIndex], totalTicks, maxAlpha);

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            if (currentSound != null) {
                mc.getSoundManager().stop(currentSound);
                currentSound = null;
            }
            SoundEvent soundEvent = FlashbangSounds.getVariantSound(variantIndex);
            SimpleSoundInstance instance = SimpleSoundInstance.forUI(soundEvent, 1.0F, Math.max(0.05F, soundVolume));
            currentSound = instance;
            mc.getSoundManager().play(instance);
        }
    }

    public static void tick() {
        if (!active) {
            return;
        }
        elapsedTicks++;
        if (elapsedTicks >= totalTicks) {
            reset();
        }
    }

    public static void reset() {
        active = false;
        elapsedTicks = 0;
        totalTicks = 0;
        holdTicks = 0;
        maxAlpha = 0.0F;
        Minecraft mc = Minecraft.getInstance();
        if (currentSound != null && mc.getSoundManager() != null) {
            mc.getSoundManager().stop(currentSound);
        }
        currentSound = null;
    }

    public static boolean isActive() {
        return active;
    }

    public static ResourceLocation getCurrentTexture() {
        return TEXTURE_CACHE[variantIndex];
    }

    public static float getCurrentAlpha(float partialTick) {
        if (!active) {
            return 0.0F;
        }
        return FlashbangMath.computeOverlayAlpha(elapsedTicks + partialTick, totalTicks, holdTicks, maxAlpha);
    }
}
