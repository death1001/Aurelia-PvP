package pvp.captainamerica;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** 纯 Java 规则校验：资源齐全 + 审查清单回归校验（防崩溃/防刷/友伤/归属）。 */
public final class RuleChecks {
    static int checks = 0;

    static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError("FAIL: " + msg);
    }

    static String res(String path) throws IOException {
        try (InputStream in = RuleChecks.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String src(String path) throws IOException {
        File f = new File("src/main/java/pvp/captainamerica/" + path);
        return f.isFile() ? Files.readString(f.toPath(), StandardCharsets.UTF_8) : null;
    }

    public static void main(String[] args) throws Exception {
        // 资源
        for (String item : new String[]{"morpher", "ration", "shield", "helmet", "chestplate",
                "leggings", "boots", "spawn_egg"}) {
            String m = res("assets/captainamerica/models/item/" + item + ".json");
            check(m != null && m.contains("parent"), "item model exists: " + item);
        }
        check(res("assets/captainamerica/textures/item/shield.png") != null, "shield pixel texture bundled");
        check(res("assets/captainamerica/textures/entity/captain_shield.png") != null, "shield entity texture bundled");
        check(res("assets/captainamerica/geo/entity/captain_shield.json") != null, "shield geo bundled");
        check(res("assets/captainamerica/animations/entity/captain_shield.json") != null, "shield anim bundled");
        String geo = res("assets/captainamerica/geo/entity/captain_america.json");
        check(geo != null && geo.contains("geometry.captain_america"), "entity geo bundled");
        String anim = res("assets/captainamerica/animations/entity/captain_america.json");
        check(anim != null && anim.contains("attack"), "entity attack animation bundled");
        check(res("assets/captainamerica/geo/item/captainamerica_armor.json") != null, "armor geo bundled");
        for (String icon : new String[]{"rush", "parry", "rally", "shield_throw", "shield_wall", "shield_bounce"}) {
            check(res("assets/captainamerica/textures/gui/" + icon + ".png") != null, "skill icon bundled: " + icon);
        }

        // 冷却（服务端 NBT）
        String cd = src("ability/SkillCooldowns.java");
        check(cd != null && cd.contains("RUSH_TICKS = 6 * 20"), "V rush 6s");
        check(cd.contains("PARRY_TICKS = 7 * 20"), "B parry 7s");
        check(cd.contains("RALLY_TICKS = 30 * 20"), "R rally 30s");
        check(cd.contains("THROW_TICKS = 6 * 20"), "Z throw 6s");
        check(cd.contains("WALL_TICKS = 14 * 20"), "X wall 14s");
        check(cd.contains("BOUNCE_TICKS = 16 * 20"), "C bounce 16s");
        check(cd.contains("PlayerEvent.Clone"), "cooldowns survive death");

        // 生物逻辑与审查规范
        String ent = src("entity/CaptainAmericaEntity.java");
        check(ent != null && ent.contains("Attributes.ATTACK_DAMAGE, 5.0D"), "NPC has ATTACK_DAMAGE (no melee crash)");
        check(ent.contains("new MeleeAttackGoal"), "NPC melee goal registered");
        check(ent.contains("throwTimer = 60") && ent.contains("dist > 4.5D"), "NPC throws shield at distant target");
        check(ent.contains("AllyCheck.isFriendly"), "NPC friend-fire filter");
        check(ent.contains("!isPlayerControlled()"), "NPC skills never run on shadow entity");
        check(ent.contains("triggerAnim(\"emotes\", name)"), "NPC emote is animation-only");

        String proj = src("entity/CaptainShieldProjectile.java");
        check(proj != null && proj.contains("MODE_THROW") && proj.contains("MODE_BOUNCE"), "shield projectile modes");
        check(proj.contains("mob.canAttack(candidate)"), "projectile applies NPC friend-fire filter");
        check(proj.contains("damageSources().thrown(this, shooter)"), "projectile damage bound to shooter");
        check(proj.contains("invulnerableTime = 0"), "NPC retains original i-frame handling");
        check(proj.contains("hitIds"), "projectile dedupes per target");
        check(proj.contains("setPos(position().add(getDeltaMovement()))"), "returning shield actually moves");
        check(proj.contains("setCarriedStack") && proj.contains("carriedStack.copy()")
                && !proj.contains("new ItemStack(CaptainAmericaMod.SHIELD.get())"),
                "return/drop gives back original bound shield only");
        check(proj.contains("matchesSession") && proj.contains("sp.inventoryMenu.broadcastChanges()"),
                "bound shield never dropped as swallowed ItemEntity and syncs on return");

        String body = src("ability/BodySkills.java");
        check(body != null && body.contains("damageSources().playerAttack(p)"), "body skills bind attacker");
        check(body.contains("AllyCheck.isFriendly"), "body skills filter allies");
        check(body.contains("前方障碍物阻挡"), "rush blocked by solid wall");
        check(body.contains("new Vec3(view.x, 0.0D, view.z)") && body.contains("noCollision(p,next)"),
                "rush is horizontal and checks foot/body/head blocks");
        check(body.contains("refundHalf") && body.contains("CaptainAmericaAbilities.syncClassSkills(p)"),
                "untriggered parry refunds half cooldown and syncs HUD");

        String shield = src("ability/ShieldSkills.java");
        check(shield != null && shield.contains("held.is(CaptainAmericaMod.SHIELD.get())"),
                "shield skills require holding shield");
        check(shield.contains("CaptainAmericaArmor.valid(p, CaptainAmericaAbilities.getSessionToken(p))"),
                "shield skills validate armor session token");
        check(shield.contains("src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile"),
                "wall blocks projectiles");
        check(shield.contains("CaptainAmericaAbilities.wallProtects(target)"), "wall protects allies");

        String keys = src("client/ShieldKeys.java");
        check(keys != null && keys.contains("GLFW.GLFW_KEY_Z") && keys.contains("GLFW.GLFW_KEY_X")
                && keys.contains("GLFW.GLFW_KEY_C"), "Z/X/C keys registered");
        check(keys.contains("ClientAbilityState.localTransformed()"), "shield keys only while transformed");
        check(keys.contains("new ShieldSkillPacket(i + 1)"), "shield keys send C2S packet");
        check(keys.contains("setCooldowns") && !keys.contains("CLIENT_CD[i] = COOLDOWN_SECONDS[i] * 20"),
                "client HUD cooldown synced from server");

        String armor = src("item/CaptainAmericaArmor.java");
        check(armor != null && armor.contains("putBoolean(\"Unbreakable\", true)"), "bound armor unbreakable");
        check(armor.contains("new ItemStack(CaptainAmericaMod.SHIELD.get())"), "transform grants shield");
        check(armor.contains("devices == 1 && shields <= 1"), "TOKEN anti-dupe covers shield");
        check(armor.contains("CaptainShieldProjectile.class") && armor.contains("proj.discard()"),
                "stop destroys in-flight shields");
        check(armor.contains("s.getItem() instanceof CaptainShieldItem") && armor.contains("onItemToss"),
                "onItemToss returns bound shield instead of deleting it");
        check(!armor.contains("钢铁侠"), "no ironman comment residue");
        String net = src("network/ModPackets.java");
        check(net != null && net.contains("PROTOCOL = \"4\""), "ModPackets protocol bumped after adding CapVfxPacket");
        String abilities = src("ability/CaptainAmericaAbilities.java");
        check(abilities != null && abilities.contains("caster.level() != target.level()"),
                "wall protection checks same dimension");
        check(abilities.contains("\"captainamerica:textures/gui/rush.png\"")
                && abilities.contains("\"captainamerica:textures/gui/parry.png\"")
                && abilities.contains("\"captainamerica:textures/gui/rally.png\""),
                "body skill icons wired to ClassSkillsAPI");
        check(keys.contains("textures/gui/shield_throw.png") && keys.contains("g.blit("),
                "shield HUD renders custom skill icons");
        java.nio.file.Path csClient = new File("../classskills/src/main/java/pvp/classskills/ClassSkillsClient.java").toPath();
        check(Files.isRegularFile(csClient) && Files.readString(csClient, StandardCharsets.UTF_8)
                .contains("case \"captainamerica\""), "classskills registers captainamerica title and color");
        String cmd = src("CaptainAmericaCommands.java");
        check(cmd.contains("src.hasPermission(2)"), "debug command requires OP");
        String compat = src("compat/EpicFightCompat.java");
        check(compat != null && compat.contains("EpicFightCapabilities"), "EpicFight weapon capability bridge");
        String toml = res("META-INF/mods.toml");
        check(toml != null && toml.contains("modId=\"epicfight\"") && toml.contains("mandatory=false"),
                "EpicFight optional dependency declared");

        String readme = new String(Files.readAllBytes(new File("README.md").toPath()), StandardCharsets.UTF_8);
        check(readme.contains("美国队长") && !readme.contains("钢铁侠"), "README describes captain america");

        String fx = src("ability/CaptainAmericaFx.java");
        check(fx != null && fx.contains("tickWallBarrier") && fx.contains("playParryCounter")
                && fx.contains("tickShieldTrail"), "CaptainAmericaFx provides barrier/parry/shield VFX and SFX");
        check(abilities.contains("CaptainAmericaFx.tickWallBarrier"), "wall barrier renders visible dome");
        check(res("assets/captainamerica/textures/entity/captain_shield_glowmask.png") != null,
                "shield glowmask bundled");
        check(res("assets/captainamerica/textures/vfx/cap_vfx.png") != null,
                "CaptainAmerica 4x4 VFX atlas bundled");
        check(src("client/CaptainShieldRenderer.java").contains("AutoGlowingGeoLayer")
                && src("client/CaptainShieldRenderer.java").contains("Axis.XP.rotationDegrees(82.0F)"),
                "CaptainShieldRenderer uses AutoGlowingGeoLayer and flat horizontal spin");
        check(!proj.contains("setYRot(getYRot() + 18.0F)"),
                "shield projectile no longer double-axis tumbles on client");
        check(src("client/CapVfxClient.java") != null
                && src("client/CapDraw.java") != null
                && src("network/CapVfxPacket.java") != null,
                "Client S2C VFX renderer pipeline present");
        String efShield = res("data/captainamerica/capabilities/weapons/shield.json");
        check(efShield != null && efShield.contains("epicfight:sword"),
                "EpicFight weapon capability datapack bundled for shield");

        System.out.println("RuleChecks: " + checks + " checks passed");
    }
}
