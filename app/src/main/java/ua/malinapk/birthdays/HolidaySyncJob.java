package ua.malinapk.birthdays;
import android.app.job.*;
import android.content.*;

public class HolidaySyncJob extends JobService {
 static final int JOB=54002;
 static void ensure(Context c){JobScheduler s=c.getSystemService(JobScheduler.class);if(s.getPendingJob(JOB)==null)s.schedule(new JobInfo.Builder(JOB,new ComponentName(c,HolidaySyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(24*60*60*1000L).setPersisted(true).build());}
 private volatile Thread worker;
 @Override public boolean onStartJob(JobParameters p){Thread t=new Thread(()->{try{HolidayStore.refresh(this);}catch(Exception ignored){}finally{if(worker==Thread.currentThread()){worker=null;jobFinished(p,false);}}},"holiday-calendar-sync");worker=t;t.start();return true;}
 @Override public boolean onStopJob(JobParameters p){Thread t=worker;worker=null;if(t!=null)t.interrupt();return true;}
}
