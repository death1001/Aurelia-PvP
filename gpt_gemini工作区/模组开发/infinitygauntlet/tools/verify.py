#!/usr/bin/env python3
"""Release sanity checks (stdlib only). Not a substitute for Forge GameTest or client QA."""
import argparse,importlib.util,json,pathlib,struct,zipfile,zlib,hashlib
root=pathlib.Path(__file__).resolve().parents[1]
ap=argparse.ArgumentParser()
ap.add_argument("--jar",type=pathlib.Path,default=root/"build/libs/infinitygauntlet-1.0.0.jar")
ap.add_argument("--pools",type=pathlib.Path,default=root.parents[2]/"config/pvploot/pools")
a=ap.parse_args(); base="assets/infinitygauntlet/"
names=["infinity_gauntlet"]+[s+"_stone" for s in ("power","space","reality","soul","time","mind")]
def png(raw,size):
    assert raw.startswith(b"\x89PNG\r\n\x1a\n")
    assert struct.unpack(">IIBB",raw[16:26])==(size,size,8,6),"dimensions or RGBA"
    pos=8
    while pos<len(raw):
        n=struct.unpack(">I",raw[pos:pos+4])[0]
        chunk=raw[pos+4:pos+8+n]
        assert zlib.crc32(chunk)&0xffffffff==struct.unpack(">I",raw[pos+8+n:pos+12+n])[0]
        pos+=n+12
    assert pos==len(raw)
with zipfile.ZipFile(a.jar) as jar:
    assert jar.testzip() is None
    entries=jar.namelist()
    assert not any("GameChecks" in i or "RuleTests" in i or "battleTest" in i for i in entries)
    assert all(struct.unpack(">H",jar.read(i)[6:8])[0]==61 for i in entries if i.endswith(".class"))
    lang=[json.loads(jar.read(base+"lang/"+s+".json")) for s in ("zh_cn","en_us")]
    assert lang[0].keys()==lang[1].keys()
    for name in names:
        assert json.loads(jar.read(base+"models/item/"+name+".json"))["textures"]["layer0"]=="infinitygauntlet:item/"+name
        png(jar.read(base+"textures/item/"+name+".png"),32)
        key="item.infinitygauntlet."+name
        assert all(words[key] and words[key+".hint"] for words in lang)
    png(jar.read(base+"textures/item/gauntlet_metal.png"),64)
    glove=json.loads(jar.read(base+"models/item/infinity_gauntlet.json"))
    assert glove["textures"]["metal"]=="infinitygauntlet:item/gauntlet_metal"
    assert glove["elements"] and all(all(-16<=a<b<=32 for a,b in zip(part["from"],part["to"])) for part in glove["elements"])
    assert all(view+"_"+hand in glove["display"] for view in ("firstperson","thirdperson") for hand in ("lefthand","righthand"))
    assert "infinitygauntlet:infinity_gauntlet" in json.loads(jar.read("data/pvp_skills/tags/items/weapons.json"))["values"]
    png(jar.read(base+"textures/entity/reality_wall.png"),64)
    assert json.loads(jar.read("data/forge/loot_modifiers/global_loot_modifiers.json"))["replace"] is False
    assert json.loads(jar.read("data/infinitygauntlet/loot_modifiers/chest_relic.json"))["type"]=="infinitygauntlet:chest_relic"
    print("PASS reobf archive CRC, Java 17 class files, seven models, 3D gauntlet, weapon tag, nine RGBA textures, both languages, additive loot codec, no test fixture")
spec=importlib.util.spec_from_file_location("merge_loot",root/"tools/merge_loot.py")
merge=importlib.util.module_from_spec(spec);spec.loader.exec_module(merge)
prob=[]
for tier in merge.WEIGHTS:
    obj=json.loads((a.pools/(tier+".json")).read_text())
    keep=json.loads(json.dumps(obj));rows=obj["entries"];assert merge.merge(obj,tier)==0
    ids={n["item"]:n["weight"] for n in rows if n["item"].startswith("infinitygauntlet:")}
    assert sorted(ids)==sorted(["infinitygauntlet:"+x for x in names]) and sum(row["item"].startswith("infinitygauntlet:") for row in rows)==7
    total=sum(e["weight"] for e in rows);prob.append(sum(ids.values())/total)
    assert merge.merge(obj,tier,True)==7 and merge.merge(obj,tier)==7 and obj==keep
    print("PASS",tier,"exactly seven separate entries; probability per weighted roll",round(prob[-1],4))
assert prob==sorted(prob) and len(set(prob))==3
print("SHA256",hashlib.sha256(a.jar.read_bytes()).hexdigest())
