function whitecourt:release_chunks
scoreboard players set #active ac_build 0
scoreboard players set #complete ac_build 0
tellraw @a[tag=whitecourt_operator] {"text":"Whitecourt: placement stopped. Inspect #tile ac_build and repair before retrying.","color":"red"}
