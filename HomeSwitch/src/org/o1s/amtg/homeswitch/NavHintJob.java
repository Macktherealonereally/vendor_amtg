/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.o1s.amtg.homeswitch;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Runs when the "Navigation hint" setting changed (see {@link NavHint}). */
public class NavHintJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        // Watch first, then read: a change in between starts the next job.
        NavHint.watch(this);
        NavHint.sync(this);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
