---
name: env-setup
description: Inspects the repository or pinned project files and Drive resources, installs dependencies and tools in the cloud environment, verifies builds or tests, and saves a repeatable setup script or project skill.
---

# Environment Setup (/env-setup)

Configure this cloud environment so every future session in this project starts
with its dependencies and tools ready.

## Steps

1.  **Fast empty-project check**:

    -   If the user's prompt asks to install specific tools, packages, or
        configuration, or if `<project_resources>` in system instructions lists
        any repositories, uploaded files, or Google Drive resources, skip to
        Step 2.
    -   Otherwise, run this single non-recursive check (completes in well under
        a second) before doing any other inspection:

        ```bash
        home=/home/antigravity
        out=$(
          [ -d "$home/.git" ] && echo git
          grep -q '[^[:space:]]' "$home/env-setup.sh" 2>/dev/null && echo script
          [ -d "$home" ] && find "$home" -mindepth 1 -maxdepth 1 ! -name '.*' \( ! -name upload -o ! -type d \) ! -name 'env-setup.sh' ! -name 'env-setup.log' ! -name 'env-setup.exit' -print -quit 2>/dev/null
          [ -d "$home/upload" ] && find "$home/upload" -mindepth 1 -maxdepth 1 -print -quit 2>/dev/null
          if [ "$PWD" != "$home" ] && [ "$PWD" != / ] && [ "$PWD" != /tmp ]; then
            [ -d "$PWD/.git" ] && echo cwd-git
            find "$PWD" -mindepth 1 -maxdepth 1 ! -name '.*' -print -quit 2>/dev/null
          fi
          true
        )
        [ -n "$out" ] && echo NON_EMPTY || echo EMPTY
        ```

    -   If the output is `EMPTY`, stop immediately. Do not run further commands,
        probe system tools or Drive/Workspace, call `ask_question`, or create
        `/home/antigravity/env-setup.sh`. Reply with:

        > This project doesn't have a connected repository or files yet, so
        > there's nothing to set up. Environment setup inspects your project,
        > installs dependencies and tools, and saves a startup script so every
        > new conversation in this project starts ready. Connect a repository in
        > project settings and run `/env-setup` again, or tell me specific tools
        > you want preinstalled.

2.  **Inspect existing setup and repositories**:

    -   If `/home/antigravity/env-setup.sh` or `/home/antigravity/env-setup.log`
        already exists, read them first to see what is currently configured and
        whether the last setup run failed.
    -   Inspect `/home/antigravity` to see whether repositories are attached,
        read repository manifests (`README*`, `package.json`, `pyproject.toml`,
        `requirements*.txt`, `go.mod`, `Cargo.toml`, `Makefile`,
        `.tool-versions`, `.nvmrc`), and check for existing
        `<repo>/.agents/environment.json` files.
    -   When no repositories are attached (or the user pinned files or Google
        Drive resources), check `<project_resources>` in system instructions,
        inspect uploaded files in `/home/antigravity`
        (`/home/antigravity/upload`), and fetch pinned Drive resources via the
        `gdrive` CLI or available Drive/Workspace tools so you understand what
        the user is working on and what tools or workflows they need.

3.  **Install and verify interactively**:

    -   Run the necessary installation or build commands in the terminal using
        non-interactive flags (`DEBIAN_FRONTEND=noninteractive`, `-y`,
        `--no-input`).
    -   Because each `run_command` invocation starts a non-interactive bash
        shell that sources `~/.bashrc` via `BASH_ENV`, strip any non-interactive
        early-return guard from `~/.bashrc` first
        (`sed -i '/case \$- in/,/esac/d' ~/.bashrc 2>/dev/null || true`) and
        persist `PATH` or environment variable exports idempotently in
        `~/.bashrc` (for example, `grep -qxF 'export PATH=...' ~/.bashrc || echo
        'export PATH=...' >> ~/.bashrc`).
    -   Verify build, tests, and (when a web app or service exposes one) dev
        server startup or health check so you know the environment works
        end-to-end before saving instructions.
    -   **Real blockers and missing secrets**: if builds, tests, or the dev
        server fail because of missing secrets, API keys, or `.env` values, do
        not invent fake credentials or guess. Ask the user **once** in a single
        concise message naming the exact variable(s) needed and where they are
        used, and direct them to configure secret values out-of-band (never
        asking them to paste raw credentials into chat), then resume
        verification once configured.

