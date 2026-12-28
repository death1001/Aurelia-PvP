// Cloisters. Central lane at x51/158 and inward-facing side arches; no solid door.
for(let x of [56,153]){let f=face('x',x);for(let z=19;z<=139;z++){for(let y=1;y<=9;y++)f(z,y,0,BR);f(z,10,0,Q);if(z%5===0)f(z,11,0,slab('quartz_slab'))}
 for(let z=24;z<=134;z+=10){arch(f,z,4,2,1);if(z<134)pier(x,z+5,9)}
 let side=x<100?-1:1;for(let z=19;z<=139;z++){for(let i=1;i<=9;i++){put(x+side*i,10+Math.floor(i/4),z,i===9?Q:(z%10===4?B:T))}for(let i=2;i<=7;i++)put(x+side*i,0,z,(z%10===4||i===2||i===7)?BR:F)}
 // Crosswalks at each hall. Carve aperture for teaching flow, reframe.
 for(let z of [40,80,120]){arch(f,z,4,2,1);for(let i=-2;i<=2;i++)for(let j=1;j<=3;j++)f(z+i,j,0,0)}}
const court=[62,52,146,106];
box(62,0,52,146,0,106,'smooth_sandstone');
for(let x=62;x<=146;x++)for(let z=52;z<=106;z++){let a=Math.min(x-62,146-x,z-52,106-z);let X=x-104,Z=z-79,r=X*X+Z*Z,az=Math.abs(Z),ax=Math.abs(X);
 let b=a===0?D:a===1?Q:a===3?F:null;if(!b&&((r>100&&r<130)||(r>24&&r<36)))b=A;
 if(!b&&ax+az<=15&&((az<=1&&ax>5)||(ax<=1&&az>5)||(ax===az&&ax<8)))b=JA;
 if(!b&&(X%12===0&&Z%12===0))b='cut_sandstone';if(b)put(x,0,z,b)}
for(let x of [63,145])for(let z of [53,105])put(x,0,z,GL);
function garden(cx,cz){for(let x=cx-13;x<=cx+13;x++)for(let z=cz-6;z<=cz+6;z++){let a=Math.abs(x-cx),b=Math.abs(z-cz);if(a+b>17)continue;let rim=a===13||b===6||a+b===17;put(x,0,z,rim?BR:'moss_block');if(!rim&&a%4===0&&b%3===0)put(x,1,z,((x+z)%2?'blue_orchid':'azure_bluet'))}
 for(let sx of [-8,8]){let x=cx+sx;put(x,1,cz,'flowering_azalea');put(x,2,cz,'oak_leaves[persistent=true]')}
 for(let i=-3;i<=3;i++)for(let j=-2;j<=2;j++){if(Math.abs(i)+Math.abs(j)>4)continue;let x=cx+i,z=cz+j;put(x,0,z,Q);put(x,1,z,Math.abs(i)===3||Math.abs(j)===2||Math.abs(i)+Math.abs(j)===4?slab('quartz_slab'):'water[level=0]')}
 put(cx,1,cz,CH);put(cx,2,cz,PI);put(cx,3,cz,GL);put(cx,4,cz,slab('quartz_slab'))}
