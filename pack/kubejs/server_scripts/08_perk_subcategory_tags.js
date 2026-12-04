// priority: 620
// Dynamically tags all registered weapons & shields with #synota:perk_* item tags
// matching WeaponClassifier.java so players can filter subcategories directly in JEI!
// Covers Vanilla 1.21 (Mace, Trident, Bows), Simply Swords, Scorched Guns Neoforged,
// Cataclysm: Spellbooks, Reliquary, Silent Gear, Oritech, Just Dire Things, Modern
// Industrialization, EvilCraft, Eternal Starlight, Born in Chaos, Enigmatic Legacy+,
// The Aether's Delight, Cataclysm, Mowzie's Mobs, Orbital Railgun, and Epic Fight / WoM.
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2101.7 / Rhino rule).

// Exact JAR-verified Scorched Guns 1.5 firearms (data/scguns/guns/*.json)
var SYNOTA_SCGUNS_FIREARMS = {
  arc_worker: true, astella: true, auvtomag: true, basker: true, big_bore: true,
  birdfeeder: true, blasphemy: true, blooper: true, blunderbuss: true, bomb_lance: true,
  boomstick: true, brawler: true, bruiser: true, callwell: true, callwell_conversion: true,
  callwell_terminal: true, carapice: true, cogloader: true, combat_shotgun: true, cr4k_mining_laser: true,
  crusader: true, cyclone: true, dark_matter: true, defender_pistol: true, doublet: true,
  dozier_rl: true, drill: true, drill_conversion: true, earths_corpse: true, echoes_2: true,
  fencer_carabine: true, fencer_thumper: true, flayed_god: true, flintlock_pistol: true, floundergat: true,
  forlorn_hope: true, freyr: true, gale: true, gattaler: true, gauss_rifle: true,
  grandle: true, grandle_og: true, greaser_smg: true, gyrojet_pistol: true, hammer_gl: true,
  handcannon: true, homemaker: true, howler: true, howler_conversion: true, hullbreaker: true,
  hyperbaria: true, inertial: true, inquisitor: true, iron_javelin: true, iron_spear: true,
  jackhammer: true, jr_wristbreaker: true, kalaskah: true, killer_23: true, kiln_gun: true,
  krauser: true, laser_musket: true, libertas: true, llr_director: true, lockewood: true,
  locust: true, lone_wonder: true, longarm: true, m22_waltz: true, m3_carabine: true,
  m3_marksman: true, mak_mkii: true, makeshift_rifle: true, mangalitsa: true, marlin: true,
  mas_55: true, mas_peddler: true, micina: true, minksy: true, mk43_rifle: true,
  mokova: true, musket: true, nailer: true, nervepinch: true, newborn_cyst: true,
  niami: true, osgood_50: true, pax: true, plasgun: true, plasmabuss: true,
  prima_materia: true, prush_gun: true, pulsar: true, pyroclastic_flow: true, railworker: true,
  rat_king_and_queen: true, raygun: true, red_raydar: true, repeating_musket: true, rg_jigsaw: true,
  ribs_glory: true, rocket_rifle: true, rusty_gnat: true, saketini: true, saketini_ironport: true,
  scrapper: true, scratches: true, sculk_resonator: true, sequoia: true, shard_culler: true,
  shellurker: true, soul_drummer: true, spirulida: true, spitfire: true, sterilizer: true,
  stigg: true, stiletto: true, super_shotgun: true, terra_incognita: true, teslock_rifle: true,
  thunderhead: true, tl_runner: true, trenchur: true, triquetra: true, trotters: true,
  truant: true, turnpike: true, ultra_knight_hawk: true, umax_pistol: true, uppercut: true,
  valora: true, venturi: true, vulcanic_repeater: true, waltz_conversion: true, weevil: true,
  whispers: true, whistler: true, whizzbanger: true, winnie: true, winnie_millend: true,
  zilk_45: true,
}

