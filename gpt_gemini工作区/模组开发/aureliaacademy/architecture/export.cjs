'use strict';
const fs=require('fs'),p=require('path'),z=require('zlib'),crypto=require('crypto');
class N{constructor(n=2048){this.b=Buffer.allocUnsafe(n);this.i=0}need(k){if(this.i+k>this.b.length){let t=Buffer.allocUnsafe(Math.max(this.i+k,this.b.length*2));this.b.copy(t,0,0,this.i);this.b=t}}
u(v){this.need(1);this.b[this.i++]=v} s(v){this.need(2);this.b.writeUInt16BE(v,this.i);this.i+=2} i32(v){this.need(4);this.b.writeInt32BE(v,this.i);this.i+=4} str(s){let b=Buffer.from(s);this.s(b.length);this.buf(b)}buf(b){this.need(b.length);b.copy(this.b,this.i);this.i+=b.length}
tag(t,k){this.u(t);this.str(k)}int(k,v){this.tag(3,k);this.i32(v)}short(k,v){this.tag(2,k);this.s(v)}strtag(k,v){this.tag(8,k);this.str(v)}list(k,t,n){this.tag(9,k);this.u(t);this.i32(n)}xyz(k,v){this.list(k,3,3);v.forEach(a=>this.i32(a))}intarr(k,v){this.tag(11,k);this.i32(v.length);v.forEach(a=>this.i32(a))}bytes(k,v){this.tag(7,k);this.i32(v.length);this.buf(v)}out(){return this.b.subarray(0,this.i)}}
function asset(name,data){fs.mkdirSync(p.dirname(name),{recursive:true});fs.writeFileSync(name,data)}
module.exports=({W,L,H,Y0,OX,OZ,OY,grid,palette,ix,stats})=>{
 let s=new N();s.tag(10,'Schematic');s.int('Version',2);s.int('DataVersion',3465);s.short('Width',W);s.short('Height',H);s.short('Length',L);s.intarr('Offset',[0,0,0]);s.int('PaletteMax',palette.length);s.tag(10,'Palette');palette.forEach((st,i)=>s.int(st,i));s.u(0);
 let bd=new N(grid.length);for(let v of grid){while(v>=128){bd.u(128|(v&127));v>>>=7}bd.u(v)}s.bytes('BlockData',bd.out());s.list('BlockEntities',10,0);s.u(0);asset('out/whitecourt.schem',z.gzipSync(s.out(),{level:9}));
 const dir='out/Whitecourt_1.20.1',root=dir+'/data/whitecourt',fn=root+'/functions/';asset(dir+'/pack.mcmeta',JSON.stringify({pack:{pack_format:15,description:'Aurelia Whitecourt Academy | manual installation | Java 1.20.1'}}));let commands=[],tiles=[],total=0;
 for(let y=0;y<H;y+=32)for(let zz=0;zz<L;zz+=32)for(let xx=0;xx<W;xx+=32){let sh=[Math.min(32,W-xx),Math.min(32,H-y),Math.min(32,L-zz)],positions=[],local=new Map();for(let j=0;j<sh[1];j++)for(let k=0;k<sh[2];k++)for(let i=0;i<sh[0];i++){let val=grid[ix(xx+i,Y0+y+j,zz+k)];if(!val)continue;if(!local.has(val))local.set(val,local.size);positions.push([i,j,k,local.get(val)])}
 if(!positions.length)continue;let n=new N(positions.length*44);n.tag(10,'');n.int('DataVersion',3465);n.xyz('size',sh);n.list('palette',10,local.size);for(let k of local.keys()){let [name,props]=palette[k].split('[');n.strtag('Name',name);if(props){n.tag(10,'Properties');for(let kv of props.slice(0,-1).split(',')){let [a,b]=kv.split('=');n.strtag(a,b)}n.u(0)}n.u(0)}
 n.list('blocks',10,positions.length);for(let b of positions){n.xyz('pos',b.slice(0,3));n.int('state',b[3]);n.u(0)}n.list('entities',10,0);n.u(0);let key='t_'+xx+'_'+y+'_'+zz,file=root+'/structures/'+key+'.nbt';asset(file,z.gzipSync(n.out(),{level:7}));let pos=[OX+xx,OY+Y0+y,OZ+zz];commands.push('place template whitecourt:'+key+' '+pos.join(' '));tiles.push({key,pos,sh,count:positions.length});total+=positions.length;
 }
 if(total!==stats.nonAir)throw Error('missing tile blocks '+total);
 asset(fn+'place_tiles.mcfunction',commands.join('\n')+'\n');
 // Manual preview/installer, snapshot no tickets of third parties. Uses forced chunks only if this operation adds them.
 let add=['scoreboard objectives add ac_build dummy','scoreboard players set #ready ac_build 0'],del=[];for(let x=Math.floor(OX/16);x<=Math.floor((OX+W-1)/16);x++)for(let zc=Math.floor(OZ/16);zc<=Math.floor((OZ+L-1)/16);zc++){let a=' '+x*16+' '+zc*16;let k='#c'+x+'_'+zc;add.push('execute store success score '+k+' ac_build run forceload add'+a);del.push('execute if score '+k+' ac_build matches 1 run forceload remove'+a)}
 asset(fn+'load_chunks.mcfunction',add.join('\n')+'\n');asset(fn+'release_chunks.mcfunction',del.join('\n')+'\n');
 // No install trigger on reload and no independent tick; deployment is intentionally opt-in.
 asset(fn+'install.mcfunction','execute in aurelia:training_ground run function whitecourt:load_chunks\nschedule function whitecourt:install_loaded 5s replace\n');
 asset(fn+'install_loaded.mcfunction','execute in aurelia:training_ground run function whitecourt:place_tiles\nexecute in aurelia:training_ground run function whitecourt:release_chunks\n');
 require('./installer.cjs')(fn,tiles);stats.tiles=tiles;stats.sha256=crypto.createHash('sha256').update(fs.readFileSync('out/whitecourt.schem')).digest('hex');asset('out/geometry.json',JSON.stringify(stats,null,2));
 console.log('Non-air blocks '+total+'; palette '+palette.length+'; structure tiles '+tiles.length+'; connected floor cells '+stats.reachableFloorCells+'; sha256 '+stats.sha256);
};
