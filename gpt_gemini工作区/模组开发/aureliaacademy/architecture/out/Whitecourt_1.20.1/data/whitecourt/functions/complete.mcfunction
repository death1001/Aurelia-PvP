function whitecourt:release_chunks
scoreboard players set #active ac_build 0
scoreboard players set #complete ac_build 1
tellraw @a[tag=whitecourt_operator] {"text":"Whitecourt: placement completed; validate six halls before opening.","color":"green"}
