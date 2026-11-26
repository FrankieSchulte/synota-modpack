// priority: 1000
// Custom progression items for ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods

StartupEvents.registry('item', event => {
  event.create('synota:guild_charter')
    .displayName('Frontier Guild Charter')
    .tooltip('§7Proof of induction into the Frontier Guild.')
    .tooltip('§8Open your Questbook to track Tiers, Branches & Market unlocks.')
    .maxStackSize(1)

  event.create('synota:guild_initiation_seal')
    .displayName('Guild Initiation Seal')
    .tooltip('§aTier 0 Capstone — Right-click to unlock Tier 1: The Frontier & Forges')
    .tooltip('§7Unlocks Iron, Tin, Silver, Lead, Tinkers, Magic & Market Tier 1 for your party.')
    .glow(true)
    .maxStackSize(16)

  event.create('synota:guild_respec_scroll')
    .displayName('Guild Respec Scroll')
    .tooltip('§eRight-click to refund all spent Skill Tree points.')
    .tooltip('§7Purchasable anytime from the Frontier Guild Market.')
    .maxStackSize(16)

  event.create('synota:skill_tome_minor')
    .displayName('Frontier Mastery Tome')
    .tooltip('§bRight-click to gain +1 Skill Tree Point.')
    .tooltip('§7Earned through Quests, Boss milestones & rare Guild Bounties.')
    .glow(true)
    .maxStackSize(16)

  event.create('synota:guild_catchup_t1')
    .displayName('Tier I Catch-Up Charter')
    .tooltip('§eRight-click to sync Tier 1: The Frontier & Forges for a new teammate.')
    .tooltip('§7Craftable or purchasable in the Market for friends joining mid-season.')
    .maxStackSize(16)

  event.create('synota:tech_proof_t1')
    .displayName('Foundry Mastery Seal (Tier I)')
    .tooltip('§eTech Branch Proof — Foundry & Flux')
    .tooltip('§7Forged from Tinkers Smeltery & Thermal Metallurgy.')
    .maxStackSize(16)

  event.create('synota:magic_proof_t1')
    .displayName('Arcane Initiate Seal (Tier I)')
    .tooltip('§dMagic Branch Proof — Apprentice Arcana')
    .tooltip('§7Imbued with Ars Nouveau Source & Iron\'s Spells Essence.')
    .maxStackSize(16)

  event.create('synota:frontier_boss_trophy')
    .displayName('Frontier Guardian Trophy')
    .tooltip('§6Tier 1 Boss Proof — Right-click to claim Tier 2 & +1 Curios Slot!')
    .tooltip('§7Dropped by Ferrous Wroughtnaut, Frostmaw, Umvuthi, or Void Blossom.')
    .glow(true)
    .maxStackSize(16)

  event.create('synota:convergence_catalyst')
    .displayName('Magitech Convergence Catalyst')
    .tooltip('§6Forged where high science and deep arcana finally unite.')
    .glow(true)
    .maxStackSize(1)
})
