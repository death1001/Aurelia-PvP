# -*- coding: utf-8 -*-
"""从 captainamerica 工程迁移生成 captainamerica 骨架（仅源码与资源，不含 build/run）。"""
import os, shutil, re

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(BASE, "captainamerica")
DST = os.path.join(BASE, "captainamerica")

def copy_tree(src, dst):
    for root, dirs, files in os.walk(src):
        dirs[:] = [d for d in dirs if d not in ("build", "run", ".gradle")]
        rel = os.path.relpath(root, src)
        out = dst if rel == "." else os.path.join(dst, rel)
        os.makedirs(out, exist_ok=True)
        for f in files:
            if f.startswith("_") and f.endswith(".log"):
                continue
            shutil.copy2(os.path.join(root, f), os.path.join(out, f))

copy_tree(SRC, DST)

# 删除 captainamerica 特有的类与资源
DROP = [
    "src/main/java/pvp/captainamerica/ability/CaptainAmericaAbilities.java",
    "src/main/java/pvp/captainamerica/ability/SkillActions.java",
    "src/main/java/pvp/captainamerica/ability/SkillCooldowns.java",
    "src/main/java/pvp/captainamerica/client/KeyBindings.java",
    "src/main/java/pvp/captainamerica/client/MicroMissileModel.java",
    "src/main/java/pvp/captainamerica/client/MicroMissileRenderer.java",
    "src/main/java/pvp/captainamerica/client/RepulsorBoltModel.java",
    "src/main/java/pvp/captainamerica/client/RepulsorBoltRenderer.java",
    "src/main/java/pvp/captainamerica/entity/LaserDisc.java",
    "src/main/java/pvp/captainamerica/entity/MicroMissile.java",
    "src/main/java/pvp/captainamerica/entity/RepulsorBolt.java",
    "src/main/java/pvp/captainamerica/network/SuperJumpPacket.java",
    "src/main/java/pvp/captainamerica/network/PalmLaserPacket.java",
    "src/main/java/pvp/captainamerica/network/FlightControlPacket.java",
    "src/main/java/pvp/captainamerica/client/ClientInteractHandler.java",
    "src/main/java/pvp/captainamerica/CaptainAmericaCommands.java",
    "src/main/java/pvp/captainamerica/entity/CaptainAmericaEntity.java",
    "src/main/java/pvp/captainamerica/item/CaptainAmericaArmor.java",
    "src/main/java/pvp/captainamerica/client/CaptainAmericaArmorModel.java",
    "src/main/java/pvp/captainamerica/client/CaptainAmericaArmorRenderer.java",
    "src/main/java/pvp/captainamerica/client/CaptainAmericaRenderer.java",
    "src/main/java/pvp/captainamerica/entity/CaptainAmericaModel.java",
    "src/main/java/pvp/captainamerica/item/CaptainAmericaArmorItem.java",
    "src/main/java/pvp/captainamerica/item/CaptainAmericaArmorMaterial.java",
    "src/main/java/pvp/captainamerica/item/MorpherItem.java",
    "src/test/java/pvp/captainamerica/RuleChecks.java",
    "src/gameTest/java/pvp/captainamerica/WorldChecks.java",
    "README.md",
]
for rel in DROP:
    p = os.path.join(DST, rel)
    if os.path.exists(p): os.remove(p)

# 资产中删除 captainamerica 专有资源
for root, dirs, files in os.walk(os.path.join(DST, "src/main/resources")):
    for f in files:
        if any(k in f for k in ("laser_bolt", "micro_missile")):
            os.remove(os.path.join(root, f))
    dirs[:] = [d for d in dirs if d not in ("laser_bolt", "micro_missile")]

# 移动目录结构：pvp/captainamerica -> pvp/captainamerica, assets/captainamerica -> assets/captainamerica
for sub in ("src/main/java/pvp", "src/test/java/pvp", "src/gameTest/java/pvp"):
    old = os.path.join(DST, sub, "captainamerica")
    new = os.path.join(DST, sub, "captainamerica")
    if os.path.isdir(old): os.rename(old, new)
for sub in ("src/main/resources/assets", "src/gameTest/resources/data", "src/gameTest/resources/gameteststructures"):
    old = os.path.join(DST, sub, "captainamerica")
    new = os.path.join(DST, sub, "captainamerica")
    if os.path.isdir(old): os.rename(old, new)

