package pvp.damagepop;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 屏幕右上角精简伤害播报 HUD（仅播报自己打出的伤害）。
 * 自动避让原版右上角药水图标与 pvpbattle 右侧大逃杀战况侧边栏。
 */
public final class DamageFeedOverlay {
    private static final int COMBO_WINDOW_TICKS = 11; // ~0.55s
    private static final int ENTER_TICKS = 4;
    private static final int FADE_TICKS = 12;
    private static final int PULSE_TICKS = 6;
    private static final int ROW_HEIGHT = 16;
    private static final int ROW_GAP = 3;
    private static final int MAX_SOURCE_PX = 68;
    private static final int MAX_TARGET_PX = 58;

    private static final class FeedEntry {
        final int targetEntityId;
        final String sourceKey;
        final String sourceDisplay;
        final String targetDisplay;
        final DamageKind kind;
        final boolean critical;

        float totalAmount;
        int hitCount;
        int ageTicks;
        int sinceLastHitTicks;
        int pulseTicks;
        int enterTicks;
        final int maxTicks;

        FeedEntry(
            int targetEntityId,
            String sourceKey,
            String sourceDisplay,
            String targetDisplay,
            DamageKind kind,
            boolean critical,
            float amount,
            int maxTicks
        ) {
            this.targetEntityId = targetEntityId;
            this.sourceKey = sourceKey;
            this.sourceDisplay = sourceDisplay;
            this.targetDisplay = targetDisplay;
            this.kind = kind;
            this.critical = critical;
            this.totalAmount = amount;
            this.hitCount = 1;
            this.ageTicks = 0;
            this.sinceLastHitTicks = 0;
            this.pulseTicks = PULSE_TICKS;
            this.enterTicks = 0;
            this.maxTicks = Math.max(20, maxTicks);
        }

        void merge(float addAmount) {
            this.totalAmount += addAmount;
            this.hitCount++;
            this.ageTicks = 0;
            this.sinceLastHitTicks = 0;
            this.pulseTicks = PULSE_TICKS;
        }

        void tick() {
            ageTicks++;
            sinceLastHitTicks++;
            if (enterTicks < ENTER_TICKS) {
                enterTicks++;
            }
            if (pulseTicks > 0) {
                pulseTicks--;
            }
        }
    }

    private static final List<FeedEntry> ENTRIES = new ArrayList<>();
    private static ClientLevel trackedLevel;

    // 延迟反射缓存：零硬依赖探测 pvpbattle 右侧战况侧边栏位置
    private static boolean pvpBattleProbed = false;
    private static Field pvpStateField;
    private static Method pvpModeMethod;
    private static Object pvpScaleConfig;
    private static Object pvpOffsetXConfig;
    private static Method configGetMethod;

    private DamageFeedOverlay() {}

    public static void clear() {
        ENTRIES.clear();
    }

    private static void syncLevel(ClientLevel level) {
        if (trackedLevel != level) {
            ENTRIES.clear();
            trackedLevel = level;
        }
    }

