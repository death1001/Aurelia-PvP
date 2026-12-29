// Offline migration and invariants for the installed Minecraft pack; never overwrites source pools.
const fs=require('node:fs'), path=require('node:path'), assert=require('node:assert/strict');
const [input,out,tacz]=process.argv.slice(2);
if(!input||!out||!tacz||path.resolve(input)===path.resolve(out)) throw Error('usage: node pair-loot.cjs ORIGINAL_POOLS NEW_OUTPUT TACC_PACK');
const read=p=>JSON.parse(fs.readFileSync(p,'utf8').replace(/^\uFEFF/,''));
const readData=p=>JSON.parse(fs.readFileSync(p,'utf8').replace(/^\uFEFF/,'').replace(/"(?:\\.|[^"\\])*"|\/\/[^\r\n]*|\/\*[\s\S]*?\*\//g,s=>s.startsWith('"')?s:' '));
const sizes={glock_17:24,hk_mp5a5:30,m870:10,ak47:45,m4a1:45,hk416d:45,scar_l:45,sks_tactical:24,ai_awp:12,m700:12,svd:24,scar_h:40,m249:90,pkm:90,rpg7:3,m320:4,minigun:120};
fs.mkdirSync(out,{recursive:true});
const manifest={};
for(const [tier,chance] of Object.entries({common:.25,rare:.45,legendary:.60})){
 const file=path.join(input,tier+'.json'), raw=fs.readFileSync(file,'utf8'), baseline=read(file);
 const parsed=structuredClone(baseline);
 const guns=x=>x.entries[0]?.item==='tacz:modern_kinetic_gun';
 const ammo=x=>x.entries[0]?.item==='tacz:ammo';
 const gp=parsed.bonusGroups.filter(guns);
 assert.equal(gp.length,1); assert.equal(gp[0].chance,chance);
 assert.equal(gp[0].minRolls,1);assert.equal(gp[0].maxRolls,1);
 assert.equal(parsed.bonusGroups.filter(ammo).length,1);
 let changed=raw.replace(/,?\r?\n    \{\r?\n      "_comment": "\[12\. [^\r\n]+\r?\n(?:[\s\S]*?)\r?\n    \}(?=,?\r?\n  \])/,'');
 for(const row of gp[0].entries){
   const [,gun]=/GunId:"tacz:([a-z0-9_]+)"/.exec(row.nbt);
   assert(!(gun in manifest));assert(sizes[gun]>=2);
   const index=readData(path.join(tacz,'index/guns',gun+'.json'));
   const ammoId=readData(path.join(tacz,'data/guns',index.data.split(':')[1]+'.json')).ammo;
   const ai=readData(path.join(tacz,'index/ammo',ammoId.split(':')[1]+'.json'));
   assert(ai.stack_size>0);
   const paired={item:'tacz:ammo_box',nbt:'{AmmoId:"'+ammoId+'",AmmoCount:'+sizes[gun]+',Level:0}'};
   row.paired=paired;
   const lines=changed.split('\n');
   const i=lines.findIndex(l=>l.includes('GunId:\\"tacz:'+gun+'\\"'));
   assert(i>=0); lines[i]=lines[i].replace(/ \}(,?\r?)$/,', '+'"paired": '+JSON.stringify(paired)+' }$1');
   changed=lines.join('\n'); manifest[gun]={tier,ammo:ammoId,count:sizes[gun]};
 }
 parsed.bonusGroups=parsed.bonusGroups.filter(g=>!ammo(g));
 assert.deepEqual(JSON.parse(changed),parsed,'all unrelated loot, metadata, probability and weight must be unchanged');
 fs.writeFileSync(path.join(out,tier+'.json'),changed);
}
assert.equal(Object.keys(manifest).length,17);
console.log(JSON.stringify(manifest,null,2));
