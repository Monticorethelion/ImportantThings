# Important Things

Shared reminder lists for two people on Android. Each person has their own
list, and both can see (and edit) both lists. Items can be reordered by
priority (drag the ☰ handle), checked off, deleted, edited (tap the text) and
"put away" until a date, when they come back with a notification.

- Kotlin + Jetpack Compose, minSdk 28
- Firebase Auth (Google sign-in) + Cloud Firestore, free Spark plan
- Sideloaded; the app updates itself from this repo's GitHub Releases

## Who can use it

Only Google accounts listed in the private `allowed` collection in Firestore
(one document per account, with the email address as the document ID). It is
created by hand in the Firebase console so the addresses aren't in this repo.
[`firestore.rules`](firestore.rules) enforces it, and the app reads the same
list to find the other person's tab.

## One-time setup

1. **Firebase app**: register an Android app with package
   `io.github.monticorethelion.importantthings` and the signing key's SHA-1 and
   SHA-256. Download `google-services.json` and commit it as
   `app/google-services.json` (it isn't secret; the rules protect the data).
2. **Allowed accounts**: Firebase console → Firestore Database → Data → Start
   collection `allowed`, and add one document per account with the email
   address as the document ID.
3. **Firestore rules**: Firebase console → Firestore Database → Rules, paste
   [`firestore.rules`](firestore.rules), Publish.
4. **GitHub secrets** (Settings → Secrets and variables → Actions → New
   repository secret):
   - `SIGNING_KEYSTORE_BASE64`: the keystore file, base64-encoded
   - `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD`, `SIGNING_KEY_ALIAS`

   Keep a private backup of the keystore. If it's lost, future updates can't
   install over the existing app (you'd have to uninstall and reinstall).

## Releasing a new version

Bump `appVersion` in [`app/build.gradle.kts`](app/build.gradle.kts), add what's
new to `PATCH_NOTES` in
[`PatchNotes.kt`](app/src/main/java/io/github/monticorethelion/importantthings/PatchNotes.kt)
in everyday words, and merge to `main`. The **Release** workflow builds a signed APK and publishes GitHub
Release `v<version>`. On next launch both phones show "Update available"; tap
**Update**, allow "Install unknown apps" for this app the first time, then
confirm in Android's installer.

The first install is manual: open the latest release on the phone, download
the `.apk`, and open it.

## Pull request builds

Every pull request runs the **Build** workflow, which uploads an installable
APK under the run's *Artifacts*.

## Notes

- "Put away" reminders are local notifications on the list owner's phone. If
  one person puts away an item on the other's list, the owner's phone schedules
  the reminder the next time it opens the app.
- Making the other person's list read-only is a one-line change in
  `firestore.rules` (see the comment there) plus hiding the edit controls.