# 重命名文件里的 CaptainAmerica -> CaptainAmerica
rename_map = {
    "CaptainAmericaMod.java": "CaptainAmericaMod.java",
    "CaptainAmericaCommands.java": "CaptainAmericaCommands.java",
    "CaptainAmericaEntity.java": "CaptainAmericaEntity.java",
    "CaptainAmericaModel.java": "CaptainAmericaModel.java",
    "CaptainAmericaRenderer.java": "CaptainAmericaRenderer.java",
    "CaptainAmericaArmor.java": "CaptainAmericaArmor.java",
    "CaptainAmericaArmorItem.java": "CaptainAmericaArmorItem.java",
    "CaptainAmericaArmorMaterial.java": "CaptainAmericaArmorMaterial.java",
    "CaptainAmericaArmorModel.java": "CaptainAmericaArmorModel.java",
    "CaptainAmericaArmorRenderer.java": "CaptainAmericaArmorRenderer.java",
    "MorpherItem.java": "MorpherItem.java",
    "RationItem.java": "RationItem.java",
    "energy.json": "ration.json",
    "energy.png": "ration.png",
    "energy.png.mcmeta": "ration.png.mcmeta",
    "morpher.json": "morpher.json",
    "morpher.png": "morpher.png",
    "captainamerica.mixins.json": "captainamerica.mixins.json",
    "captainamerica.entity.json": "captainamerica.entity.json",
    "captainamerica_armor.json": "captainamerica_armor.json",
    "captainamerica.png": "captain_america.png",
    "captainamerica.json": "captain_america.json",
    "captain_america_smoke.snbt": "captain_america_smoke.snbt",
}
for root, dirs, files in os.walk(DST):
    for f in files:
        if f in rename_map:
            os.rename(os.path.join(root, f), os.path.join(root, rename_map[f]))

# 全文替换标识符与资源名
subs = [
    ("pvp.captainamerica", "pvp.captainamerica"),
    ("assets/captainamerica", "assets/captainamerica"),
    ("data/captainamerica", "data/captainamerica"),
    ("captain_america_smoke", "captain_america_smoke"),
    ("CaptainAmericaArmorItem", "CaptainAmericaArmorItem"),
    ("CaptainAmericaArmorMaterial", "CaptainAmericaArmorMaterial"),
    ("CaptainAmericaArmorModel", "CaptainAmericaArmorModel"),
    ("CaptainAmericaArmorRenderer", "CaptainAmericaArmorRenderer"),
    ("CaptainAmericaArmor", "CaptainAmericaArmor"),
    ("CaptainAmericaEntity", "CaptainAmericaEntity"),
    ("CaptainAmericaRenderer", "CaptainAmericaRenderer"),
    ("CaptainAmericaModel", "CaptainAmericaModel"),
    ("CaptainAmericaAbilities", "CaptainAmericaAbilities"),
    ("CaptainAmericaMod", "CaptainAmericaMod"),
    ("CaptainAmericaCommands", "CaptainAmericaCommands"),
    ("captainamerica_armor", "captainamerica_armor"),
    ("captainamerica_layer_1", "captainamerica_layer_1"),
    ("captainamerica_layer_2", "captainamerica_layer_2"),
    ("captainamerica:", "captainamerica:"),
    ("captainamerica.mixins.json", "captainamerica.mixins.json"),
    ("MorpherItem", "MorpherItem"),
    ("RationItem", "RationItem"),
    ("RATION", "RATION"),
    ("captainamerica_locked_morpher", "captainamerica_locked_morpher"),
    ("captainamerica_bound", "captainamerica_bound"),
    ("captainamerica_session", "captainamerica_session"),
    ("captainamerica_cd_", "captainamerica_cd_"),
    ("morpher", "morpher"),
    ("ration_effect", "ration_effect"),
    ("\"captainamerica\"", "\"captainamerica\""),
    ("'captainamerica'", "'captainamerica'"),
    ("captainamerica-1.0.0.jar", "captainamerica-1.0.0.jar"),
    ("version = '1.0.0'", "version = '1.0.0'"),
    ("CaptainAmerica", "CaptainAmerica"),
    ("captainamerica", "captainamerica"),
]
for root, dirs, files in os.walk(DST):
    for f in files:
        p = os.path.join(root, f)
        try:
            s = open(p, encoding="utf-8").read()
        except (UnicodeDecodeError, OSError):
            continue
        o = s
        for a, b in subs:
            s = s.replace(a, b)
        if s != o:
            open(p, "w", encoding="utf-8").write(s)

# 修正 mods.toml 与 build.gradle 显示名
p = os.path.join(DST, "src/main/resources/META-INF/mods.toml")
s = open(p, encoding="utf-8").read()
s = s.replace('version="1.2.0"', 'version="1.0.0"')
s = s.replace('displayName="CaptainAmerica | CaptainAmerica"', 'displayName="美国队长 | Captain America"')
s = s.replace('钢铁侠生物 NPC 与玩家变身盔甲，含喷气飞行、蓝色激光、旋转激光与微型导弹齐射。Powered by GeckoLib & ClassSkills.',
              '美国队长生物 NPC 与玩家变身盔甲，含 V/B/R 身体技与史诗战斗振金盾牌 Z/X/C 技能。Powered by GeckoLib & ClassSkills & EpicFight.')
open(p, "w", encoding="utf-8").write(s)

print("migrated skeleton ->", DST)
