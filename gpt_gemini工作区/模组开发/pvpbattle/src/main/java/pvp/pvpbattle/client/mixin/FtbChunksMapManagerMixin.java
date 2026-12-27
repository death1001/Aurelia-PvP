package pvp.pvpbattle.client.mixin;

import dev.ftb.mods.ftbchunks.client.map.MapManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.FtbMapCacheSeeder;

import java.util.UUID;

/**
 * 在 FTB Chunks 初始化世界地图缓存之前，为首次进入奥瑞利亚世界的玩家自动写入预探索完整地图缓存，
 * 避免新玩家首次进入时需要手动跑图才能在 M 键地图上看到地形。
 */
@Mixin(value = MapManager.class, remap = false)
abstract class FtbChunksMapManagerMixin {
    @Inject(method = "startUp(Ljava/util/UUID;)V", at = @At("HEAD"), remap = false, require = 1)
    private static void pvpbattle$seedAureliaMapCache(UUID serverId, CallbackInfo ci) {
        FtbMapCacheSeeder.seedBeforeMapManagerStartup(serverId);
    }
}
