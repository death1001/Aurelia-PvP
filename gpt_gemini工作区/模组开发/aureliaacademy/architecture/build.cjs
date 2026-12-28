'use strict';
// Whitecourt Academy: integer voxel authoring. x/z local; y measured from floor block 230.
const fs=require('node:fs'), path=require('node:path'), zlib=require('node:zlib');
const W=210,L=160,H=66,Y0=-22,OX=304,OZ=-79,OY=230;
const grid=new Uint16Array(W*L*H), palette=['minecraft:air'], ids=new Map([[palette[0],0]]);
function id(s){if(typeof s==='number')return s;if(!s.includes(':'))s='minecraft:'+s;if(!ids.has(s)){ids.set(s,palette.length);palette.push(s)}return ids.get(s)}
const ix=(x,y,z)=>((y-Y0)*L+z)*W+x, valid=(x,y,z)=>x>=0&&x<W&&z>=0&&z<L&&y>=Y0&&y<Y0+H;
function put(x,y,z,b){if(!valid(x,y,z))throw Error('bounds '+[x,y,z]);grid[ix(x,y,z)]=id(b)}
function g(x,y,z){return valid(x,y,z)?grid[ix(x,y,z)]:0}
function box(x,y,z,X,Y,Z,b){b=id(b);if(x>X||y>Y||z>Z)return;if(!valid(x,y,z)||!valid(X,Y,Z))throw Error('box bounds '+[x,y,z,X,Y,Z]);for(let j=y;j<=Y;j++)for(let k=z;k<=Z;k++)grid.fill(b,ix(x,j,k),ix(X,j,k)+1)}
const Q='smooth_quartz', BR='quartz_bricks', PI='quartz_pillar',CH='chiseled_quartz_block', C='calcite',D='polished_deepslate',B='deepslate_bricks',T='deepslate_tiles',GR='gray_terracotta', N='light_gray_concrete',F='polished_diorite',A='polished_andesite',G='gilded_blackstone', U='blue_terracotta', I='light_blue_terracotta', GL='sea_lantern',JA='cut_copper', WO='dark_oak_planks';
const slab=b=>b+'[type=bottom,waterlogged=false]', st=(b,f)=>b+'[facing='+f+',half=bottom,shape=straight,waterlogged=false]';
function hash(x,z){let a=Math.imul(x+127,0x168147d)^Math.imul(z+367,0x165667b1);a=Math.imul(a^(a>>>16),0x27d4eb2d);return (a^(a>>>15))>>>0}
function oct(x,z){return Math.max(Math.abs(x),Math.abs(z),Math.ceil((Math.abs(x)+Math.abs(z))*.72))}
for(let z=0;z<L;z++)for(let x=0;x<W;x++){let e=Math.min(x,209-x,z,159-z), corner=Math.min(x,209-x)+Math.min(z,159-z);if(corner<8)continue;
 const r=hash(x>>2,z>>2),d=Math.min(21,5+Math.floor(Math.min(e,18)*.49)+Math.floor((Math.sin(x*.19)+Math.cos(z*.25)+2)*1.35)+(r%4));
 for(let y=-d;y<=0;y++){let b=y===0?((x%12===0||z%12===0)?F:'smooth_stone'):y===-1?BR:y===-2?D:y===-3?F:y<-d+2?B:'stone_bricks';if(y<-3&&e>2&&e<8&&r%5===0)b='andesite';put(x,y,z,b)}}
function pier(x,z,h){box(x-1,0,z-1,x+1,1,z+1,BR);put(x,2,z,CH);box(x,3,z,x,h-2,z,PI);put(x,h-1,z,CH);box(x-1,h,z-1,x+1,h,z+1,Q)}
// Oriented face maps horizontal u and perpendicular depth v onto X/Z.
function face(axis,k){return (u,y,v,b)=>axis==='x'?put(k+v,y,u,b):put(u,y,k+v,b)}
// Pointed two-centre opening; jambs rise into a structured, stepped archivolt.
function arch(fn,c,r,spring,base,dep=0,trim=Q,glass=false){let last=0;for(let dx=-r;dx<=r;dx++){let roof=spring+Math.round(Math.sqrt(Math.max(0,4*r*r-(Math.abs(dx)+r)**2)));if(Math.abs(dx)===r){for(let j=base;j<roof;j++)fn(c+dx,j,dep,PI)}
 else for(let j=base;j<roof;j++)fn(c+dx,j,dep,glass?(dx===0&&j>spring-1?PI:'light_blue_stained_glass'):0);
 fn(c+dx,roof,dep,trim);if(dx===0)fn(c+dx,roof+1,dep,CH);last=roof}}