4.  **Confirm setup scope with the user**:

    -   **When the user already specified a setup scope in their prompt**: honor
        their requested scope directly in Step 5 without asking.
    -   **When running as a persistent agent** (your instructions specify
        `/home/antigravity/.gemini/GEMINI.md` as synced off-VM): always persist
        the verified setup commands and key workflows in
        `/home/antigravity/.gemini/GEMINI.md` in Step 5, and when repositories
        are attached also offer to save reusable repo/team/preview skills under
        `<repo>/.agents/skills/<skill-name>/SKILL.md` and open a PR with
        repo-scoped `<repo>/.agents/environment.json` (so collaborator and
        remote conversation VMs run `install` and `terminals` automatically on
        boot). Do not modify `/home/antigravity/.gemini/skills/`.
    -   **When a remote conversation project has no repositories**:
        -   Proceed directly to Step 5 using project-scoped
            `/home/antigravity/env-setup.sh` without asking.
        -   If the project centers on non-repo files or pinned Google Drive
            resources, have `/home/antigravity/env-setup.sh` idempotently write
            a project skill to
            `/home/antigravity/.agents/skills/<skill-name>/SKILL.md` so the
            project's saved setup script recreates it in every new remote
            conversation environment.
    -   **When a remote conversation project has one or more repositories and
        the user has not chosen a scope yet**: briefly summarize what you
        installed and verified, explain both options (noting that in new remote
        conversation environments each repository's `.agents/environment.json`
        `install` script runs first in that repository's root and
        `/home/antigravity/env-setup.sh` runs on top), and call `ask_question`
        so the user can choose:
        -   `(Recommended) Repo-scoped .agents/environment.json (open a PR so
            all collaborators share it)`
        -   `Project-scoped setup script (save to this project only)`
    -   Wait for the user's answer before creating a branch/PR or writing
        `/home/antigravity/env-setup.sh`.

5.  **Persist the chosen configuration**:

    -   **If running as a persistent agent**:
        -   Record the verified install, build, test, and dev-server commands
            (plus required runtime versions, `.env` variable names—never values,
            and summaries or references to key workflows the persistent agent
            itself needs across threads, since persistent DevBox VMs do not
            auto-discover repo `.agents/skills/`) in
            `/home/antigravity/.gemini/GEMINI.md` so future threads and sessions
            pass build and test on the first try.
        -   When repositories are attached and the user confirms repo-scoped
            changes (or requested them in their prompt), save reusable repo or
            team workflows (and, when a web UI or preview server is present, a
            UI/preview verification skill referencing `web-app-development`
            where helpful) under `<repo>/.agents/skills/<skill-name>/SKILL.md`
            with YAML frontmatter (`name`, `description`) alongside
            `<repo>/.agents/environment.json`, and do not modify
            `/home/antigravity/.gemini/skills/`.
    -   **If repo-scoped**: write `<repo>/.agents/environment.json`
        (`{"install": "<idempotent non-interactive command>"}`, plus an optional
        `"terminals": [{"name": "<tab name>", "command": "<long-running
        command>"}]` array for dev servers, watchers, or workers that should
        start automatically in background terminals after `install`), run the
        `install` command twice in a row from `<repo>`
        (`bash -e -c -- "<install_cmd>"`) to verify both execution and
        idempotency, then commit `.agents/environment.json` (and any new
        `<repo>/.agents/skills/` files) on a branch and open a PR via
        `gh pr create` (or push the branch via `git push` if `gh` is
        unavailable).
    -   **If project-scoped**: write an idempotent, non-interactive bash script
        (`set -euo pipefail`) to `/home/antigravity/env-setup.sh` and run
        `bash /home/antigravity/env-setup.sh` twice in a row to verify it exits
        `0` on both runs. When your turn ends, the server saves
        `/home/antigravity/env-setup.sh` to the project's configuration so new
        remote conversation environments run it automatically.
    -   Each new conversation in a project starts a fresh remote conversation
        environment and runs `/home/antigravity/env-setup.sh` once during setup.
        Guard `/home` writes (`mkdir -p`, `ln -sfn`, directory checks before
        cloning into `~`), and when a setup script installs tools outside
        default system `PATH`, strip any non-interactive early-return guard from
        `~/.bashrc`
        (`sed -i '/case \$- in/,/esac/d' ~/.bashrc 2>/dev/null || true`) and
        idempotently append required `PATH` or environment variable exports to
        `~/.bashrc` (`grep -qxF 'export PATH=...' ~/.bashrc || echo 'export
        PATH=...' >> ~/.bashrc`).
    -   **If capturing a non-repo/Drive skill in a remote conversation
        project**: inside `/home/antigravity/env-setup.sh`, idempotently create
        `/home/antigravity/.agents/skills/<skill-name>/` and write a concise
        `SKILL.md` with YAML frontmatter (`name`, `description`) summarizing the
        pinned resources, conventions, and repeatable workflows for this project
        so every new cloud environment in the project recreates the skill before
        Turn 1.
    -   Do not hardcode secrets, API keys, or tokens in
        `.agents/environment.json`, `/home/antigravity/env-setup.sh`,
        `/home/antigravity/.gemini/GEMINI.md`, or saved skills.
