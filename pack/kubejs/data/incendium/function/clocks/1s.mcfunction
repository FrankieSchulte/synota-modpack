# clock: 1s (Synota P0 override: hosts relocated in.eid fallback check)

schedule function incendium:clocks/1s 1s replace

function incendium:castle/1s

execute as @a at @s run function incendium:player/1s

execute as @e[type=blaze,tag=in.dune_blaze] at @s run function incendium:entity/dune_blaze/1s
execute as @e[type=blaze,tag=in.sentry] at @s run function incendium:entity/sentry/1s

effect give @e[type=piglin,predicate=incendium:biome/toxic_heap] poison 10 1


scoreboard players remove @e[type=vex,tag=in.spirit] in.lifetime 1
scoreboard players remove @e[type=slime,tag=in.toxic_slime] in.lifetime 1

# Relocated from clocks/main (1t -> 20t): catches any mob needing an in.eid after a 32768-id wrap
execute as @e[type=#incendium:mobs_no_player] unless score @s in.eid matches 0..32767 run function incendium:technical/entity_id/check
