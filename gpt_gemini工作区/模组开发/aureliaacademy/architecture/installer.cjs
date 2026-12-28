'use strict';
const fs=require('fs');
module.exports=(dir,tiles)=>{
 const write=(k,lines)=>{fs.mkdirSync(dir+'steps',{recursive:true});fs.writeFileSync(dir+k+'.mcfunction',lines.join('\n')+'\n')};
 // Each scheduled entry explicitly restores the dimension. No tick/load tags; operator phase-6 opt-in only.
 const exec='execute in aurelia:training_ground run function whitecourt:', to=n=>'whitecourt:steps/t'+n;
 write('install',['scoreboard objectives add ac_build dummy','execute unless score #active ac_build matches 1 unless score #complete ac_build matches 1 in aurelia:training_ground run function whitecourt:begin']);
 write('begin',['scoreboard players set #active ac_build 1','scoreboard players set #complete ac_build 0','scoreboard players set #tries ac_build 0','scoreboard players set #tile ac_build 0','function whitecourt:load_chunks','schedule function whitecourt:install_loaded 3s replace']);
 const verify=['scoreboard players set #ready ac_build 1'];
 for(let x=19;x<=32;x++)for(let z=-5;z<=5;z++)verify.push('execute unless loaded '+(x*16)+' 230 '+(z*16)+' run scoreboard players set #ready ac_build 0');
 verify.push('scoreboard players add #tries ac_build 1','execute if score #ready ac_build matches 1 run schedule function '+to(0)+' 1t replace','execute if score #ready ac_build matches 0 if score #tries ac_build matches ..10 run schedule function whitecourt:install_loaded 1s replace','execute if score #ready ac_build matches 0 if score #tries ac_build matches 11.. run function whitecourt:failure');
 write('verify_chunks',verify);write('install_loaded',['execute if score #active ac_build matches 1 in aurelia:training_ground run function whitecourt:verify_chunks']);
 tiles.forEach(({key,pos},i)=>{let out=['execute unless score #active ac_build matches 1 run scoreboard players set #placed ac_build 0','execute if score #active ac_build matches 1 in aurelia:training_ground store success score #placed ac_build run place template whitecourt:'+key+' '+pos.join(' '),'execute if score #active ac_build matches 1 if score #placed ac_build matches 0 run '+exec+'failure','execute if score #active ac_build matches 1 if score #placed ac_build matches 1 run scoreboard players add #tile ac_build 1'];
 out.push(i===tiles.length-1?'execute if score #active ac_build matches 1 if score #placed ac_build matches 1 run '+exec+'complete':'execute if score #active ac_build matches 1 if score #placed ac_build matches 1 run schedule function '+to(i+1)+' 2t replace');write('steps/t'+i,out)});
 write('complete',['function whitecourt:release_chunks','scoreboard players set #active ac_build 0','scoreboard players set #complete ac_build 1','tellraw @a[tag=whitecourt_operator] {"text":"Whitecourt: placement completed; validate six halls before opening.","color":"green"}']);
 write('failure',['function whitecourt:release_chunks','scoreboard players set #active ac_build 0','scoreboard players set #complete ac_build 0','tellraw @a[tag=whitecourt_operator] {"text":"Whitecourt: placement stopped. Inspect #tile ac_build and repair before retrying.","color":"red"}']);
};
