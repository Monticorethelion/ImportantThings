# Backlog

Ideas, open questions and unbuilt plans. Nothing here is decided.

## Ideas Monti wants later

- Priority stripes or badges on top items ("save as later option").
- Per-item emoji or color tags ("save as later option").

## Offered, not chosen

- Make the other person's list view-only (a one-line change in
  `firestore.rules` plus hiding the edit controls).
- A Settings option to hide Android's bottom bar completely (offered alongside
  the spacing fix).
- Push notifications (Firebase Cloud Messaging) when the other person adds
  something important.

## Open questions

- [PR 8](https://github.com/Monticorethelion/ImportantThings/pull/8): delete
  PR test-build APKs after 2 days instead of GitHub's default 90. Open since
  2026-12-10.
- GitHub Actions storage warning (2026-12-10/11): old artifacts were deleted
  and Actions builds ran fine afterwards. The public repo shouldn't count
  toward the limit, so a warning may come from the account's monthly meter or
  another private repo. Still unconfirmed where the block was showing.
