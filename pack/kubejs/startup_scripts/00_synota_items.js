// priority: 1000
// Custom progression items for ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods

StartupEvents.registry('item', event => {
  event.create('synota:guild_charter')
    .displayName('Frontier Guild Charter')
    .tooltip('§7Proof of induction into the Frontier Guild.')
    .maxStackSize(1)

  event.create('synota:guild_respec_scroll')
    .displayName('Guild Respec Scroll')
    .tooltip('§7Purchased from the Frontier Market to reset Skill Tree points.')
    .maxStackSize(16)

  event.create('synota:tech_proof_t1')
    .displayName('Foundry Mastery Seal (Tier I)')
    .tooltip('§eTech Branch Proof — Foundry & Flux')
    .maxStackSize(16)

  event.create('synota:magic_proof_t1')
    .displayName('Arcane Initiate Seal (Tier I)')
    .tooltip('§dMagic Branch Proof — Apprentice Arcana')
    .maxStackSize(16)

  event.create('synota:convergence_catalyst')
    .displayName('Magitech Convergence Catalyst')
    .tooltip('§6Forged where high science and deep arcana finally unite.')
    .glow(true)
    .maxStackSize(1)
})
