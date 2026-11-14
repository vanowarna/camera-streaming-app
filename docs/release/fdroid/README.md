# Getting Afterlens into F-Droid

F-Droid builds apps from source on its own servers and signs them with its own key. To get in,
you add one small metadata file to F-Droid's data repository (`fdroiddata` on GitLab) through a
**merge request**. A merge request is GitLab's name for a pull request.

The file is ready: [`io.github.vanowarna.afterlens.yml`](io.github.vanowarna.afterlens.yml).
The app's text, icon and pictures are already in this repo under `fastlane/metadata/android/`,
and F-Droid reads them from there.

Expect days to weeks before the app appears. A volunteer reviewer will ask questions in the
merge request. Answer them politely and quickly; that is the main thing that speeds it up.

## Before you start

Check each of these. If one is not true, fix it first.

| # | Check | Why |
|---|---|---|
| 1 | `v1.0.0` is tagged and the GitHub release exists | F-Droid builds from the tag's commit |
| 2 | `fastlane/metadata/android/en-US/images/phoneScreenshots/` has 4–6 real screenshots | The listing looks empty without them ([how](../../../fastlane/metadata/android/en-US/images/phoneScreenshots/README.md)) |
| 3 | The changelog file name in `fastlane/metadata/android/en-US/changelogs/` equals the 1.0.0 `versionCode` (`1000099.txt`; doc 10 §11) | F-Droid shows "What's new" from the file named after the version code |
| 4 | `android/app/build.gradle.kts` at the tag has **literal** `versionCode` and `versionName` values | F-Droid's update check reads them from the source; a value that only comes from a CI variable or the git tag is invisible to it |
| 5 | A release build works **without** the signing secrets (it just comes out unsigned) | F-Droid builds without our key and signs the APK itself |
| 6 | No Google Play services, Firebase or tracking libraries | F-Droid only accepts free software (Afterlens has none of these) |

## About the JitPack dependency (RootEncoder)

Afterlens downloads RootEncoder from JitPack (`https://jitpack.io`), not from Maven Central.
F-Droid's source scanner allows JitPack: it is on the list of trusted Maven repositories in
`fdroidserver/scanner.py` (checked on 2026-11-14). So the build should pass the scanner as it is.

Some reviewers still prefer libraries built from source, because JitPack builds whatever is on
GitHub without checking it. If the reviewer asks for that, the options are, from easiest:

1. Reply that RootEncoder is Apache-2.0, has no binary files, and is a pinned release (2.8.1).
   Often this is enough.
2. Add RootEncoder as a **git submodule** and build it as part of the project (an agent task;
   F-Droid prefers submodules over its own `srclibs` because they update automatically).
3. Use F-Droid `srclibs` (the reviewer usually helps with this).

## Step by step (Windows 11 + WSL2 Ubuntu)

You do everything in the browser except one optional local test.

### 1. Create a GitLab account

1. Go to <https://gitlab.com/users/sign_up> and sign up (you can use "Sign in with GitHub").
2. Confirm your email.

### 2. Fork fdroiddata

1. Open <https://gitlab.com/fdroid/fdroiddata>.
2. Click **Fork** (top right). Keep your user name as the namespace and click **Fork project**.
   The fork is large; wait until the page loads.

### 3. Add the metadata file (in the browser)

1. In **your** fork, click the branch drop-down (it says `master`) and create a new branch
   named `io.github.vanowarna.afterlens`. (GitLab: **Code → Branches → New branch**.)
2. On that branch, open the `metadata` folder.
3. Click **+** → **New file**. Name it `io.github.vanowarna.afterlens.yml`.
4. Paste the content of our template file, then:
   - delete the comment lines at the top (the lines starting with `#`);
   - replace `COMMIT_SHA_OF_v1.0.0` with the full commit SHA of the `v1.0.0` tag. To find it,
     open <https://github.com/vanowarna/camera-streaming-app/tags>, click the commit link under
     `v1.0.0`, and copy the long 40-character ID from the address bar;
   - the 1.0.0 `versionCode` is `1000099` (doc 10 §11); check it matches `android/app/build.gradle.kts` at the tag.
5. Commit message: `New App: io.github.vanowarna.afterlens`. Click **Commit changes**.

### 4. Open the merge request

1. GitLab shows a banner "Create merge request". Click it. (Or: **Code → Merge requests → New
   merge request**, source = your branch, target = `fdroid/fdroiddata` `master`.)
2. Pick the **App inclusion** template in the description drop-down if offered, and fill it in.
   Tick the boxes that are true. Useful answers:
   - The app is free software (Apache-2.0) with no tracking and no proprietary dependencies.
   - Anti-features: none. The app only serves video on the local network; it makes no internet
     connections.
   - You are the developer (vanowarna) and you agree to the inclusion.
3. Tick **Allow commits from members who can merge**. This lets the reviewer fix small things
   for you.
4. Click **Create merge request**.

The fdroiddata CI then runs `fdroid lint` and a test build on your merge request. If a job turns
red, open it, copy the last 30 lines of the log, and give them to an agent with a link to this
file.

### 5. Answer the reviewer

You get an email for every comment. Typical questions: the JitPack library (see above), the
version code, screenshots, or the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission (answer: the
app is a camera that streams all day with the screen off; without the exemption many phones stop
it).

## Alternative: a Request For Packaging

If the merge request feels like too much, open an issue instead at
<https://gitlab.com/fdroid/rfp/-/issues> ("Request For Packaging") with the app name, the repo
link, the licence and a short description. A volunteer may package it, but this is usually
slower than doing the merge request yourself.

## Optional: test the build on your PC first

This is not required: the fdroiddata CI does the same check after you push. Only try it if a CI
build fails and you want to repeat it locally. It needs about 5 GB of disk space and Docker.

In WSL2 Ubuntu:

```bash
sudo apt update && sudo apt install -y docker.io git
sudo usermod -aG docker "$USER"   # then close and reopen the Ubuntu window
git clone https://gitlab.com/fdroid/fdroidserver.git ~/fdroidserver
git clone https://gitlab.com/<your-gitlab-name>/fdroiddata.git ~/fdroiddata
cd ~/fdroiddata && git switch io.github.vanowarna.afterlens
docker run --rm -it -v ~/fdroiddata:/build:z -v ~/fdroidserver:/home/vagrant/fdroidserver:Z \
  --entrypoint /bin/bash registry.gitlab.com/fdroid/fdroidserver:buildserver
# inside the container:
cd /build
fdroid readmeta
fdroid rewritemeta io.github.vanowarna.afterlens
fdroid lint io.github.vanowarna.afterlens
fdroid build -v -l io.github.vanowarna.afterlens
```

The Docker command follows F-Droid's quick-start guide; check it there if it fails
[VERIFY: exact mount paths may change].

## Sources

- F-Droid build metadata reference: <https://f-droid.org/docs/Build_Metadata_Reference/>
- Submitting quick start guide: <https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/>
- Allowed categories: `config/categories.yml` in <https://gitlab.com/fdroid/fdroiddata>
- Trusted Maven repositories (includes JitPack): `fdroidserver/scanner.py` in
  <https://gitlab.com/fdroid/fdroidserver>
- F-Droid on Maven repositories and JitPack: <https://f-droid.org/2022/07/22/maven-central.html>
