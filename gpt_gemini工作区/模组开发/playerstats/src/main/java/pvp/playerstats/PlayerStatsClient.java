package pvp.playerstats;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mod.EventBusSubscriber(modid = PlayerStatsMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerStatsClient {
    private static final int PANEL_WIDTH = 164;
    private static final int PANEL_HEIGHT = 166;
    private static final int HEADER_HEIGHT = 20;
    private static final int ROW_HEIGHT = 13;
    private static final int SECTION_HEIGHT = 14;

    private static boolean initializedOpenState = false;
    private static boolean panelOpen = false;
    private static int scrollOffset = 0;
    private static int maxScroll = 0;

    // 服务端同步的职业与技能树 Tag 增伤缓存
    private static String syncedClassId = "";
    private static int syncedTagWeaponPct = 0;
    private static int syncedTagStaffPct = 0;
    private static int syncedTagBowPct = 0;
    private static int syncedBerserkPct = 0;
    private static double syncedMaxReductionCap = 0.80D;

    // 记录面板当前绘制区域，供滚轮与悬停判断
    private static int lastPanelX = 0;
    private static int lastPanelY = 0;
    private static Button toggleButton = null;

    private record StatRow(boolean isSection, String label, String value, int valueColor, List<Component> tooltip) {}

    private PlayerStatsClient() {}

    public static void handleSync(PlayerStatsMod.S2CSyncStatsPacket pkt) {
        syncedClassId = pkt.classId() == null ? "" : pkt.classId();
        syncedTagWeaponPct = pkt.tagWeaponPct();
        syncedTagStaffPct = pkt.tagStaffPct();
        syncedTagBowPct = pkt.tagBowPct();
        syncedBerserkPct = pkt.berserkPct();
        syncedMaxReductionCap = pkt.maxWeaponReductionCap();
    }

    private static boolean isSupportedInventory(Screen screen) {
        return screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen;
    }

    private static String classDisplayName(String cls) {
        return switch (cls) {
            case "warrior" -> "战士";
            case "mage" -> "法师";
            case "archer" -> "弓箭手";
            case "support" -> "辅助";
            default -> "无职业";
        };
    }

    private static int classAccentColor(String cls) {
        return switch (cls) {
            case "warrior" -> 0xFFE59A2B;
            case "mage" -> 0xFFB86BFF;
            case "archer" -> 0xFF4BE08A;
            case "support" -> 0xFFFFE98A;
            default -> 0xFF9CA3AF;
        };
    }

    private static String fmtPct(double frac) {
        return String.format("%.1f%%", frac * 100.0D);
    }

    private static String fmtSignedPct(double frac) {
        double p = frac * 100.0D;
        return (p >= 0.0D ? "+" : "") + String.format("%.1f%%", p);
    }

    private static int bonusColor(double val, int neutralColor) {
        if (val > 0.0001D) return 0xFF55FF88;
        if (val < -0.0001D) return 0xFFFF6666;
        return neutralColor;
    }

    private static List<Component> tip(String... lines) {
        List<Component> list = new ArrayList<>(lines.length);
        for (String l : lines) list.add(Component.literal(l));
        return list;
    }

    // Optional, client-side view of the last server-owned KingSync snapshot. This mod
    // must continue working unchanged in installs without Eclipse King or with an old JAR.
    private static final class CrownReadout {
        private static final double[] NONE = {};
        private static java.lang.reflect.Method query = lookup();
        private static java.lang.reflect.Method lookup() {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("eclipseking")) return null;
            try {
                return Class.forName("pvp.eclipseking.KingSync", false, PlayerStatsClient.class.getClassLoader())
                    .getMethod("clientAttributeBonuses", java.util.UUID.class);
            } catch (ReflectiveOperationException | LinkageError ex) { return null; }
        }
        static double[] read(LocalPlayer p) {
            if (query == null) return NONE;
            try {
                Object x = query.invoke(null, p.getUUID());
                if (x instanceof double[] v && v.length == 4) {
                    for (double value : v) if (!Double.isFinite(value)) return NONE;
                    return v;
                }
            } catch (ReflectiveOperationException | LinkageError ex) { query=null; }
            return NONE;
        }
    }

    private static List<StatRow> buildRows(LocalPlayer p, double[] crown) {
        List<StatRow> rows = new ArrayList<>();
        boolean crowned = crown.length == 4;

        double hp = p.getHealth();
        double maxHp = p.getMaxHealth();
        double armor = p.getAttributeValue(Attributes.ARMOR);
        double toughness = p.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        double moveSpeed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double movePct = moveSpeed / 0.10D; // 原版玩家默认移速基准 0.10 = 100%
        double sprintBonus = PlayerStatsAPI.getSprintingSpeedBonus(p);
        double kbRes = p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double resistance = PlayerStatsAPI.getResistance(p);

        double critChance = PlayerStatsAPI.getCritChance(p);
        double critDmg = PlayerStatsAPI.getCritDamage(p);
        double lifeSteal = PlayerStatsAPI.getLifeSteal(p);

        double physBonus = PlayerStatsAPI.getPhysicalDamageBonus(p);
        double meleeBonus = PlayerStatsAPI.getMeleeDamageBonus(p);
        double rangedBonus = PlayerStatsAPI.getRangedDamageBonus(p);
        double magicBonus = PlayerStatsAPI.getMagicDamageBonus(p);

        double attrWeapon = PlayerStatsAPI.getAttributeWeaponDamageBonus(p, "weapons");
        double attrStaff = PlayerStatsAPI.getAttributeWeaponDamageBonus(p, "staves");
        double attrBow = PlayerStatsAPI.getAttributeWeaponDamageBonus(p, "bows");
        double totalWeapon = syncedTagWeaponPct / 100.0D + attrWeapon + syncedBerserkPct / 100.0D;
        double totalStaff = syncedTagStaffPct / 100.0D + attrStaff + syncedBerserkPct / 100.0D;
        double totalBow = syncedTagBowPct / 100.0D + attrBow + syncedBerserkPct / 100.0D;

        double redWeaponRaw = PlayerStatsAPI.getRawWeaponDamageReduction(p, "weapons");
        double redStaffRaw = PlayerStatsAPI.getRawWeaponDamageReduction(p, "staves");
        double redBowRaw = PlayerStatsAPI.getRawWeaponDamageReduction(p, "bows");
        double redWeapon = Math.min(syncedMaxReductionCap, redWeaponRaw);
        double redStaff = Math.min(syncedMaxReductionCap, redStaffRaw);
        double redBow = Math.min(syncedMaxReductionCap, redBowRaw);
        String capStr = String.format("%.0f%%", syncedMaxReductionCap * 100.0D);

        // === 基础与生存 ===
        rows.add(new StatRow(true, "▸ 基础与生存", "", 0xFFE2E8F0, List.of()));
        rows.add(new StatRow(false, "血量", String.format("%.1f / %.1f", hp, maxHp), 0xFFFF6B6B,
            tip("§c血量 (当前 / 最大生命值)", "§7属性: minecraft:generic.max_health", "§7已由 AttributeFix 解除原版上限")));
        if (crowned) {
            // These are not attributes. Never add them to the player or combine dissimilar
            // damage stages into an alleged effective total. HP, armor and speed stay live.
            rows.add(new StatRow(true, "▸ 君王固有 · 已生效", "", 0xFFFFD57E, List.of()));
            rows.add(new StatRow(false, "王权物理增伤", fmtSignedPct(crown[0]), 0xFFFFD57E,
                tip("§6变身固有：命中合法目标的指定物理伤害", "§7物理伤害结算时相乘。法术不享受；不改变武器面板。")));
            rows.add(new StatRow(false, "王权基础减伤", fmtPct(crown[1]), 0xFFFFD57E,
                tip("§6正常受击时的基础减伤，不含护甲", "§7核心暴露、命中位置和阶段可以改变实际承伤；", "§7不含虚空及强制死亡。")));
            rows.add(new StatRow(false, "王权吸血", fmtPct(crown[2]), 0xFFFFD57E,
                tip("§6按敌人实际损失的生命回复", "§7被免疫、护盾吸收或超出剩余生命的部分不计入。")));
            rows.add(new StatRow(false, "王权基础移速", fmtSignedPct(crown[3]), 0xFFFFD57E,
                tip("§6基础移速加成已计入下方移动速度", "§7阶段、格挡与技能可能继续改变当前速度。")));
            rows.add(new StatRow(true, "▸ 通用属性", "", 0xFFE2E8F0, List.of()));
        }
        rows.add(new StatRow(false, "护甲", toughness > 0.01D ? String.format("%.1f (韧%.0f)", armor, toughness) : String.format("%.1f", armor), 0xFF93C5FD,
            tip("§9护甲与盔甲韧性", String.format("§7护甲值: §f%.1f  §7盔甲韧性: §f%.1f", armor, toughness))));
        rows.add(new StatRow(false, crowned ? "属性减伤" : "全伤害减免", fmtPct(resistance), bonusColor(resistance, 0xFFE5E7EB),
            tip("§b全伤害减免", "§7属性: puffish_attributes:resistance", "§7按比例减少受到的所有伤害")));
        rows.add(new StatRow(false, "移动速度", fmtPct(movePct), bonusColor(movePct - 1.0D, 0xFFE5E7EB),
            tip("§a移动速度（相对原版基准 100%）",
                String.format("§7实际属性值: §f%.3f §7(原版默认 0.100)", moveSpeed),
                String.format("§7额外疾跑加成: §a%s", fmtSignedPct(sprintBonus)))));
        rows.add(new StatRow(false, "击退抗性", fmtPct(kbRes), bonusColor(kbRes, 0xFFE5E7EB),
            tip("§e击退抗性", "§7属性: minecraft:generic.knockback_resistance", "§7100% 时完全免疫普通击退")));

        // === 暴击与续航 ===
        rows.add(new StatRow(true, "▸ 暴击与续航", "", 0xFFE2E8F0, List.of()));
        rows.add(new StatRow(false, "暴击率", fmtPct(critChance), critChance > 0.0501D ? 0xFFFFD166 : 0xFFE5E7EB,
            tip("§6RPG 暴击率（默认 5.0%）", "§7属性: playerstats:crit_chance", "§7普攻、史诗格斗、武器技能、法杖与弓箭均可触发")));
        rows.add(new StatRow(false, "暴击伤害", fmtPct(critDmg), critDmg > 1.5001D ? 0xFFFF9F43 : 0xFFE5E7EB,
            tip("§6暴击伤害倍率（默认 150.0%）", "§7属性: playerstats:crit_damage", "§7触发暴击时最终伤害乘以此倍率")));
        rows.add(new StatRow(false, crowned ? "属性吸血率" : "吸血率", fmtPct(lifeSteal), bonusColor(lifeSteal, 0xFFE5E7EB),
            tip("§c生命偷取", "§7属性: puffish_attributes:life_steal", "§7攻击造成伤害时按比例回复自身生命")));

        // === 伤害加成 ===
        rows.add(new StatRow(true, "▸ 伤害加成", "", 0xFFE2E8F0, List.of()));
        rows.add(new StatRow(false, crowned ? "属性物理增伤" : "物理伤害加成", fmtSignedPct(physBonus), bonusColor(physBonus, 0xFFE5E7EB),
            tip("§f物理伤害加成", "§7属性: playerstats:physical_damage_bonus",
                "§7对所有非魔法伤害生效（普攻/连招/物理技能/弓箭）",
                String.format("§8附: Puffish 近战 %s / 远程 %s", fmtSignedPct(meleeBonus), fmtSignedPct(rangedBonus)))));
        rows.add(new StatRow(false, "魔法伤害加成", fmtSignedPct(magicBonus), bonusColor(magicBonus, 0xFFE5E7EB),
            tip("§d魔法伤害加成", "§7属性: puffish_attributes:magic_damage", "§7对魔法类伤害及凝视延时法术生效")));
        rows.add(new StatRow(false, "武器伤害加成", fmtSignedPct(totalWeapon), bonusColor(totalWeapon, 0xFFE5E7EB),
            tip("§6【分类：武器】全伤害加成",
                String.format("§7技能树词条: §a+%d%%  §7属性加成: §a%s", syncedTagWeaponPct, fmtSignedPct(attrWeapon)),
                syncedBerserkPct > 0 ? String.format("§6临时狂暴增益: +%d%%", syncedBerserkPct) : "§7属性 ID: playerstats:weapon_damage_bonus")));
        rows.add(new StatRow(false, "法杖伤害加成", fmtSignedPct(totalStaff), bonusColor(totalStaff, 0xFFE5E7EB),
            tip("§d【分类：法杖】全伤害加成",
                String.format("§7技能树词条: §a+%d%%  §7属性加成: §a%s", syncedTagStaffPct, fmtSignedPct(attrStaff)),
                syncedBerserkPct > 0 ? String.format("§6临时狂暴增益: +%d%%", syncedBerserkPct) : "§7属性 ID: playerstats:staff_damage_bonus")));
        rows.add(new StatRow(false, "弓箭伤害加成", fmtSignedPct(totalBow), bonusColor(totalBow, 0xFFE5E7EB),
            tip("§a【分类：弓箭】全伤害加成",
                String.format("§7技能树词条: §a+%d%%  §7属性加成: §a%s", syncedTagBowPct, fmtSignedPct(attrBow)),
                syncedBerserkPct > 0 ? String.format("§6临时狂暴增益: +%d%%", syncedBerserkPct) : "§7属性 ID: playerstats:bow_damage_bonus")));

        // === 武器伤害减免 ===
        rows.add(new StatRow(true, "▸ 武器伤害减免", "", 0xFFE2E8F0, List.of()));
        rows.add(new StatRow(false, "武器伤害减免", fmtPct(redWeapon), bonusColor(redWeapon, 0xFFE5E7EB),
            tip("§6受到【分类：武器】伤害减免", "§7属性: playerstats:weapon_damage_reduction",
                String.format("§7当前有效: §a%s §7(原始 %s / 上限 %s)", fmtPct(redWeapon), fmtPct(redWeaponRaw), capStr))));
        rows.add(new StatRow(false, "法杖伤害减免", fmtPct(redStaff), bonusColor(redStaff, 0xFFE5E7EB),
            tip("§d受到【分类：法杖】伤害减免", "§7属性: playerstats:staff_damage_reduction",
                String.format("§7当前有效: §a%s §7(原始 %s / 上限 %s)", fmtPct(redStaff), fmtPct(redStaffRaw), capStr))));
        rows.add(new StatRow(false, "弓箭伤害减免", fmtPct(redBow), bonusColor(redBow, 0xFFE5E7EB),
            tip("§a受到【分类：弓箭】伤害减免", "§7属性: playerstats:bow_damage_reduction",
                String.format("§7当前有效: §a%s §7(原始 %s / 上限 %s)", fmtPct(redBow), fmtPct(redBowRaw), capStr))));

        return rows;
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!isSupportedInventory(screen)) {
            toggleButton = null;
            return;
        }

        if (!initializedOpenState) {
            panelOpen = PlayerStatsConfig.PANEL_OPEN_BY_DEFAULT.get();
            initializedOpenState = true;
        }

        // 打开物品栏时向服务端请求一次最新同步
        if (Minecraft.getInstance().player != null) {
            PlayerStatsMod.NET.sendToServer(new PlayerStatsMod.C2SRequestSyncPacket());
        }

        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        int btnW = 46;
        int btnH = 16;
        int btnX = (screen instanceof CreativeModeInventoryScreen)
            ? container.getGuiLeft() - btnW - 6
            : container.getGuiLeft() + 2;
        int btnY = (screen instanceof CreativeModeInventoryScreen)
            ? container.getGuiTop() - btnH - 2
            : container.getGuiTop() - btnH - 2;

        toggleButton = Button.builder(Component.literal(panelOpen ? "属性▼" : "属性▶"), btn -> {
            panelOpen = !panelOpen;
            btn.setMessage(Component.literal(panelOpen ? "属性▼" : "属性▶"));
            if (panelOpen) {
                scrollOffset = 0;
                // 若配方书处于展开态，自动收起配方书防止重叠
                if (screen instanceof InventoryScreen inv && inv.getRecipeBookComponent().isVisible()) {
                    inv.getRecipeBookComponent().toggleVisibility();
                }
                if (Minecraft.getInstance().player != null) {
                    PlayerStatsMod.NET.sendToServer(new PlayerStatsMod.C2SRequestSyncPacket());
                }
            }
        }).bounds(btnX, btnY, btnW, btnH).build();

        event.addListener(toggleButton);
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!isSupportedInventory(screen)) return;

        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;

        // 实时同步按钮位置（防止配方书切换引起 guiLeft 变动）
        if (toggleButton != null) {
            if (screen instanceof InventoryScreen inv) {
                if (inv.getRecipeBookComponent().isVisible() && panelOpen) {
                    panelOpen = false;
                    toggleButton.setMessage(Component.literal("属性▶"));
                }
                toggleButton.setX(container.getGuiLeft() + 2);
                toggleButton.setY(container.getGuiTop() - 18);
            } else {
                toggleButton.setX(container.getGuiLeft() - toggleButton.getWidth() - 6);
                toggleButton.setY(container.getGuiTop() - 18);
            }
        }

        if (!panelOpen) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        GuiGraphics gg = event.getGuiGraphics();
        Font font = mc.font;
        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();

        int panelX = Math.max(4, container.getGuiLeft() - PANEL_WIDTH - 6 + PlayerStatsConfig.PANEL_OFFSET_X.get());
        int panelY = Math.max(4, container.getGuiTop() + PlayerStatsConfig.PANEL_OFFSET_Y.get());
        lastPanelX = panelX;
        lastPanelY = panelY;

        double[] crown = CrownReadout.read(player);
        int accent = crown.length == 4 ? 0xFFFFD57E : classAccentColor(syncedClassId);
        List<StatRow> rows = buildRows(player, crown);

        // 计算内容总高度
        int contentHeight = 4;
        for (StatRow r : rows) {
            contentHeight += r.isSection() ? SECTION_HEIGHT : ROW_HEIGHT;
        }
        int viewTop = panelY + HEADER_HEIGHT + 2;
        int viewHeight = PANEL_HEIGHT - HEADER_HEIGHT - 6;
        maxScroll = Math.max(0, contentHeight - viewHeight);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        if (scrollOffset < 0) scrollOffset = 0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // 面板底板与边框
        gg.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xE610131C);
        gg.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + 2, accent); // 顶部职业主题色条
        gg.fill(panelX, panelY + PANEL_HEIGHT - 1, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xCC4B5563);
        gg.fill(panelX, panelY, panelX + 1, panelY + PANEL_HEIGHT, 0xCC4B5563);
        gg.fill(panelX + PANEL_WIDTH - 1, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xCC4B5563);

        // 标题栏 + 当前职业徽标
        gg.fill(panelX + 1, panelY + 2, panelX + PANEL_WIDTH - 1, panelY + HEADER_HEIGHT, 0xCC1B2030);
        gg.drawString(font, "角色属性", panelX + 6, panelY + 7, 0xFFFFFFFF, true);
        String clsText = crown.length == 4 ? "[蚀日君王]" : "[" + classDisplayName(syncedClassId) + "]";
        int clsW = font.width(clsText);
        gg.drawString(font, clsText, panelX + PANEL_WIDTH - clsW - 6, panelY + 7, accent, true);

        // 裁剪绘制可滚动列表
        gg.enableScissor(panelX + 2, viewTop, panelX + PANEL_WIDTH - 6, viewTop + viewHeight);
        int curY = viewTop + 2 - scrollOffset;
        List<Component> hoveredTip = null;

        for (StatRow row : rows) {
            int h = row.isSection() ? SECTION_HEIGHT : ROW_HEIGHT;
            if (curY + h >= viewTop && curY <= viewTop + viewHeight) {
                if (row.isSection()) {
                    gg.fill(panelX + 4, curY + 1, panelX + PANEL_WIDTH - 8, curY + h - 2, 0x66273044);
                    gg.drawString(font, row.label(), panelX + 6, curY + 3, row.valueColor(), false);
                } else {
                    boolean hovered = mouseX >= panelX + 3 && mouseX <= panelX + PANEL_WIDTH - 8
                        && mouseY >= Math.max(viewTop, curY) && mouseY < Math.min(viewTop + viewHeight, curY + h);
                    if (hovered) {
                        gg.fill(panelX + 4, curY, panelX + PANEL_WIDTH - 8, curY + h - 1, 0x55475569);
                        if (!row.tooltip().isEmpty()) {
                            hoveredTip = row.tooltip();
                        }
                    }
                    gg.drawString(font, row.label(), panelX + 7, curY + 2, 0xFFD1D5DB, false);
                    int vw = font.width(row.value());
                    gg.drawString(font, row.value(), panelX + PANEL_WIDTH - 10 - vw, curY + 2, row.valueColor(), false);
                }
            }
            curY += h;
        }
        gg.disableScissor();

        // 滚动条
        if (maxScroll > 0) {
            int trackX = panelX + PANEL_WIDTH - 5;
            gg.fill(trackX, viewTop, trackX + 3, viewTop + viewHeight, 0x661F2937);
            int thumbH = Math.max(18, (int) ((viewHeight / (double) contentHeight) * viewHeight));
            int thumbY = viewTop + (int) ((scrollOffset / (double) maxScroll) * (viewHeight - thumbH));
            gg.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, accent);
        }

        // 悬停说明 Tooltip（绘制在最顶层）
        if (hoveredTip != null) {
            gg.renderTooltip(font, hoveredTip, Optional.empty(), mouseX, mouseY);
        }
    }

    @SubscribeEvent
    public static void onMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!panelOpen || !isSupportedInventory(event.getScreen())) return;
        double mx = event.getMouseX();
        double my = event.getMouseY();
        if (mx >= lastPanelX && mx <= lastPanelX + PANEL_WIDTH && my >= lastPanelY && my <= lastPanelY + PANEL_HEIGHT) {
            if (maxScroll > 0) {
                int delta = event.getScrollDelta() > 0 ? -16 : 16;
                scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
            }
            event.setCanceled(true);
        }
    }
}
