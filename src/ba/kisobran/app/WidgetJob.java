package ba.kisobran.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Ucitava prognozu za widgete kad ima interneta. */
public class WidgetJob extends JobService {
    @Override public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try {
                    ok = Widget.refresh(getApplicationContext());
                } finally {
                    jobFinished(params, !ok);
                }
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
