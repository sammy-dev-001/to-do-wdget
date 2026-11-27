# WidgIt (To-Do & Sticky Note Widgets)

A lightweight Android app and home-screen widget suite built with Jetpack Compose, Jetpack Glance, DataStore, and Room.

## Features
* **Today Tasks Widget & Manager**: Add, reorder (drag & drop), complete, swipe-to-delete, filter by date, and track progress directly from the home screen or full-screen overlay.
* **Sticky Notes & Rich Editor**: Write formatted notes (bold, italic, underline, strikethrough, bullet/numbered lists, colour tags) and pin any note to the home-screen sticky note widget.

## Tech Stack
* Kotlin & Jetpack Compose (Material 3)
* Jetpack Glance (`AppWidget`)
* Preferences DataStore & Room (with KSP)
* `richeditor-compose` & `reorderable`

## Building

### Cloud Build (GitHub Actions)
Pushing to `master`/`main` (or manually triggering **Actions → Android CI → Run workflow**) runs unit tests and builds a debug APK (`widgit-debug-apk`) downloadable from the GitHub Actions run artifacts.

### Local Build
1. Open in Android Studio or ensure Android SDK & JDK 17 are installed.
2. Run `./gradlew testDebugUnitTest assembleDebug`.
