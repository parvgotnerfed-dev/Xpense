package dev.parv.xpense;
import android.app.job.*;
public final class HealthJob extends JobService {
    public boolean onStartJob(JobParameters params){
        Reminders.run(getApplicationContext(),()->Ledger.main.post(()->jobFinished(params,false)));
        return true;
    }
    public boolean onStopJob(JobParameters params){return true;}
}
