package pvp.classskills;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = ClassSkillsMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClassSkillsClient {
    public static final KeyMapping KEY_SLOT_1 = new KeyMapping(
        "key.classskills.slot_1",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_V,
        "key.categories.classskills"
    );
    public static final KeyMapping KEY_SLOT_2 = new KeyMapping(
        "key.classskills.slot_2",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B,
        "key.categories.classskills"
    );
    public static final KeyMapping KEY_SLOT_3 = new KeyMapping(
        "key.classskills.slot_3",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_R,
        "key.categories.classskills"
    );
    private static final KeyMapping[] KEY_SLOTS = new KeyMapping[] { KEY_SLOT_1, KEY_SLOT_2, KEY_SLOT_3 };

    private static String clientClassId = "";
    private static final String[] clientSkillIds = new String[] { "", "", "" };
    private static final String[] clientDisplayNames = new String[] { "", "", "" };
    private static final ResourceLocation[] clientTextures = new ResourceLocation[3];
    private static final ItemStack[] clientIcons = new ItemStack[] { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
    private static final int[] clientTargetModes = new int[] { 0, 0, 0 };
    private static final int[] clientCooldownRemain = new int[] { 0, 0, 0 };
    private static final int[] clientCooldownTotal = new int[] { 0, 0, 0 };
    private static long lastEmptyTipMs = 0L;

    // 滚轮选队友交互状态
    private static final boolean[] prevKeyDown = new boolean[] { false, false, false };
    private static int selectingSlot = -1;
    private static boolean selectionCanceled = false;
    private static int selectedIndex = 0;
    private static UUID selectedUuid = null;
    private static int targetRefreshTicker = 0;
    private static List<ClassSkillsMod.TargetEntry> targetCandidates = new ArrayList<>();

    private ClassSkillsClient() {}

    // 变身蜘蛛侠时让出职业技能键(V/B/R)与职业技能栏 UI（反射软依赖，未装 spiderman 时始终 false）
    private static boolean spiderChecked = false;
    private static java.lang.reflect.Method spiderTransformedMethod = null;

    private static boolean isSpiderTransformed() {
        if (!spiderChecked) {
            spiderChecked = true;
            try {
                Class<?> cls = Class.forName("pvp.spiderman.client.ClientAbilityState");
                spiderTransformedMethod = cls.getMethod("localTransformed");
            } catch (Throwable ignored) {
                spiderTransformedMethod = null;
            }
        }
        if (spiderTransformedMethod == null) return false;
        try {
            return Boolean.TRUE.equals(spiderTransformedMethod.invoke(null));
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_SLOT_1);
        event.register(KEY_SLOT_2);
        event.register(KEY_SLOT_3);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "class_skill_slots", HUD_OVERLAY);
    }

    public static void handleSync(ClassSkillsMod.S2CSyncSlotsPacket pkt) {
        clientClassId = pkt.classId() == null ? "" : pkt.classId();
        for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
            clientSkillIds[i] = pkt.skillIds()[i] == null ? "" : pkt.skillIds()[i];
            clientDisplayNames[i] = pkt.displayNames()[i] == null ? "" : pkt.displayNames()[i];
            clientTargetModes[i] = pkt.targetModes()[i];
            clientCooldownRemain[i] = Math.max(0, pkt.cooldownRemain()[i]);
            clientCooldownTotal[i] = Math.max(0, pkt.cooldownTotal()[i]);
            String icon = pkt.iconItems()[i];
            clientTextures[i] = icon != null && icon.endsWith(".png") ? ResourceLocation.tryParse(icon) : null;
            clientIcons[i] = clientTextures[i] == null ? resolveIcon(icon) : ItemStack.EMPTY;
        }
        if (selectingSlot >= 0 && (clientClassId.isEmpty() || clientSkillIds[selectingSlot].isEmpty())) {
            closeSelector();
        }
    }

    public static void handleTargetList(ClassSkillsMod.S2CTargetListPacket pkt) {
        if (pkt.slot() != selectingSlot) return;
        targetCandidates = new ArrayList<>(pkt.entries());
        if (targetCandidates.isEmpty()) {
            selectedIndex = 0;
            selectedUuid = null;
            return;
        }
        if (selectedUuid != null) {
            for (int i = 0; i < targetCandidates.size(); i++) {
                if (targetCandidates.get(i).uuid().equals(selectedUuid)) {
                    selectedIndex = i;
                    return;
                }
            }
        }
        selectedIndex = Math.min(selectedIndex, targetCandidates.size() - 1);
        selectedUuid = targetCandidates.get(selectedIndex).uuid();
    }

    private static void closeSelector() {
        selectingSlot = -1;
        selectionCanceled = false;
        selectedIndex = 0;
        selectedUuid = null;
        targetRefreshTicker = 0;
        targetCandidates.clear();
    }

    private static ItemStack resolveIcon(String itemId) {
        if (itemId == null || itemId.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return ItemStack.EMPTY;
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) return new ItemStack(Items.NETHER_STAR);
        return new ItemStack(item);
    }

    private static int classAccentColor(String cls) {
        return switch (cls) {
            case "witherstorm" -> 0xFFD08AFF;
            case "warrior" -> 0xFFE59A2B;
            case "mage" -> 0xFFB86BFF;
            case "archer" -> 0xFF4BE08A;
            case "support" -> 0xFFFFE98A;
            default -> 0xFF9AA4B2;
        };
    }

    private static String classShortTitle(String cls) {
        return switch (cls) {
            case "witherstorm" -> "凋零风暴";
            case "warrior" -> "战士技能";
            case "mage" -> "法师技能";
            case "archer" -> "弓手技能";
            case "support" -> "辅助技能";
            default -> "职业技能";
        };
    }

    private static String shortKeyLabel(KeyMapping key) {
        String s = key.getTranslatedKeyMessage().getString();
        if (s == null || s.isEmpty()) return "?";
        if (s.length() <= 3) return s.toUpperCase();
        if (s.contains("Button ")) return "M" + s.replaceAll("[^0-9]", "");
        return s.substring(0, 3).toUpperCase();
    }

    private static final IGuiOverlay HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        if (isSpiderTransformed()) return;
        if (clientClassId == null || clientClassId.isEmpty()) return;

        Font font = mc.font;
        int slotSize = 24;
        int gap = 4;
        int step = slotSize + gap;
        int baseX = screenWidth / 2 + 98 + ClassSkillsConfig.HUD_OFFSET_X.get();
        if ("witherstorm".equals(clientClassId)) baseX = Math.min(baseX, screenWidth - 3 * step);
        int baseY = screenHeight - 28 + ClassSkillsConfig.HUD_OFFSET_Y.get();
        int accent = classAccentColor(clientClassId);

        int filledCount = 0;
        for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
            if (!clientSkillIds[i].isEmpty()) filledCount++;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        String header = classShortTitle(clientClassId) + " " + filledCount + "/3";
        gg.drawString(font, header, baseX, baseY - 10, accent, true);

        for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
            int x = baseX + i * step;
            int y = baseY;
            boolean occupied = !clientSkillIds[i].isEmpty();
            boolean activeSelect = (i == selectingSlot);
            int rem = clientCooldownRemain[i];
            int tot = Math.max(1, clientCooldownTotal[i]);

            int bg = activeSelect ? 0xE0262216 : (occupied ? 0xC8141822 : 0x8012151C);
            if ("witherstorm".equals(clientClassId)) {
                bg = 0xEA190D25;
                gg.pose().pushPose();
                gg.pose().translate(x + slotSize / 2f, y - 18, 0);
                gg.pose().scale(.6f, .6f, 1);
                String[] label = clientDisplayNames[i].split(" ", 2);
                gg.drawCenteredString(font, label[0], 0, 0, accent);
                if (label.length == 2) gg.drawCenteredString(font, label[1], 0, -11, 0xFFF1CAFF);
                gg.pose().popPose();
            }
            int border = activeSelect ? 0xFFFFFFFF : (occupied ? accent : 0x996B7280);
            gg.fill(x, y, x + slotSize, y + slotSize, bg);
            gg.fill(x, y, x + slotSize, y + 1, border);
            gg.fill(x, y + slotSize - 1, x + slotSize, y + slotSize, border);
            gg.fill(x, y, x + 1, y + slotSize, border);
            gg.fill(x + slotSize - 1, y, x + slotSize, y + slotSize, border);

            if (occupied) {
                if (clientTextures[i] != null) {
                    gg.blit(clientTextures[i], x + 4, y + 4, 0, 0, 16, 16, 16, 16);
                } else if (!clientIcons[i].isEmpty()) {
                    gg.renderFakeItem(clientIcons[i], x + 4, y + 4);
                }
                if (rem > 0) {
                    float ratio = Math.min(1.0f, Math.max(0.0f, (rem - partialTick) / (float) tot));
                    int maskH = Math.max(1, (int) Math.ceil((slotSize - 2) * ratio));
                    gg.fill(x + 1, y + slotSize - 1 - maskH, x + slotSize - 1, y + slotSize - 1, 0xB8000000);
                    String cdText = rem >= 20 ? String.valueOf((int) Math.ceil(rem / 20.0)) : String.format("%.1f", rem / 20.0);
                    int tw = font.width(cdText);
                    gg.drawString(font, cdText, x + (slotSize - tw) / 2, y + 8, 0xFFFFFFFF, true);
                }
            } else {
                int tw = font.width("空");
                gg.drawString(font, "空", x + (slotSize - tw) / 2, y + 7, 0x889CA3AF, false);
            }

            String keyLabel = shortKeyLabel(KEY_SLOTS[i]);
            int kw = font.width(keyLabel);
            gg.fill(x + slotSize - kw - 3, y + slotSize - 9, x + slotSize - 1, y + slotSize - 1, 0xCC0B0D12);
            gg.drawString(font, keyLabel, x + slotSize - kw - 1, y + slotSize - 8, occupied ? 0xFFFFFFFF : 0xFFB0B7C3, false);
        }

        // 绘制按住技能键时的滚轮选队友面板
        if (selectingSlot >= 0 && selectingSlot < ClassSkillsMod.MAX_SLOTS) {
            renderTargetSelector(gg, font, screenWidth, screenHeight, accent);
        }
    };

    private static void renderTargetSelector(GuiGraphics gg, Font font, int sw, int sh, int accent) {
        String skillTitle = clientDisplayNames[selectingSlot];
        String tip = "滚轮切换 · 松开释放 · 右键取消";
        int panelW = 168;
        int rowH = 14;
        int rows = Math.max(1, Math.min(6, targetCandidates.size()));
        int panelH = 26 + rows * rowH + 6;
        int px = (sw - panelW) / 2;
        int py = sh / 2 + 22;

        gg.fill(px, py, px + panelW, py + panelH, 0xD810131C);
        gg.fill(px, py, px + panelW, py + 1, accent);
        gg.fill(px, py + panelH - 1, px + panelW, py + panelH, accent);
        gg.fill(px, py, px + 1, py + panelH, accent);
        gg.fill(px + panelW - 1, py, px + panelW, py + panelH, accent);

        gg.drawString(font, "§e" + skillTitle, px + 6, py + 4, 0xFFFFFFFF, true);
        gg.drawString(font, "§7" + tip, px + 6, py + 14, 0xFFCBD5E1, false);

        int listY = py + 26;
        if (targetCandidates.isEmpty()) {
            gg.drawString(font, "§c当前同维度没有可选队友", px + 10, listY + 2, 0xFFFCA5A5, false);
            return;
        }

        for (int i = 0; i < Math.min(6, targetCandidates.size()); i++) {
            ClassSkillsMod.TargetEntry e = targetCandidates.get(i);
            int ry = listY + i * rowH;
            boolean sel = (i == selectedIndex);
            if (sel) {
                gg.fill(px + 3, ry, px + panelW - 3, ry + rowH - 1, 0x66FFE98A);
            }
            int hpPct = (int) Math.round(e.hpRatio() * 100.0);
            String prefix = sel ? "§e▶ " : "§7  ";
            String right = (e.isSelf() ? "自身" : e.distanceBlocks() + "m") + " " + hpPct + "%";
            gg.drawString(font, prefix + (sel ? "§f" : "§7") + e.name(), px + 5, ry + 3, 0xFFFFFFFF, false);
            int rw = font.width(right);
            int hpColor = hpPct <= 35 ? 0xFFFF6B6B : (hpPct <= 70 ? 0xFFFFD166 : 0xFF6EE7B7);
            gg.drawString(font, right, px + panelW - rw - 6, ry + 3, hpColor, false);
        }
    }

    @Mod.EventBusSubscriber(modid = ClassSkillsMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeClientEvents {
        @SubscribeEvent
        public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
            if (selectingSlot < 0) return;
            event.setCanceled(true);
            if (targetCandidates.isEmpty()) return;
            double delta = event.getScrollDelta();
            if (delta == 0) return;
            int step = delta > 0 ? -1 : 1;
            selectedIndex = (selectedIndex + step + targetCandidates.size()) % targetCandidates.size();
            selectedUuid = targetCandidates.get(selectedIndex).uuid();
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.35f);
            }
        }

        @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Pre event) {
            if (selectingSlot < 0) return;
            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && event.getAction() == GLFW.GLFW_PRESS) {
                selectionCanceled = true;
                selectingSlot = -1;
                targetCandidates.clear();
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    p.displayClientMessage(Component.literal("§7已取消技能目标选择。"), true);
                    p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 0.7f);
                }
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;

            if (player == null) {
                clientClassId = "";
                closeSelector();
                for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
                    clientSkillIds[i] = "";
                    clientDisplayNames[i] = "";
                    clientTextures[i] = null;
                    clientIcons[i] = ItemStack.EMPTY;
                    clientTargetModes[i] = 0;
                    clientCooldownRemain[i] = 0;
                    clientCooldownTotal[i] = 0;
                    prevKeyDown[i] = false;
                }
                return;
            }

            if (!mc.isPaused()) {
                for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
                    if (clientCooldownRemain[i] > 0) {
                        clientCooldownRemain[i]--;
                    }
                }
            }

            if (mc.screen != null || mc.isPaused() || isSpiderTransformed()) {
                if (selectingSlot >= 0) closeSelector();
                for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
                    prevKeyDown[i] = KEY_SLOTS[i].isDown();
                    while (KEY_SLOTS[i].consumeClick()) {}
                }
                return;
            }

            // 选人期间每 10 tick 刷新一次队友列表（血量/距离实时更新）
            if (selectingSlot >= 0) {
                targetRefreshTicker++;
                if (targetRefreshTicker >= 10) {
                    targetRefreshTicker = 0;
                    ClassSkillsMod.NET.sendToServer(new ClassSkillsMod.C2SRequestTargetsPacket(selectingSlot));
                }
            }

            for (int i = 0; i < ClassSkillsMod.MAX_SLOTS; i++) {
                boolean isDown = KEY_SLOTS[i].isDown();
                boolean pressedEdge = isDown && !prevKeyDown[i];
                boolean releasedEdge = !isDown && prevKeyDown[i];
                prevKeyDown[i] = isDown;

                ActiveSkillSpec.TargetMode mode = ActiveSkillSpec.TargetMode.byId(clientTargetModes[i]);
                boolean occupied = !clientSkillIds[i].isEmpty();

                if (occupied && mode != ActiveSkillSpec.TargetMode.INSTANT) {
                    // 目标选择型技能：按住选人，松开释放
                    while (KEY_SLOTS[i].consumeClick()) {}
                    if (pressedEdge) {
                        if (clientClassId.isEmpty()) continue;
                        if (clientCooldownRemain[i] > 0) {
                            double sec = clientCooldownRemain[i] / 20.0;
                            player.displayClientMessage(
                                Component.literal(String.format("§e【%s】冷却中（剩余 %.1fs）", clientDisplayNames[i], sec)),
                                true
                            );
                            continue;
                        }
                        selectingSlot = i;
                        selectionCanceled = false;
                        selectedIndex = 0;
                        selectedUuid = null;
                        targetRefreshTicker = 0;
                        targetCandidates.clear();
                        ClassSkillsMod.NET.sendToServer(new ClassSkillsMod.C2SRequestTargetsPacket(i));
                    } else if (releasedEdge && selectingSlot == i) {
                        if (!selectionCanceled && !targetCandidates.isEmpty()) {
                            int idx = Math.min(selectedIndex, targetCandidates.size() - 1);
                            UUID chosen = targetCandidates.get(idx).uuid();
                            ClassSkillsMod.NET.sendToServer(new ClassSkillsMod.C2SCastSlotPacket(i, chosen));
                        } else if (!selectionCanceled) {
                            player.displayClientMessage(Component.literal("§e附近同维度没有可选队友，已取消释放。"), true);
                        }
                        closeSelector();
                    }
                    continue;
                }

                // 瞬发型技能或空槽：短按直接触发
                while (KEY_SLOTS[i].consumeClick()) {
                    if (clientClassId == null || clientClassId.isEmpty()) continue;
                    if (!occupied) {
                        long now = System.currentTimeMillis();
                        if (now - lastEmptyTipMs >= 600L) {
                            lastEmptyTipMs = now;
                            player.displayClientMessage(
                                Component.literal("§7职业技能栏 " + (i + 1) + " 为空（请在 K 技能树下方加点学习主动技能）"),
                                true
                            );
                            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35f, 0.75f);
                        }
                        continue;
                    }
                    if (clientCooldownRemain[i] > 0) {
                        double sec = clientCooldownRemain[i] / 20.0;
                        player.displayClientMessage(
                            Component.literal(String.format("§e【%s】冷却中（剩余 %.1fs）", clientDisplayNames[i], sec)),
                            true
                        );
                        continue;
                    }
                    ClassSkillsMod.NET.sendToServer(new ClassSkillsMod.C2SCastSlotPacket(i, ClassSkillsMod.ZERO_UUID));
                }
            }
        }
    }
}