// Simply Swords uniques aligned 1:1 with WeaponClassifier.java
var SYNOTA_SIMPLYSWORDS_REACH = {
  magispear: true, magiscythe: true, watching_warglaive: true, soulrender: true,
  soulpyre: true, icewhisper: true, arcanethyst: true, thunderbrand: true,
  livyatan: true, wickpiercer: true, frostfall: true, flamewind: true,
  tempest: true, dreadtide: true, caelestis: true, dawnquiver: true,
  riftmane: true, ribboncleaver: true,
}

var SYNOTA_SIMPLYSWORDS_HEAVY = {
  mjolnir: true, hearthflame: true, soulkeeper: true, enigma: true,
  hiveheart: true, awakened_lichblade: true, waking_lichblade: true,
  slumbering_lichblade: true, the_devourer: true, sword_on_a_stick: true,
  waxweaver: true, sunfire: true, harbinger: true, stormbringer: true,
  decaying_relic: true, dormant_relic: true, righteous_relic: true, tainted_relic: true,
}

var SYNOTA_SIMPLYSWORDS_FAST = {
  emberblade: true, emberlash: true, bramblethorn: true, molten_edge: true,
  storms_edge: true, stars_edge: true, shadowsting: true, soulstealer: true,
  soulstalker: true, whisperwind: true, bloodwake: true, chompolotl: true,
  dreadwhisper: true, gloampiercer: true, stormscale: true, ionbound_stormscale: true,
  wraithfang: true, wraithmaw: true, magiblade: true, magic_estoc: true,
  twisted_blade: true, twilight: true,
}

// Exact full-ID weapon overrides (100% aligned with WeaponClassifier.java — zero JEI/tooltip divergence!)
var SYNOTA_EXACT_WEAPON_PERKS = {
  'aether:pig_slayer': 'fast',
  'born_in_chaos_v1:birch_branches': 'reach',
  'born_in_chaos_v1:icy_sweetness': 'heavy',
  'born_in_chaos_v1:soulbane': 'heavy',
  'born_in_chaos_v1:supreme_measure': 'heavy',
  'cataclysm:black_steel_targe': 'shield',
  'cataclysm:khopesh': 'fast',
  'cataclysm:meat_shredder': 'heavy',
  'cataclysm:wrath_of_the_desert': 'archery',
  'enigmaticlegacyplus:ender_slayer': 'heavy',
  'epicfight:bokken': 'fast',
  'eternal_starlight:glistering_morning_star': 'heavy',
  'eternal_starlight:rage_of_stars': 'spellblade',
  'irons_spellbooks:hellrazor': 'spellblade',
  'irons_spellbooks:magehunter': 'spellblade',
  'irons_spellbooks:misery': 'spellblade',
  'irons_spellbooks:spellbreaker': 'spellblade',
  'irons_spellbooks:twilight_gale': 'spellblade',
  'malum:edge_of_deliverance': 'spellblade',
  'malum:sundering_anchor': 'heavy_thrown',
  'malum:unwinding_chaos': 'spellblade',
  'malum:weight_of_worlds': 'spellblade',
  'reliquary:mercy_cross': 'heavy',
  'simplyswords:decaying_relic': 'spellblade',
  'simplyswords:dormant_relic': 'spellblade',
  'simplyswords:righteous_relic': 'spellblade',
  'simplyswords:tainted_relic': 'spellblade',
  'wom:blackstar': 'reach',
}

var SYNOTA_SCGUNS_HEAVY_ENERGY = {
  arc_worker: true, astella: true, blasphemy: true, blooper: true, bomb_lance: true,
  cr4k_mining_laser: true, dark_matter: true, dozier_rl: true, earths_corpse: true,
  echoes_2: true, fencer_thumper: true, flayed_god: true, freyr: true, gauss_rifle: true,
  gyrojet_pistol: true, hammer_gl: true, hullbreaker: true, hyperbaria: true,
  laser_musket: true, llr_director: true, locust: true, newborn_cyst: true,
  plasgun: true, plasmabuss: true, prima_materia: true, pulsar: true,
  pyroclastic_flow: true, railworker: true, raygun: true, red_raydar: true,
  rocket_rifle: true, sculk_resonator: true, shard_culler: true, shellurker: true,
  soul_drummer: true, sterilizer: true, terra_incognita: true, teslock_rifle: true,
  thunderhead: true, whizzbanger: true,
}

