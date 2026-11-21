/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

public class HomeSwitchActivity extends CollapsingToolbarBaseActivity {
    private static final String TAG = "home_switch";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    new HomeSwitchFragment(), TAG).commit();
        }
    }
}
