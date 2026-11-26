// priority: 700
// Cohesive Phase 1 cross-mod tags & recipes uniting Survival, Economy, Tech T1, and Magic T1

ServerEvents.tags('item', event => {
  event.add('synota:hearty_meals', [
    'farmersdelight:beef_stew',
    'farmersdelight:chicken_soup',
    'farmersdelight:vegetable_soup',
    'farmersdelight:fish_stew',
    'farmersdelight:fried_rice',
    'farmersdelight:pumpkin_soup',
    'farmersdelight:baked_cod_stew',
    'farmersdelight:noodle_soup',
    'farmersdelight:pasta_with_meatballs',
    'farmersdelight:pasta_with_mutton_chop',
    'farmersdelight:roast_chicken',
    'farmersdelight:ratatouille',
    'farmersdelight:mushroom_rice',
    'minecraft:mushroom_stew',
    'minecraft:rabbit_stew',
    'minecraft:beetroot_soup',
  ])
})

ServerEvents.recipes(event => {
  // 1. Tier 0 Capstone: Guild Initiation Seal (bridges Primitive Homestead -> Tier 1 Frontier)
  event.shaped('synota:guild_initiation_seal', [
    ' C ',
    'FPB',
    ' L ',
  ], {
    C: 'minecraft:copper_ingot',
    F: 'minecraft:flint',
    P: 'minecraft:paper',
    B: '#synota:hearty_meals',
    L: 'minecraft:leather',
  }).id('synota:crafting/guild_initiation_seal')

  // 2. Tier I Catch-Up Charter (for friends joining mid-season)
  event.shapeless('synota:guild_catchup_t1', [
    'minecraft:paper',
    'minecraft:copper_ingot',
    'lightmanscurrency:coin_iron',
    'lightmanscurrency:coin_iron',
  ]).id('synota:crafting/guild_catchup_t1')

  // 3. Tech I Mastery Proof: Foundry Mastery Seal (Tinkers + Thermal metallurgy)
  event.shaped('synota:tech_proof_t1', [
    'SGS',
    'BMB',
    'SIS',
  ], {
    S: 'tconstruct:seared_bricks',
    G: 'thermal:copper_gear',
    B: 'thermal:bronze_ingot',
    M: 'minecraft:copper_block',
    I: 'minecraft:iron_ingot',
  }).id('synota:crafting/tech_proof_t1')

  // 4. Magic I Mastery Proof: Arcane Initiate Seal (Ars Nouveau + Iron's Spells)
  event.shaped('synota:magic_proof_t1', [
    'EAE',
    'SIG',
    'EAE',
  ], {
    E: 'irons_spellbooks:arcane_essence',
    A: 'ars_nouveau:source_gem',
    S: 'irons_spellbooks:common_ink',
    I: 'minecraft:gold_ingot',
    G: 'minecraft:amethyst_shard',
  }).id('synota:crafting/magic_proof_t1')

  // 5. Frontier Alloying Bridge (Tier 1 Bronze without requiring Thermal Expansion machines yet)
  //    3 Copper Ingots + 1 Tin Ingot + Coal/Charcoal -> 4 Bronze Ingots (also alloyable in Tinkers Smeltery!)
  event.shapeless(Item.of('thermal:bronze_ingot', 4), [
    'minecraft:copper_ingot',
    'minecraft:copper_ingot',
    'minecraft:copper_ingot',
    '#forge:ingots/tin',
    '#minecraft:coals',
  ]).id('synota:crafting/primitive_bronze_alloy')

  // 6. Accessible Tier 0 Shipping Bin (wood + copper + barrel)
  event.remove({ output: 'shippingbin:shipping_bin' })
  event.shaped('shippingbin:shipping_bin', [
    'CTC',
    'PBP',
    'PPP',
  ], {
    C: 'minecraft:copper_ingot',
    T: '#minecraft:trapdoors',
    P: '#minecraft:planks',
    B: '#forge:barrels/wooden',
  }).id('synota:crafting/shipping_bin')

  // 7. Economy-balanced Waystone (requires Lightman's Currency Gold Coins + Warp Stone)
  event.remove({ output: 'waystones:waystone' })
  event.shaped('waystones:waystone', [
    ' S ',
    'GWG',
    'OOO',
  ], {
    S: 'minecraft:stone_bricks',
    G: 'lightmanscurrency:coin_gold',
    W: 'waystones:warp_stone',
    O: 'minecraft:obsidian',
  }).id('synota:crafting/balanced_waystone')
})
