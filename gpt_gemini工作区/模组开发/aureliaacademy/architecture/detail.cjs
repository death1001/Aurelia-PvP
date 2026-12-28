// Second-pass dress, based on first actual client run.
for(let north of [false,true]){const z=north?3:156,sg=north?1:-1;
 // Both portals have an archivolt on the outer face, an inlaid rose and enamelled twin standards.
 for(let faceSign of [1,-1]){let vdir=sg*faceSign;let f=face('z',z+vdir);
  for(let off=-7;off<=7;off++){let ht=5+Math.round(Math.sqrt(Math.max(0,4*49-(Math.abs(off)+7)**2)));
   if(Math.abs(off)===7)for(let y=1;y<=ht;y++)f(104+off,y,0,PI);f(104+off,ht,0,Q);if(off%2===0)f(104+off,ht+1,0,CH)}
  for(let dz of [0,1]){let w=face('z',z+vdir*dz);for(let xx=-4;xx<=4;xx++)for(let yy=-4;yy<=4;yy++){let r=xx*xx+yy*yy;if(r>17)continue;let b=r>=12?CH:xx===0||yy===0||Math.abs(xx)===Math.abs(yy)?Q:r<=2?GL:'cyan_stained_glass';w(104+xx,20+yy,0,b)}}
  for(let side of [-1,1]){let xx=104+side*13;for(let y=6;y<=18;y++){let width=y===6?0:1;for(let dx=-width;dx<=width;dx++){let stripe=y===17||y===9||(y===12&&dx===0);f(xx+dx,y,0,stripe?'yellow_terracotta':'blue_concrete')}}for(let dx=-2;dx<=2;dx++)f(xx+dx,19,0,'cut_copper');
  for(let y=1;y<=14;y++)f(104+side*9,y,0,y%5===0?CH:PI);
  for(let i=0;i<=2;i++)f(104+side*(9+i),15-i,0,slab('quartz_slab'));}
 }
 // Interior ribs lead organically to the passage; orange/gold paving picks out the procession.
 for(let ss of [-1,1]){for(let j=0;j<3;j++){let xx=104+ss*(11-j),zz=z+sg*(8+j);box(xx,1,zz,xx,6+j,zz,PI);put(xx,7+j,zz,CH)}}
 for(let k=-2;k<=2;k++)for(let kk of [0,1,2])put(104+k,0,z+sg*(9+kk),Math.abs(k)===2?'cut_copper':Q);
}
// A railed terrace caps the few accessible outside-edge blocks past the arrival/transition arches.
for(let z of [0,159])for(let x=8;x<=201;x++){put(x,1,z,BR);put(x,2,z,x%6===0?CH:slab('quartz_slab'))}
// Six pinnacled halls each carry a visible colour crest and have a vaulted, well-lit interior without tile entities.
for(let h of halls){let {cx,cz,side,accent}=h,xf=cx+16*side;for(let k of [-10,10]){let z=cz+k;box(xf+side,1,z,xf+side,8,z,PI);put(xf+side,9,z,CH);put(xf+side,10,z,Q);put(xf+side,11,z,slab('quartz_slab'))}
 for(let k of [-7,7]){let f=face('x',xf+side);for(let j=3;j<=8;j++)f(cz+k,j,0,j===4||j===8?'white_terracotta':accent)}
 for(let a of [-8,8]){let x=cx+a;for(let j=-11;j<=11;j++){let ht=7+Math.round((11-Math.abs(j))*.58);put(x,ht,cz+j,j===0?CH:'stripped_dark_oak_log[axis=z]');if(Math.abs(j)===11)box(x,1,cz+j,x,ht-1,cz+j,PI)}
 for(let j of [-6,6]){put(x,9,cz+j,GL);put(x,8,cz+j,'lantern[hanging=true,waterlogged=false]')}}
 // Hub gardens use small, genuinely branched cypresses. Keep the sensor/door route at its original center.
 for(let zz of [cz-11,cz+11]){put(xf+side*4,1,zz,CH);put(xf+side*4,2,zz,GL);put(xf+side*4,3,zz,slab('quartz_slab'))}}
for(let cx of [76,133])for(let cz of [27,129]){for(let off of [-8,8]){let x=cx+off,z=cz;box(x,1,z,x,5,z,'spruce_log');for(let y=3;y<=8;y++){let R=y<6?2:y<8?1:0;for(let i=-R;i<=R;i++)for(let j=-R;j<=R;j++){if(Math.abs(i)+Math.abs(j)>R+1||(i===0&&j===0&&y<=5))continue;put(x+i,y,z+j,y<5?'spruce_leaves[persistent=true]':'azalea_leaves[persistent=true]')}}}}
// North gate gains an actual roofed transfer canopy with clear, coloured portal feet.
for(let x of [93,115])for(let z of [12,23]){pier(x,z,11);put(x,12,z,CH)}
for(let x=92;x<=116;x++)for(let z=11;z<=24;z++){let yy=12+Math.round((12-Math.abs(x-104))*.55);put(x,yy,z,x===92||x===116||z===11||z===24?Q:Math.abs(x-104)%4===0?'cyan_terracotta':T)}
for(let x=97;x<=111;x++){put(x,0,23,Math.abs(104-x)%3===0?GL:BR)}
