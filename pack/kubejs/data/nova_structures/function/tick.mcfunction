# Synota P0 override for Dungeons & Taverns (nova_structures:tick)
# Keeps lightning->Allay conversion responsive at 5t while pacing wither_skeleton tagging to 20t.
execute as @e[type=lightning_bolt] at @s run function nova_structures:find_allays
execute unless score $wither nova_tick matches 1..4 run scoreboard objectives add nova_tick dummy
execute unless score $wither nova_tick matches 1..4 run scoreboard players set $wither nova_tick 1
execute if score $wither nova_tick matches 1 as @e[type=wither_skeleton, tag=!withering] run function nova_structures:add_withering
scoreboard players add $wither nova_tick 1
execute if score $wither nova_tick matches 5.. run scoreboard players set $wither nova_tick 1
schedule function nova_structures:tick 5t
