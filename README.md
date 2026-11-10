# Solo Patches

<p align="center">
  <img src="docs/assets/solo-patches.jpg" alt="Solo Patches artwork" width="240" height="240">
</p>

Patches for WebNovel **`com.qidian.Int.reader` 8.24.2 APKM**, for use with [Morphe](https://morphe.software). No other app version or input format is supported.

**Pre-publication beta preparation:** the intended first public candidate is `v1.0.0-beta.1`, not yet published. The earlier validated local bundle was `1.0.0`; the candidate is a separate build, not a renamed recovery artifact. Releases distribute patch bundles and source only—never stock or patched WebNovel APKs. Local CLI patching has worked; **Morphe Manager's required multi-source workflow has not been verified end to end**. No stable release, remote CI success or account-safety guarantee is claimed.

## Patches

| Patch | Scope and defaults |
| --- | --- |
| **Hide ads** | Launch splash promotions, reader bottom banners, chapter-end ads/placeholders, Library promoted-book slot and daily recommendation banner. Runtime switch starts on; books and manual check-in remain. |
| **Hide popups** | Home campaigns/banners, Library sale icon, automatic check-in, notification nags, automatic ratings and reader-exit promotions. Runtime switch starts on; manual rating/check-in, purchases and login dialogs remain native. |
| **WebNovel GmsCore compatibility** | WebNovel-specific Google sign-in routing/availability adaptation. Requires both external compatibility patches and the provider below; no runtime switch. |
| **Material You colors** | Optional native app and separate reader-page/text colors on Android 12+. App theming starts off; reader override defaults on when app theming is enabled. Preserves saved native reader presets. Not a Material 3 layout replacement. |
| **Main navigation controls** | Reorder bottom tabs; hide Featured, Writing or Explore. Library/Profile stay reachable; native Writing availability and promotional replacements remain. |
| **Disable reader reward timer** | Adds an opt-in runtime switch, off initially, that stops the corner farming controller/ticker—not just its widget. **Enabling it stops timer-based reading rewards.** Independent reading statistics remain native; no battery-saving claim. |
| **Custom fonts** | Experimental retained UI/reader TTF/OTF imports, previews and resets. **Further font work is deferred; leave unselected unless deliberately testing it.** |
| **Disable Firebase Analytics** | Optional, unselected by default: deactivates Firebase Analytics collection in the patched build. No runtime switch; repatch to change it. Does not disable Firebase Auth/FCM, Facebook, AppsFlyer, Knobs, anti-tamper reports or independent reading accounting. Not anti-ban protection; runtime traffic reduction has not been verified. |

Inline recommendations and user-opened event pages are outside popup blocking. Comments-only push filtering is not implemented. Rewarded ads, purchases and server-side content access are not unlocked or fabricated.

## Required compatibility

Use the untouched, publisher-signed **8.24.2 APKM** as input, not an already patched or repacked app. Obtain it lawfully yourself; this repository does not provide it.

The locally working combination requires [rushiranpise's pinned **v1.23.1** bundle](https://github.com/rushiranpise/morphe-patches/releases/tag/v1.23.1), with:

1. **Spoof app signature** for native startup compatibility. Official Morphe **Spoof signature** is a different implementation, not the tested replacement. This does **not** change the APK's actual signing certificate.
2. **GmsCore support (MicroG)** with **`mainActivityName=/BaseSignInActivity;`**. Do not use the default Activity match.
3. Solo Patches' **WebNovel GmsCore compatibility**, applied after the external patches, and an installed, trusted **`app.revanced.android.gms`** provider for Google login. That provider's provenance has not been audited by this project; no provider replacement is part of this setup.

Pin the external bundle rather than silently using its latest release. The CLI reports mixed patcher versions for these two bundles; the recorded combination validated locally, not in Manager. Earlier builds failed Google login; the final local login build was confirmed by its owner. Startup or an account picker alone does not prove login works, and future server changes may break it.

## Install an opt-in candidate

**These are instructions for after manual publication, not currently available downloads.** Install Morphe Manager from [its official site](https://morphe.software), then read the candidate's release notes before opting in. Do not patch an important installation without a recovery plan.

1. Open the [candidate release](https://gitlab.com/solo-patches/solo-patches/-/releases/v1.0.0-beta.1) once it exists. Check its version and published `SHA256SUMS`; retain the published `morphe-signing.pub` for bundle-signing identity. The bundle signature is embedded, not a detached `.asc` file. A checksum downloaded with the file detects corruption, not independent publisher trust.
2. After publication, open [Add Solo Patches to Morphe](https://morphe.software/add-source?gitlab=solo-patches/solo-patches), or use **Sources > + > Remote** with `https://gitlab.com/solo-patches/solo-patches`. For an explicitly pinned beta, paste this direct metadata URL instead:
   ```text
   https://gitlab.com/solo-patches/solo-patches/-/releases/v1.0.0-beta.1/downloads/patches-bundle.json
   ```
   The direct URL intentionally pins this beta; the repository source follows its reviewed metadata updates. Alternatively, import `patches-1.0.0-beta.1.mpp` through **Sources > + > Local**; local sources need manual updates.
3. Import the pinned external **v1.23.1** `.mpp` as another local source. Use **Expert mode** to select patches across both sources. Include the external patches/options and local GmsCore patch exactly as above; choose local UI patches deliberately. Keep Custom fonts off unless testing it.
4. Select the clean **8.24.2 APKM**, review the patch selections/options and patch. **This multi-source Manager procedure remains unverified.** If Manager cannot expose both sources, preserve external-before-local ordering or apply the activity option, stop; the recorded local CLI method is in [Development](docs/DEVELOPMENT.md#patch-a-local-candidate). Do not drop required compatibility patches to force success.
5. Install the resulting APK through Manager. **If WebNovel is already installed, proceed only with a safe same-package/same-key update.** A signature conflict is a reason to stop—not to uninstall or clear data. After launch, open **Profile > Settings > Patch controls**.

**Source links remain unusable until publication.** Manager reads root metadata from recognized repository branches (`main`/`dev`), not release assets automatically. The planned reviewed root metadata points to immutable candidate assets; it must be available alongside the published release before repository discovery can work. There is no moving `latest` beta feed. General source behavior is documented in [Morphe's source guide](https://github.com/MorpheApp/morphe-manager/blob/main/docs/patch-sources.md).

## Patch controls

Choices save automatically and only controls compiled into your APK appear. Startup/Google compatibility stay active without a separate Compatibility section. **Reopen app** recreates the activity stack without clearing data or signing out; it is not an OS process restart.

- **Ads/popups:** reopen Library after changing ad blocking. Manual check-in stays available.
- **Appearance:** app and reader Material You are separate; reader override depends on app theming. Turn reader override off to restore the saved native preset, then reopen the reader. Some gradients, bitmaps and WebView/Flutter surfaces remain stock. Reader background artwork is hidden only while overriding; saved files/choices stay intact.
- **Navigation:** use **Reorder tabs**, per-tab visibility or **Reset to stock**. Changes apply on return to the main screen and persist. Reset touches navigation choices only.
- **Reader:** **Disable reading reward timer** carries a reward-loss warning. Close/reopen the reader after changing it. Turning it off restores native timer behavior; enabling it forfeits that timer's rewards.

**Disable Firebase Analytics** is a build-time selection, not a Patch controls switch. Repatch clean input without it to remove its deactivation flag; any native consent/preferences still apply afterward.

## Updates, privacy and account risk

Keep the APK signing key private and backed up, and use the same key for updates. Bundle verification keys do not replace the APK signing key. A same-key update preserved local data in prior testing; that is not a guarantee against app/server migrations or data loss. Source updates do not modify an already installed APK: repatch clean supported input, review selections and install a compatible same-key update. Do not uninstall, clear app data or log out as an update workaround.

Patching can violate WebNovel's terms and lead to restrictions, account bans, broken login or data loss. **There is no anti-ban protection.** Trust every patch source and the GmsCore provider before granting account access. Authentication, TLS/certificate pinning, native enforcement, purchases and server-side rewards/content protections are not bypassed. This is not a privacy audit of WebNovel or its dependencies.

Local checks cover startup, selected Library controls, navigation, timer and native color behavior. The ten-patch beta APK passed same-key installation, startup, serialized branch checks and the Firebase Analytics metadata/SDK configuration probe. Purchases, rewarded ads, every reader ad placement and server-driven campaign variants remain unverified; reader screenshots did not establish reader-ad visual coverage. No new Google sign-in or traffic-reduction test was performed. See [development validation boundaries](docs/DEVELOPMENT.md#prior-device-validation-boundary).

## Reports and contributions

After publication, use [GitLab issues](https://gitlab.com/solo-patches/solo-patches/-/issues) and the bug/feature templates. Include app version/input format, Solo and external bundle versions, Manager/CLI version, Android version, selected patches/options, safe reproduction steps and expected/actual behavior. Report only a short, manually redacted error excerpt if needed—**no account/session/token values, full logs, APKs, app data, chapter text, screen dumps or attachments containing account/reading data**.

[Contributing](CONTRIBUTING.md) covers changes and privacy-safe reports; [Development](docs/DEVELOPMENT.md) preserves local build, patching and regression methods. Feature requests must preserve authentication, purchases and native/server-side protections.

## License and credits

[GNU General Public License v3.0](LICENSE), with inherited branding conditions in [NOTICE](NOTICE). Solo Patches is an independent project, not affiliated with WebNovel, Morphe, ReVanced or Google; those names identify compatibility and prior work only.

Based on the [Morphe patches template](https://github.com/MorpheApp/morphe-patches-template). Thanks to [Morphe](https://github.com/MorpheApp), [ReVanced](https://github.com/ReVanced), and [rushiranpise](https://github.com/rushiranpise/morphe-patches) for the required external compatibility patches. [hxreborn](https://github.com/hxreborn/morphe-patches) and rushiranpise provided README/repository-structure references; [HushMessenger](https://github.com/SysAdminDoc/HushMessenger) and [HushGram](https://github.com/SysAdminDoc/HushGram) informed Patch controls design. Original notices remain in LICENSE and NOTICE.

Header artwork was supplied by the project owner. No separate artwork license was provided; the code license does not grant rights to third-party artwork.
