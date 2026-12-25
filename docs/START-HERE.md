# Start here

**Important Things** is a free Android app for two people. Each person keeps
their own list of important things, and both of you can see (and edit) both
lists. It runs on Firebase (free Spark plan, Google sign-in) and is sideloaded;
it updates itself from this repo's GitHub Releases.

## Current status (2026-12-25)

- Released: **v1.6.0** (2026-12-24: items that are lists). **v1.7.0** (eight of
  Remorce's pull requests: reminder and update fixes, wider Undo, moving items
  from the menu and smaller ideas) releases when its pull request is merged.
- Working: two lists, items that open as their own list, Top and Reminders tabs,
  put away, bell reminders at a set
  time or in a scheduled check-in, "What's changed" card, one configurable home-screen
  widget, colors and themes, in-app updates.
- Pull-request test builds now expire after 2 days.

## Next 3 steps

1. Check whether the GitHub Actions storage warning is still showing (see
   [BACKLOG](BACKLOG.md#open-questions)).
2. Decide whether to update the README (feature list and a link here).
3. Try the new bell, then pick the next feature from the
   [BACKLOG](BACKLOG.md).

## Everything else

- [DESIGN](DESIGN.md): how the app works now.
- [DECISIONS](DECISIONS.md): what was decided, when and why.
- [BACKLOG](BACKLOG.md): ideas, open questions and unbuilt plans.
- [README](../README.md): one-time setup and how to release.
- [firestore.rules](../firestore.rules): who can read and write what.
