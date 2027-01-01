---
name: commit
description: Write a commit message for the current changes, following this repo's "ELASTIC-#: <summary>" convention, and print it for copy-pasting into IntelliJ's Commit Message field. Use when the user runs /commit or asks for a commit message. Never creates the commit itself.
allowed-tools: Bash(git status:*), Bash(git diff:*), Bash(git log:*), Bash(git branch:*), Bash(git rev-parse:*), Bash(git show:*)
---

# Commit message

Generate a commit message for the `elastic-search` project. **Output only — the user commits from IntelliJ.**

## Hard rules

- **Never** run `git add`, `git commit`, `git stash`, `git reset`, `git push`, or any command that changes the repository state. Read-only git commands only.
- **Never** write the message into a file (`COMMIT_EDITMSG`, hooks, etc.). It goes into the reply so the user can copy it.
- The final answer ends with **one fenced code block containing nothing but the message** — no comments inside the block, no `git commit -m` wrapper, no quotes around it. It must be paste-ready for IntelliJ's *Commit Message* field.

`$ARGUMENTS` (optional, combinable):

| Argument | Meaning |
|---|---|
| _(empty)_ | Describe everything currently changed. |
| `az` | Write the message in Azerbaijani instead of English. |
| `ELASTIC-12` | Use this ticket key instead of the one from the branch name. |
| `staged` | Describe only the staged changes. |
| any other text | Treat it as a hint about what the change is about. |

## 1. Collect context

Run these together (Bash tool, parallel calls are fine):

```bash
git branch --show-current
git status --porcelain=v1
git diff --stat && git diff                     # unstaged
git diff --cached --stat && git diff --cached   # staged
git log -n 15 --pretty=format:'%s'
```

Read the actual diff, not just the file names — the message must describe **behaviour**, not files. For new files that `git diff` does not show, read them directly.

Scope:
- `staged` passed, or something is already staged and the working tree is otherwise clean → describe the staged changes.
- Otherwise → describe every uncommitted change (staged + unstaged + new files).
- Nothing changed → say so and stop; do not invent a message.

## 2. Ticket key

1. From `$ARGUMENTS` if it contains an `ELASTIC-\d+` token (case-insensitive).
2. Otherwise from the branch name, case-insensitive: `feature/elastic-1` → `ELASTIC-1`. Always uppercase it.
3. If neither yields a key (e.g. on `master`), produce the message without a prefix and mention that before the block.

## 3. Message format

**Short and to the point: one subject line, no body.**

```
ELASTIC-1: Add product search with sorting
```

Rules:

- `<TICKET>: <imperative summary>`, aim for ≤ 50 characters after the ticket key, never more than 72 in total, no trailing dot. English by default; Azerbaijani only when `az` is passed.
- Name the main change only. Leave out details a reviewer sees in the diff (file names, versions, config keys).
- Several related changes → one summary that covers them, not a list.
- Add a body only when the changes cannot honestly fit one line: at most 2 bullets, each under 60 characters.
- Never write filler like "update files", "fix bug", "changes", or a bare "refactor".
- No `Co-Authored-By` or other trailer: the user authors the commit.

## 4. Things worth flagging (outside the code block)

Keep these to one short line each, placed **before** the code block, and never let them block the output:

- A literal password, API key or other secret in `src/main/resources/application*.yml`, `docker-compose.yml`, `.env` or any other config → remind the user to use an environment variable placeholder instead.
- A changed type or analyzer on an existing `@Field` in `Product` → Elasticsearch cannot change it in place; the `products` index has to be recreated and reindexed.
- Files that normally should not be committed: `build/`, `.gradle/`, `.idea/`, `*.iml`, `logs/`, `*.log`, `.env`, `.claude/settings.local.json`.
- Two clearly unrelated changes in the working tree → suggest splitting them and say what the second message would be.

## 5. Output shape

Answer in the user's language around the message. Short note lines (only if there is something to flag), then:

````
```
ELASTIC-1: <summary>
```
````

Nothing after the block.
