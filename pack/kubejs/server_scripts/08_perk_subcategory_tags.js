// priority: 620
// Dynamically tags all registered weapons & shields with #synota:perk_* item tags
// matching WeaponClassifier.java so players can filter subcategories directly in JEI!
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2001.6.5 / Rhino rule).

ServerEvents.tags('item', function (event) {
  var allIds = Ingredient.all.itemIds
  var longReach = []
  var heavyWeapon = []
  var fastBlade = []
  var archery = []
  var firearms = []
  var thrown = []
  var shields = []

  allIds.forEach(function (id) {
    var parts = id.split(':')
    if (parts.length !== 2) return
    var ns = parts[0].toLowerCase()
    var p = parts[1].toLowerCase()

    // Skip obvious non-weapon items
    if (p.indexOf('pickaxe') !== -1 || p.indexOf('shovel') !== -1 || p.indexOf('hoe') !== -1
        || p.indexOf('helmet') !== -1 || p.indexOf('chestplate') !== -1 || p.indexOf('leggings') !== -1
        || p.indexOf('boots') !== -1 || p.indexOf('ore') !== -1 || p.indexOf('block') !== -1
        || p.indexOf('ingot') !== -1 || p.indexOf('nugget') !== -1 || p.indexOf('template') !== -1
        || p.indexOf('pattern') !== -1 || p.indexOf('cast') !== -1 || p.indexOf('part') !== -1
        || p.indexOf('head') !== -1 || p.indexOf('handle') !== -1 || p.indexOf('spawn_egg') !== -1
        || p.indexOf('trophy') !== -1 || p.indexOf('banner') !== -1 || p.indexOf('music_disc') !== -1) {
      return
    }

    if (p.indexOf('shield') !== -1 || p.indexOf('bulwark') !== -1 || p.indexOf('aegis') !== -1) {
      shields.push(id)
    }

    if (p.indexOf('bow') !== -1 || p.indexOf('crossbow') !== -1) {
      if (p.indexOf('bowl') === -1 && p.indexOf('rainbow') === -1 && p.indexOf('elbow') === -1) {
        archery.push(id)
      }
    }

    if (p.indexOf('pistol') !== -1 || p.indexOf('rifle') !== -1 || p.indexOf('shotgun') !== -1
        || p.indexOf('blunderbuss') !== -1 || p.indexOf('handcannon') !== -1 || p.indexOf('railgun') !== -1
        || p.indexOf('gatling') !== -1 || p.indexOf('shoulder_weapon') !== -1 || p.indexOf('dart_shooter') !== -1
        || p.indexOf('blowgun') !== -1 || p.indexOf('vulcan') !== -1 || p.indexOf('ender_blaster') !== -1
        || p.indexOf('powder_cannon') !== -1 || p.indexOf('meteor_cannon') !== -1 || p.indexOf('rocket_launcher') !== -1
        || p.indexOf('infinity_launcher') !== -1 || p.indexOf('mana_gun') !== -1 || p.indexOf('flare_gun') !== -1) {
      firearms.push(id)
    }

    if (p.indexOf('shuriken') !== -1 || p.indexOf('chakram') !== -1 || p.indexOf('throwing') !== -1
        || p.indexOf('boomerang') !== -1 || p.indexOf('lightning_knife') !== -1 || p.indexOf('trident') !== -1
        || p.indexOf('coral_spear') !== -1 || p.indexOf('coral_bardiche') !== -1
        || p.indexOf('ceraunus') !== -1 || p.indexOf('astrape') !== -1) {
      thrown.push(id)
    }

    if (p.indexOf('spear') !== -1 || p.indexOf('halberd') !== -1 || p.indexOf('bardiche') !== -1
        || p.indexOf('lance') !== -1 || p.indexOf('glaive') !== -1 || p.indexOf('pike') !== -1
        || p.indexOf('scythe') !== -1 || p.indexOf('trident') !== -1 || p.indexOf('soul_render') !== -1
        || p.indexOf('ceraunus') !== -1 || p.indexOf('astrape') !== -1 || p.indexOf('earthdive') !== -1
        || p.indexOf('agony') !== -1 || p.indexOf('moonless') !== -1 || p.indexOf('antitheus') !== -1
        || (ns === 'wom' && p.indexOf('staff') !== -1)
        || id === 'mowziesmobs:sculptor_staff') {
      longReach.push(id)
      return
    }

    if (p.indexOf('greatsword') !== -1 || p.indexOf('claymore') !== -1 || p.indexOf('longsword') !== -1
        || p.indexOf('flamberge') !== -1 || p.indexOf('greataxe') !== -1 || p.indexOf('waraxe') !== -1
        || p.indexOf('hammer') !== -1 || p.indexOf('maul') !== -1 || p.indexOf('gavel') !== -1
        || p.indexOf('cleaver') !== -1 || p.indexOf('paxel') !== -1 || p.indexOf('incinerator') !== -1
        || p.indexOf('annihilator') !== -1 || p.indexOf('immolator') !== -1 || p.indexOf('infernal_forge') !== -1
        || p.indexOf('void_forge') !== -1 || p.indexOf('brontes') !== -1 || p.indexOf('behemoth') !== -1
        || p.indexOf('gesetz') !== -1 || p.indexOf('solar') !== -1 || p.indexOf('ruine') !== -1
        || p.indexOf('torment') !== -1 || p.indexOf('storm_ruler') !== -1 || p.indexOf('astral_breaker') !== -1
        || p.indexOf('devastation') !== -1 || p.endsWith('_axe') || id === 'mowziesmobs:wrought_axe') {
      heavyWeapon.push(id)
      return
    }

    if (p.indexOf('dagger') !== -1 || p.indexOf('knife') !== -1 || p.indexOf('athame') !== -1
        || p.indexOf('katana') !== -1 || p.indexOf('tachi') !== -1 || p.indexOf('rapier') !== -1
        || p.indexOf('satsujin') !== -1 || p.indexOf('murasama') !== -1 || p.indexOf('gauntlet') !== -1
        || p.indexOf('claw') !== -1 || p.indexOf('herrscher') !== -1) {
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
