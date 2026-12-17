tellraw @s {"text":"冒险已开始。房主可点击下方选项召集全员。","color":"gold"}
execute if entity @s[nbt={UUID:[I;0,12292,-1718661094,-1763573189]}] run tellraw @s {"text":"  [确认重置并全员返回圣殿] ","color":"red","clickEvent":{"action":"run_command","value":"/trigger al_pick set 9"}}
