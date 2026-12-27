package pvp.pvpbattle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.*;

/**
 * 大厅小队管理模块（与 AlbaHall 数据包双向同步）：
 * - 基于原版 Scoreboard PlayerTeam 持久化成员名册统计人数（含离线占位），杜绝离线卡位突破 4 人上限
 * - 支持跨局保留小队（可配置）、一键均衡随机分队、全员清空、清理离线占位
 * - 动态房主鉴权（单人/局域网房主或独立服 OP4），替代 AlbaHall 硬编码 UUID
 * - 开局前人数严重失衡时给予房主二次确认提醒
 */
final class LobbyTeamManager {
    private static final String[] TEAM_IDS = { "", "al_t1", "al_t2", "al_t3", "al_t4" };
    private static final String[] TEAM_NAMES = { "", "赤焰小队", "苍蓝小队", "翠影小队", "星辉小队" };
    private static final ChatFormatting[] TEAM_COLORS = {
        ChatFormatting.YELLOW, ChatFormatting.RED, ChatFormatting.AQUA, ChatFormatting.DARK_GREEN, ChatFormatting.LIGHT_PURPLE
    };

    private static final Map<UUID, Long> IMBALANCE_CONFIRM_UNTIL = new HashMap<>();

    private LobbyTeamManager() {}

    static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        // 玩家可用快捷小队指令（无需 OP 权限，对局中自动禁用）
        dispatcher.register(
            Commands.literal("al_team")
                // 允许权限 >= 2 的函数加载源解析 alba:pick，运行期各子命令仍通过 getPlayerOrException() 强制玩家身份
                .requires(src -> src.isPlayer() || src.hasPermission(2))
                .then(Commands.literal("menu").executes(ctx -> {
                    openMenu(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("join")
                    .then(Commands.argument("team", IntegerArgumentType.integer(1, 4))
                        .executes(ctx -> joinTeam(
                            ctx.getSource().getPlayerOrException(),
                            IntegerArgumentType.getInteger(ctx, "team")
                        ) ? 1 : 0)))
                .then(Commands.literal("leave").executes(ctx -> {
                    leaveTeam(ctx.getSource().getPlayerOrException(), true);
                    return 1;
                }))
                .then(Commands.literal("random").executes(ctx -> randomJoin(ctx.getSource().getPlayerOrException()) ? 1 : 0))
        );
    }

    private static int maxPerTeam() {
        return Math.max(1, PvpBattleConfig.MAX_PLAYERS_PER_TEAM.get());
    }

    private static boolean isLobbyEditable(ServerPlayer sp) {
        if (BattleManager.isRunning()) {
            sp.sendSystemMessage(Component.literal("§c对局已经开始，当前无法修改小队。"));
            return false;
        }
        MinecraftServer server = sp.server;
        if (server != null) {
            Scoreboard board = server.getScoreboard();
            var obj = board.getObjective("alba");
            if (obj != null && board.hasPlayerScore("#state", obj)) {
                int state = board.getOrCreatePlayerScore("#state", obj).getScore();
                if (state == 2) {
                    sp.sendSystemMessage(Component.literal("§c冒险已经启程，当前无法修改小队。"));
                    return false;
                }
            }
        }
        return true;
    }

    private static int currentTeamIdx(ServerPlayer sp) {
        for (int i = 1; i <= 4; i++) {
            if (sp.getTags().contains(TEAM_IDS[i])) return i;
        }
        if (sp.server != null) {
            PlayerTeam pt = sp.server.getScoreboard().getPlayersTeam(sp.getScoreboardName());
            if (pt != null) {
                for (int i = 1; i <= 4; i++) {
                    if (TEAM_IDS[i].equals(pt.getName())) return i;
                }
            }
        }
        return 0;
    }

    /** 统计某小队所有成员名（原版计分板队伍含离线成员 + 在线带标签成员） */
    static Set<String> collectRosterNames(MinecraftServer server, int teamIdx) {
        Set<String> names = new LinkedHashSet<>();
        if (teamIdx < 1 || teamIdx > 4) return names;
        String id = TEAM_IDS[teamIdx];
        PlayerTeam pt = server.getScoreboard().getPlayerTeam(id);
        if (pt != null) {
            names.addAll(pt.getPlayers());
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.getTags().contains(id)) {
                names.add(sp.getScoreboardName());
            }
        }
        return names;
    }

    static void ensureVanillaTeams(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        for (int i = 1; i <= 4; i++) {
            PlayerTeam pt = board.getPlayerTeam(TEAM_IDS[i]);
            if (pt == null) {
                pt = board.addPlayerTeam(TEAM_IDS[i]);
                pt.setDisplayName(Component.literal(TEAM_NAMES[i]).withStyle(TEAM_COLORS[i]));
                pt.setColor(TEAM_COLORS[i]);
                pt.setAllowFriendlyFire(false);
            }
        }
    }

    static void setTeamTagAndScoreboard(MinecraftServer server, ServerPlayer sp, int idx) {
        ensureVanillaTeams(server);
        Scoreboard board = server.getScoreboard();
        String name = sp.getScoreboardName();
        for (int i = 1; i <= 4; i++) {
            sp.removeTag(TEAM_IDS[i]);
            PlayerTeam old = board.getPlayerTeam(TEAM_IDS[i]);
            if (old != null && old.getPlayers().contains(name)) {
                board.removePlayerFromTeam(name, old);
            }
        }
        if (idx >= 1 && idx <= 4) {
            sp.addTag(TEAM_IDS[idx]);
            PlayerTeam target = board.getPlayerTeam(TEAM_IDS[idx]);
            if (target != null) {
                board.addPlayerToTeam(name, target);
            }
        }
    }

    static void setScoreboardTeamOffline(MinecraftServer server, String scoreboardName, int idx) {
        if (server == null || scoreboardName == null || scoreboardName.isEmpty()) return;
        ensureVanillaTeams(server);
        Scoreboard board = server.getScoreboard();
        for (int i = 1; i <= 4; i++) {
            PlayerTeam old = board.getPlayerTeam(TEAM_IDS[i]);
            if (old != null && old.getPlayers().contains(scoreboardName)) {
                board.removePlayerFromTeam(scoreboardName, old);
            }
        }
        if (idx >= 1 && idx <= 4) {
            PlayerTeam target = board.getPlayerTeam(TEAM_IDS[idx]);
            if (target != null) {
                board.addPlayerToTeam(scoreboardName, target);
            }
        }
    }

    static String formattedTeamName(int idx) {
        return switch (idx) {
            case 1 -> "§c赤焰小队";
            case 2 -> "§b苍蓝小队";
            case 3 -> "§2翠影小队";
            case 4 -> "§d星辉小队";
            default -> "§e自由冒险者";
        };
    }

    private static void runSilent(MinecraftServer server, String cmd) {
        try {
            server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput().withPermission(4), cmd
            );
        } catch (Exception ignored) {}
    }

