#!/usr/bin/env python3
"""Merge the seven relics into existing Aurelia PvPLoot pools. No network, no overwrites of existing entries."""
import argparse,json,os,tempfile
from pathlib import Path

STONES=("power","space","reality","soul","time","mind")
WEIGHTS={"common":(1,1),"rare":(2,1),"legendary":(3,2)}
def merge(obj,tier,remove=False):
    entries=obj["entries"]
    ids={"infinitygauntlet:"+s+"_stone":WEIGHTS[tier][0] for s in STONES}
    ids["infinitygauntlet:infinity_gauntlet"]=WEIGHTS[tier][1]
    if remove:
        before=len(entries)
        obj["entries"]=[row for row in entries if row.get("item") not in ids]
        return before-len(obj["entries"])
    existing={row.get("item") for row in entries}
    for ident,weight in ids.items():
        if ident not in existing:entries.append(dict(item=ident,weight=weight,minCount=1,maxCount=1))
    return len(set(ids)-existing)
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("pools",type=Path,help="instance/config/pvploot/pools")
    ap.add_argument("--apply",action="store_true",help="default is a no-write preview")
    ap.add_argument("--remove",action="store_true",help="remove only the seven known item IDs")
    args=ap.parse_args()
    planned=[]
    for t in WEIGHTS:
        p=args.pools/(t+".json")
        raw=p.read_text(encoding="utf-8-sig")
        obj=json.loads(raw)
        n=merge(obj,t,args.remove);planned.append((p,obj,n))
    for path,obj,n in planned:
        print(path.name,n,"entries removed" if args.remove else "entries added")
        if args.apply and n:
            raw=path.read_bytes()
            backup=path.with_suffix(".json.before-infinity")
            if not backup.exists():backup.write_bytes(raw)
            with tempfile.NamedTemporaryFile("w",encoding="utf-8",dir=path.parent,delete=False) as fout:
                json.dump(obj,fout,ensure_ascii=False,indent=2);fout.write("\n");tmp=fout.name
            os.replace(tmp,path)
    print("Applied." if args.apply else "Preview only (add --apply to write).")
if __name__=="__main__":main()
