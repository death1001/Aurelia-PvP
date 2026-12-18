"""Run the checked-out bonus policy and actual populateContainer() with deterministic adapter fixtures.
This is not a Minecraft server or a registry test. Uses the real project's JSON pools when present.
"""
from pathlib import Path
import json, re, shutil, tempfile, subprocess, sys
ROOT=Path(__file__).resolve().parents[2]
SRC=ROOT.parent/'pvploot/src/main/java/pvp/pvploot'
CONFIG=ROOT.parents[2]/'config/pvploot/pools'
def extract(text,name):
    m=re.search(r'\b(?:public |private )?static [^{};\n]+ '+name+r'\([^\n]*\) \{',text)
    if not m: raise ValueError(name)
    start=m.start();i=m.end();depth=1
    while depth:
        depth+=(text[i]=='{')-(text[i]=='}');i+=1
    return text[start:i]
source=(SRC/'LootPoolManager.java').read_text(encoding='utf-8')
use=(SRC/'LootChestBlock.java').read_text(encoding='utf-8')
m=re.search(r'if \(be\.getOpenedMatchId\(\) != curMatch\) \{\s*(LootPoolManager\.populateContainer\(tier, be, sl\.random\);\s*be\.setOpenedMatchId\(curMatch\);\s*data\.markOpened\(pos, tier\);)',use)
assert m, 'First-open / persistence guard has changed; re-audit before release.'
assert 'BonusScrollRoll.IDS.contains(itemId)' in source
assert 'openedMatchId = tag.getLong("openedMatchId")' in (SRC/'LootChestBlockEntity.java').read_text(encoding='utf-8')
assert 'tag.putLong("openedMatchId", openedMatchId)' in (SRC/'LootChestBlockEntity.java').read_text(encoding='utf-8')
assert set(['common','rare','legendary'])=={p.stem for p in CONFIG.glob('*.json')}
defs=[]
for code in ['common','rare','legendary']:
    pool=json.loads((CONFIG/(code+'.json')).read_text(encoding='utf8'))
    def vals(rows):
        return 'List.of('+','.join('new PoolItem('+json.dumps(r['item'])+','+str(r.get('weight',10))+','+str(r.get('minCount',1))+','+str(r.get('maxCount',r.get('minCount',1)))+')' for r in rows)+')'
    defs.append('POOLS.put(LootTier.'+code.upper()+',new PoolDef('+str(pool['minRolls'])+','+str(pool['maxRolls'])+','+vals(pool['guaranteed'])+','+vals(pool['entries'])+','+str(sum(r.get('weight',10) for r in pool['entries']))+'));')
pkg='package pvp.pvploot;\nimport java.util.*;\n'
fixture=pkg+'''
enum LootTier {COMMON,RARE,LEGENDARY}
class RandomSource extends Random {RandomSource(long seed){super(seed);}}
record ResourceLocation(String id){}
record Item(String id){}
class Items {static Item AIR=new Item("air");}
class ForgeRegistries {static class ItemsRegistry {boolean missing=false;Item getValue(ResourceLocation k){return missing?Items.AIR:new Item(k.id());}}static ItemsRegistry ITEMS=new ItemsRegistry();}
record ItemStack(Item item,int count){boolean isEmpty(){return item==null||count<1;}}
class Container {ItemStack[] arr;final int n;int saves=0;long opened=-1;Container(int size){n=size;clearContent();}
 void clearContent(){arr=new ItemStack[n];}int getContainerSize(){return n;}
 void setItem(int slot,ItemStack st){if(arr[slot]!=null)throw new AssertionError("overwrite");arr[slot]=st;}
 void setChanged(){saves++;}long getOpenedMatchId(){return opened;}void setOpenedMatchId(long id){opened=id;}
}
class SimLevel {RandomSource random=new RandomSource(9);}class SavedData {int marked;void markOpened(int pos,LootTier tier){marked++;}}
'''
body=pkg+'''class LootPoolManager {
 record PoolItem(String itemId,int weight,int minCount,int maxCount){}
 record PoolDef(int minRolls,int maxRolls,List<PoolItem> guaranteed,List<PoolItem> entries,int totalWeight){}
 static final Map<LootTier,PoolDef> POOLS=new EnumMap<>(LootTier.class);
 static ItemStack buildStack(PoolItem p,RandomSource rng){ int qty=p.minCount()==p.maxCount()?p.minCount():p.minCount()+rng.nextInt(p.maxCount()-p.minCount()+1);return new ItemStack(new Item(p.itemId()),qty);}
 static void reloadAll(){'''+''.join(defs)+'}\n'+extract(source,'populateContainer')+'\n'+extract(source,'pickWeighted')+'\n}'
