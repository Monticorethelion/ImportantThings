# Design

How the app works today (v1.7.0). History lives in [DECISIONS](DECISIONS.md).

## Platform

- Kotlin + Jetpack Compose, minSdk 28, package
  `io.github.monticorethelion.importantthings`.
- Firebase Auth (Google sign-in) and Cloud Firestore on the free Spark plan.
- Sideloaded APK, signed with one key for every build.

## Who can use it

Only Google accounts listed in the Firestore `allowed` collection (one document
per account, email address as the document ID). It is created by hand in the
Firebase console, so the addresses are never in this repo or the APK.
[`firestore.rules`](../firestore.rules) enforces it. The app reads the same
list to find the other person's tab.

## Data (Firestore)

- `allowed/{email}`: the allowlist. Read-only to the app.
- `users/{email}`: `name`, `color` (accent color) and `schedule` (check-in
  repeat, time, weekday, day of month). You can only write your own.
- `lists/{ownerEmail}/items/{id}`: `text`, `order`, who and when for created,
  done, put away (with `putAwayUntil`) and deleted, plus `watchers` (who has
  it in their check-in) and `remindAt` (each person's own one-time reminder).
  An item that is a list has `isList`, and the items inside it are in the same
  collection with its id as their `parent`. Deleted items are kept, flagged `deleted`, so reminders can
  report on them.
- Both people can read and write both lists.

## Screens

Tabs: **your list**, **the other person's list**, **Top** (the first 5 active
items of each list, plus how many are put away) and **Reminders** (the check-in
schedule, and the items you've belled, when they'll ring and what has happened
to them; finished ones leave it).

Words: a **reminder** rings once, at a time you picked. The **check-in** is the
repeating notification about one item at a time.

On a list you can:

- Swipe an item right to finish it, or left to put it away. A tip under the list
  says so until you've swiped or tapped "Hide tip".
- Add an item ("Add something important…").
- Reorder by priority by dragging the handle, or with "Move to top", "Move up"
  and "Move down" in the item's menu. Screen readers also offer the same moves as
  actions on the handle.
- Check an item off, edit it (tap the text), or use the menu to **Put away…**
  until a date or **Delete**. Put-away items show "Bring back".
- Swipe an item right to finish it, or left to put it away.
- Tap **Undo** after finishing, un-ticking, putting away, bringing back or deleting an item, cancelling
  a reminder or leaving the check-in. Several in a row are undone together.
- Tap the **bell** and choose when to be reminded: in an hour, this evening,
  tomorrow morning, a date and time you pick, or your regular check-in. If the
  check-in is off, it asks for a daily time first.

**An item can be a list of its own**, such as "Clean the house" with a room per
item. Choose **Turn into a list** in its menu; it opens so you can add to it.

- Tapping it opens it, and Back (or the arrow) returns. It is renamed from its
  menu. Items inside work like any other, and can be turned into lists too.
- On the list it shows progress ("2 of 5 done"). Finishing it with unfinished
  items inside asks first. Finishing everything inside doesn't finish it.
- Finishing or deleting it takes everything inside along: those items stop
  reminding, and come back if you restore it.
- Only an empty list can be turned back into a plain item.
- The Top tab and the widget show only the main list, with "(3 left)" for a
  list. Notifications name the list: "Clean the house: Kitchen".

While you edit an item, Back asks before it drops your change.

A **"What's changed"** card shows what the *other* person did since you last
tapped "Got it" (up to the newest change shown): added, completed, put away or deleted items, and put-away
items that came back. Your own changes are left out. The cards are at the top of every tab and scroll away
with the list.

The menu has Settings, Check for updates, Sign out and the version number.

A list that hasn't arrived yet says "Loading…"; one that can't be loaded says so
and offers "Try again". When the phone is offline, a line under the tabs says so:
changes are kept on the phone and sync later. If the server refuses a change, a
message names it.

Rotating or folding the phone, or switching it to dark theme or larger text, re-lays out the screen without restarting it, so
an open dialog, Undo or an update download survives. The tabs share the width
equally, and scroll sideways only when a label wouldn't fit (large text). When an
item's text would get too narrow, its buttons go under it. In a window lower than
480 dp (a phone on its side) dates and times are typed instead of picked, the
cards at the top shrink to a row, and the title makes way for the keyboard.
Times follow the phone's 12- or 24-hour setting.

## Settings

- **Your color**: your accent color, saved to your profile so both phones
  show it.
- **Theme**: Match phone, Light or Dark. **Background colors**: app palette or
  match wallpaper. From Android 12 the launch screen uses the chosen theme too.

## Notifications

- **Put-away items coming back**: when a put-away date passes, the list
  owner's phone notifies them. If one person puts away an item on the other's
  list, the owner's phone schedules it the next time it opens the app.
- **One-time reminders**: ring at the time picked with the bell, only on the
  phone of the person who set them. The item stays on the list. Finishing or
  deleting it, on either phone, cancels the reminder and clears one that already
  rang. The phone syncs about every half hour and when you open the app, and
  looks once more just before it rings. Offline it can't look, so it rings anyway.
  Once it has rung, it stays under Reminders for a week, or until you clear it,
  set a new one or finish the item.
- **Check-in**: on the schedule you set in the Reminders tab (Off, Daily, Weekly or
  Monthly at a chosen time, with "Send me one now" to test it) you get one notification about one
  belled item, rotating so the least recently shown comes up next ("How's X
  going?" for your items, "Ask <name> about X" for theirs). It rings at the chosen hour in the phone's current time zone. Completed items
  drop out at once; deleted ones get one last mention first.
- All use exact alarms (AlarmManager) and high-importance channels so they
  pop up. Alarms are restored after a reboot and
  cleared on sign-out. If notifications are blocked, the app says so.

## Widget

One resizable home-screen widget. Tapping a list opens it in the app, after you close an edit that is still open. Long-press it and tap Settings to set, per
widget: which lists show and in what order, items per list (1 to 9 or "As many
as fit"), background (including clear) and text size. Fixed counts get room
first; "As many as fit" lists share the rest. If there isn't room for a line of
each list, the last one is left out. A preview stays in view while you
change things. "Dark glass" is 65% black, so its text is readable on any
wallpaper.

## Updates and releases

- On launch (or "Check for updates") the app checks this repo's latest GitHub
  Release. If it is newer, it shows "Update available"; **Later**
  hides it until the app starts again; tapping **Update**
  downloads the APK, showing progress, and opens Android's installer. If
  the download fails, a message says so and Update tries again.
- If you leave the app during the download, the installer opens when you come
  back.
- Releasing: bump `appVersion` in `app/build.gradle.kts` and merge to `main`.
  The **Release** workflow builds a signed APK and publishes `v<version>`.
- Every pull request runs the **Build** workflow, which uploads a test APK.
