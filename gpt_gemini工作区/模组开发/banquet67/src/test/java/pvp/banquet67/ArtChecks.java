package pvp.banquet67;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.JsonUtil;

public class ArtChecks {
    static JsonObject load(String file) throws IOException {
        try (var in = ArtChecks.class.getResourceAsStream("/assets/banquet67/" + file)) {
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in, file),
                    StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    public static void main(String[] args) throws Exception {
        for (String id : List.of("marshal","maestro","echo","relic0","relic1","relic2","relic3")) {
            var mesh = load("geo/entity/" + id + ".geo.json");
            var tree = GeometryTree.fromModel(JsonUtil.GEO_GSON.fromJson(mesh, Model.class));
            if (!tree.topLevelBones().containsKey("root")) throw new AssertionError(id);
            var names = new HashSet<String>();
            for (var part : mesh.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                var b = part.getAsJsonObject();
                if (b.has("parent") && !names.contains(b.get("parent").getAsString())) throw new AssertionError(b);
                if (!names.add(b.get("name").getAsString())) throw new AssertionError(b);
            }
            boolean relic = id.startsWith("relic");
            var data = load("animations/entity/" + (relic ? "relic" : id) + ".animation.json")
                    .getAsJsonObject("animations");
            var clips = JsonUtil.GEO_GSON.fromJson(data, BakedAnimations.class);
            if (clips.animations().size() != (relic ? 4 : 11)) throw new AssertionError(id);
            for (var entry : data.entrySet()) {
                if (!names.containsAll(entry.getValue().getAsJsonObject().getAsJsonObject("bones").keySet()))
                    throw new AssertionError(entry.getKey());
            }
        }
        System.out.println("GeckoLib models, bone links and animation parsing PASSED");
    }
}