test=pkg+'''class Test {
 static int checks;
 static void ck(boolean test,String label){if(!test)throw new AssertionError(label);System.out.println("PASS "+label);checks++;}
 static void openGuard(Container be,long curMatch,SimLevel sl,SavedData data,int pos,LootTier tier){
 if (be.getOpenedMatchId() != curMatch) {'''+m.group(1)+'''} }
 public static void main(String[] args){
 final int trials=100000;double previous=0;LootPoolManager.reloadAll();
 for(LootTier t:LootTier.values()){
  int[] counts=new int[4];int total=0;RandomSource rng=new RandomSource(61180+t.ordinal());
  Container box=new Container(27);var d=LootPoolManager.POOLS.get(t);
  for(int n=0;n<trials;n++){
   LootPoolManager.populateContainer(t,box,rng);
   int scrolls=0,ordinary=0;boolean guaranteed=false;
   for(ItemStack e:box.arr)if(e!=null){
    int j=BonusScrollRoll.IDS.indexOf(e.item().id());
    if(j>=0){scrolls++;counts[j]++;if(e.count()!=1)throw new AssertionError("stack");}
    else {ordinary++;if(e.item().id().equals(d.guaranteed().get(0).itemId()))guaranteed=true;}
   }
   if(scrolls>1||!guaranteed||ordinary<d.minRolls()+d.guaranteed().size()||ordinary>d.maxRolls()+d.guaranteed().size())throw new AssertionError("composition");
   total+=scrolls;
  }
  double observed=total/(double)trials,expected=BonusScrollRoll.percent(t)/100d;
  ck(Math.abs(observed-expected)<0.005,t+" observed="+total+"/"+trials+" types="+Arrays.toString(counts)+" (absolute tolerance 0.5 percentage points)");
  ck(observed>previous,t+" rate strictly increasing");previous=observed;
  ck(Arrays.stream(counts).allMatch(x->x>0&&Math.abs(x/(double)trials-expected/4)<0.003),t+" all four appear and composition preserved");
 }
 SimLevel world=new SimLevel();SavedData data=new SavedData();Container chest=new Container(27);
 openGuard(chest,1,world,data,0,LootTier.COMMON);var first=chest.arr;openGuard(chest,1,world,data,0,LootTier.COMMON);
 ck(first==chest.arr&&data.marked==1&&chest.saves==1,"reopening same match no reroll");
 openGuard(chest,2,world,data,0,LootTier.RARE);ck(first!=chest.arr&&data.marked==2,"next match refresh");
 ck(BonusScrollRoll.pick(LootTier.LEGENDARY,false,n->{throw new AssertionError();})==null,"full chest keeps original loot; no RNG spent");
 for(LootTier t:LootTier.values()){
  int pct=BonusScrollRoll.percent(t);
  ck(BonusScrollRoll.pick(t,true,n->n==100?pct-1:0)!=null,"last successful index "+t);
  ck(BonusScrollRoll.pick(t,true,n->pct)==null,"first rejected index "+t);
 }
 ForgeRegistries.ITEMS.missing=true;for(int i=0;i<100;i++)LootPoolManager.populateContainer(LootTier.LEGENDARY,chest,world.random);
 ck(Arrays.stream(chest.arr).filter(Objects::nonNull).noneMatch(e->BonusScrollRoll.IDS.contains(e.item().id())),"optional registry missing: no broken items");
 System.out.println("LOOT_ASSERTIONS="+checks+" SAMPLED_CHESTS="+3*trials);
 }}
'''
with tempfile.TemporaryDirectory() as temp:
    t=Path(temp)
    for name,body in [('Fixtures',fixture),('LootPoolManager',body),('Test',test)]:
        (t/(name+'.java')).write_text(body,encoding='utf-8')
    comp=['javac'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    src=[str(f) for f in t.glob('*.java')]+[str(SRC/'BonusScrollRoll.java')]
    flags=['--release','17','-encoding','UTF-8','-d',temp,*src]
    r=subprocess.run(comp+flags,capture_output=True,text=True)
    if r.returncode and 'release version 17 not supported' in r.stderr:
        subprocess.run(comp+['-source','17','-target','17']+flags[2:],check=True)
    elif r.returncode:sys.exit(r.stderr)
    subprocess.run(['java','-Xmx128m','-ea','-cp',temp,'pvp.pvploot.Test'],check=True)