    static void refreshAlbaHud(MinecraftServer server, ServerPlayer sp) {
        runSilent(server, "function alba:count");
        if (sp != null) {
            runSilent(server, "execute as " + sp.getScoreboardName() + " run function alba:status");
        }
    }

    private static void assignTeamInternal(MinecraftServer server, ServerPlayer sp, int idx) {
        ensureVanillaTeams(server);
        Scoreboard board = server.getScoreboard();
        String name = sp.getScoreboardName();
        for (int i = 1; i <= 4; i++) {
            sp.removeTag(TEAM_IDS[i]);
            PlayerTeam old = board.getPlayerTeam(TEAM_IDS[i]);
            if (old != null && old.getPlayers().contains(name)) {
                board.removePlayerFromTeam(name, old);
            }
        }
        sp.removeTag("al_ready");
        if (idx >= 1 && idx <= 4) {
            sp.addTag(TEAM_IDS[idx]);
            PlayerTeam target = board.getPlayerTeam(TEAM_IDS[idx]);
            if (target != null) {
                board.addPlayerToTeam(name, target);
            }
        }
    }

    static boolean joinTeam(ServerPlayer sp, int idx) {
        if (idx < 1 || idx > 4 || sp.server == null) return false;
        if (!isLobbyEditable(sp)) return false;

        MinecraftServer server = sp.server;
        String selfName = sp.getScoreboardName();
        int cur = currentTeamIdx(sp);
        if (cur == idx) {
            sp.sendSystemMessage(Component.literal("§e你已经在 " + TEAM_NAMES[idx] + " 中。"));
            return true;
        }

        Set<String> roster = collectRosterNames(server, idx);
        roster.remove(selfName);
        int cap = maxPerTeam();
        if (roster.size() >= cap) {
            sp.sendSystemMessage(Component.literal("§6" + TEAM_NAMES[idx] + " 已满（上限 " + cap + " 人，含离线占位成员）。"));
            return false;
        }

        assignTeamInternal(server, sp, idx);
        sp.sendSystemMessage(Component.literal("已加入 " + TEAM_NAMES[idx] + "，请重新准备。").withStyle(TEAM_COLORS[idx]));
        refreshAlbaHud(server, sp);
        return true;
    }

