# ScrubNub Synota's Suite — prevent From The Fog redstone torches from overwriting water/lava or spawning in underwater air pockets
#eastCheck
execute if data entity @s {Facing:5b} unless block ~ ~ ~ minecraft:water unless block ~ ~ ~ minecraft:lava unless block ~ ~1 ~ minecraft:water if block ~-1 ~ ~ #watching:torch_spawn_blocks run setblock ~ ~ ~ redstone_wall_torch[facing=east]
#westCheck
execute if data entity @s {Facing:4b} unless block ~ ~ ~ minecraft:water unless block ~ ~ ~ minecraft:lava unless block ~ ~1 ~ minecraft:water if block ~1 ~ ~ #watching:torch_spawn_blocks run setblock ~ ~ ~ redstone_wall_torch[facing=west]
#southCheck
execute if data entity @s {Facing:3b} unless block ~ ~ ~ minecraft:water unless block ~ ~ ~ minecraft:lava unless block ~ ~1 ~ minecraft:water if block ~ ~ ~-1 #watching:torch_spawn_blocks run setblock ~ ~ ~ redstone_wall_torch[facing=south]
#northCheck
execute if data entity @s {Facing:2b} unless block ~ ~ ~ minecraft:water unless block ~ ~ ~ minecraft:lava unless block ~ ~1 ~ minecraft:water if block ~ ~ ~1 #watching:torch_spawn_blocks run setblock ~ ~ ~ redstone_wall_torch[facing=north]
#downCheck
execute if data entity @s {Facing:0b} unless block ~ ~ ~ minecraft:water unless block ~ ~1 ~ minecraft:water unless block ~ ~2 ~ minecraft:water unless block ~ ~1 ~ minecraft:lava unless block ~ ~1 ~ minecraft:seagrass unless block ~ ~1 ~ minecraft:tall_seagrass unless block ~ ~1 ~ minecraft:kelp unless block ~ ~1 ~ minecraft:kelp_plant unless block ~ ~1 ~ minecraft:bubble_column if block ~ ~ ~ #watching:torch_spawn_blocks if block ~ ~1 ~ #watching:air_blocks run setblock ~ ~1 ~ redstone_torch

#removeCheck
kill @s
