# vendor/amtg — "Advanced MindTheGapps" for the o1s LineageOS 23.2 build

Third build variant next to NG (no GApps) and MTG (MindTheGapps minimal set).
Enabled only with `WITH_AMTG=true` (see `device/samsung/o1s/lineage_o1s.mk`);
NG/MTG builds never read this directory's modules (own Soong namespace).

Contents
- MindTheGapps (vendor/gapps, baklava f8cdcff) minimal set, plus its own extras:
  Velvet (Google app), SetupWizard, GoogleRestore, SpeechServicesByGoogle,
  MarkupGoogle_v2, Wellbeing.
- Pixel apps from Evolution-X/vendor_gms `bka` @ 89c3940a (Pixel 'stallion'
  CP1A.260505.005): Google Phone, Messages, Contacts, Gboard, Calendar, Clock,
  Photos, Android System Intelligence, Private Compute Services, Device Health
  Services. Fetch with `./fetch-blobs.sh` (sha256-pinned, see blobs.txt).
- Overrides: Phone→Dialer, Messages→messaging, Contacts→Contacts,
  Calendar→Etar, Clock→DeskClock. Lineage's Gallery (Glimpse) and keyboard
  (LatinIME) stay next to Photos and Gboard.
- `etc/`: privapp allowlist generated from the Pixel allowlist
  (tools/gen-privapp-xml.py; ro.control_privapp_permissions=enforce would
  otherwise abort boot), Pixel sysconfig/default-permissions subset.
- `overlay/AmtgFrameworkOverlay`: Google Phone/Messages as default dialer/SMS,
  ASI as text classifier, Live Caption, app prediction, content capture.
- Pixel Launcher (NexusLauncherRelease) from Evolution-X/vendor_gms `cnb` @ 3df8a3b7
  (Pixel 'mustang' CP2A.260605.012, same platform release as this tree; plain
  git blob, not LFS). Installed next to Trebuchet, which stays the default.
  Settings > Display > Home screen app (`HomeSwitch/`, AmtgHomeSwitch) sets
  `persist.sys.amtg.launcher=pixel|lineage` and restarts. The static overlay
  `overlay/AmtgPixelLauncherFrameworkOverlay` only exists while the property is
  `pixel` at boot (requiredSystemPropertyName): it makes Pixel Launcher the
  recents provider and turns on ASI's At a Glance and search services. It has to
  be static: PackageManagerService grants the "recents" permissions at start-up,
  before a mutable overlay could be enabled. In Trebuchet mode Pixel Launcher is
  disabled (one bundled home app, no idle launcher); Trebuchet is never disabled.
  `overlay/AmtgPixelLauncherOverlay` points its "Wallpaper & style" at ThemePicker.
  `etc/init/init.amtg-home.rc` turns the package parser cache off after a switch
  back to Trebuchet (the cache would keep the recents overlay in PackageManager).

Licensing: the APKs are proprietary Google software. Neither MindTheGapps nor
Evolution X grants a licence for them; like every GApps package they are
redistributed without one. The `proprietary/` directory is git-ignored and must
not be pushed; only the makefiles, XMLs and scripts here are our own work.
