@AGENTS.md

## Claude Code notes

- `claude` starts as the `architect` agent (`.claude/settings.json` → `"agent": "architect"`). For a quick direct
  implementation session use `claude --agent developer`.
- Model aliases are pinned in `.claude/settings.json` (`ANTHROPIC_DEFAULT_{OPUS,SONNET,HAIKU}_MODEL` → 5.5).
- HITL questions use the `AskUserQuestion` tool. Delegation uses the `Agent` tool with the agent names listed above.
- Workers run as **background subagents in parallel**. Completion notifications report back to the architect;
  `SendMessage` resumes or steers a worker, and `TaskStop` cancels one. You can watch them in `/tasks`.
- Forks and built-in general agents are denied in `.claude/settings.json`, so every delegation goes to a routed
  model.
- Optional per-task isolation: `isolation: "worktree"` (branches from `HEAD`; `.worktreeinclude` copies
  `local.properties`).
- Release and deploy workflows are user-invoked skills: `/release <version>`, `/publish-local`, `/docs-deploy`,
  `/commit`. Pushes, tags, GitHub Releases, workflow dispatches and Maven Local publishes always ask for permission;
  Maven Central publishing from a local machine is denied (CI publishes from a GitHub Release).
- Serena has been retired. Its memories were checked against the code and moved into this file and the skills.
