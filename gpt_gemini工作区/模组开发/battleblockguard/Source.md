# Battle Block Guard 1.0.0

## settings.gradle 

~~~gradle
pluginManagement {
 repositories { gradlePluginPortal(); maven { url = 'https://maven.minecraftforge.net/' } }
}
rootProject.name='battleblockguard'
~~~

## build.gradle 

~~~gradle
plugins { id 'net.minecraftforge.gradle' version '6.0.54' }
version = '1.0.0'
group = 'battleblockguard'
java.toolchain.languageVersion = JavaLanguageVersion.of(17)
minecraft { mappings channel: 'official', version: '1.20.1' }
dependencies { minecraft 'net.minecraftforge:forge:1.20.1-47.4.10' }
tasks.withType(JavaCompile).configureEach { options.encoding='UTF-8' }
// Explicit Mojmap + SRG selectors replace the annotation processor/refmap.
jar {
    manifest.attributes('MixinConfigs': 'battleblockguard.mixins.json')
    finalizedBy 'reobfJar'
}
~~~

## gradle.properties 

~~~properties
org.gradle.jvmargs=-Xmx3G -Dfile.encoding=UTF-8
~~~

## src/main/java/battleblockguard/BattleMode.java 

~~~java
package battleblockguard;

import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

public final class BattleMode {
    private BattleMode() {}
    private record Api(Class<?> patch, Method lookup, Method mode) {}
    private static class Cache {
        static final Api API = resolve();
        static Api resolve() {
            try {
                if (!ModList.get().isLoaded("epicfight")) return null;
                String root = "yesman.epicfight.world.capabilities.";
                Class<?> patch = Class.forName(root + "entitypatch.player.PlayerPatch");
                Class<?> caps = Class.forName(root + "EpicFightCapabilities");
                Method lookup = caps.getMethod("getEntityPatch", Entity.class, Class.class);
                Method mode;
                try {
                    mode = patch.getMethod("isBattleMode");
                } catch (NoSuchMethodException renamed) {
                    mode = patch.getMethod("isEpicFightMode");
                }
                return new Api(patch, lookup, mode);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }
    }
    public static boolean isBattleMode(Player player) {
        if (player == null) return false;
        Api api = Cache.API;
        if (api == null) return false;
        try {
            Object patch = api.lookup.invoke(null, player, api.patch);
            return patch != null && Boolean.TRUE.equals(api.mode.invoke(patch));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
~~~

## src/main/java/battleblockguard/Guard.java 

~~~java
package battleblockguard;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("battleblockguard")
public final class Guard {
    private static final ForgeConfigSpec.BooleanValue ENABLED;
    private static final ForgeConfigSpec SPEC;
    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        ENABLED = builder.define("disableBlockBreakingInBattleMode", true);
        SPEC = builder.build();
    }
    public Guard() {
        ModLoadingContext.get().registerConfig(FMLEnvironment.dist.isClient()
            ? ModConfig.Type.CLIENT : ModConfig.Type.COMMON, SPEC);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Guard::click);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Guard::breaking);
    }
    public static boolean blocks(Player player) {
        return (!SPEC.isLoaded() || ENABLED.get()) && BattleMode.isBattleMode(player);
    }
    private static void click(LeftClickBlock event) {
        if (blocks(event.getEntity())) event.setCanceled(true);
    }
    private static void breaking(BlockEvent.BreakEvent event) {
        if (blocks(event.getPlayer())) event.setCanceled(true);
    }
}
~~~

## src/main/java/battleblockguard/mixin/AttackPreferenceMixin.java 

~~~java
package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch", remap=false)
abstract class AttackPreferenceMixin {
    // After vanilla-mode, entity and lock-on checks, before work preference.
    @Inject(method="canPlayAttackAnimation()Z", cancellable=true, require=0,
        at=@At(value="FIELD", target="Lyesman/epicfight/config/ClientConfig;preferenceWork:Lyesman/epicfight/config/ClientConfig$PreferenceWork;"))
    private void allowBlockAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK
                && Guard.blocks(mc.player)) cir.setReturnValue(true);
    }
}
~~~

## src/main/java/battleblockguard/mixin/GameModeMixin.java 

~~~java
package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(MultiPlayerGameMode.class)
abstract class GameModeMixin {
    @Inject(method={"startDestroyBlock", "m_105269_", "continueDestroyBlock", "m_105283_"},
            at=@At("HEAD"), cancellable=true, remap=false, require=2)
    private void guardMining(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (Guard.blocks(Minecraft.getInstance().player)) {
            MultiPlayerGameMode mode = (MultiPlayerGameMode)(Object)this;
            if (mode.isDestroying()) mode.stopDestroyBlock();
            cir.setReturnValue(false);
        }
    }
}
~~~

## src/main/java/battleblockguard/mixin/LanDaoMixin.java 

~~~java
package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="swordmagic.LanDao", remap=false)
abstract class LanDaoMixin extends SwordItem {
    protected LanDaoMixin(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative() && !Guard.blocks(player)
            && super.canAttackBlock(state, level, pos, player);
    }
}
~~~

## src/main/java/battleblockguard/mixin/MinecraftMixin.java 

~~~java
package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Minecraft.class, priority=1100)
abstract class MinecraftMixin {
    @Unique
    private boolean battleblockguard$stop(boolean tick) {
        Minecraft mc = (Minecraft)(Object)this;
        boolean active = mc.gameMode != null && mc.gameMode.isDestroying();
        boolean block = !tick && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if ((!active && !block) || !Guard.blocks(mc.player)) return false;
        if (active) mc.gameMode.stopDestroyBlock();
        return block;
    }

    @Inject(method={"tick", "m_91398_"}, at=@At("HEAD"), remap=false)
    private void clearOldProgress(CallbackInfo ci) {
        battleblockguard$stop(true);
    }

    @Inject(method={"startAttack", "m_202354_"}, at=@At("HEAD"), cancellable=true, remap=false)
    private void guardClick(CallbackInfoReturnable<Boolean> cir) {
        if (battleblockguard$stop(false)) cir.setReturnValue(false);
    }

    @Inject(method={"continueAttack", "m_91386_"}, at=@At("HEAD"), cancellable=true, remap=false)
    private void guardHold(boolean leftClick, CallbackInfo ci) {
        if (leftClick && battleblockguard$stop(false)) ci.cancel();
    }
}
~~~

## src/main/resources/battleblockguard.mixins.json 

~~~json
{
  "required": true,
  "minVersion": "0.8.5",
  "package": "battleblockguard.mixin",
  "compatibilityLevel": "JAVA_17",
  "mixins": ["LanDaoMixin"],
  "client": ["GameModeMixin", "MinecraftMixin", "AttackPreferenceMixin"],
  "injectors": {"defaultRequire": 1}
}
~~~

## src/main/resources/META-INF/mods.toml 

~~~toml
modLoader="javafml"
loaderVersion="[47,48)"
license="MIT"
[[mods]]
modId="battleblockguard"
version="1.0.0"
displayName="Battle Block Guard"
displayTest="IGNORE_ALL_VERSION"
description="Keep Epic Fight attacks separate from block mining."
[[dependencies.battleblockguard]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1]"
ordering="NONE"
side="BOTH"
[[dependencies.battleblockguard]]
modId="forge"
mandatory=true
versionRange="[47.4.10,48)"
ordering="NONE"
side="BOTH"
~~~

## src/main/resources/pack.mcmeta 

~~~mcmeta
{"pack":{"pack_format":15,"description":"Battle Block Guard"}}
~~~
