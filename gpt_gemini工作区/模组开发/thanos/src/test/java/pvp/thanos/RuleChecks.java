package pvp.thanos;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 灭霸模组离线资源与配置完整性回归检查（由 ./gradlew check 自动执行）。
 */
public final class RuleChecks {

    public static void main(String[] args) throws Exception {
        // 1. 校验 GeckoLib 模型与 8 个必备动作
        JsonObject geo = readJson("assets/thanos/geo/entity/thanos.geo.json");
        var geoList = geo.getAsJsonArray("minecraft:geometry");
        check(geoList != null && geoList.size() == 1, "geo must contain 1 geometry entry");
        var bones = geoList.get(0).getAsJsonObject().getAsJsonArray("bones");
        check(bones != null && bones.size() >= 30, "geo must have full Thanos skeleton (>=30 bones)");

        JsonObject animRoot = readJson("assets/thanos/animations/entity/thanos.animation.json");
        JsonObject anims = animRoot.getAsJsonObject("animations");
        for (String req : List.of("idle", "walk", "run", "jump", "attack", "beam", "blink", "snap")) {
            check(anims.has(req), "missing required animation: " + req);
        }
        double snapLen = anims.getAsJsonObject("snap").get("animation_length").getAsDouble();
        check(Math.abs(snapLen - 1.0D) < 0.02D, "snap animation length must be 1.0s, got " + snapLen);

        // 2. 校验贴图与物品模型资源
        for (String path : List.of(
                "assets/thanos/textures/entity/thanos.png",
                "assets/thanos/textures/item/raccoon_driftwood.png",
                "assets/thanos/textures/item/morpher.png",
                "assets/thanos/textures/item/helmet.png",
                "assets/thanos/textures/item/chestplate.png",
                "assets/thanos/textures/item/leggings.png",
                "assets/thanos/textures/item/boots.png",
                "assets/thanos/textures/models/armor/thanos_hidden_layer_1.png",
                "assets/thanos/textures/models/armor/thanos_hidden_layer_2.png",
                "assets/thanos/textures/gui/power_stone.png",
                "assets/thanos/textures/gui/space_stone.png",
                "assets/thanos/textures/gui/time_stone.png",
                "assets/thanos/textures/gui/reality_stone.png",
                "assets/thanos/textures/gui/six_beam.png",
                "assets/thanos/textures/gui/snap.png",
                "assets/thanos/models/item/raccoon_driftwood.json",
                "assets/thanos/models/item/morpher.json",
                "assets/thanos/models/item/spawn_egg.json",
                "assets/thanos/sounds.json",
                "assets/thanos/lang/zh_cn.json",
                "assets/thanos/lang/en_us.json",
                "thanos.mixins.json"
        )) {
            checkExists(path);
        }

        // 3. 校验全部 8 个 OGG 音效
        for (String snd : List.of(
                "transform", "power_punch", "space_blink", "time_dodge",
                "reality_clone", "six_beam", "snap", "blocked")) {
            checkExists("assets/thanos/sounds/" + snd + ".ogg");
        }

        // 4. 校验 5 个 Effekseer 1.70e .efkefc 与配套贴图
        for (String efk : List.of(
                "power_impact", "space_blink", "time_dodge", "reality_clone", "snap_burst")) {
            checkExists("assets/thanos/effeks/" + efk + ".efkefc");
        }
        for (String tex : List.of("ring", "glow", "star")) {
            checkExists("assets/thanos/effeks/Texture/" + tex + ".png");
        }

        // Decode adjacent frames from a single buffer: old NPC messages and player-only owner IDs.
        for (int id = 1; id <= 27; id++) {
            if (id > 8 && id < 16) continue;
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                int owner = id >= 16 ? 19_876_543 : -1;
                var fx = new pvp.thanos.network.ThanosVfxPacket(id, 0.5, -7, 3, 6.25, 7.5, 8.125, .25f, 13, owner, true);
                for (int i = 0; i < 2; i++) pvp.thanos.network.ThanosVfxPacket.encode(fx, buf);
                for (int i = 0; i < 2; i++) check(fx.equals(pvp.thanos.network.ThanosVfxPacket.decode(buf)), "FX route/owner round trip " + id);
                check(buf.readableBytes() == 0, "FX packet frame consumed " + id);
            } finally { buf.release(); }
        }
        var routes=readJson("data/thanos/tags/items/owns_weapon_keys.json").getAsJsonArray("values");
        java.util.Set<String> seen=new java.util.HashSet<>();
        for (var route:routes) {
            var entry=route.getAsJsonObject();
            check(!entry.get("required").getAsBoolean() && seen.add(entry.get("id").getAsString()), "optional unique weapon");
        }
        check(seen.containsAll(List.of("guandao:guandao","starbolt:starbolt_crossbow","excalibur:excalibur")), "weapon skill ownership");
        checkExists("assets/thanos/textures/effect/player_gem_facet.png");
        System.out.println("Player effects: 20 network variants, full-width caster IDs, consecutive-frame checks; weapon ownership data valid.");
        System.out.println("Thanos RuleChecks PASSED (8 animations, 15 textures, 8 sounds, 5 Effekseer 1.70e effects).");
    }

    private static JsonObject readJson(String path) throws Exception {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            check(in != null, "missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void checkExists(String path) throws Exception {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            check(in != null && in.readAllBytes().length > 0, "missing or empty resource: " + path);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new IllegalStateException("RuleCheck failed: " + msg);
    }
}
