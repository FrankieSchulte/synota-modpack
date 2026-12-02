// priority: 620
// Dynamically tags all registered weapons & shields with #synota:perk_* item tags
// matching WeaponClassifier.java so players can filter subcategories directly in JEI!
// Covers Vanilla 1.21 (Mace, Trident, Bows), Silent Gear, Oritech, Just Dire Things,
// Modern Industrialization, EvilCraft, Eternal Starlight, Born in Chaos, Enigmatic Legacy+,
// The Aether's Delight, Cataclysm, Mowzie's Mobs, Orbital Railgun, and Epic Fight / WoM.
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2101.7 / Rhino rule).

ServerEvents.tags('item', function (event) {
  var allIds = Item.getTypeList ? Item.getTypeList() : Ingredient.all.itemIds
  var longReach = []
  var heavyWeapon = []
  var fastBlade = []
  var archery = []
  var firearms = []
  var thrown = []
  var shields = []

  var skipTokens = [
    'pickaxe', 'shovel', 'hoe', 'helmet', 'chestplate', 'leggings', 'boots',
    'ore', 'block', 'ingot', 'nugget', 'template', 'pattern', 'cast', 'part',
    'head', 'handle', 'spawn_egg', 'trophy', 'banner', 'music_disc',
    'blueprint', 'pendant', 'charm', 'casing', 'module', 'upgrade', 'plate',
    'dust', 'scroll', 'potion', 'arrow', 'crate', 'plush', 'statue', 'stand',
    'key', 'token', 'coin', 'cake', 'pie', 'stew', 'soup', 'salad', 'seed',
    'sapling', 'plank', 'slab', 'stair', 'fence', 'door', 'sign', 'brick',
    'wool', 'glass', 'dye', 'raw_', '_blade', '_limbs', '_prongs', 'tip',
    'grip', 'binding', 'coating', 'lining', 'fletching', 'bowstring',
    'generator', 'machine', 'tank', 'pipe', 'cable', 'battery', 'panel',
    'circuit', 'processor', 'hull', 'hatch', 'gear', 'fuel', 'fluid',
    'bucket', 'cell', 'disc', 'record', 'egg', 'meat', 'steak', 'fish',
    'bread', 'apple', 'berry', 'flower', 'leaves', 'log', 'wood', 'stone',
    'sand', 'dirt', 'gravel', 'clay', '_pulling_', '_using', '_idle',
  ]

  allIds.forEach(function (rawId) {
    var id = String(rawId)
    var parts = id.split(':')
    if (parts.length !== 2) return
    var ns = parts[0].toLowerCase()
    var p = parts[1].toLowerCase()

    // Skip obvious non-weapon items & Silent Gear / Foundry craft components
    for (var s = 0; s < skipTokens.length; s++) {
      if (p.indexOf(skipTokens[s]) !== -1) return
    }

    if (p.indexOf('shield') !== -1 || p.indexOf('bulwark') !== -1 || p.indexOf('aegis') !== -1) {
      shields.push(id)
    }

    if (p.indexOf('bow') !== -1 || p.indexOf('crossbow') !== -1) {
      if (
        p.indexOf('bowl') === -1 &&
        p.indexOf('rainbow') === -1 &&
        p.indexOf('elbow') === -1 &&
        p.indexOf('ribbon') === -1 &&
        p.indexOf('bow_tie') === -1
      ) {
        archery.push(id)
      }
    }

    if (
      p.indexOf('pistol') !== -1 || p.indexOf('rifle') !== -1 || p.indexOf('shotgun') !== -1 ||
      p.indexOf('blunderbuss') !== -1 || p.indexOf('handcannon') !== -1 || p.indexOf('railgun') !== -1 ||
      p.indexOf('gatling') !== -1 || p.indexOf('shoulder_weapon') !== -1 || p.indexOf('dart_shooter') !== -1 ||
      p.indexOf('blowgun') !== -1 || p.indexOf('vulcan') !== -1 || p.indexOf('ender_blaster') !== -1 ||
      p.indexOf('powder_cannon') !== -1 || p.indexOf('meteor_cannon') !== -1 || p.indexOf('rocket_launcher') !== -1 ||
      p.indexOf('infinity_launcher') !== -1 || p.indexOf('mana_gun') !== -1 || p.indexOf('flare_gun') !== -1 ||
      p.indexOf('portable_laser') !== -1 || p.indexOf('napoleon') !== -1
    ) {
      firearms.push(id)
    }

    if (
      p.indexOf('shuriken') !== -1 || p.indexOf('chakram') !== -1 || p.indexOf('throwing') !== -1 ||
      p.indexOf('boomerang') !== -1 || p.indexOf('slingshot') !== -1 || p.indexOf('lightning_knife') !== -1 ||
      p.indexOf('trident') !== -1 || p.indexOf('coral_spear') !== -1 || p.indexOf('coral_bardiche') !== -1 ||
      p.indexOf('ceraunus') !== -1 || p.indexOf('astrape') !== -1 || p.indexOf('brontes') !== -1 ||
      p.indexOf('shadow_glaive') !== -1
    ) {
      thrown.push(id)
    }

    var isPike = p.indexOf('pike') !== -1 && p.indexOf('spike') === -1
    if (
      p.indexOf('spear') !== -1 || p.indexOf('halberd') !== -1 || p.indexOf('bardiche') !== -1 ||
      p.indexOf('lance') !== -1 || p.indexOf('glaive') !== -1 || isPike ||
      p.indexOf('scythe') !== -1 || p.indexOf('trident') !== -1 || p.indexOf('soul_render') !== -1 ||
      p.indexOf('ceraunus') !== -1 || p.indexOf('astrape') !== -1 || p.indexOf('earthdive') !== -1 ||
      p.indexOf('agony') !== -1 || p.indexOf('moonless') !== -1 || p.indexOf('antitheus') !== -1 ||
      (ns === 'wom' && (p.indexOf('staff') !== -1 || p.indexOf('nova') !== -1 || p.indexOf('orbit') !== -1)) ||
      id === 'mowziesmobs:sculptor_staff'
    ) {
      longReach.push(id)
      return
    }

    if (
      p.indexOf('greatsword') !== -1 || p.indexOf('claymore') !== -1 || p.indexOf('longsword') !== -1 ||
      p.indexOf('flamberge') !== -1 || p.indexOf('greataxe') !== -1 || p.indexOf('waraxe') !== -1 ||
      p.indexOf('hammer') !== -1 || p.indexOf('maul') !== -1 || p.indexOf('mace') !== -1 ||
      p.indexOf('gavel') !== -1 || p.indexOf('cleaver') !== -1 || p.indexOf('paxel') !== -1 ||
      p.indexOf('war_pick') !== -1 || p.indexOf('chainsaw') !== -1 || p.indexOf('incinerator') !== -1 ||
      p.indexOf('annihilator') !== -1 || p.indexOf('immolator') !== -1 || p.indexOf('infernal_forge') !== -1 ||
      p.indexOf('void_forge') !== -1 || p.indexOf('brontes') !== -1 || p.indexOf('behemoth') !== -1 ||
      p.indexOf('gesetz') !== -1 || p.indexOf('solar') !== -1 || p.indexOf('ruine') !== -1 ||
      p.indexOf('torment') !== -1 || p.indexOf('storm_ruler') !== -1 || p.indexOf('astral_breaker') !== -1 ||
      p.indexOf('devastation') !== -1 || p.indexOf('wretched_claymore') !== -1 ||
      p.endsWith('_axe') || id === 'mowziesmobs:wrought_axe' || id === 'modern_industrialization:quantum_sword'
    ) {
      heavyWeapon.push(id)
      return
    }

    if (
      p.indexOf('dagger') !== -1 || p.indexOf('knife') !== -1 || p.indexOf('athame') !== -1 ||
      p.indexOf('katana') !== -1 || p.indexOf('tachi') !== -1 || p.indexOf('uchigatana') !== -1 ||
      p.indexOf('rapier') !== -1 || p.indexOf('sickle') !== -1 || p.indexOf('satsujin') !== -1 ||
      p.indexOf('murasama') !== -1 || p.indexOf('gauntlet') !== -1 || p.indexOf('claw') !== -1 ||
      p.indexOf('knuckle') !== -1 || p.indexOf('kama') !== -1 || p.indexOf('jabberwocky') !== -1 ||
      p.indexOf('herrscher') !== -1
    ) {
      fastBlade.push(id)
    }
  })

  if (longReach.length > 0) event.add('synota:perk_long_reach', longReach)
  if (heavyWeapon.length > 0) event.add('synota:perk_heavy_weapon', heavyWeapon)
  if (fastBlade.length > 0) event.add('synota:perk_fast_blade', fastBlade)
  if (archery.length > 0) event.add('synota:perk_archery', archery)
  if (firearms.length > 0) event.add('synota:perk_firearms', firearms)
  if (thrown.length > 0) event.add('synota:perk_thrown', thrown)
  if (shields.length > 0) event.add('synota:perk_shield', shields)
})
