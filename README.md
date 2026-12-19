# ApplyCtrl

A native Android app and optional desktop web version for organizing resumes, cover letters, submitted applications, and saved job opportunities.

## Features

- Separate lists for documents, applications, and potential jobs
- Searchable job lists and expandable position summaries
- Direct links to job postings and documents
- Local access to the most recently imported job data
- Optional one-tap updates from a linked JSON file in local storage or a cloud file provider

## Getting started

1. Open this repository in Android Studio with Android SDK 35 and JDK 17.
2. Sync the Gradle project and run the app on an Android device or emulator (Android 7.0 or later).
3. Copy `examples/job-search-data.example.json` to your own private storage as `job-search-data.json` and edit it with your information.
4. Tap **Update** in the app and select that file using Android's file picker. If your file provider supports persistent access, future updates reload the same file.

Keep private job data in your own storage. Update the file in place rather than replacing it with a new file. A local file only reflects local changes, while a cloud provider may provide updated cloud content.

For a command-line debug build, run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`).

## Desktop version

Run `python -m http.server 8000 --directory desktop` from the repository root and open `http://localhost:8000`. Use **Import data** to load your own JSON file. The web version stores imported data locally in the browser.

## Data format

The JSON file uses schema version 1. It includes a `jobs` array and a `documents` array. Every record needs a unique `id` and a `title`; jobs also need a `company`, `status`, and a category of `applied` or `potential`. Documents use `resumes` or `coverLetters` and need an HTTPS `url`.

Optional job fields include `location`, `hours`, `pay`, `appliedDate`, `timing`, `summary`, `responsibilities`, `requirements`, `notes`, `referral`, `priority`, `source`, and `linkLabel`. Optional document fields include `format` and `notes`. Use the optional `folders` object for HTTPS links to document folders.

The checked-in starter data is empty. The examples contain fictional entries only.

## Technology

Java, native Android UI components, Android Storage Access Framework, and JSON. The app does not require a custom backend, internet permission, or its own sign-in. Document and posting links open in the appropriate installed application; external document editors handle account selection and saving changes.