    static void leaveTeam(ServerPlayer sp, boolean notify) {
        if (sp.server == null) return;
        if (notify && !isLobbyEditable(sp)) return;
        assignTeamInternal(sp.server, sp, 0);
        if (notify) {
            sp.sendSystemMessage(Component.literal("§7已退出小队，当前为自由冒险者。"));
        }
        refreshAlbaHud(sp.server, sp);
    }

    static boolean randomJoin(ServerPlayer sp) {
        if (sp.server == null) return false;
        if (!isLobbyEditable(sp)) return false;

        MinecraftServer server = sp.server;
        String selfName = sp.getScoreboardName();
        int cap = maxPerTeam();
        int minSize = Integer.MAX_VALUE;
        int[] sizes = new int[5];
        for (int i = 1; i <= 4; i++) {
            Set<String> roster = collectRosterNames(server, i);
            roster.remove(selfName);
            sizes[i] = roster.size();
            if (sizes[i] < cap && sizes[i] < minSize) {
                minSize = sizes[i];
            }
        }
        if (minSize == Integer.MAX_VALUE) {
            sp.sendSystemMessage(Component.literal("§6所有小队均已满（每队上限 " + cap + " 人）。"));
            return false;
        }
        List<Integer> candidates = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            if (sizes[i] == minSize && sizes[i] < cap) {
                candidates.add(i);
            }
        }
        int chosen = candidates.get(sp.getRandom().nextInt(candidates.size()));
        assignTeamInternal(server, sp, chosen);
        sp.sendSystemMessage(Component.literal("随机分配至 " + TEAM_NAMES[chosen] + "，请重新准备。").withStyle(TEAM_COLORS[chosen]));
        refreshAlbaHud(server, sp);
        return true;
    }

    static void openMenu(ServerPlayer sp) {
        if (sp.server == null) return;
        MinecraftServer server = sp.server;
        int cap = maxPerTeam();
        Set<String> onlineNames = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            onlineNames.add(p.getScoreboardName());
        }

        sp.sendSystemMessage(Component.literal("§6✦ 选择小队 · 每队最多 " + cap + " 人（含离线占位）"));
        for (int i = 1; i <= 4; i++) {
            final int teamIdx = i;
            Set<String> roster = collectRosterNames(server, teamIdx);
            List<String> labels = new ArrayList<>();
            for (String n : roster) {
                labels.add(onlineNames.contains(n) ? n : n + "(离线)");
            }
            MutableComponent line = Component.literal("  [" + TEAM_NAMES[teamIdx] + " " + roster.size() + "/" + cap + "] ")
                .withStyle(s -> s.withColor(TEAM_COLORS[teamIdx])
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/al_team join " + teamIdx)));
            line.append(Component.literal(labels.isEmpty() ? "空" : String.join(", ", labels)).withStyle(ChatFormatting.GRAY));
            sp.sendSystemMessage(line);
        }

        MutableComponent actions = Component.literal("  ");
        actions.append(Component.literal("[随机加入]")
            .withStyle(s -> s.withColor(ChatFormatting.LIGHT_PURPLE)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/al_team random"))));
        actions.append(Component.literal("  "));
        actions.append(Component.literal("[退出小队]")
            .withStyle(s -> s.withColor(ChatFormatting.GRAY)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/al_team leave"))));
        sp.sendSystemMessage(actions);

        if (PvpBattleMod.isHostPlayer(sp)) {
            MutableComponent hostBar = Component.literal("§e  房主管理：");
            hostBar.append(Component.literal("[一键均衡分队]")
                .withStyle(s -> s.withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pvpbattle team balance"))));
            hostBar.append(Component.literal(" "));
            hostBar.append(Component.literal("[清空全队]")
                .withStyle(s -> s.withColor(ChatFormatting.RED)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pvpbattle team clearall"))));
            hostBar.append(Component.literal(" "));
            hostBar.append(Component.literal("[清理离线占位]")
                .withStyle(s -> s.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pvpbattle team prune"))));
            sp.sendSystemMessage(hostBar);
        }
    }

    static String balanceOnlineTeams(MinecraftServer server) {
        if (BattleManager.isRunning()) return "§c对局进行中无法重新分队。";
        ensureVanillaTeams(server);
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isSpectator()) players.add(sp);
        }
        if (players.size() < 2) {
            return "§e当前在线非旁观玩家不足 2 人，无需均衡分队。";
        }

        clearAllVanillaAndTags(server);
        Collections.shuffle(players, new Random(server.overworld().getGameTime() ^ System.nanoTime()));
        int cap = maxPerTeam();
        int teamCount = Math.min(4, Math.max(2, (int) Math.ceil((double) players.size() / cap)));
        for (int i = 0; i < players.size(); i++) {
            int idx = (i % teamCount) + 1;
            if (collectRosterNames(server, idx).size() < cap) {
                assignTeamInternal(server, players.get(i), idx);
            }
        }
        runSilent(server, "function alba:count");
        for (ServerPlayer sp : players) {
            runSilent(server, "execute as " + sp.getScoreboardName() + " run function alba:status");
            int t = currentTeamIdx(sp);
            sp.sendSystemMessage(Component.literal(
                t > 0 ? "§a[一键均衡分队] §f你已被分配至 " + TEAM_NAMES[t] + "，请重新准备！" : "§e[一键均衡分队] 所有小队已满，当前为自由冒险者。"
            ));
        }
        IMBALANCE_CONFIRM_UNTIL.clear();
        return "§a已将 " + players.size() + " 名玩家均匀随机分配至 " + teamCount + " 支小队！";
    }

    static String clearAllTeams(MinecraftServer server) {
        if (BattleManager.isRunning()) return "§c对局进行中无法清空小队。";
        clearAllVanillaAndTags(server);
        runSilent(server, "function alba:count");
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            runSilent(server, "execute as " + sp.getScoreboardName() + " run function alba:status");
            sp.sendSystemMessage(Component.literal("§e[小队管理] §f房主已清空全部小队，请重新自由组队。"));
        }
        IMBALANCE_CONFIRM_UNTIL.clear();
        return "§a已清空全部 4 支小队的在线与离线成员。";
    }

    static String pruneOfflineSlots(MinecraftServer server) {
        if (BattleManager.isRunning()) return "§c对局进行中无法清理占位。";
        Set<String> onlineNames = new HashSet<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            onlineNames.add(sp.getScoreboardName());
        }
        Scoreboard board = server.getScoreboard();
        int removed = 0;
        for (int i = 1; i <= 4; i++) {
            PlayerTeam pt = board.getPlayerTeam(TEAM_IDS[i]);
            if (pt == null) continue;
            for (String member : new ArrayList<>(pt.getPlayers())) {
                if (!onlineNames.contains(member)) {
                    board.removePlayerFromTeam(member, pt);
                    removed++;
                }
            }
        }
        runSilent(server, "function alba:count");
        return removed > 0 ? "§a已清理 " + removed + " 个离线占位成员。" : "§7当前没有离线占位成员。";
    }

    private static void clearAllVanillaAndTags(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        for (int i = 1; i <= 4; i++) {
            PlayerTeam pt = board.getPlayerTeam(TEAM_IDS[i]);
            if (pt != null) {
                for (String member : new ArrayList<>(pt.getPlayers())) {
                    board.removePlayerFromTeam(member, pt);
                }
            }
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            for (int i = 1; i <= 4; i++) {
                sp.removeTag(TEAM_IDS[i]);
            }
            sp.removeTag("al_ready");
        }
    }

    /** AlbaHall welcome.mcfunction 调用：按配置决定跨局保留小队还是清空 */
    static void onLobbyWelcome(ServerPlayer sp) {
        if (sp == null || sp.server == null) return;
        MinecraftServer server = sp.server;
        sp.removeTag("al_ready");
        if (!PvpBattleConfig.KEEP_TEAMS_ACROSS_ROUNDS.get()) {
            assignTeamInternal(server, sp, 0);
            return;
        }
        int cur = currentTeamIdx(sp);
        if (cur >= 1 && cur <= 4) {
            Set<String> roster = collectRosterNames(server, cur);
            roster.remove(sp.getScoreboardName());
            if (roster.size() < maxPerTeam()) {
                assignTeamInternal(server, sp, cur);
            } else {
                assignTeamInternal(server, sp, 0);
                sp.sendSystemMessage(Component.literal("§e上一局所属小队人数已满，已自动转为自由冒险者。"));
            }
        } else {
            assignTeamInternal(server, sp, 0);
        }
    }

    /** AlbaHall act5.mcfunction 调用：动态房主鉴权 + 人数失衡提醒 */
    static void tryHostStart(ServerPlayer sp) {
        if (sp == null || sp.server == null) return;
        MinecraftServer server = sp.server;
        runSilent(server, "function alba:count");

        if (!PvpBattleMod.isHostPlayer(sp)) {
            sp.sendSystemMessage(Component.literal("§6仅存档房主或管理员（OP4）可以启程。"));
            return;
        }

        Scoreboard board = server.getScoreboard();
        var obj = board.getObjective("alba");
        if (obj == null) return;
        int state = board.hasPlayerScore("#state", obj) ? board.getOrCreatePlayerScore("#state", obj).getScore() : 0;
        int all = board.hasPlayerScore("#all", obj) ? board.getOrCreatePlayerScore("#all", obj).getScore() : 0;
        int ready = board.hasPlayerScore("#ready", obj) ? board.getOrCreatePlayerScore("#ready", obj).getScore() : 0;

        if (state != 0) return;
        if (ready != all) {
            sp.sendSystemMessage(Component.literal("§6还有冒险者尚未准备（" + ready + " / " + all + "）。"));
            return;
        }

        // 检查在线非旁观玩家的小队人数平衡性
        Map<String, Integer> teamCounts = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            int idx = currentTeamIdx(p);
            String key = idx > 0 ? TEAM_IDS[idx] : "solo:" + p.getUUID();
            teamCounts.merge(key, 1, Integer::sum);
        }
        if (teamCounts.size() >= 2) {
            int max = Collections.max(teamCounts.values());
            int min = Collections.min(teamCounts.values());
            long now = server.overworld().getGameTime();
            if (max - min >= 2 && IMBALANCE_CONFIRM_UNTIL.getOrDefault(sp.getUUID(), Long.MIN_VALUE) < now) {
                IMBALANCE_CONFIRM_UNTIL.put(sp.getUUID(), now + 200L); // 10 秒二次确认窗口
                MutableComponent warn = Component.literal(
                    "§e[人数失衡提醒] §f当前队伍人数差距较大（最大队 §c" + max + "§f 人 vs 最小队 §b" + min + "§f 人）。"
                    + " 10 秒内再次右键金星可确认直接启程，或点击："
                );
                warn.append(Component.literal("[一键均衡分队]")
                    .withStyle(s -> s.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pvpbattle team balance"))));
                sp.sendSystemMessage(warn);
                return;
            }
        }

        IMBALANCE_CONFIRM_UNTIL.remove(sp.getUUID());
        runSilent(server, "function alba:begin");
    }

    /** AlbaHall running.mcfunction 调用：动态房主鉴权显示重置按钮 */
    static void showRunningMenu(ServerPlayer sp) {
        if (sp == null) return;
        sp.sendSystemMessage(Component.literal("§6冒险已开始。房主可点击下方选项提前结束并召集全员。"));
        if (PvpBattleMod.isHostPlayer(sp)) {
            sp.sendSystemMessage(Component.literal("  [确认重置并全员返回圣殿] ")
                .withStyle(s -> s.withColor(ChatFormatting.RED)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pvpbattle end force"))));
        }
    }
}
