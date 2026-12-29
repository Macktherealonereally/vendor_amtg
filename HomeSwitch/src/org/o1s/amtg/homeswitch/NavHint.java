/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.app.ActivityManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.om.OverlayInfo;
import android.content.om.OverlayManager;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Log;

import lineageos.providers.LineageSettings;

/**
 * Makes Settings' "Navigation hint" switch work with Pixel Launcher.
 *
 * <p>On phones the launcher draws the hint bar. Trebuchet reads the Lineage setting itself,
 * Pixel Launcher does not know it. {@link #OVERLAY} makes the bar transparent in Pixel
 * Launcher; this class keeps the overlay in line with the setting. The launcher reads the
 * colours when it creates the bar, so it is restarted, as Trebuchet does for this setting.
 */
final class NavHint {
    private static final String OVERLAY = "org.o1s.amtg.overlay.pixellauncher.nohint";
    private static final int JOB_ID = 1;
    private static final long TRIGGER_DELAY_MS = 100;

    private NavHint() {}

    /** Turns the overlay on when the hint is off, and the other way round. */
    static void sync(Context context) {
        final OverlayManager om = context.getSystemService(OverlayManager.class);
        try {
            final boolean hide = LineageSettings.System.getInt(context.getContentResolver(),
                    LineageSettings.System.NAVIGATION_BAR_HINT, 1) == 0;
            final OverlayInfo info = om.getOverlayInfo(OVERLAY, context.getUser());
            if (info != null && info.isEnabled() != hide) {
                om.setEnabled(OVERLAY, hide, context.getUser());
                if (HomeSwitch.isPixel()) {
                    restartPixelLauncher(context);
                }
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            Log.e(HomeSwitch.TAG, "cannot apply the navigation hint setting", e);
        }
    }

    private static void restartPixelLauncher(Context context)
            throws PackageManager.NameNotFoundException {
        final int uid = context.getPackageManager()
                .getApplicationInfo(HomeSwitch.PKG_PIXEL, 0).uid;
        context.getSystemService(ActivityManager.class).killUid(uid, "navigation hint changed");
    }

    /** Runs {@link NavHintJob} the next time the setting changes. */
    static void watch(Context context) {
        final Uri uri = LineageSettings.System.getUriFor(
                LineageSettings.System.NAVIGATION_BAR_HINT);
        final JobInfo job = new JobInfo.Builder(JOB_ID,
                new ComponentName(context, NavHintJob.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(uri, 0))
                .setTriggerContentUpdateDelay(TRIGGER_DELAY_MS)
                .setTriggerContentMaxDelay(TRIGGER_DELAY_MS)
                .build();
        try {
            context.getSystemService(JobScheduler.class).forNamespace(HomeSwitch.TAG)
                    .schedule(job);
        } catch (RuntimeException e) {
            Log.e(HomeSwitch.TAG, "cannot watch the navigation hint setting", e);
        }
    }
}
