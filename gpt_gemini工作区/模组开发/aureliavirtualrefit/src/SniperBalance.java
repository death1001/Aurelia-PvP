package net.aurelia.virtualrefit;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

public final class SniperBalance {
    private static ForgeConfigSpec.DoubleValue m700, svd, limit;
    static void define(ForgeConfigSpec.Builder b) {
        b.push("chestSnipers");
        m700=b.comment("Game damage scale; only for the named loot item.").defineInRange("m700",1.25,1.0,2.0);
        svd=b.comment("Game damage scale; only for the named loot item.").defineInRange("svd",1.20,1.0,2.0);
        limit=b.comment("Cap on the legacy M700/SVD bonus before the loot balance multiplier; not a final damage cap.").defineInRange("pvpFraction",0.90,0.01,0.99);
        b.pop();
    }
    public static boolean eligible(ResourceLocation id) {
        if(id==null||!id.m_135827_().equals("tacz"))return false;
        return switch(id.m_135815_()) {case "m700","ai_awp","svd" -> true; default -> false;};
    }
    // Display order only. The gun's native allow-list and authoritative installation checks still decide legality.
    public static int opticRank(ResourceLocation id){
        if(!id.m_135827_().equals("tacz"))return 100;
        return switch(id.m_135815_()){case "scope_standard_8x" -> 0;case "scope_mk4ert" -> 1;case "scope_mk5hd" -> 2;default -> 100;};
    }
    // Keep this distinct from eligible(), which controls sniper-only scope ordering.
    private static double lootScale(ResourceLocation id){
        if(id==null || !id.m_135827_().equals("tacz"))return 1;
        return switch(id.m_135815_()){
            case "m700","svd","ai_awp" -> 2.0;
            case "ak47","m4a1","hk416d","scar_l","sks_tactical","scar_h" -> 1.5;
            default -> 1.0;
        };
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onImpact(EntityHurtByGunEvent.Pre e) {
        if(e.getLogicalSide()!=LogicalSide.SERVER || !(e.getAttacker() instanceof ServerPlayer))return;
        double releaseScale=lootScale(e.getGunId());
        if(releaseScale==1.0)return;
        double scale=switch(e.getGunId().m_135815_()){case "m700" -> m700.get();case "svd" -> svd.get();default -> 1.0;};
        double base=e.getBaseAmount()*scale;
        if(!Double.isFinite(base)||base<=0)return;
        if(scale>1 && e.getHurtEntity() instanceof ServerPlayer p) {
            double factor=e.isHeadShot()?Math.max(0,e.getHeadshotMultiplier()):1;
            if(factor>0)base=Math.max(e.getBaseAmount(), Math.min(base,p.m_21233_()*limit.get()/factor)); // never reduce pre-existing damage
        }
        // Scale the exact previous release result once. TaCZ still owns headshots, armor and falloff.
        e.setBaseAmount((float)(base*releaseScale));
    }
}
