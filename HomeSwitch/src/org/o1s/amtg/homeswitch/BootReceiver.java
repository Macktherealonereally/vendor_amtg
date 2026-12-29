/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-applies the home mode and the navigation hint early in every boot. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent.getAction();
        if (!Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            return;
        }
        NavHint.watch(context);
        NavHint.sync(context);
        final PendingResult result = goAsync();
        HomeSwitch.apply(context, HomeSwitch.isPixel(), false, result::finish);
    }
}
