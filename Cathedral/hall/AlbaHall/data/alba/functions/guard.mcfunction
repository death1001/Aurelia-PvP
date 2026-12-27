tag @s remove al_ok
execute if dimension minecraft:overworld if entity @s[x=13640,y=74,z=-2477,dx=80,dy=65,dz=327] run tag @s add al_ok
execute if dimension minecraft:overworld if entity @s[x=13577,y=74,z=-2355,dx=206,dy=65,dz=38] run tag @s add al_ok
execute if dimension minecraft:overworld if entity @s[x=13665,y=74,z=-2480,dx=30,dy=65,dz=5] run tag @s add al_ok
execute if dimension aurelia:training_ground run tag @s add al_ok
execute unless entity @s[tag=al_ok] run function alba:back