ServerEvents.tags('item', function (event) {
  var allIds = Item.getTypeList ? Item.getTypeList() : Ingredient.all.itemIds
  var longReach = []
  var heavyWeapon = []
  var fastBlade = []
  var spellblade = []
  var archery = []
  var firearms = []
  var heavyOrdnance = []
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
    '_remnant', '_relic', '_tablet', '_forge', '_gem', '_slot', 'guide_book',
  ]

  allIds.forEach(function (rawId) {
    var id = String(rawId)
    var parts = id.split(':')
    if (parts.length !== 2) return
    var ns = parts[0].toLowerCase()
    var p = parts[1].toLowerCase()

    // Exact full-ID overrides (checked first before skipTokens so unique relics & named weapons always match)
    var exactKind = SYNOTA_EXACT_WEAPON_PERKS[id]
    if (exactKind) {
      if (exactKind === 'reach') longReach.push(id)
      else if (exactKind === 'heavy') heavyWeapon.push(id)
      else if (exactKind === 'heavy_thrown') {
        heavyWeapon.push(id)
        thrown.push(id)
      }
      else if (exactKind === 'fast') fastBlade.push(id)
      else if (exactKind === 'spellblade') spellblade.push(id)
      else if (exactKind === 'archery') archery.push(id)
      else if (exactKind === 'shield') shields.push(id)
      return
    }

    // Direct exact-ID handlers for Scorched Guns firearms, Cataclysm: Spellbooks, and Reliquary
    if (ns === 'scguns') {
      if (SYNOTA_SCGUNS_FIREARMS[p] === true) {
        if (SYNOTA_SCGUNS_HEAVY_ENERGY[p] === true) {
          heavyOrdnance.push(id)
        } else {
          firearms.push(id)
        }
        if (p === 'iron_javelin' || p === 'iron_spear') {
          thrown.push(id)
        }
        return
      }
      if (p === 'cog_mace' || p === 'anthralite_hammer' || p === 'anthralite_paxel' || p === 'anthralite_axe') {
        heavyWeapon.push(id)
        return
      }
      if (p === 'anthralite_knife') {
        fastBlade.push(id)
        return
      }
      return
    }

    if (ns === 'cataclysm_spellbooks') {
      if (p === 'amber_staff' || p === 'bloom_stone_staff' || p === 'coral_staff' || p === 'void_staff') {
        longReach.push(id)
        return
      }
      if (p === 'monstrous_flamberge' || p === 'hellfire_forge' || p === 'the_berserker' || p === 'the_combuster' ||
          p === 'murasama_blade' || p === 'gauntlet_of_power' || p === 'the_nightstalker' || p === 'spellstealer' ||
          p === 'burst_sheath' || p === 'spirit_sunderer') {
        spellblade.push(id)
        return
      }
      if (p === 'gauntlet_of_gattling' || p === 'disc_driver') {
        heavyOrdnance.push(id)
        return
      }
      return
    }

    if (ns === 'irons_spellbooks') {
      if (p.indexOf('rapier') !== -1 || p.indexOf('flamberge') !== -1 || p.indexOf('spellbreaker') !== -1 ||
          p.indexOf('hellrazor') !== -1 || p.indexOf('magehunter') !== -1 || p.indexOf('misery') !== -1 ||
          p.indexOf('twilight_gale') !== -1 || p.indexOf('boreal_blade') !== -1 || p.indexOf('decrepit_scythe') !== -1 ||
          p.indexOf('truthseeker') !== -1) {
        spellblade.push(id)
        return
      }
    }

    if (ns === 'ars_nouveau' || ns === 'ars_elemental') {
      if (p.indexOf('enchanters_sword') !== -1 || p.indexOf('enchanters_scythe') !== -1) {
        spellblade.push(id)
        return
      }
    }

    if (ns === 'malum') {
      if (p === 'soul_stained_steel_sword' || p === 'soul_stained_steel_scythe' || p === 'soul_stained_steel_axe' ||
          p === 'tyrving' || p === 'edge_of_deliverance' || p === 'weight_of_worlds' || p === 'unwinding_chaos') {
        spellblade.push(id)
        return
      }
    }

    if (ns === 'eternal_starlight') {
      if (p === 'rage_of_stars' || p === 'energy_sword' || p === 'starfire_sword' ||
          p === 'moonring_greatsword' || p === 'shattered_sword') {
        spellblade.push(id)
        return
      }
    }

    if (ns === 'reliquary') {
      if (p === 'handgun') {
        firearms.push(id)
        return
      }
      if (p === 'magicbane') {
        spellblade.push(id)
        return
      }
      if (p === 'mercy_cross') {
        heavyWeapon.push(id)
        return
      }
      return
    }

    // Silent Gear non-weapon part guard (matches WeaponClassifier.isSilentGearNonWeaponPart)
    if (ns === 'silentgear') {
      if (
        p.indexOf('blueprint') !== -1 || p.indexOf('template') !== -1 || p.indexOf('guide_book') !== -1 ||
        p.endsWith('_part') || p.endsWith('_head') || p.endsWith('_blade') || p.endsWith('_rod') ||
        p.endsWith('_tip') || p.endsWith('_grip') || p.endsWith('_binding') || p.endsWith('_lining') ||
        p.endsWith('_coating') || p.endsWith('_fletching') || p.endsWith('_bowstring') ||
        p.endsWith('_casing') || p.endsWith('_plates') || p.endsWith('_shard') ||
        p.endsWith('_fragment') || p.endsWith('_limbs') || p.endsWith('_prongs')
      ) {
        return
      }
    }

    // Simply Swords explicit unique classification (before generic skip tokens)
    if (ns === 'simplyswords') {
      if (p.indexOf('chakram') !== -1) {
        thrown.push(id)
        fastBlade.push(id)
        return
      }
      if (p.indexOf('runic_') === 0 || p === 'magiblade' || p === 'magiscythe' || p === 'magispear' ||
          p.endsWith('estoc') || p === 'arcanethyst' || p === 'caelestis' || p.indexOf('lichblade') !== -1 ||
          p === 'decaying_relic' || p === 'dormant_relic' || p === 'righteous_relic' || p === 'tainted_relic') {
        spellblade.push(id)
        return
      }
      if (SYNOTA_SIMPLYSWORDS_REACH[p] === true) {
        longReach.push(id)
        return
      }
      if (SYNOTA_SIMPLYSWORDS_HEAVY[p] === true) {
        heavyWeapon.push(id)
        return
      }
      if (SYNOTA_SIMPLYSWORDS_FAST[p] === true) {
        fastBlade.push(id)
        return
      }
    }

    // Skip obvious non-weapon items & craft components
    for (var s = 0; s < skipTokens.length; s++) {
      if (p.indexOf(skipTokens[s]) !== -1) return
    }

    if (p.indexOf('shield') !== -1 || p.indexOf('bulwark') !== -1 || p.indexOf('aegis') !== -1 || p.indexOf('targe') !== -1) {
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
      p.indexOf('railgun') !== -1 || p.indexOf('laser_gatling') !== -1 || p.indexOf('shoulder_weapon') !== -1 ||
      p.indexOf('ender_blaster') !== -1 || p.indexOf('infinity_launcher') !== -1 || p.indexOf('portable_laser') !== -1 ||
      p.indexOf('powder_cannon') !== -1 || p.indexOf('meteor_cannon') !== -1 || p.indexOf('rocket_launcher') !== -1
    ) {
      heavyOrdnance.push(id)
    } else if (
      p.indexOf('pistol') !== -1 || p.indexOf('rifle') !== -1 || p.indexOf('shotgun') !== -1 ||
      p.indexOf('blunderbuss') !== -1 || p.indexOf('handcannon') !== -1 ||
      p.indexOf('gatling') !== -1 || p.indexOf('dart_shooter') !== -1 ||
      p.indexOf('blowgun') !== -1 || p.indexOf('vulcan') !== -1 ||
      p.indexOf('mana_gun') !== -1 || p.indexOf('flare_gun') !== -1 || p.indexOf('napoleon') !== -1
    ) {
      firearms.push(id)
    }

    if (
      p.indexOf('shuriken') !== -1 || p.indexOf('chakram') !== -1 || p.indexOf('throwing') !== -1 ||
      p.indexOf('kunai') !== -1 || p.indexOf('boomerang') !== -1 || p.indexOf('slingshot') !== -1 ||
      p.indexOf('lightning_knife') !== -1 || p.indexOf('trident') !== -1 || p.indexOf('coral_spear') !== -1 ||
      p.indexOf('coral_bardiche') !== -1 || p.indexOf('ceraunus') !== -1 || p.indexOf('astrape') !== -1 ||
      p.indexOf('brontes') !== -1 || p.indexOf('shadow_glaive') !== -1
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
      p.indexOf('torment') !== -1 || p.indexOf('large_sword') !== -1 || p.indexOf('darkwarblade') !== -1 ||
      p.indexOf('tyrving') !== -1 || p.indexOf('the_twist') !== -1 || p.indexOf('annihilating_sword') !== -1 ||
      p.indexOf('storm_ruler') !== -1 || p.indexOf('astral_breaker') !== -1 ||
      p.indexOf('devastation') !== -1 || p.indexOf('wretched_claymore') !== -1 ||
      p.indexOf('sword_on_a_stick') !== -1 || p.indexOf('soul_brazier') !== -1 ||
      p.endsWith('_axe') || id === 'mowziesmobs:wrought_axe' || id === 'modern_industrialization:quantum_sword'
    ) {
      heavyWeapon.push(id)
      return
    }

    var isSai = p === 'sai' || p.endsWith('_sai')
    if (
      p.indexOf('dagger') !== -1 || p.indexOf('knife') !== -1 || p.indexOf('kunai') !== -1 ||
      p.indexOf('athame') !== -1 || p.indexOf('katana') !== -1 || p.indexOf('tachi') !== -1 ||
      p.indexOf('uchigatana') !== -1 || p.indexOf('rapier') !== -1 || p.indexOf('saber') !== -1 ||
      p.indexOf('cutlass') !== -1 || p.indexOf('machete') !== -1 || p.indexOf('twinblade') !== -1 ||
      isSai || p.indexOf('sickle') !== -1 || p.indexOf('satsujin') !== -1 ||
      p.indexOf('murasama') !== -1 || p.indexOf('gauntlet') !== -1 || p.indexOf('claw') !== -1 ||
      p.indexOf('knuckle') !== -1 || p.indexOf('kama') !== -1 || p.indexOf('jabberwocky') !== -1 ||
      p.indexOf('herrscher') !== -1 || p.indexOf('bayonet') !== -1 || p.indexOf('glove') !== -1 ||
      p.indexOf('fist') !== -1
    ) {
      fastBlade.push(id)
    }
  })

  if (longReach.length > 0) event.add('synota:perk_long_reach', longReach)
  if (heavyWeapon.length > 0) event.add('synota:perk_heavy_weapon', heavyWeapon)
  if (fastBlade.length > 0) event.add('synota:perk_fast_blade', fastBlade)
  if (spellblade.length > 0) event.add('synota:perk_spellblade', spellblade)
  if (archery.length > 0) event.add('synota:perk_archery', archery)
  if (firearms.length > 0) event.add('synota:perk_firearms', firearms)
  if (heavyOrdnance.length > 0) event.add('synota:perk_heavy_ordnance', heavyOrdnance)
  if (thrown.length > 0) event.add('synota:perk_thrown', thrown)
  if (shields.length > 0) event.add('synota:perk_shield', shields)
})