function band(axis,k,from,to,y,b){for(let u=from;u<=to;u++)face(axis,k)(u,y,0,b)}
function cren(fn,a,b,y){for(let u=a;u<=b;u++){fn(u,y,0,BR);if((u-a)%4<2){fn(u,y+1,0,Q);fn(u,y+2,0,slab('smooth_quartz_slab'))}}}
function perimeter(axis,k,a,b){let f=face(axis,k);for(let u=a;u<=b;u++){for(let y=1;y<=10;y++)f(u,y,0,y===2||y===8?Q:BR);f(u,9,0,CH);if((u-a)%8===4){f(u,5,0,'blue_stained_glass');f(u,6,0,'light_blue_stained_glass')}}cren(f,a,b,11);for(let u=a+4;u<=b-3;u+=12){let x=axis==='x'?k:u,z=axis==='x'?u:k;pier(x,z,11)}}
perimeter('x',3,12,147);perimeter('x',206,12,147);perimeter('z',3,12,197);perimeter('z',156,12,197);
function tower(cx,cz,r,body,peak,roof=true){for(let z=-r;z<=r;z++)for(let x=-r;x<=r;x++){let d=oct(x,z);if(d>r)continue;
 for(let y=1;y<=body;y++){let ring=d>=r-(y<=3||y===body-2?1:0);if(!ring&&y!==body&&y!==1)continue;let b=(y===2||y===6||y===body-2)?Q:(x%3===0&&z%3===0?PI:BR);if((x===0||z===0)&&d===r&&((y>=8&&y<=11)||(y>=16&&y<=18)))b='cyan_stained_glass';put(cx+x,y,cz+z,b)}
 if(d===r&&(Math.abs(x)+Math.abs(z))%4<2){put(cx+x,body+1,cz+z,Q);put(cx+x,body+2,cz+z,slab('quartz_slab'))}}
 if(roof)for(let y=body+1;y<peak;y++){let R=Math.max(0,Math.round((r-2)*(1-(y-body-1)/(peak-body-1))));for(let x=-R;x<=R;x++)for(let z=-R;z<=R;z++)if(oct(x,z)<=R)put(cx+x,y,cz+z,oct(x,z)===R&&((x===0||z===0)||Math.abs(x)===Math.abs(z))?D:(y%5===0?B:T))}
 put(cx,peak,cz,JA);if(peak+1<=43)put(cx,peak+1,cz,'lightning_rod[facing=up,powered=false,waterlogged=false]')}
for(let x of [9,200])for(let z of [9,150])tower(x,z,8,22,39);
const halls=[
 {id:'movement',name:'步法庭',cx:29,cz:120,side:1,accent:'green_terracotta'},
 {id:'combat',name:'格斗堂',cx:29,cz:80,side:1,accent:'red_terracotta'},
 {id:'weapon',name:'兵器廊',cx:29,cz:40,side:1,accent:'blue_terracotta'},
 {id:'professions',name:'四职议厅',cx:180,cz:40,side:-1,accent:'purple_terracotta'},
 {id:'loot',name:'补给工坊',cx:180,cz:80,side:-1,accent:'yellow_terracotta'},
 {id:'team',name:'战前集结厅',cx:180,cz:120,side:-1,accent:'cyan_terracotta'}];
