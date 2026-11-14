# Release signing key and publishing a release

| Field | Value |
|---|---|
| Purpose | One-time setup of the Android release signing key, then how a release is made, approved and verified |
| Audience | The owner (Windows 11 with Ubuntu on WSL2). No Android experience needed. |
| Related | doc 12 §2 and §4 (workflow, custody), doc 10 §11 (version numbers), doc 13 (stores) |

Every Android app update must be signed with the **same key** as the version already installed. This key proves that a new APK really comes from you. Two rules follow from that:

- **If you lose the key, people who installed Afterlens from GitHub can never update it.** They would have to uninstall (losing their settings) and install a new app. So you back it up twice (step 3).
- **If someone else gets the key and the passwords, they can publish fake updates.** So the key and passwords live only in your password manager, your backups and GitHub's encrypted secrets. Never put them in the repository, an issue, a chat, an email or a screenshot.

## 1. Install Java in Ubuntu (WSL2)

`keytool`, the program that makes the key, comes with Java.

1. Open **Ubuntu** from the Start menu.
2. Run:

   ```bash
   sudo apt update
   sudo apt install -y openjdk-17-jdk-headless
   keytool -help 2>&1 | head -n 3
   ```

   The last command should print `Key and Certificate Management Tool`. `sudo` asks for your Ubuntu password; nothing appears on screen while you type it, which is normal.

## 2. Create the key

1. Open your password manager and create an entry called **"Afterlens release key"**. Generate one **strong password** (at least 20 random characters, letters and digits; avoid quotes and spaces so it is easy to paste). This is the **keystore password**. Java 17 creates PKCS12 keystores, where the key inside uses the same password, so it is also the **key password**. Also write down the **alias**: `afterlens`.
2. In Ubuntu, make a private folder and go into it:

   ```bash
   mkdir -p ~/afterlens-key && chmod 700 ~/afterlens-key && cd ~/afterlens-key
   ```

3. Create the key (one command; copy it whole):

   ```bash
   keytool -genkeypair -v -keystore afterlens-release.jks -alias afterlens -keyalg RSA -keysize 4096 -validity 10000
   ```

   It asks these questions. Paste with right-click (or Ctrl+Shift+V) in the Ubuntu window:

   | Prompt | What to enter |
   |---|---|
   | `Enter keystore password:` / `Re-enter new password:` | The keystore password from your password manager (nothing shows while you paste; press Enter) |
   | `What is your first and last name?` | The name shown as the app's publisher, e.g. your name or `Afterlens`. It is public: anyone can read it from the APK |
   | `What is the name of your organizational unit?` | Press Enter (empty) or `Afterlens` |
   | `What is the name of your organization?` | Press Enter or `Afterlens` |
   | `What is the name of your City or Locality?` | Press Enter (it is public too, so leave it empty if you prefer) |
   | `What is the name of your State or Province?` | Press Enter |
   | `What is the two-letter country code for this unit?` | Your country code (e.g. `DE`) or press Enter |
   | `Is CN=..., correct?` | Type `yes` |
   | `Enter key password for <afterlens>` (older Java versions only) | Press Enter, so the key uses the keystore password |

   `-validity 10000` makes the key valid for about 27 years; it can't be extended later, so keep it this long. RSA 4096 is a strong, widely supported key type.
4. Check it:

   ```bash
   keytool -list -v -keystore afterlens-release.jks -alias afterlens | grep -E "Alias|Valid|SHA256"
   ```

   It asks for the keystore password and prints the alias, the validity dates and a **SHA256 fingerprint**. Copy the fingerprint into the password manager entry; it identifies your key publicly (F-Droid and users can check it).

## 3. Back up the key (two places)

Do this **before** anything else. Use two different places, for example:

1. **Your password manager**: attach `afterlens-release.jks` to the "Afterlens release key" entry (most password managers allow file attachments).
2. **An encrypted USB stick** kept at home (or a second password manager / encrypted cloud vault).

To reach the file from Windows: in File Explorer open `\\wsl$\Ubuntu\root` or `\\wsl$\Ubuntu\home\<your-user>`, then `afterlens-key`. Copy it from there.

Test a backup once: copy it back to a temporary folder and run the `keytool -list` command from step 2.4 on that copy.

