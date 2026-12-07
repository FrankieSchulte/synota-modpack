// priority: 735
// ScrubNub Synota's Suite — Extended Industrialization Tier 2-5 Progression & Balance
// Aligns every Extended Industrialization machine, tool, weapon, and armor piece with
// Modern Industrialization's Frontier Tier boundaries (Steam=T2, LV/MV=T3, HV/EV=T4, Quantum=T5).
// NeoForge 1.21.1 / KubeJS 2101.7 / AStages 2.5.3 (strict ES5 var/function discipline).

var EI_T2_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T2
var EI_T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

var EI_T3_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var EI_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var EI_T4_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var EI_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

var EI_T5_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T5
var EI_T5_DESC = 'Tier 5: Magitech Convergence (Apex Endgame)'

// =========================================================================
// 1. TIER 2: STEAM AGE (BRONZE & STEEL MACHINES + STEAM CHAINSAW)
// =========================================================================
global.synota.synotaRestrictItemsSoftLoot('synota/t2_extended_industrialization_steam', EI_T2_STAGE, EI_T2_DESC, [
  'extended_industrialization:bronze_bending_machine',
  'extended_industrialization:bronze_composter',
  'extended_industrialization:bronze_solar_boiler',
  'extended_industrialization:bronze_waste_collector',
  'extended_industrialization:steel_alloy_smelter',
  'extended_industrialization:steel_bending_machine',
  'extended_industrialization:steel_brewery',
  'extended_industrialization:steel_canning_machine',
  'extended_industrialization:steel_composter',
  'extended_industrialization:steel_honey_extractor',
  'extended_industrialization:steel_solar_boiler',
  'extended_industrialization:steel_waste_collector',
  'extended_industrialization:large_steam_furnace',
  'extended_industrialization:large_steam_macerator',
  'extended_industrialization:steam_farmer',
  'extended_industrialization:steam_chainsaw',
])

// =========================================================================
// 2. TIER 3: ELECTRIC AGE LV & MV (ELECTRIC MACHINES, CHAINER, SOLAR LV/MV, TESLA COIL)
// =========================================================================
global.synota.synotaRestrictItemsSoftLoot('synota/t3_extended_industrialization_lv_mv', EI_T3_STAGE, EI_T3_DESC, [
  'extended_industrialization:electric_alloy_smelter',
  'extended_industrialization:electric_bending_machine',
  'extended_industrialization:electric_brewery',
  'extended_industrialization:electric_canning_machine',
  'extended_industrialization:electric_composter',
  'extended_industrialization:electric_farmer',
  'extended_industrialization:electric_honey_extractor',
  'extended_industrialization:electric_waste_collector',
  'extended_industrialization:large_electric_furnace',
  'extended_industrialization:large_electric_macerator',
  'extended_industrialization:lv_solar_panel',
  'extended_industrialization:mv_solar_panel',
  'extended_industrialization:lv_photovoltaic_cell',
  'extended_industrialization:mv_photovoltaic_cell',
  'extended_industrialization:universal_transformer',
  'extended_industrialization:large_configurable_chest',
  'extended_industrialization:machine_chainer',
  'extended_industrialization:machine_chainer_relay',
  'extended_industrialization:machine_config_card',
  'extended_industrialization:robot_auto_feeder',
  'extended_industrialization:electric_beacon',
  'extended_industrialization:tesla_coil',
  'extended_industrialization:tesla_receiver',
  'extended_industrialization:tesla_calibrator',
  'extended_industrialization:tesla_particle_generator',
  'extended_industrialization:lv_tesla_receiver_hatch',
  'extended_industrialization:mv_tesla_receiver_hatch',
])

// =========================================================================
// 3. TIER 4: ELECTRIC AGE HV, EV & SUPERCONDUCTOR (PROCESSING ARRAY, TESLA TOWER, NANO GEAR)
// =========================================================================
global.synota.synotaRestrictItemsSoftLoot('synota/t4_extended_industrialization_hv_ev', EI_T4_STAGE, EI_T4_DESC, [
  'extended_industrialization:hv_solar_panel',
  'extended_industrialization:hv_photovoltaic_cell',
  'extended_industrialization:processing_array',
  'extended_industrialization:tesla_tower',
  'extended_industrialization:lethal_tesla_coil',
  'extended_industrialization:hv_tesla_receiver_hatch',
  'extended_industrialization:ev_tesla_receiver_hatch',
  'extended_industrialization:tesla_handheld_receiver',
  'extended_industrialization:tesla_interdimensional_upgrade',
  'extended_industrialization:superconductor_tesla_winding',
  'extended_industrialization:looting_module',
  'extended_industrialization:silk_touch_module',
  'extended_industrialization:electric_mining_drill',
  'extended_industrialization:electric_chainsaw',
  'extended_industrialization:nano_saber',
  'extended_industrialization:ultimate_laser_drill',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t4_extended_industrialization_nano_armor', EI_T4_STAGE, EI_T4_DESC, [
  'extended_industrialization:nano_helmet',
  'extended_industrialization:nyano_helmet',
  'extended_industrialization:nano_chestplate',
  'extended_industrialization:nano_leggings',
  'extended_industrialization:nano_boots',
])

// =========================================================================
// 4. TIER 5: MAGITECH CONVERGENCE APEX (QUANTUM NANO GEAR & GRAVICHESTPLATE)
// =========================================================================
global.synota.synotaRestrictItemsSoftLoot('synota/t5_extended_industrialization_quantum', EI_T5_STAGE, EI_T5_DESC, [
  'extended_industrialization:nano_quantum_saber',
  'extended_industrialization:superconductor_tesla_receiver_hatch',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t5_extended_industrialization_quantum_armor', EI_T5_STAGE, EI_T5_DESC, [
  'extended_industrialization:nano_quantum_helmet',
  'extended_industrialization:nyano_quantum_helmet',
  'extended_industrialization:nano_quantum_chestplate',
  'extended_industrialization:nano_quantum_leggings',
  'extended_industrialization:nano_quantum_boots',
  'extended_industrialization:nano_gravichestplate',
])
