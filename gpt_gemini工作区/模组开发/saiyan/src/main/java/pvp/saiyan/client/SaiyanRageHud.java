package pvp.saiyan.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.scores.Objective;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import pvp.saiyan.SaiyanMod;

/**
 * 画面最右侧竖直怒气槽 HUD（按屏幕宽高与 GUI Scale 自适应，避让计分板与药水图标）：
 *  - 深灰金属切角外框 + 1px 亮边 + 底部圆托 + 橙→红竖直渐变能量柱 + 柔和上升流光纹 + 每 25% 刻度线
 *  - 满槽红金脉动 + 槽顶旋转能量珠 + 平滑渐隐右缘红金光晕 + 一次性 2 秒淡出提示
 */
public final class SaiyanRageHud {
    private static final ResourceLocation TEX_ORB = SaiyanMod.rl("textures/gui/rage_orb.png");

    private SaiyanRageHud() {}

    public static final IGuiOverlay OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int sw, int sh) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        ClientSaiyanState.Entry e = ClientSaiyanState.local();
        if (e == null || !e.isTransformed()) return;

        long nowMs = System.currentTimeMillis();
        float targetRage = e.rageHalf / 2.0F;
        float lerpRate = targetRage >= e.displayedRage ? 0.22F : 0.08F;
        e.displayedRage = Mth.lerp(lerpRate, e.displayedRage, targetRage);
        if (Math.abs(e.displayedRage - targetRage) < 0.05F) e.displayedRage = targetRage;

        float ratio = Mth.clamp(e.displayedRage / 100.0F, 0.0F, 1.0F);
        boolean full = e.rageHalf >= 200;

        // 按屏幕比例自适应，小窗口最小 8px 宽
        int barW = Mth.clamp(Math.round(sw * 0.015F), 8, 16);
        int barH = Mth.clamp(Math.round(sh * 0.28F), 72, 160);

        // 0.3s 滑入
        float slideT = Mth.clamp((nowMs - e.transformEnteredMs) / 300.0F, 0.0F, 1.0F);
        float slideEase = 1.0F - (1.0F - slideT) * (1.0F - slideT);
        int slideOffX = Math.round((1.0F - slideEase) * (barW + 32));

        int rightMargin = 14;
        boolean hasScoreboard = false;
        if (mc.level != null) {
            Objective obj = mc.level.getScoreboard().getDisplayObjective(1);
            hasScoreboard = (obj != null);
        }
        int barX = sw - rightMargin - barW + slideOffX;
        int barY = (sh - barH) / 2;
        if (hasScoreboard) {
            barY = Math.min(sh - barH - 28, Math.max(barY, sh / 2 + 12));
            if (barY + barH > sh - 18) barX -= 110;
        }
        if (!player.getActiveEffects().isEmpty() && barY < 56) {
            barY = 56;
        }

        int shakeX = 0, shakeY = 0;
        if (nowMs < e.hitShakeUntilMs) {
            shakeX = (int) Math.round(Math.sin(nowMs * 0.09D) * 2.0D);
            shakeY = (int) Math.round(Math.cos(nowMs * 0.11D) * 1.5D);
        }
        int x = barX + shakeX;
        int y = barY + shakeY;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // 满槽时屏幕右边缘平滑渐隐红金微光（多条细竖带避免硬边方框感）
        if (full) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(nowMs * 0.008D);
            int strips = 10;
            int totalW = 24;
            for (int i = 0; i < strips; i++) {
                float t = (i + 1) / (float) strips;
                int a = (int) ((t * t) * (18 + 16 * pulse));
                int sx0 = sw - totalW + (i * totalW) / strips;
                int sx1 = sw - totalW + ((i + 1) * totalW) / strips;
                gg.fill(sx0, 0, sx1, sh, (a << 24) | 0xFF4A18);
            }
        }

        // 满槽脉动外发光框
        if (full) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(nowMs * 0.01D);
            int a1 = (int) (55 + 65 * pulse);
            int a2 = (int) (25 + 35 * pulse);
            gg.fill(x - 3, y - 3, x + barW + 3, y + barH + 3, (a2 << 24) | 0xFFAA20);
            gg.fill(x - 2, y - 2, x + barW + 2, y + barH + 2, (a1 << 24) | 0xFFD848);
        }

        // 深灰金属外壳与四角切角
        gg.fill(x, y + 1, x + barW, y + barH - 1, 0xE01C202A);
        gg.fill(x + 1, y, x + barW - 1, y + barH, 0xE01C202A);
        int rim = full ? 0xFFFFDF60 : (nowMs < e.gainFlashUntilMs ? 0xFFFFFFFF : 0xFFAAB6C8);
        gg.fill(x + 1, y, x + barW - 1, y + 1, rim);
        gg.fill(x + 1, y + barH - 1, x + barW - 1, y + barH, rim);
        gg.fill(x, y + 1, x + 1, y + barH - 1, rim);
        gg.fill(x + barW - 1, y + 1, x + barW, y + barH - 1, rim);

        // 内部深色半透明底槽 + 内阴影
        int inX = x + 2, inY = y + 2, inW = barW - 4, inH = barH - 4;
        gg.fill(inX, inY, inX + inW, inY + inH, 0xC8090C12);
        gg.fill(inX, inY, inX + 1, inY + inH, 0x55000000);

        // 由下向上升起的鲜明橙→红渐变能量柱（满槽转为红金炽光）
        int fillH = Math.round(inH * ratio);
        if (fillH > 0) {
            int fy = inY + inH - fillH;
            int topCol = full ? 0xFFFFE852 : 0xFFFF2E1E;
            int midCol = full ? 0xFFFF8C20 : 0xFFFF6818;
            int botCol = full ? 0xFFE6301A : 0xFFFFB224;
            int midY = fy + fillH / 2;
            gg.fillGradient(inX, fy, inX + inW, midY, topCol, midCol);
            gg.fillGradient(inX, midY, inX + inW, inY + inH, midCol, botCol);

            // 竖向中心高光脊线，增强能量柱立体感
            if (inW >= 4) {
                gg.fill(inX + 1, fy, inX + 2, inY + inH, full ? 0x60FFF8C8 : 0x45FFE2A8);
            }

            // 程序化向上流动的柔和能量波纹（绝不覆盖底色导致泛白）
            int spacing = 14;
            int scroll = (int) ((nowMs / 35L) % spacing);
            for (int ry = inY + inH - scroll; ry >= fy; ry -= spacing) {
                int h = Math.min(3, ry - fy + 1);
                if (h > 0 && ry < inY + inH) {
                    gg.fill(inX, ry - h + 1, inX + inW, ry + 1, full ? 0x50FFF8C0 : 0x38FFD898);
                }
            }
            // 能量液面亮线
            gg.fill(inX, fy, inX + inW, Math.min(inY + inH, fy + 1), full ? 0xFFFFFCE0 : 0xFFFFE4A0);
        }

        // 每 25% 清晰刻度线（深底+亮线确保满槽也清晰可读）
        for (int q = 1; q <= 3; q++) {
            int ty = inY + inH - Math.round(inH * (q * 0.25F));
            gg.fill(inX, ty - 1, inX + inW, ty, 0x70000000);
            gg.fill(inX, ty, inX + inW, ty + 1, 0xCCF0F6FF);
        }

        // 底部金属圆形底托
        gg.fill(x - 1, y + barH, x + barW + 1, y + barH + 3, 0xE6363D4C);
        gg.fill(x + 1, y + barH + 3, x + barW - 1, y + barH + 5, 0xE6222732);

        // 满槽时槽顶旋转能量珠
        if (full) {
            float angle = (nowMs % 3600L) * 0.1F;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            gg.pose().pushPose();
            gg.pose().translate(x + barW / 2.0F, y - 9.0F, 0.0F);
            gg.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angle));
            gg.blit(TEX_ORB, -7, -7, 0, 0, 14, 14, 14, 14);
            gg.pose().popPose();
        }

        // 底部百分比文字
        Font font = mc.font;
        String pctText = (e.rageHalf / 2) + "%";
        int pctCol = full ? 0xFFFFE666 : 0xFFFFB866;
        gg.drawCenteredString(font, pctText, x + barW / 2, y + barH + 7, pctCol);

        // 满槽一次性 2 秒淡出横幅
        if (nowMs < e.fullBannerUntilMs) {
            float remT = Mth.clamp((e.fullBannerUntilMs - nowMs) / 600.0F, 0.0F, 1.0F);
            int alpha = Math.max(16, (int) (255 * remT));
            String tip = "怒气已满 · 可进阶";
            int tw = font.width(tip);
            gg.drawString(font, tip, x - tw - 8, y - 4, (alpha << 24) | 0xFFE055, true);
        }
    };
}
