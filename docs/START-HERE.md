# Start here

**Important Things** is a free Android app for two people. Each person keeps
their own list of important things, and both of you can see (and edit) both
lists. It runs on Firebase (free Spark plan, Google sign-in) and is sideloaded;
it updates itself from this repo's GitHub Releases.

## Current status (2026-12-19)

- Live version: **v1.4.0** (released 2026-12-08) on both phones.
- Working: two lists, Top and Reminders tabs, put away, bell reminders with a
  scheduled check-in, "What's changed" card, one configurable home-screen
  widget, colors and themes, in-app updates.
- Open: [PR 8](https://github.com/Monticorethelion/ImportantThings/pull/8)
  (delete test builds after 2 days), waiting on a decision since 2026-12-10.

## Next 3 steps

1. Decide whether to merge PR 8.
2. Check whether the GitHub Actions storage warning is still showing (see
   [BACKLOG](BACKLOG.md#open-questions)).
3. Pick the next feature from the [BACKLOG](BACKLOG.md).

## Everything else

- [DESIGN](DESIGN.md): how the app works now.
- [DECISIONS](DECISIONS.md): what was decided, when and why.
- [BACKLOG](BACKLOG.md): ideas, open questions and unbuilt plans.
- [README](../README.md): one-time setup and how to release.
- [firestore.rules](../firestore.rules): who can read and write what.
