# WhatsApp Sound Sticker Maker (Android APK)

Converts any video into a **512x512 square, max 5-second MP4 Sound Sticker** with crisp AAC audio, saves it to your Gallery (`Movies/WhatsAppSoundStickers`), and sends it straight to WhatsApp in one tap.

## Note on WhatsApp Sticker Format
WhatsApp's native static/animated `.webp` sticker tray strips all audio by design. To send a **sound sticker** on WhatsApp, the video must be formatted as a compact **512x512 square H.264/AAC MP4 (<= 5s)** and shared directly to WhatsApp as a playable square clip.

## Option A: Build the APK in 90 Seconds Without Installing Anything (GitHub Actions)
1. Create a new repository on GitHub and upload all files from this folder.
2. Open the **Actions** tab in your GitHub repository and run **Build Ready-to-Install APK**.
3. Download **`WhatsAppSoundStickerMaker-APK`** from Artifacts, unzip `app-debug.apk`, and install it on your Android phone.

## Option B: Build Locally on PC
1. Open this folder in **Android Studio** (Ladybug or newer) and let Gradle sync, **or** run `build-apk.bat` on Windows if `ANDROID_HOME` and JDK 17 are configured.
2. Install `app/build/outputs/apk/debug/app-debug.apk` on your phone.
