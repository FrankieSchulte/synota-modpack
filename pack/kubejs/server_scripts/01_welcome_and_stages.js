// priority: 100
// First-join onboarding and Frontier Guild stage hooks

PlayerEvents.loggedIn(event => {
  const { player } = event

  if (!player.persistentData.getBoolean('synota_initialized')) {
    player.persistentData.putBoolean('synota_initialized', true)
    player.stages.add(global.SYNOTA_STAGES.TEAM_TIERS.T0)
    player.give('synota:guild_charter')
    player.tell(Text.translate('synota.welcome.title').gold().bold())
    player.tell(Text.translate('synota.welcome.subtitle').gray())
  }
})