    public static void onDamageDealt(DamagePopNetwork.S2CPopupPacket pkt) {
        if (!DamagePopConfig.feedEnabled() || !pkt.dealtByViewer()) {
            return;
        }
        DamageKind kind = pkt.kind();
        if (!kind.isDamage()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (trackedLevel == null || mc.player == null) {
            return;
        }

        String rawSource = pkt.sourceName();
        String sourceDisplay = (rawSource != null && !rawSource.isBlank())
            ? rawSource.trim()
            : Component.translatable(kind.fallbackSourceKey()).getString();
        String targetDisplay = (pkt.targetName() != null && !pkt.targetName().isBlank())
            ? pkt.targetName().trim()
            : Component.translatable("damagepop.target.unknown").getString();

        int maxTicks = Math.max(20, Math.round(DamagePopConfig.feedDurationSeconds() * 20.0f));
        boolean crit = pkt.critical();

        if (DamagePopConfig.feedMergeCombo()) {
            for (FeedEntry entry : ENTRIES) {
                if (entry.sinceLastHitTicks <= COMBO_WINDOW_TICKS
                    && entry.targetEntityId == pkt.targetEntityId()
                    && entry.kind == kind
                    && entry.critical == crit
                    && entry.sourceKey.equals(sourceDisplay)) {
                    entry.merge(pkt.amount());
                    // 将刚更新的连击项提到最上方，视觉反馈更直接
                    if (ENTRIES.get(0) != entry) {
                        ENTRIES.remove(entry);
                        ENTRIES.add(0, entry);
                    }
                    return;
                }
            }
        }

        FeedEntry fresh = new FeedEntry(
            pkt.targetEntityId(),
            sourceDisplay,
            sourceDisplay,
            targetDisplay,
            kind,
            crit,
            pkt.amount(),
            maxTicks
        );
        ENTRIES.add(0, fresh);
        int maxRows = Math.max(1, DamagePopConfig.feedMaxRows());
        while (ENTRIES.size() > maxRows) {
            ENTRIES.remove(ENTRIES.size() - 1);
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (trackedLevel == null || mc.isPaused() || ENTRIES.isEmpty()) {
            return;
        }
        Iterator<FeedEntry> it = ENTRIES.iterator();
        while (it.hasNext()) {
            FeedEntry entry = it.next();
            entry.tick();
            if (entry.ageTicks >= entry.maxTicks) {
                it.remove();
            }
        }
    }

    public static final IGuiOverlay OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        if (ENTRIES.isEmpty() || !DamagePopClient.isEnabled() || !DamagePopConfig.feedEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || mc.options.renderDebug) {
            return;
        }

        Font font = mc.font;
        float scale = Mth.clamp(DamagePopConfig.feedScale(), 0.6f, 1.6f);

        // 1. 探测右上角原版药水图标占用行数与宽度
        int beneficialCount = 0;
        int harmfulCount = 0;
        for (MobEffectInstance inst : player.getActiveEffects()) {
            if (!inst.showIcon()) {
                continue;
            }
            if (inst.getEffect().isBeneficial()) {
                beneficialCount++;
            } else {
                harmfulCount++;
            }
        }

        // 2. 探测 pvpbattle 右侧大逃杀侧边栏是否显示
        int sidebarLeft = detectPvpBattleSidebarLeft(screenWidth);
        boolean hasRightSidebar = sidebarLeft > screenWidth / 2 && sidebarLeft < screenWidth - 10;

        int anchorRightPx = hasRightSidebar
            ? (sidebarLeft - 8)
            : (screenWidth - 8);
        anchorRightPx = Mth.clamp(anchorRightPx + DamagePopConfig.feedOffsetX(), 110, screenWidth - 4);

        // 根据水平位置与药水图标占用情况决定顶部安全 Y，确保与 Buff 图标零重叠
        int topSafeY;
        if (!hasRightSidebar) {
            if (harmfulCount > 0) {
                topSafeY = 56;
            } else if (beneficialCount > 0) {
                topSafeY = 30;
            } else {
                topSafeY = 8;
            }
        } else {
            // 已避让到侧边栏左侧；仅当药水图标多到横向延伸至 anchorRightPx 时下移避让
            int benLeft = screenWidth - beneficialCount * 25;
            int harmLeft = screenWidth - harmfulCount * 25;
            if (harmfulCount > 0 && harmLeft - 6 < anchorRightPx) {
                topSafeY = 56;
            } else if (beneficialCount > 0 && benLeft - 6 < anchorRightPx) {
                topSafeY = 30;
            } else {
                topSafeY = 26; // 与大逃杀侧边栏顶部对齐，且避开顶部安全区方向条
            }
        }

        int baseY = Mth.clamp(topSafeY + DamagePopConfig.feedOffsetY(), 4, Math.max(4, screenHeight - 120));
        // 为右下角技能栏保留安全底部边界
        int maxBottomPx = screenHeight - 100;

        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(anchorRightPx, baseY, 0.0f);
        ps.scale(scale, scale, 1.0f);

        int maxRows = Math.max(1, DamagePopConfig.feedMaxRows());
        int cursorY = 0;

        for (int i = 0; i < ENTRIES.size() && i < maxRows; i++) {
            FeedEntry entry = ENTRIES.get(i);
            float bottomScreenY = baseY + (cursorY + ROW_HEIGHT) * scale;
            if (bottomScreenY > maxBottomPx) {
                break;
            }

            float age = entry.ageTicks + partialTick;
            float remain = entry.maxTicks - age;
            if (remain <= 0.0f) {
                continue;
            }

            float alpha = remain < FADE_TICKS
                ? Mth.clamp(remain / (float) FADE_TICKS, 0.0f, 1.0f)
                : 1.0f;
            alpha = alpha * alpha; // 柔和淡出曲线
            int alphaByte = Math.round(alpha * 255.0f);
            if (alphaByte < 10) {
                cursorY += ROW_HEIGHT + ROW_GAP;
                continue;
            }

            // 入场滑入动效（4 tick 从右平滑滑入）
            float enterT = Mth.clamp((entry.enterTicks + partialTick) / (float) ENTER_TICKS, 0.0f, 1.0f);
            float easeOut = 1.0f - (1.0f - enterT) * (1.0f - enterT) * (1.0f - enterT);
            int slideX = Math.round((1.0f - easeOut) * 18.0f);

            // 连击/命中瞬间轻闪烁
            float pulse = entry.pulseTicks > 0
                ? Mth.clamp((entry.pulseTicks - partialTick) / (float) PULSE_TICKS, 0.0f, 1.0f)
                : 0.0f;

            String srcText = "[" + truncate(font, entry.sourceDisplay, MAX_SOURCE_PX) + "]";
            String arrowText = " \u2192 ";
            String tgtText = truncate(font, entry.targetDisplay, MAX_TARGET_PX);
            String numCore = DamagePopRenderer.formatNumber(entry.totalAmount, DamagePopConfig.showDecimals());
            String dmgText = (entry.critical && DamagePopConfig.critPrefix())
                ? ("\u2726" + numCore)
                : numCore;
            Component dmgComp = Component.literal(dmgText).withStyle(net.minecraft.ChatFormatting.BOLD);
            String tagText = Component.translatable(entry.kind.feedTagKey(entry.critical)).getString();
            String comboText = entry.hitCount > 1 ? (" \u00D7" + entry.hitCount) : "";

            int wSrc = font.width(srcText);
            int wArrow = font.width(arrowText);
            int wTgt = font.width(tgtText);
            int wDmg = font.width(dmgComp);
            int wTag = font.width(tagText);
            int wCombo = comboText.isEmpty() ? 0 : font.width(comboText);

            final int padLeft = 6;   // 含左侧 2px 色条 + 4px 内距
            final int padRight = 5;
            final int gapMain = 6;   // 目标名与伤害数字之间的呼吸间距
            final int gapTag = 3;    // 数字与属性标签之间间距

            int cardW = padLeft + wSrc + wArrow + wTgt + gapMain + wDmg + gapTag + wTag + wCombo + padRight;
            int x0 = -cardW + slideX;
            int y0 = cursorY;

            int accentRgb = entry.kind.feedAccentRgb(entry.critical);
            int numRgb = entry.kind.displayRgb(entry.critical);

            // 背景底色（暴击带微弱暖金底调，命中有瞬间轻闪）
            int bgAlpha = Math.round(alpha * (entry.critical ? 204 : 188));
            int baseBgRgb = entry.critical ? 0x17120A : 0x0B101B;
            int bgColor = (bgAlpha << 24) | baseBgRgb;
            gg.fill(x0, y0, x0 + cardW, y0 + ROW_HEIGHT, bgColor);

            if (pulse > 0.01f) {
                int flashAlpha = Math.round(alpha * pulse * (entry.critical ? 64 : 38));
                if (flashAlpha >= 4) {
                    gg.fill(x0 + 2, y0, x0 + cardW, y0 + ROW_HEIGHT, (flashAlpha << 24) | (accentRgb & 0x00FFFFFF));
                }
            }

            // 外边框（暴击亮金描边，普通冷灰细边）
            int borderAlpha = Math.round(alpha * (entry.critical ? 168 : 96));
            int borderRgb = entry.critical ? 0xFFD43B : 0x334155;
            int borderCol = (borderAlpha << 24) | borderRgb;
            gg.fill(x0, y0, x0 + cardW, y0 + 1, borderCol);
            gg.fill(x0, y0 + ROW_HEIGHT - 1, x0 + cardW, y0 + ROW_HEIGHT, borderCol);
            gg.fill(x0 + cardW - 1, y0, x0 + cardW, y0 + ROW_HEIGHT, borderCol);

            // 左侧 2px 属性强调色条
            int barCol = (alphaByte << 24) | (accentRgb & 0x00FFFFFF);
            gg.fill(x0, y0, x0 + 2, y0 + ROW_HEIGHT, barCol);

            // 文字行绘制
            int textY = y0 + 4;
            int tx = x0 + padLeft;

            int srcCol = (alphaByte << 24) | 0xCBD5E1;
            int arrowCol = (alphaByte << 24) | 0x94A3B8;
            int tgtCol = (alphaByte << 24) | 0xF8FAFC;
            int dmgCol = (alphaByte << 24) | (numRgb & 0x00FFFFFF);
            int tagCol = (alphaByte << 24) | (entry.critical ? (accentRgb & 0x00FFFFFF) : blendLight(accentRgb));
            int comboCol = (alphaByte << 24) | 0xFBBF24;

            gg.drawString(font, srcText, tx, textY, srcCol, true);
            tx += wSrc;
            gg.drawString(font, arrowText, tx, textY, arrowCol, false);
            tx += wArrow;
            gg.drawString(font, tgtText, tx, textY, tgtCol, true);
            tx += wTgt + gapMain;
            gg.drawString(font, dmgComp, tx, textY, dmgCol, true);
            tx += wDmg + gapTag;
            gg.drawString(font, tagText, tx, textY, tagCol, true);
            if (wCombo > 0) {
                tx += wTag;
                gg.drawString(font, comboText, tx, textY, comboCol, true);
            }

            cursorY += ROW_HEIGHT + ROW_GAP;
        }

        ps.popPose();
    };

    private static int blendLight(int rgb) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + 32);
        int g = Math.min(255, ((rgb >> 8) & 0xFF) + 32);
        int b = Math.min(255, (rgb & 0xFF) + 32);
        return (r << 16) | (g << 8) | b;
    }

    private static String truncate(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ell = "\u2026";
        int ellW = font.width(ell);
        if (maxWidth <= ellW) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellW) + ell;
    }

    private static int detectPvpBattleSidebarLeft(int screenWidth) {
        if (!pvpBattleProbed) {
            pvpBattleProbed = true;
            try {
                Class<?> clientCls = Class.forName("pvp.pvpbattle.PvpBattleClient");
                pvpStateField = clientCls.getDeclaredField("state");
                pvpStateField.setAccessible(true);

                Class<?> cfgCls = Class.forName("pvp.pvpbattle.PvpBattleConfig");
                pvpScaleConfig = cfgCls.getField("SIDEBAR_SCALE").get(null);
                pvpOffsetXConfig = cfgCls.getField("SIDEBAR_OFFSET_X").get(null);
                configGetMethod = pvpScaleConfig.getClass().getMethod("get");
            } catch (Throwable ignored) {
                pvpStateField = null;
            }
        }
        if (pvpStateField == null) {
            return -1;
        }
        try {
            Object st = pvpStateField.get(null);
            if (st == null) {
                return -1;
            }
            if (pvpModeMethod == null) {
                pvpModeMethod = st.getClass().getMethod("mode");
            }
            int mode = ((Number) pvpModeMethod.invoke(st)).intValue();
            if (mode == 0) { // BattleManager.MODE_IDLE
                return -1;
            }
            double scale = 0.85D;
            int offsetX = 0;
            if (configGetMethod != null && pvpScaleConfig != null && pvpOffsetXConfig != null) {
                scale = Math.max(0.60D, Math.min(1.20D, ((Number) configGetMethod.invoke(pvpScaleConfig)).doubleValue()));
                offsetX = ((Number) configGetMethod.invoke(pvpOffsetXConfig)).intValue();
            }
            int visW = Math.round((float) (102.0D * scale));
            return screenWidth - visW - 6 + offsetX;
        } catch (Throwable ignored) {
            return -1;
        }
    }
}
