# Application Manager

A native Android app and optional desktop web version for organizing resumes, cover letters, submitted applications, and interesting job opportunities.

## Features

- Separate document, applied-job, and potential-job lists
- Searchable jobs with expandable position summaries and full, selectable posting URLs
- Flag potential jobs to highlight them and move them to the top of the list
- Saved flags survive job-data refreshes when record IDs stay the same
- One-tap updates from a linked JSON file and optional signed APK updates on Android
- Direct links to job postings and editable cloud documents

## Android setup

1. Open the repository in Android Studio with Android SDK 35 and JDK 17. Build and install on Android 7.0 or newer. For a command-line debug build, run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`).
2. Copy `examples/job-search-data.example.json` to private local or cloud storage as `job-search-data.json` and edit it with your information.
3. Tap **Update** and select that JSON file. Android will remember the selection when the provider supports persistent read access.
4. To enable software updates, choose a signed APK from your private storage when prompted. Future taps of **Update** refresh job data and check the connected APK. You can reconnect either source from the home screen.

For future APK builds, keep the same application ID and signing key, increment `versionCode`, and replace the linked APK's contents in place. Android will ask for installation approval. The app verifies the package identity, signing certificate, and version before offering an update. Keep existing job IDs and overwrite the same linked JSON file to preserve flags and the file grant. A local file reflects local changes; a cloud file provider may supply updated cloud contents.

## Desktop version

Run `python -m http.server 8000 --directory desktop` from the repository root and open `http://localhost:8000`. Use **Import data** to load a JSON file. Job data and flags are stored locally in your browser.

## Data format

The JSON file uses schema version 1 with `jobs` and `documents` arrays. Every record needs a unique `id` and `title`. Jobs need a `company`, `status` and category (`applied` or `potential`). Documents use `resumes` or `coverLetters` and an HTTPS `url`.

Optional job fields include `location`, `hours`, `pay`, `appliedDate`, `timing`, `summary`, `responsibilities`, `requirements`, `notes`, `referral`, `priority`, `source`, and `linkLabel`. Optional document fields include `format` and `notes`. Use the optional `folders` object for HTTPS links to document folders.

The bundled starter data is empty. The example file contains fictional entries. Store real job records, documents and signing keys privately.

## Technology

Java, Android native UI components, Storage Access Framework, JSON, HTML, CSS and JavaScript. File access uses Android's document picker. External document editors handle account selection and saving changes.
