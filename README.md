# Application Manager

Application Manager organizes resumes, cover letters, submitted applications and potential jobs. It includes a native Android app, a native Windows desktop app and an optional browser-based viewer. The bundled starter data is empty.

## Features

- Four searchable sections for resumes, cover letters, applied jobs and potential jobs
- Flag potential jobs to highlight them and move them to the top
- Synchronize flags between Android and Windows using a shared file
- Refresh the job list from a linked JSON file, with local caching
- Open job postings and cloud documents in their appropriate application
- Optional verified APK and signed Windows software updates from a user-selected file or shared folder

Current native versions: Android **1.8** and Windows **2.5**. Both versions focus on job and document management. No model API, backend service, API key or paid AI subscription is needed.

## Set up your private job data

1. Copy `app/src/main/assets/job-search-data.json` to a private folder as `job-search-data.json`, then add your information. See `examples/job-search-data.example.json` for fictional examples.
2. To synchronize flags, copy `examples/Application-flags.example.txt` into the same folder as `Application-flags.txt`. Use a writable cloud provider or other shared storage you control.
3. Keep record IDs stable and update the existing JSON file in place so flags and file access grants persist. Store your real job records and documents privately.

## Android

Open the repository in Android Studio with Android SDK 35 and JDK 17. Run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`) or build a signed APK with your own signing configuration. Android 7.0 (API 24) or newer is supported.

- Tap **Update** or **Choose data source** and select your private job JSON file.
- Tap **Connect shared flags**, or long-press **Update**, to connect the writable `Application-flags.txt` file.
- To enable software updates, select an APK from your private storage. Keep the application ID and signing certificate unchanged for future builds, increment `versionCode`, and replace the linked APK in place. Android verifies the package, signature and version before requesting installation approval.

Android uses the system document picker for file access and does not request internet permission. External links open in the user's selected browser or document editor.

## Windows desktop

The native application is built with C# and Windows Forms using .NET Framework 4.8 (or a compatible installed .NET Framework compiler). On Windows, run `windows/build.cmd` and launch `windows/ApplicationManager.exe`.

- Use **Choose data file** to connect your private `job-search-data.json` file. The app can also detect the standard Google Drive for desktop `My Drive/Application Manager` folder.
- Click **Update** to refresh records and merge the shared flags. The app keeps its cached data when the linked file is unavailable.
- The optional `Resume-preview.png` in the linked folder enables an in-app preview when there is one resume. Otherwise documents open through their links.

### Optional signed Windows releases

Install Python and the `cryptography` package. From `windows/`, run `python release.py` to create your own 3072-bit RSA release key and public modulus. Then run `build.cmd` to embed that public modulus in the executable. Run `python release.py 7` to produce the signed `Windows.amupdate` package for the current build number. For new versions, increment the `Build` constant and assembly version, rebuild, then sign the package using the same private key and matching build number. Place the package beside the private job JSON file. The application validates the signature before accepting an update.

Keep `release.pem` private and back it up securely. Public source builds without a configured release key support normal manual upgrades; signed packages are optional. No maintainer signing keys or personal release packages are included.

## Optional desktop web viewer

Run `python -m http.server 8000 --directory desktop` from the repository root and open `http://localhost:8000`. Use **Import data** to load your private JSON file. This viewer stores its own data and flags in the browser; shared flag synchronization is supported by the native Android and Windows apps.

## Data format

The JSON file uses schema version 1 with `jobs` and `documents` arrays. Every record requires a unique `id` and `title`. Jobs require a `company`, `status` and category (`applied` or `potential`). Documents use the category `resumes` or `coverLetters` and an HTTPS `url`.

Optional job fields include `location`, `hours`, `pay`, `appliedDate`, `timing`, `summary`, `requirements`, `notes`, `referral`, `priority`, `source` and `linkLabel`. The optional `folders` object stores HTTPS links to document folders. The flag ledger begins with `ApplicationManagerFlags1` and tracks per-job flag changes using IDs and timestamps, so shared flags can merge across devices.

## Technology

Java, Android SDK, C#, Windows Forms, JSON, HTML, CSS and JavaScript. This repository includes blank starter data, fictional examples and build source only. Personal resumes, actual job records, private Drive links, API keys, signing credentials and compiled releases belong outside the repository.