function buildHall(h){let {cx,cz,side,accent}=h,dx=16,dz=14;let xf=cx+dx*side,back=cx-dx*side;
 box(cx-dx,0,cz-dz,cx+dx,0,cz+dz,WO);
 for(let x=cx-dx;x<=cx+dx;x++){for(let zz of [-dz,dz]){let f=face('z',cz+zz);for(let y=1;y<=9;y++)f(x,y,0,y===1||y===8?Q:BR)}}
 for(let zz of [-dz,dz]){let f=face('z',cz+zz);for(let xx of [cx-10,cx,cx+10])arch(f,xx,3,3,2,0,Q,true)}
 for(let xx of [xf,back]){let f=face('x',xx);for(let u=-dz;u<=dz;u++){let height=9+Math.floor((dz-Math.abs(u))*.69);for(let y=1;y<=height;y++)f(cz+u,y,0,y===1||y===9?Q:BR)}
  if(xx===xf){arch(f,cz,4,4,1);for(let a of [-9,9])arch(f,cz+a,2,4,2,0,Q,true);for(let a of [-6,6])pier(xx,cz+a,10);for(let k=-2;k<=2;k++){f(cz+k,13,0,'blue_stained_glass');f(cz+k,14,0,accent)}f(cz,15,0,GL);f(cz,16,0,CH)}
  else {for(let a of [-8,0,8])arch(f,cz+a,3,4,2,0,Q,true)}}
 for(let x=cx-dx-1;x<=cx+dx+1;x++){for(let off=-dz-1;off<=dz+1;off++){let ht=10+Math.floor((dz+1-Math.abs(off))*.69);let b=off===0?D:(x===cx-dx-1||x===cx+dx+1)?Q:(Math.abs(off)%7===0?B:Math.abs(off)%4===1?'blue_terracotta':T);
 if(off!==0&&Math.floor((dz+2-Math.abs(off))*.69)>Math.floor((dz+1-Math.abs(off))*.69)&&b===T)b=st('deepslate_tile_stairs',off>0?'north':'south');put(x,ht,cz+off,b);
 if(off===0&&(x-cx)%8===0)put(x,ht+1,cz,D)}}
 for(let a of [-1,1])for(let off of [-10,0,10]){let px=cx+off,pz=cz+a*(dz+1);box(px,1,pz,px,7,pz,PI);put(px,8,pz,CH)}
 for(let x=cx-13;x<=cx+13;x++){if(x===cx||x%4===0){put(x,0,cz-3,accent);put(x,0,cz+3,accent)}}
 for(let off of [-7,7]){let xx=cx+off;for(let y=12;y<=18;y++)put(xx,y,cz,'chain[axis=y,waterlogged=false]');put(xx,11,cz,'lantern[hanging=true,waterlogged=false]')}
 // Runtime targets and prompts are separate from these passive silhouettes.
 if(h.id==='movement'){[1,1,2,2,1].forEach((ht,i)=>box(cx-10+i*5,1,cz-10,cx-8+i*5,ht,cz-8,'moss_block'));box(cx-12,0,cz-11,cx+12,0,cz-6,'green_wool')}
 if(h.id==='combat'||h.id==='weapon'){for(let k of [-8,0,8]){let t=back+side*2;put(t,1,cz+k,'stripped_spruce_log');put(t,2,cz+k,'target');put(t,3,cz+k,slab('spruce_slab'));put(t+side*5,0,cz+k,'chiseled_quartz_block')}}
 if(h.id==='professions'){for(let i=0;i<4;i++){let z=cz-9+6*i,x=back+side*3;box(x-1,0,z-1,x+1,0,z+1,['red','blue','yellow','green'][i]+'_glazed_terracotta');put(x,1,z,CH);put(x,2,z,slab('smooth_quartz_slab'))}}
 if(h.id==='loot'){for(let z of [cz-8,cz+8]){box(cx-7,1,z,cx+7,1,z,WO);box(cx-7,2,z,cx+7,2,z,slab('spruce_slab'));put(cx-5,3,z,'polished_blackstone_button[face=floor,facing=north,powered=false]');put(cx+4,3,z,'anvil')}}
 if(h.id==='team'){for(let z of [cz-7,cz+7]){for(let x=cx-11;x<=cx+9;x+=4)put(x,0,z,z<cz?'blue_glazed_terracotta':'yellow_glazed_terracotta');box(cx-10,1,z+Math.sign(z-cz)*3,cx+9,1,z+Math.sign(z-cz)*3,st('spruce_stairs',z<cz?'north':'south'))}}
}
halls.forEach(buildHall);
eval(fs.readFileSync(path.join(__dirname,'finish.cjs'),'utf8'));
