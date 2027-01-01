package pvp.hulk;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 纯 Java 离线规则校验（由 Gradle ruleChecks 任务执行，不依赖游戏运行时）：
 *  1. 校验核心模型、7 套骨骼动画、贴图、音效与本地化资源完整性；
 *  3. 校验冷却时间与狂暴持续时间约束。
 */
public final class RuleChecks {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("RuleCheck failed: " + msg);
        passed++;
    }

    private static String readRes(String path) throws Exception {
        try (InputStream in = RuleChecks.class.getResourceAsStream(path)) {
            check(in != null, "Resource missing: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void checkBinaryRes(String path, byte[] magic) throws Exception {
        try (InputStream in = RuleChecks.class.getResourceAsStream(path)) {
            check(in != null, "Binary resource missing: " + path);
            byte[] data = in.readAllBytes();
            check(data.length >= magic.length, "Binary resource too small: " + path);
            for (int i = 0; i < magic.length; i++) {
                check(data[i] == magic[i], "Invalid magic header in: " + path);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. Geo & Animation JSON 校验
        String geo = readRes("/assets/hulk/geo/entity/hulk.geo.json");
        check(geo.contains("\"format_version\":\"1.12.0\""), "Geo format_version must be 1.12.0");
        for (String bone : new String[]{"root", "pelvis", "torso", "head", "jaw", "arm_L", "arm_R", "hip_L", "hip_R", "shockwave", "pulse_1", "pulse_2", "pulse_3"}) {
            check(geo.contains("\"name\":\"" + bone + "\""), "Geo missing bone: " + bone);
        }

        String anim = readRes("/assets/hulk/animations/entity/hulk.animation.json");
        check(anim.contains("\"format_version\":\"1.8.0\""), "Anim format_version must be 1.8.0");
        for (String name : new String[]{"idle", "walk", "run", "attack", "smash", "jump", "roar"}) {
            check(anim.contains("\"" + name + "\":{"), "Animation missing: " + name);
        }

        // 2. PNG 贴图与 OGG 音效校验
        byte[] pngMagic = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        for (String p : new String[]{
                "/assets/hulk/textures/entity/hulk.png",
                "/assets/hulk/textures/item/buffet_fried_rice.png",
                "/assets/hulk/textures/item/morpher.png",
                "/assets/hulk/textures/item/helmet.png",
                "/assets/hulk/textures/item/chestplate.png",
                "/assets/hulk/textures/item/leggings.png",
                "/assets/hulk/textures/item/boots.png",
                "/assets/hulk/textures/models/armor/hulk_hidden_layer_1.png",
                "/assets/hulk/textures/gui/super_jump.png",
                "/assets/hulk/textures/gui/rage_smash.png",
                "/assets/hulk/textures/gui/hulk_roar.png",
                "/assets/hulk/textures/mob_effect/rage.png"
        }) {
            checkBinaryRes(p, pngMagic);
        }

        byte[] oggMagic = {'O', 'g', 'g', 'S'};
        for (String s : new String[]{"transform", "super_jump", "land_slam", "smash_rage", "roar"}) {
            checkBinaryRes("/assets/hulk/sounds/" + s + ".ogg", oggMagic);
        }

        String zh = readRes("/assets/hulk/lang/zh_cn.json");
        check(zh.contains("自助餐炒饭"), "zh_cn must include 自助餐炒饭");
        check(zh.contains("浩克变身器"), "zh_cn must include 浩克变身器");

        double y=0,x=0,peak=0,vy=pvp.hulk.ability.HulkSkillActions.SUPER_JUMP_VY;
        double vx=pvp.hulk.ability.HulkSkillActions.LEAP_SPEED;
        for(int t=0;t<60;t++){
            y+=vy; x+=vx;
            peak=Math.max(peak,y);
            vy=(vy-.08)*.98;
            vx*=t==0?.546:.91;
            if(y<=0) break;
        }
        check(peak>=4 && peak<=7 && x>=10 && x<=15,"arc "+x+" "+peak);
        check(pvp.hulk.ability.SkillCooldowns.RAGE_SMASH_TICKS==280,"smash cooldown");
        check(pvp.hulk.ability.SkillCooldowns.RAGE_DURATION_TICKS==160,"rage duration");
        for(String icon:new String[]{"super_jump","rage_smash","hulk_roar"})
            checkBinaryRes("/assets/hulk/textures/gui/gamma_"+icon+".png",pngMagic);

        System.out.println("Hulk RuleChecks PASSED (" + passed + " assertions).");
    }
}
