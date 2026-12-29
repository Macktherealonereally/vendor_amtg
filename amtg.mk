# AMTG ("Advanced MindTheGapps"): MindTheGapps minimal set + MindTheGapps'
# own extras + Pixel apps from Evolution-X/vendor_gms (see blobs.txt).
# Inherit AFTER vendor/gapps/arm64/arm64-vendor.mk with TARGET_IS_GROUPER := true
# (the MTG base stays the same set the MTG variant ships).

PRODUCT_SOONG_NAMESPACES += vendor/amtg

# MindTheGapps extras (modules defined in vendor/gapps, normally pulled in only
# without TARGET_IS_GROUPER): Google app (Assistant, "Hey Google", Circle to
# Search), Google setup wizard + restore, Speech Services (TTS/recognition),
# Markup, Digital Wellbeing.
PRODUCT_PACKAGES += \
    Velvet \
    SetupWizard \
    GoogleRestore \
    SpeechServicesByGoogle \
    MarkupGoogle_v2 \
    Wellbeing \
    wellbeing.xml

# Pixel apps (vendor/amtg/Android.bp)
PRODUCT_PACKAGES += \
    GoogleDialer \
    PrebuiltBugle \
    GoogleContacts \
    LatinIMEGooglePrebuilt \
    AmtgLatinIMENotDefault \
    CalendarGooglePrebuilt \
    PrebuiltDeskClockGoogle \
    Photos \
    DevicePersonalizationPrebuiltPixel \
    DeviceIntelligenceNetworkPrebuilt \
    TurboPrebuilt \
    privapp-permissions-amtg-product.xml \
    default-permissions-amtg.xml \
    sysconfig-amtg.xml \
    AmtgFrameworkOverlay \
    AmtgSettingsOverlay

# Pixel Launcher as an option next to Trebuchet (Settings > Display > Home screen
# app, takes a restart). Trebuchet stays the default and is never overridden.
PRODUCT_PACKAGES += \
    NexusLauncherRelease \
    privapp-permissions-amtg-pixel-launcher.xml \
    sysconfig-amtg-pixel-launcher.xml \
    AmtgPixelLauncherOverlay \
    AmtgPixelLauncherNoHintOverlay \
    AmtgPixelLauncherFrameworkOverlay \
    AmtgHomeSwitch \
    init.amtg-home.rc
