scoreboard players set #active ac_build 1
scoreboard players set #complete ac_build 0
scoreboard players set #tries ac_build 0
scoreboard players set #tile ac_build 0
function whitecourt:load_chunks
schedule function whitecourt:install_loaded 3s replace
