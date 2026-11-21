/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

public class HomeSwitchFragment extends SettingsBasePreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener {

    private static final String KEY_TREBUCHET = "home_trebuchet";
    private static final String KEY_PIXEL = "home_pixel";

    private SelectorWithWidgetPreference mTrebuchet;
    private SelectorWithWidgetPreference mPixel;
    private boolean mSwitching;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);

        mTrebuchet = addChoice(context, screen, KEY_TREBUCHET,
                R.string.home_trebuchet, R.string.home_trebuchet_summary);
        mPixel = addChoice(context, screen, KEY_PIXEL,
                R.string.home_pixel, R.string.home_pixel_summary);
        mPixel.setEnabled(HomeSwitch.isPixelLauncherInstalled(context));

        FooterPreference footer = new FooterPreference(context);
        footer.setTitle(R.string.home_switch_footer);
        screen.addPreference(footer);

        setPreferenceScreen(screen);
    }

    private SelectorWithWidgetPreference addChoice(Context context, PreferenceScreen screen,
            String key, int title, int summary) {
        SelectorWithWidgetPreference pref = new SelectorWithWidgetPreference(context);
        pref.setKey(key);
        pref.setTitle(title);
        pref.setSummary(summary);
        pref.setPersistent(false);
        pref.setOnClickListener(this);
        screen.addPreference(pref);
        return pref;
    }

    @Override
    public void onResume() {
        super.onResume();
        updateChecked();
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference emitter) {
        final boolean pixel = emitter == mPixel;
        updateChecked(); // stays on the running mode until the user confirms
        if (mSwitching || pixel == HomeSwitch.isPixel()) {
            return;
        }
        final Context context = requireContext();
        final CharSequence name = getText(pixel ? R.string.home_pixel : R.string.home_trebuchet);
        new AlertDialog.Builder(context)
                .setTitle(getString(R.string.home_switch_confirm_title, name))
                .setMessage(R.string.home_switch_confirm_message)
                .setPositiveButton(R.string.home_switch_restart, (dialog, which) -> {
                    if (HomeSwitch.switchAndReboot(context, pixel)) {
                        mSwitching = true;
                        mTrebuchet.setEnabled(false);
                        mPixel.setEnabled(false);
                    } else {
                        Toast.makeText(context, R.string.home_switch_failed,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void updateChecked() {
        final boolean pixel = HomeSwitch.isPixel();
        mTrebuchet.setChecked(!pixel);
        mPixel.setChecked(pixel);
    }
}
