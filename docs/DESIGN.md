# Design

How the app works today (v1.4.0). History lives in [DECISIONS](DECISIONS.md).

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
  belled it). Deleted items are kept, flagged `deleted`, so reminders can
  report on them.
- Both people can read and write both lists.

## Screens

Tabs: **your list**, **the other person's list**, **Top** (the first 5 active
items of each list, plus how many are put away) and **Reminders** (the items
you've belled and what has happened to them).

On a list you can:

- Add an item ("Add something important…").
- Reorder by priority by dragging the handle.
- Check an item off, edit it (tap the text), or use the menu to **Put away…**
  until a date or **Delete**. Put-away items show "Bring back".
- Tap the **bell** to include the item in your reminders.

A **"What's changed"** card shows what the *other* person did since you last
tapped "Got it": added, completed, put away or deleted items, and put-away
items that came back. Your own changes are left out.

The menu has Settings, Check for updates, Sign out and the version number.

## Settings

- **Your color**: your accent color, saved to your profile so both phones
  show it.
- **Theme**: Match phone, Light or Dark. **Background colors**: app palette or
  match wallpaper.
- **Reminder schedule**: Off, Daily, Weekly or Monthly at a chosen time, with
  "Send me one now" to test it.

## Notifications

- **Put-away items coming back**: when a put-away date passes, the list
  owner's phone notifies them. If one person puts away an item on the other's
  list, the owner's phone schedules it the next time it opens the app.
- **Check-in**: on your reminder schedule you get one notification about one
  belled item, rotating so the least recently shown comes up next ("How's X
  going?" for your items, "Ask <name> about X" for theirs). It rings at the chosen hour in the phone's current time zone. Completed or deleted items get one last
  mention, then drop out.
- Both use exact alarms (AlarmManager) and high-importance channels so they
  pop up. Alarms are restored after a reboot.

## Widget

One resizable home-screen widget. Long-press it and tap Settings to set, per
widget: which lists show and in what order, items per list (1 to 10 or "As many
as fit"), background (including clear) and text size. Fixed counts get room
first; "As many as fit" lists share the rest.

## Updates and releases

- On launch (or "Check for updates") the app checks this repo's latest GitHub
  Release. If it is newer, it shows "Update available"; tapping **Update**
  downloads the APK and opens Android's installer.
- If you leave the app during the download, the installer opens when you come
  back.
- Releasing: bump `appVersion` in `app/build.gradle.kts` and merge to `main`.
  The **Release** workflow builds a signed APK and publishes `v<version>`.
- Every pull request runs the **Build** workflow, which uploads a test APK.
