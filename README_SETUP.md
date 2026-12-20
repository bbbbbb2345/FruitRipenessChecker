# Fruit Ripeness Checker - Android Studio Project (INFS 324L)

## How to Open & Run in Android Studio:
1. Extract this ZIP file (`FruitRipenessChecker.zip`).
2. Open **Android Studio** -> **File** -> **Open** -> Select the extracted `FruitRipenessChecker` folder.
3. Wait for **Gradle Sync** to finish (it will automatically download Chaquopy, NumPy, Pillow, CameraX, and Room).
4. Connect your Android phone (with USB Debugging enabled) or start an Emulator and click **Run (▶)**.

## How to Generate a Signed Release APK (Skill 12):
1. In Android Studio menu: **Build** -> **Generate Signed Bundle / APK...**
2. Select **APK** -> Click **Next**.
3. Click **Create new...** to create a Keystore file (choose a path, password, and alias), then click **Next**.
4. Select **release** build variant -> Click **Create**.
5. Locate the generated APK in `app/release/app-release.apk` and install it on your Android device.
