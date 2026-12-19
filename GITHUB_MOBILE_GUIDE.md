# Mobile-Friendly GitHub Build Tutorial (Get Your JAR Without a PC!)

Follow these steps on your Android or iPhone browser to compile `KingdomNameTags.jar` automatically using GitHub Actions.

## Step 1: Download the Source ZIP
Tap **Download ZIP** in the KingdomNameTags studio to save `KingdomNameTags-Source.zip`.
Unzip it on your phone (Files app on iPhone, or ZArchiver / Files on Android).

## Step 2: Create a New GitHub Repository
1. Open `https://github.com/new` in your mobile browser and sign in.
2. Repository name: `KingdomNameTags`
3. Visibility: Public (free unlimited GitHub Actions minutes) or Private.
4. Tap **Create repository**.

## Step 3: Upload Project Files
Option A (recommended on mobile — fastest):
- Upload the unzipped folder contents using GitHub Mobile / Termux / Working Copy / Spck Editor so `.github/workflows/build.yml` stays in the exact path `.github/workflows/build.yml`.

Option B (GitHub Web Browser):
1. Tap **uploading an existing file** on your empty repository page.
2. Upload `pom.xml`, `README.md`, `CONFIGURATION.md`, and `GITHUB_MOBILE_GUIDE.md`.
3. Create `.github/workflows/build.yml` via **Add file → Create new file**, type the exact filename `.github/workflows/build.yml`, paste the contents from your unzipped folder, and tap **Commit changes**.
4. Upload the `src/` folder contents preserving the exact paths (`src/main/java/...` and `src/main/resources/...`).

## Step 4: Run GitHub Actions Build
1. Open the **Actions** tab on your GitHub repository.
2. Select **Build KingdomNameTags**.
3. If it didn't start automatically, tap **Run workflow → Run workflow**.
4. Wait ~60–90 seconds for the green checkmark.

## Step 5: Download `KingdomNameTags.jar`
1. Tap the completed workflow run.
2. Scroll down to **Artifacts**.
3. Tap **KingdomNameTags-JAR** to download the ZIP containing `KingdomNameTags.jar`.
4. Extract `KingdomNameTags.jar` and upload it to your Minecraft Paper server's `plugins/` folder!

## Optional: Auto-Create GitHub Releases
Push a version tag such as `v1.0.0` and the workflow will automatically publish a GitHub Release with both `KingdomNameTags.jar` and `KingdomNameTags-Source.zip` attached.
