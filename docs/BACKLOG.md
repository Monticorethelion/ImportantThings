# Backlog

Ideas, open questions and unbuilt plans. Nothing here is decided.

## Ideas Monti wants later

- Priority stripes or badges on top items ("save as later option").
- Per-item emoji or color tags ("save as later option").

## Ideas from the 2026-12-22 review, by benefit

Proposals only; to be picked after feedback on the new bell.

1. Done and Not now buttons on notifications.
2. Smarter check-ins: skip put-away items and favor the top of the list. This
   would change the earlier choice to include put-away items.
3. Repeating reminders per item.
4. A notice when the other person adds something to your list.
5. "Ask me about this" per item: each person picks which of their items the
   other gets check-ins about.
6. Show rewording in "What's changed", with who did it.
7. Clear finished items out of the Reminders tab.
8. Remove or rework the Top tab.

Known and not fixed: a widget showing both lists gets cut off when it is
shrunk to one row.

## Ideas for items that are lists

- "Start over": untick everything inside, for lists that repeat such as
  cleaning the house.
- Move an existing item into a list.

## Offered, not chosen

- Make the other person's list view-only (a one-line change in
  `firestore.rules` plus hiding the edit controls).
- A Settings option to hide Android's bottom bar completely (offered alongside
  the spacing fix).
- Push notifications (Firebase Cloud Messaging) when the other person adds
  something important.

## Open questions

- GitHub Actions storage warning (2026-12-10/11): old artifacts were deleted
  and Actions builds ran fine afterwards. The public repo shouldn't count
  toward the limit, so a warning may come from the account's monthly meter or
  another private repo. Still unconfirmed where the block was showing.
