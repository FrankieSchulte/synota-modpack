# Cross-Agent Handoff Dropbox

Each parallel agent owns **only its own handoff file** in this directory so agents can share verified mod IDs, newly registered `synota:` items, Market prices, and new `/synota` commands without ever editing another agent's files or causing merge conflicts:

- `from_synota_core.md` — Agent 1 (`feat/synota-core`)
- `from_quests_gating.md` — Agent 2 (`feat/quests-and-gating`)
- `from_skills_economy.md` — Agent 3 (`feat/skills-and-economy`)
- `from_mod_integration.md` — Agent 4 (`feat/mod-integration`)
- `from_visuals_perf.md` — Agent 5 (`feat/visuals-and-perf`)
- `from_oracle.md` — Agent 6 (`feat/synota-oracle`)
- `from_integrator.md` — Main / Integrator (`main`)

See [`../AGENT_OWNERSHIP.md`](../AGENT_OWNERSHIP.md) for the full ownership matrix and merge workflow.
