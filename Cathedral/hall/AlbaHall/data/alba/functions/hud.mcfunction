execute if score #state alba matches 0 run scoreboard objectives modify al_hud displayname {"text":"✦ 白昼圣殿 · 集结","color":"gold"}
execute if score #state alba matches 1 run scoreboard objectives modify al_hud displayname {"text":"✦ 白昼圣殿 · 倒计时","color":"gold"}
execute if score #state alba matches 2 run scoreboard objectives modify al_hud displayname {"text":"✦ 白昼圣殿 · 已启程","color":"gold"}
function alba:gate
