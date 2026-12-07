# from: clocks/1s (Synota optimized override for Incendium 5.4.4)
# Guards the pillory `loot replace` behind `if entity @e[type=armor_stand,tag=in.pillory,distance=..30]`
# so Minecraft does not roll `incendium:castle/base/head_self` (and trigger all KubeJS LootJS
# LootType.CHEST Rhino modifiers) every second for every online player when no pillory is nearby.

## Castle things
# tag entities nearby
execute if score $castle.AI in.state matches 1.. run tag @e[type=piglin_brute, tag=in.activate_far, tag=in.castle, distance=..90] add in.active

execute if score $castle.AI in.state matches 1.. run tag @e[type=piglin_brute, tag=in.activate_mid, tag=in.castle, distance=..32] add in.active

execute if score $castle.AI in.state matches 1.. run tag @e[type=piglin_brute, tag=in.activate_near, tag=in.castle, distance=..25] add in.active

## Spirits
scoreboard players set $chain_kill in.dummy 0
execute if entity @s[predicate=incendium:biome/has/spirit,predicate=incendium:wearing/chainmail] store success score $chain_kill in.dummy run kill @e[type=vex,tag=in.spirit,distance=..10]
execute if score $chain_kill in.dummy matches 1.. run advancement grant @s only incendium:withered_forest/chain_armor

## pillory
# Only evaluate the loot table when an uninitialized pillory stand actually exists within 30 blocks
execute if entity @e[type=armor_stand,tag=in.pillory,distance=..30] run loot replace entity @e[type=armor_stand,tag=in.pillory,distance=..30] armor.head loot incendium:castle/base/head_self
execute if entity @e[type=armor_stand,tag=in.pillory,distance=..30] run tag @e[type=armor_stand,tag=in.pillory,distance=..30] remove in.pillory

## infernal wings
item modify entity @s[predicate=incendium:wearing/infernal_feather] armor.chest incendium:infernal_wings/upgrade

function incendium:player/advancements/1s
