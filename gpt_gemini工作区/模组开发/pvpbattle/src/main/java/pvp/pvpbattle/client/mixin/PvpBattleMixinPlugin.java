package pvp.pvpbattle.client.mixin;

import net.minecraftforge.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 软依赖守卫：仅当客户端安装了 ftbchunks 时才启用 FTB Chunks 大地图相关 Mixin，
 * 未安装 ftbchunks 时静默跳过，避免类加载失败。
 */
public final class PvpBattleMixinPlugin implements IMixinConfigPlugin {
    private boolean ftbChunksLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        try {
            ftbChunksLoaded = FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById("ftbchunks") != null;
        } catch (Throwable ignored) {
            ftbChunksLoaded = false;
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName != null && mixinClassName.startsWith("pvp.pvpbattle.client.mixin.FtbChunks")) {
            return ftbChunksLoaded;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
