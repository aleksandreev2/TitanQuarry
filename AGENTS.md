# TitanQuarry development workflow

The maintainer authorizes Codex to commit and push each completed change to
`origin/develop` without asking again. This applies across sessions, including
documentation and configuration changes, unless the maintainer says otherwise.

1. Check the current branch and existing changes before editing. Work on
   `develop` and preserve any unrelated work.
2. Finish one logical change at a time. Include its tests and supporting files
   in the same commit. Run the relevant checks and fix any issues found.
3. Stage only the files or hunks for that change. Keep unrelated user edits,
   secrets, local builds and temporary captures out of the commit. Review
   `git diff --cached --check` and `git diff --cached` before committing
   with a descriptive English message.
4. Push immediately after each commit, before starting the next independent
   change or finishing the task. Check that the outgoing commits belong to
   the task, then run `git -c push.followTags=false push origin HEAD:refs/heads/develop`.
   Verify the pushed commit against `git ls-remote origin refs/heads/develop`.

Never force-push. Changes to `main`, tags and releases require a separate
request. If a push fails, retry safely where possible, keep the local commit
and report any remaining blocker. Include the commit hash and push status in
the final reply. Skip commits for read-only tasks.
