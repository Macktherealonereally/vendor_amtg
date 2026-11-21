/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemProperties;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Log;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AMTG home mode: Trebuchet (Lineage's Launcher3) or Pixel Launcher.
 *
 * <p>The recents provider (Quickstep) is fixed at boot: PackageManagerService grants the
 * "recents" permissions to the package named by config_recentsComponentName when it starts.
 * The mode is therefore a boot-time property, {@link #PROP}; the static overlay
 * AmtgPixelLauncherFrameworkOverlay only exists while it is "pixel". This class keeps the rest
 * in line with the property: Pixel Launcher is disabled in Trebuchet mode (only one bundled
 * home app, so no "choose a home app" prompt and no idle launcher), and the HOME role stays
 * on the launcher that matches the recents provider. Trebuchet is never disabled, so a build
 * without this switch can always fall back to it.
 */
final class HomeSwitch {
    static final String TAG = "AmtgHomeSwitch";

    static final String PROP = "persist.sys.amtg.launcher";
    private static final String MODE_PIXEL = "pixel";
    private static final String MODE_TREBUCHET = "lineage";

    static final String PKG_TREBUCHET = "com.android.launcher3";
    static final String PKG_PIXEL = "com.google.android.apps.nexuslauncher";
    private static final String PKG_RECENTS_OVERLAY =
            "org.o1s.amtg.overlay.pixellauncher.framework";
    private static final String DOTS_LISTENER =
            "com.android.launcher3.notification.NotificationListener";

    private static final String PREFS = "home_switch";
    private static final String KEY_APPLIED = "applied_mode";
    private static final long ROLE_TIMEOUT_MS = 5000;

    private HomeSwitch() {}

    /** The mode this boot runs in. */
    static boolean isPixel() {
        return MODE_PIXEL.equals(SystemProperties.get(PROP));
    }

    static boolean isPixelLauncherInstalled(Context context) {
        return isInstalled(context, PKG_PIXEL);
    }

    private static boolean isInstalled(Context context, String pkg) {
        try {
            context.getPackageManager().getApplicationInfo(pkg,
                    PackageManager.MATCH_DISABLED_COMPONENTS | PackageManager.MATCH_SYSTEM_ONLY);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * User choice from Settings: store the mode, hand the home role to the chosen launcher
     * and restart. Returns false (nothing changed) if the property could not be set.
     */
    static boolean switchAndReboot(Context context, boolean pixel) {
        try {
            SystemProperties.set(PROP, pixel ? MODE_PIXEL : MODE_TREBUCHET);
        } catch (RuntimeException e) {
            Log.e(TAG, "cannot set " + PROP, e);
            return false;
        }
        Log.i(TAG, "switching to " + (pixel ? "Pixel Launcher" : "Trebuchet") + ", restarting");
        final Context app = context.getApplicationContext();
        apply(app, pixel, true, () -> app.getSystemService(PowerManager.class).reboot(null));
        return true;
    }

    /**
     * Brings Pixel Launcher's enabled state, the home role and notification dots access in
     * line with {@code pixel}, then runs {@code done} (on the main thread).
     *
     * @param userChoice the user picked this mode just now: the role goes to the chosen
     *     launcher even if a third-party home app holds it. Otherwise (boot) the role moves
     *     only off the other bundled launcher (it would run without its recents, as a
     *     third-party launcher), or is set when nobody holds it.
     */
    static void apply(Context context, boolean pixel, boolean userChoice, Runnable done) {
        if (context.getSystemService(UserManager.class).isProfile()
                || !isPixelLauncherInstalled(context)) {
            done.run(); // profiles have no home role; no Pixel Launcher = nothing to manage
            return;
        }
        if (isInstalled(context, PKG_RECENTS_OVERLAY) != pixel) {
            // The zygote and PackageManager disagree about the recents overlay (see
            // init.amtg-home.rc); recents and gestures may not work until the next restart.
            Log.e(TAG, "recents overlay " + (pixel ? "missing" : "present") + " in mode "
                    + SystemProperties.get(PROP));
        }
        final PackageManager pm = context.getPackageManager();
        final AtomicBoolean finished = new AtomicBoolean();
        final Runnable finish = () -> {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            // Disable only after the role moved away, so the system never sees a holder vanish.
            if (!pixel) {
                setPixelLauncherEnabled(pm, false);
            }
            done.run();
        };
        if (pixel) {
            setPixelLauncherEnabled(pm, true);
        }
        if (!isSetupComplete(context)) {
            // The setup wizard is the home app until it finishes; leave the role alone. In
            // Trebuchet mode the role then falls back to the only bundled launcher left.
            finish.run();
            return;
        }

        final String mode = pixel ? MODE_PIXEL : MODE_TREBUCHET;
        final SharedPreferences prefs = context.createDeviceProtectedStorageContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        final boolean changed = userChoice || !mode.equals(prefs.getString(KEY_APPLIED, null));
        // Recorded once the role is where it should be, so the dots access is carried again
        // after a failed move. commit(): a reboot may follow.
        final Runnable applied = () -> prefs.edit().putString(KEY_APPLIED, mode).commit();
        if (changed) {
            carryDotsAccess(context, pixel);
        }

        final RoleManager rm = context.getSystemService(RoleManager.class);
        final String target = pixel ? PKG_PIXEL : PKG_TREBUCHET;
        final List<String> holders = rm.getRoleHoldersAsUser(RoleManager.ROLE_HOME,
                context.getUser());
        final String other = pixel ? PKG_TREBUCHET : PKG_PIXEL;
        final boolean move = !holders.contains(target)
                && (userChoice || holders.isEmpty() || holders.contains(other));
        if (!move) {
            applied.run();
            finish.run();
            return;
        }
        Log.i(TAG, "home role " + holders + " -> " + target);
        final Handler main = new Handler(Looper.getMainLooper());
        main.postDelayed(finish, ROLE_TIMEOUT_MS);
        rm.addRoleHolderAsUser(RoleManager.ROLE_HOME, target,
                RoleManager.MANAGE_HOLDERS_FLAG_DONT_KILL_APP, context.getUser(),
                context.getMainExecutor(), ok -> {
                    if (ok) {
                        applied.run();
                    } else {
                        Log.w(TAG, "could not make " + target + " the home app");
                    }
                    main.removeCallbacks(finish);
                    finish.run();
                });
    }

    private static void setPixelLauncherEnabled(PackageManager pm, boolean enabled) {
        final int state = enabled ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        try {
            if (pm.getApplicationEnabledSetting(PKG_PIXEL) != state) {
                pm.setApplicationEnabledSetting(PKG_PIXEL, state, 0);
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "cannot " + (enabled ? "enable" : "disable") + " " + PKG_PIXEL, e);
        }
    }

    /** Notification dots: give the new launcher the access the user gave the old one. */
    private static void carryDotsAccess(Context context, boolean pixel) {
        final ComponentName from = new ComponentName(pixel ? PKG_TREBUCHET : PKG_PIXEL,
                DOTS_LISTENER);
        final ComponentName to = new ComponentName(pixel ? PKG_PIXEL : PKG_TREBUCHET,
                DOTS_LISTENER);
        final NotificationManager nm = context.getSystemService(NotificationManager.class);
        try {
            if (nm.isNotificationListenerAccessGranted(from)
                    && !nm.isNotificationListenerAccessGranted(to)) {
                nm.setNotificationListenerAccessGranted(to, true);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "cannot carry notification dots access to " + to, e);
        }
    }

    private static boolean isSetupComplete(Context context) {
        return Settings.Global.getInt(context.getContentResolver(),
                        Settings.Global.DEVICE_PROVISIONED, 0) != 0
                && Settings.Secure.getInt(context.getContentResolver(),
                        Settings.Secure.USER_SETUP_COMPLETE, 0) != 0;
    }
}
