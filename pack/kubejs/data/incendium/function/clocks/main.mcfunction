# clock: 1t (Synota P0 optimized override for Incendium 5.4.4)
# Preserves 100% of Incendium gameplay while eliminating idle full-world @e scans:
# - Shield poison/wither clear narrowed from untyped @e (x4/tick) to @a (player-only objective)
# - Chilling Blade in.frozen scan gated behind $frozen.active counter (0 scans when idle)
# - Redundant per-tick in.eid sweep relocated to clocks/1s (mob/init still assigns on spawn)
# - One-time mob/init & other/init staggered to 4t cadence (tick 0 and tick 2)
# - in.ticking_entity scans fail-open gated by Synota's O(1) IncendiumTickTagTracker

schedule function incendium:clocks/main 1t replace

function incendium:technical/main
execute as @a at @s run function incendium:player/main
function incendium:castle/main

# 4-tick stagger counter for one-time spawn init scans
scoreboard players add $synota.tick4 in.dummy 1
execute if score $synota.tick4 in.dummy matches 4.. run scoreboard players set $synota.tick4 in.dummy 0

# mob init (every 4t) & ticking mob main (fail-open skip when 0 ticking mobs loaded)
execute if score $synota.tick4 in.dummy matches 0 as @e[type=#incendium:mobs_no_player, tag=!in.checked] at @s run function incendium:entity/mob/init
execute unless score $synota.no_ticking_mobs in.dummy matches 1 as @e[type=#incendium:mobs_no_player, tag=in.ticking_entity] at @s run function incendium:entity/mob/main

# chilling blade freeze decay & particles (only when $frozen.active > 0)
execute if score $frozen.active in.dummy matches 1.. run scoreboard players remove $frozen.active in.dummy 1
execute if score $frozen.active in.dummy matches 1.. run scoreboard players remove @e[type=#incendium:mobs,scores={in.frozen=1..}] in.frozen 1
execute if score $frozen.active in.dummy matches 1.. at @e[type=#incendium:mobs,scores={in.frozen=1..},predicate=incendium:random/10] run particle minecraft:snowflake ~ ~1.6 ~ 0.1 0.05 0.1 .1 5 force

# other init (every 4t, staggered 2t from mob/init) & ticking other main (fail-open skip when 0 loaded)
execute if score $synota.tick4 in.dummy matches 2 as @e[type=#incendium:other, tag=!in.checked] at @s run function incendium:entity/other/init
execute unless score $synota.no_ticking_other in.dummy matches 1 as @e[type=#incendium:other, tag=in.ticking_entity] at @s run function incendium:entity/other/main

execute if entity @a[tag=nbs_borderofli] run function incendium:border_of_life/tick

# shield cloud effect clear (in.cd_shield is player-only -> @a avoids untyped @e scans)
effect clear @a[scores={in.cd_shield=1..},predicate=incendium:holding/radiation_shield] poison
effect clear @a[scores={in.cd_shield=1..},predicate=incendium:holding/necrotic_shield] wither