## 4. Put the key into GitHub

GitHub can't take the binary file directly, so you turn it into text (base64) first.

1. In Ubuntu, in `~/afterlens-key`:

   ```bash
   base64 -w0 afterlens-release.jks > keystore.b64
   ```

2. Show the text so you can copy it: `cat keystore.b64` and select all of it (it is one very long line), or open `keystore.b64` from File Explorer in Notepad and press Ctrl+A, Ctrl+C.
3. On github.com open the repository → **Settings** → **Environments** → **New environment** → name it exactly `release` → **Configure environment**.
   - Under **Deployment protection rules** tick **Required reviewers**, add yourself (`vanowarna`) and click **Save protection rules**. Now every release waits until you approve it.
   - Optional: under **Deployment branches and tags** choose **Selected branches and tags** and add the tag rule `v*`, so only version tags can use the key.
4. On the same page, under **Environment secrets**, click **Add environment secret** four times and create exactly these names (copy them; spelling matters):

   | Name | Value |
   |---|---|
   | `ANDROID_KEYSTORE_B64` | The whole text of `keystore.b64` |
   | `ANDROID_KEYSTORE_PASSWORD` | The keystore password |
   | `ANDROID_KEY_ALIAS` | `afterlens` |
   | `ANDROID_KEY_PASSWORD` | The same keystore password again (the key's password) |

   This GitHub form is the **only** place where you paste these values. GitHub encrypts them and never shows them again, not even to you. (Repository secrets under Settings → Secrets and variables → Actions would also work, but environment secrets are safer: only an approved release job can read them.)
5. Delete the text copy: `rm ~/afterlens-key/keystore.b64`. Keep `afterlens-release.jks` only in your backups (you may delete it from WSL too once both backups are tested).

If the `release` environment doesn't exist when the first release runs, GitHub creates it automatically **without** protection and the job fails because the secrets are missing. Do step 4 before the first tag.

## 5. How a release happens

The agent or lead prepares it; you approve it.

1. **Release commit.** A PR bumps `versionName` and `versionCode` in `android/app/build.gradle.kts` (for example `1.0.0-rc.1` and `1000001`; the table is in doc 10 §11), adds the CHANGELOG section and the F-Droid changelog file. F-Droid reads the version from that file, so it must be right before tagging.
2. **Tag.** The agent/lead pushes a tag on that commit: `v1.0.0-rc.1` for a release candidate (published as a **pre-release**), `v1.0.0` for the real release.
3. **Approve.** The `release-android` workflow starts and waits. You get an email/notification "Review pending deployments". Open the repository → **Actions** → the `release-android` run → **Review deployments** → tick `release` → **Approve and deploy**. (Reject if you didn't expect a release.)
4. **Result.** After about 10–15 minutes, **Releases** shows the new release with `afterlens-<version>.apk`, `.aab` (for Google Play later), `.sbom.cdx.json` (list of everything inside the app), `-mapping.txt` (to read crash reports) and `SHA256SUMS`.

If the run fails with "Missing secret(s)", recheck step 4 names. If it fails with "Tag ... does not match versionName", the release commit is missing or the tag is on the wrong commit: the lead deletes the tag and tags the right commit.

## 6. Check a release (anyone can do this)

In Ubuntu, in a new empty folder, download the files from the release page (or with the GitHub CLI: `gh release download v1.0.0 --repo vanowarna/camera-streaming-app`), then:

1. **Checksums** (the file wasn't changed or damaged):

   ```bash
   sha256sum -c SHA256SUMS --ignore-missing
   ```

   Every downloaded file must say `OK`.
2. **Build provenance** (the APK was built by this repository's workflow from this tag). Install the GitHub CLI once (`sudo apt install -y gh`, then `gh auth login`), then:

   ```bash
   gh attestation verify afterlens-1.0.0.apk --repo vanowarna/camera-streaming-app
   ```

   It must print `Verification succeeded!` and name `.github/workflows/release-android.yml`.
3. **Signing key** (optional): on the phone, apps like AppVerifier, or on a computer `apksigner verify --print-certs afterlens-1.0.0.apk`, show the certificate SHA-256. It must equal the fingerprint you saved in step 2.4 (the workflow's run summary shows it too).
