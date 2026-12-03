// priority: 1000
// Canonical stage IDs matching docs/stages_and_tiers.md
// NeoForge 1.21.1 / KubeJS 2101.7

global.synota.SYNOTA_STAGES = {
  TEAM_TIERS: {
    T0: 'tier_0_homestead',
    T1: 'tier_1_frontier',
    T2: 'tier_2_sky_and_steel',
    T3: 'tier_3_scorched_depths',
    T4: 'tier_4_void_mastery',
    T5: 'tier_5_convergence',
  },
  PLAYER_TECH: {
    T1: 'tech_t1_foundry',
    T2: 'tech_t2_industrial',
    T3: 'tech_t3_logistics',
    T4: 'tech_t4_quantum',
  },
  PLAYER_MAGIC: {
    T1: 'magic_t1_initiate',
    T2: 'magic_t2_botanical',
    T3: 'magic_t3_occult',
    T4: 'magic_t4_archmage',
  },
  HYBRID: {
    EARLY: 'magitech_synergy_early',
    APEX: 'magitech_synergy_apex',
  },
  BOSSES: {
    T1: 'boss_t1_frontier_slain',
    T2: 'boss_t2_sun_spirit_slain',
    T3: 'boss_t3_nether_lord_slain',
    T4: 'boss_t4_guardians_slain',
    T5: 'boss_t5_apex_conquered',
  },
  CURIOS: {
    T1: 'curios_slot_t1',
    T2: 'curios_slot_t2',
    T4: 'curios_slot_t4',
  },
}

global.synota.SYNOTA_STAGE_LABELS = {
  tier_0_homestead: 'Tier 0: Primitive Homestead',
  tier_1_frontier: 'Tier 1: The Frontier & Forges',
  tier_2_sky_and_steel: 'Tier 2: Sky & Steel',
  tier_3_scorched_depths: 'Tier 3: Scorched Depths',
  tier_4_void_mastery: 'Tier 4: Void & Mastery',
  tier_5_convergence: 'Tier 5: Magitech Convergence',
  tech_t1_foundry: 'Tech I: Metalworks & Silent Gear',
  tech_t2_industrial: 'Tech II: Oritech, Dire Things & Steam',
  tech_t3_logistics: 'Tech III: Conduits, RS2 & Foregoing',
  tech_t4_quantum: 'Tech IV: Mekanism, Quantum & Autocrafting',
  magic_t1_initiate: 'Magic I: Apprentice Arcana',
  magic_t2_botanical: 'Magic II: Nature\'s Aura & Source',
  magic_t3_occult: 'Magic III: Spirits, Blood & Soul Alchemy',
  magic_t4_archmage: 'Magic IV: Depth, Evil & Hephaestus Mastery',
  magitech_synergy_early: 'Early Magitech Synergy',
  magitech_synergy_apex: 'Apex Magitech Convergence',
  boss_t1_frontier_slain: 'Frontier Guardian Conquered',
  boss_t2_sun_spirit_slain: 'Aether Sun Spirit Conquered',
  boss_t3_nether_lord_slain: 'Nether Lord Conquered',
  boss_t4_guardians_slain: 'Void Guardians Conquered',
  boss_t5_apex_conquered: 'Apex Convergence Conquered',
  curios_slot_t1: '+1 Curios Accessory Slot (Tier I)',
  curios_slot_t2: '+1 Curios Accessory Slot (Tier II)',
  curios_slot_t4: '+1 Curios Accessory Slot (Tier IV)',
}

global.synota.SYNOTA_PARTY_STAGES = [
  'tier_0_homestead',
  'tier_1_frontier',
  'tier_2_sky_and_steel',
  'tier_3_scorched_depths',
  'tier_4_void_mastery',
  'tier_5_convergence',
  'boss_t1_frontier_slain',
  'boss_t2_sun_spirit_slain',
  'boss_t3_nether_lord_slain',
  'boss_t4_guardians_slain',
  'boss_t5_apex_conquered',
]