for(let x of [76,133])for(let z of [27,129])garden(x,z);
// South ceremonial gate / north exchange gatehouse (walk-in portal dais independent of actual teleport).
for(let north of [true,false]){let z=north?3:156,sg=north?1:-1;let center=104;let f=face('z',z);
 for(let off=-16;off<=16;off++){let ht=20+Math.max(0,5-Math.abs(off));for(let y=1;y<=ht;y++)f(center+off,y,0,y===10||y===19?Q:BR)}
 arch(f,center,6,5,1,0,Q);for(let k of [-10,10])arch(f,center+k,2,8,4,0,Q,true);
 for(let k of [-16,16])tower(center+k,z+sg*5,4,19,north?32:29);
 for(let u=-6;u<=6;u++)for(let dep=1;dep<=5;dep++){if(Math.abs(u)===6)for(let j=1;j<=3;j++)f(center+u,j,sg*dep,PI);f(center+u,17-Math.abs(u),sg*dep,Q)}
 for(let xx=96;xx<=112;xx++)for(let zz=north?1:138;zz<=(north?21:158);zz++)put(xx,0,zz,(xx===96||xx===112)?CH:zz%4===0?Q:'smooth_quartz');
 if(north){for(let k of [-10,10])tower(center+k,16,3,14,26);for(let s of [-1,1])for(let i=0;i<6;i++){let x=center+s*(7-i),yy=6+i;put(x,yy,8,Q);put(x,yy+1,8,GL)}
 for(let x of [97,111]){box(x,1,8,x,5,8,PI);put(x,6,8,CH)}
 for(let k=-4;k<=4;k++){put(center+k,0,9,'cyan_glazed_terracotta');put(center+k,0,10,'polished_diorite')}}
}
// Route labels implemented by colored paving + optional server HUD, NOT block-entity signs.
for(let hh of halls){const {cx,cz,side,accent}=hh;for(let i=0;i<12;i++)for(let j of [-2,2])put(cx+side*(16+i),0,cz+j,accent)}
eval(fs.readFileSync(path.join(__dirname,'detail.cjs'),'utf8'));
const anchors={version:'1.0',dimension:'aurelia:training_ground',origin:[OX,OY+Y0,OZ],selectionCells:[W,H,L],floorY:230,feetY:231,entry:[408.5,231,73.5],northTransition:[408.5,231,-70.5],entryYaw:180,court:{min:[366,231,-27],max:[450,260,27],center:[408.5,231,0.5]},halls:halls.map(h=>({id:h.id,label:h.name,region:{min:[OX+h.cx-15,231,OZ+h.cz-13],max:[OX+h.cx+15,239,OZ+h.cz+13]},mid:[OX+h.cx+.5,231,OZ+h.cz+.5],door:[OX+h.cx+16*h.side+.5,231,OZ+h.cz+.5],aisle:[OX+(h.side===1?51:158)+.5,231,OZ+h.cz+.5],interaction:[OX+h.cx+.5,231,OZ+h.cz+.5],points:h.id==='movement'?[[-10,-10],[-5,-10],[0,-10],[5,-10],[10,-10]].map(([a,b],i)=>[OX+h.cx+a+.5,231+[1,1,2,2,1][i],OZ+h.cz+b+.5]):h.id==='professions'?[-9,-3,3,9].map(s=>[OX+h.cx-13*h.side+.5,233,OZ+h.cz+s+.5]):h.id==='team'?[-7,7].map(s=>[OX+h.cx+.5,231,OZ+h.cz+s+.5]):h.id==='loot'?[-8,8].map(s=>[OX+h.cx+.5,232,OZ+h.cz+s+.5]):[-8,0,8].map(s=>[OX+h.cx-14*h.side+.5,232,OZ+h.cz+s+.5])})),route:['entry','movement','combat','weapon','professions','loot','team','northTransition'],lighting:'No fullbright requirement. Lantern chains, tracery lamps and disabled-combat practice zones.'};
fs.mkdirSync('out',{recursive:true});fs.writeFileSync('out/anchors.json',JSON.stringify(anchors,null,2));
// Verify endpoint accessibility on actual integer grid. Conservative walk graph: 1x2 footprint and solid floor with no doors.
const walk=(x,z)=>{let floor=palette[g(x,0,z)];return floor!=='minecraft:air'&&!floor.includes('water')&&!g(x,1,z)&&!g(x,2,z)};
let seen=new Set(),queue=[[104,152]];for(let q=0;q<queue.length;q++){let [x,z]=queue[q];if(seen.has(x+z*W))continue;seen.add(x+z*W);for(let [u,v] of [[x+1,z],[x-1,z],[x,z+1],[x,z-1]])if(u>=0&&u<W&&v>=0&&v<L&&!seen.has(u+v*W)&&walk(u,v))queue.push([u,v])}
for(let h of anchors.halls)for(let v of ['mid','door','aisle']){let [x,y,z]=h[v];if(!seen.has(Math.floor(x-OX)+Math.floor(z-OZ)*W))throw Error('blocked '+h.id+' '+v)}
if(!seen.has(104+8*W)||!seen.has(104+9*W))throw Error('north unreachable');
for(let x=court[0];x<=court[2];x++)for(let z=court[1];z<=court[3];z++)for(let y=1;y<=43;y++)if(g(x,y,z))throw Error('court not open');
const counts=new Uint32Array(palette.length);for(let v of grid)counts[v]++;
const stats={cells:grid.length,nonAir:grid.length-counts[0],blocks:Object.fromEntries(palette.slice(1).map((p,i)=>[p,counts[i+1]])),reachableFloorCells:seen.size,debug:{}}; 
require('./export.cjs')({W,L,H,Y0,OX,OZ,OY,grid,palette,ix,stats});

require('./map.cjs')({W,L,H,Y0,grid,palette,anchors});