# Decisions

What Monti decided, newest last. Ideas that were offered but not clearly
approved are in [BACKLOG](BACKLOG.md).

## 2026-12-07

- **Two separate lists, not one combined list.** "She should have her own list
  that I can see and I want my own list that she can see. Not one massive
  running list."
- **Free, with no payment method.** Firebase Firestore (Spark plan) with Google
  sign-in, a Kotlin app, sideloaded.
- **No extra apps for updates.** Obtainium and Firebase App Tester were
  rejected ("I want to avoid getting additional apps if possible"). The app
  updates itself from public GitHub Releases, built by CI.
- **Keep both email addresses out of the public repo and APK.** "I'm not sure I
  want our emails floating around in a public github." The repo was deleted
  and recreated with clean history (v1.0.1); the addresses live only in the
  private Firestore `allowed` collection.
- **Both people can edit both lists** for now (as built; view-only was
  mentioned as possible but not chosen).
- **Reminders on any item, by either person.** Reminders should also show when
  an item was put away (and when it comes back), completed or deleted, "so if I
  remind myself about something she wants, then I can see if she puts it away
  or deleted it." Daily, weekly or monthly options. This became the per-item
  bell.
- **Visual customization:** each person has their own color ("I'm usually pink
  and she's usually yellow"), plus theme options and animations. Priority
  stripes and emoji/color tags were saved for later.
- **Smaller widgets, with a clear background option.** "The white on the
  default widget is too blinding."
- **The widget shows at least the top 3 items of both lists**; cutting off long
  text on the right is fine "since this is a quick view".
- **One widget, not several.** "I want it to be one widget still instead of
  multiple," with resizing and "all settings into widget settings."

## 2026-12-08

- **Fix spacing around Android's bottom bar instead of hiding it.** "Go ahead
  with the spacing."
- **Scheduled notification is a rotating check-in about one belled item**
  ("Ask her about x. Or how's x going?"), not one big summary. "I like the
  rotation idea."
- **Change summaries live in the app, not in notifications.** "Can the changes
  summary happen in the app when changes are noticed instead of in
  notifications?" This became the "What's changed" card.
- **Reliable reminders:** switched to exact alarms with high-importance
  notifications after scheduled reminders didn't arrive or pop up.

## 2026-12-19

- **Pull-request test builds expire after 2 days** instead of GitHub's default
  90, to stay under the Actions storage limit
  ([PR 8](https://github.com/Monticorethelion/ImportantThings/pull/8)).
- **Project docs live in this repo's `docs/` folder** (START HERE, DESIGN,
  DECISIONS, BACKLOG), with no email addresses or personal details because the
  repo is public. Where the old notes disagreed with the code, the code wins.

## 2026-12-22

- **The bell asks "When?"**, plus a round of bug fixes: "Go ahead with the bell
  idea and the bug fixes." A reminder rings only the phone of the person who
  set it, the item stays visible, and the rotating check-in stays as it was.

## 2026-12-24

- **An item can be turned into a list**: "ability to turn a list item into a
  list. Like a "projects" item that includes all the projects we work on. Or a
  clean the house item". The details in [DESIGN](DESIGN.md) are as built, not
  separately decided.

## 2026-12-25

- **Eight of Remorce's pull requests go in together as v1.7.0** (12, 13, 14, 15,
  16, 18, 19 and 20), chosen as "All eight that work" after a full check of
  each. Left out until they fit v1.6.0: 11 (looks and readability) and 17 (open
  an item from the Reminders tab).

## 2026-12-30

- **Finishing an item removes its reminder**: "Completing an item on either list
  should remove the reminder." This covers the bell, the check-in (no more last
  "finished" mention) and the Reminders tab. It replaces the part of the first
  reminder decision about showing completed items there; put-away and deleted
  ones still show. The other person finishing something is in "What's changed".

## 2026-12-31

- **Patch notes in the app**: "a quick patch notes section so she can see what
  changed at a glance." The card after an update and the menu page are as built,
  not separately decided.

## Standing rules

- Pull requests are merged only when Monti says so in his own words (for
  example "merge it").
