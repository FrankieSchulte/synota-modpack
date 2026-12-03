// priority: 1000
// KubeJS 7 (NeoForge 1.21.1) disallows direct property assignment on `global` from server_scripts.
// Exposing a mutable namespace object from startup_scripts lets server_scripts share constants/helpers cleanly.
global.synota = global.synota || {}
