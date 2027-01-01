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
    private boolean ftbChunksLoaded, malgaLoaded;
    private boolean kingCompatible;
    private boolean supportsKing(){
        try{
            var f=FMLLoader.getLoadingModList().getModFileById("eclipseking");
            return f!=null&&f.getMods().stream().anyMatch(m->"eclipseking".equals(m.getModId())&&
                pvp.pvpbattle.KingCompatibility.supports(m.getVersion().toString()));
        }catch(RuntimeException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().warn("King optional mixins disabled: {}",ex.toString());return false;
        }
    }
    private boolean pinned(String mod,String... versions){
        try{
            var f=FMLLoader.getLoadingModList().getModFileById(mod);
            return f!=null&&f.getMods().stream().anyMatch(m->mod.equals(m.getModId())&&java.util.Arrays.asList(versions).contains(m.getVersion().toString()));
        }catch(RuntimeException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().warn("Readability mixin disabled for {}: {}",mod,ex.toString());return false;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
        try {
            kingCompatible = supportsKing();
            malgaLoaded = pinned("malga","0.8.0");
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
        if(mixinClassName!=null && mixinClassName.endsWith(".MalgaBlastMixin"))return malgaLoaded;
        if(mixinClassName!=null){
            if(mixinClassName.endsWith(".MatchWitherTransformMixin"))return pinned("witherstorm","1.0.0");
            if(mixinClassName.endsWith(".HolyBellSpiderMotionMixin"))return pinned("spiderman","1.3.0");
            if(mixinClassName.endsWith(".MatchMalgaResetMixin"))return pinned("malga","0.8.0");
            if(mixinClassName.endsWith(".MatchWhiteNightResetMixin"))return pinned("white_night","2.0.0");
            if(mixinClassName.endsWith(".MatchZulanResetMixin"))return pinned("zulan_titan","1.0.0");
            if(mixinClassName.endsWith(".HolyBellBroomMixin"))return pinned("magicbroom","1.0.0");
            if(mixinClassName.endsWith(".HolyBellClassCastMixin"))return pinned("classskills","1.0.1");
            if(mixinClassName.endsWith(".HolyBellClassRegistryMixin"))return pinned("classskills","1.0.1");
            if(mixinClassName.endsWith(".HolyBellSupportMixin"))return pinned("classskills","1.0.1");
            if(mixinClassName.endsWith(".HolyBellSaiyanManagerMixin"))return pinned("saiyan","1.0.0");
            if(mixinClassName.endsWith(".HolyBellSaiyanCastMixin"))return pinned("saiyan","1.0.0");
            if(mixinClassName.endsWith(".HolyBellThanosCastMixin"))return pinned("thanos","1.0.0");
            if(mixinClassName.endsWith(".HolyBellThanosMorphMixin"))return pinned("thanos","1.0.0");
            if(mixinClassName.endsWith(".HolyBellThanosReleaseMixin"))return pinned("thanos","1.0.0");
            if(mixinClassName.endsWith(".HolyBellHulkCastMixin"))return pinned("hulk","1.0.0");
            if(mixinClassName.endsWith(".HolyBellHulkMorphMixin"))return pinned("hulk","1.0.0");
            if(mixinClassName.endsWith(".HolyBellHulkReleaseMixin"))return pinned("hulk","1.0.0");
            if(mixinClassName.endsWith(".HolyBellIronManCastMixin"))return pinned("ironman","1.2.0");
            if(mixinClassName.endsWith(".HolyBellIronManMorphMixin"))return pinned("ironman","1.2.0");
            if(mixinClassName.endsWith(".HolyBellIronManActionsMixin"))return pinned("ironman","1.2.0");
            if(mixinClassName.endsWith(".HolyBellEpicInnateMixin"))return pinned("epicfight","20.14.17");
            if(mixinClassName.endsWith(".HolyBellCaptainShieldMixin"))return pinned("captainamerica","1.0.0");
            if(mixinClassName.endsWith(".HolyBellCaptainCastMixin"))return pinned("captainamerica","1.0.0");
            if(mixinClassName.endsWith(".HolyBellCaptainMorphMixin"))return pinned("captainamerica","1.0.0");
            if(mixinClassName.endsWith(".HolyBellJokerCastMixin"))return pinned("joker","1.1.1");
            if(mixinClassName.endsWith(".HolyBellJokerMorphMixin"))return pinned("joker","1.1.1");
            if(mixinClassName.endsWith(".HolyBellJokerActionsMixin"))return pinned("joker","1.1.1");
            if(mixinClassName.endsWith(".HolyBellJokerDomainMixin"))return pinned("joker","1.1.1");
            if(mixinClassName.endsWith(".HolyBellSpiderCastMixin"))return pinned("spiderman","1.2.1","1.3.0");
            if(mixinClassName.endsWith(".HolyBellSpiderMorphMixin"))return pinned("spiderman","1.2.1","1.3.0");
            if(mixinClassName.endsWith(".HolyBellSpiderActionsMixin"))return pinned("spiderman","1.2.1","1.3.0");
            if(mixinClassName.endsWith(".HolyBellSpiderDomainMixin"))return pinned("spiderman","1.2.1","1.3.0");
            if(mixinClassName.endsWith(".HolyBellTaotieMorphMixin"))return pinned("taotie","1.1.0");
            if(mixinClassName.endsWith(".HolyBellTaotieCastMixin"))return pinned("taotie","1.1.0");
            if(mixinClassName.endsWith(".HolyBellClawMixin"))return pinned("taotie","1.1.0");
            if(mixinClassName.endsWith(".HolyBellWitherMorphMixin"))return pinned("witherstorm","1.0.0");
            if(mixinClassName.endsWith(".HolyBellWitherCastMixin"))return pinned("witherstorm","1.0.0");
            if(mixinClassName.endsWith(".HolyBellKingHalberdMixin"))return kingCompatible;
            if(mixinClassName.endsWith(".HolyBellKingCastMixin"))return kingCompatible;
            if(mixinClassName.endsWith(".HolyBellKingCrownMixin"))return kingCompatible;
            if(mixinClassName.endsWith(".HolyBellKingTransformMixin"))return kingCompatible;
            if(mixinClassName.endsWith(".HolyBellLumenMixin"))return pinned("lumenstaff","1.3.1");
            if(mixinClassName.endsWith(".HolyBellGuandaoMixin"))return pinned("guandao","1.3.2");
            if(mixinClassName.endsWith(".HolyBellEaMixin"))return pinned("eastaff","2.1.0");
            if(mixinClassName.endsWith(".HolyBellSaberMixin"))return pinned("excalibur","1.3.0");
            if(mixinClassName.endsWith(".HolyBellGazeMixin"))return pinned("thegaze","1.2.0");
            if(mixinClassName.endsWith(".HolyBellGazeReleaseMixin"))return pinned("thegaze","1.2.0");
            if(mixinClassName.endsWith(".HolyBellCrescentMixin"))return pinned("crescentbow","3.0.0");
            if(mixinClassName.endsWith(".HolyBellStarboltMixin"))return pinned("starbolt","1.0.0");
            if(mixinClassName.endsWith(".HolyBellAlexMixin"))return pinned("alexweapon","1.0.0");
            if(mixinClassName.endsWith(".HolyBellLandaoMixin"))return pinned("swordmagic","1.4.0");
            if(mixinClassName.endsWith(".HolyBellArcaneMixin"))return pinned("arcanegrapple","1.2.0");
            if(mixinClassName.endsWith(".HolyBellInfinitySnapMixin"))return pinned("infinitygauntlet","1.0.0");
            if(mixinClassName.endsWith(".HolyBellInfinityStoneMixin"))return pinned("infinitygauntlet","1.0.0");
            if(mixinClassName.endsWith(".HolyBellBanquetMixin"))return pinned("banquet67","2.1.0");
            if(mixinClassName.endsWith(".HolyBellQinggongMixin"))return pinned("qinggong","1.1.0","1.1.1");
            if(mixinClassName.endsWith(".MatchThanosTransformMixin"))return pinned("thanos","1.0.0");
            if(mixinClassName.endsWith(".MatchHulkTransformMixin"))return pinned("hulk","1.0.0");
            if(mixinClassName.endsWith(".MatchIronManTransformMixin"))return pinned("ironman","1.2.0");
            if(mixinClassName.endsWith(".MatchCaptainAmericaTransformMixin"))return pinned("captainamerica","1.0.0");
            if(mixinClassName.endsWith(".MatchJokerTransformMixin"))return pinned("joker","1.1.1");
            if(mixinClassName.endsWith(".MatchSpiderTransformMixin"))return pinned("spiderman","1.2.1","1.3.0");
            if(mixinClassName.endsWith(".MatchTaotieTransformMixin"))return pinned("taotie","1.1.0");
            if(mixinClassName.endsWith(".MatchSaiyanTransformMixin"))return pinned("saiyan","1.0.0");
            if(mixinClassName.endsWith(".ReadabilityDodgeDefenseMixin"))return pinned("aureliadodge","1.1.0");
            if(mixinClassName.endsWith(".ReadabilityEpicDefenseMixin"))return pinned("epicfight","20.14.17");
            if(mixinClassName.endsWith(".ReadabilitySaberDefenseMixin"))return pinned("excalibur","1.3.0");
            if(mixinClassName.endsWith(".ReadabilityShieldWallDefenseMixin"))return pinned("captainamerica","1.0.0");
            if(mixinClassName.endsWith(".SaiyanBeamReadabilityMixin"))return pinned("saiyan","1.0.0");
            if(mixinClassName.endsWith(".ReadabilityAscendDefenseMixin"))return pinned("saiyan","1.0.0");
            if(mixinClassName.endsWith(".ReadabilityArcherDefenseMixin"))return pinned("classskills","1.0.1");
            if(mixinClassName.endsWith(".ReadabilityKingImmunityMixin"))return kingCompatible;
        }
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
