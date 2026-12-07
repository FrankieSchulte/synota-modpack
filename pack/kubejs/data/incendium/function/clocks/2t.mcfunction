# clock: every 2t (Synota optimized override for Incendium 5.4.4)
# Fail-open gates the full-world castle ticking-mob scan behind Synota's O(1) IncendiumTickTagTracker.

schedule function incendium:clocks/2t 2t replace

execute unless score $synota.no_ticking_mobs in.dummy matches 1 as @e[type=#incendium:castle,tag=in.castle,tag=in.ticking_entity] at @s run function incendium:castle/mob/2t

effect clear @a[tag=in.hazmat] poison

execute as @e[type=area_effect_cloud,tag=in.thunder] at @s run function incendium:item/voltaic_trident/explode/lightning/2t
