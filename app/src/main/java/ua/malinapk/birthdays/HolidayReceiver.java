package ua.malinapk.birthdays;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class HolidayReceiver extends BroadcastReceiver {
 static final String ACTION="ua.malinapk.birthdays.HOLIDAY_ALARM",CHANNEL="holidays";
 static void channel(Context c){NotificationChannel n=new NotificationChannel(CHANNEL,"Свята",NotificationManager.IMPORTANCE_HIGH);n.setDescription("Нагадування про свята і пам’ятні дати");c.getSystemService(NotificationManager.class).createNotificationChannel(n);}
 static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,54001,new Intent(c,HolidayReceiver.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static boolean enabled(Context c){return HolidayStore.prefs(c).getBoolean("enabled",true);}
 static boolean offset(Context c,int d){return HolidayStore.prefs(c).getBoolean("offset"+d,true);}
 static LocalTime time(Context c){return LocalTime.of(HolidayStore.prefs(c).getInt("hour",8),HolidayStore.prefs(c).getInt("minute",0));}
 static void schedule(Context c){AlarmManager am=c.getSystemService(AlarmManager.class);PendingIntent pi=alarm(c);am.cancel(pi);if(!enabled(c)||(!offset(c,0)&&!offset(c,1)&&!offset(c,2))){pi.cancel();return;}LocalDateTime now=LocalDateTime.now();LocalDateTime next=now.toLocalDate().atTime(time(c));String last=HolidayStore.prefs(c).getString("lastRun","");if(!next.isAfter(now)){if(!last.equals(now.toLocalDate().toString())&&canNotify(c))next=now.plusSeconds(3);else next=next.plusDays(1);}ReminderReceiver.setAlarm(c,am,pi,next);}
 static boolean canNotify(Context c){NotificationManager nm=c.getSystemService(NotificationManager.class);channel(c);return nm.areNotificationsEnabled()&&nm.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;}
 static synchronized boolean deliver(Context c){if(!enabled(c)||!canNotify(c))return false;LocalDate today=LocalDate.now();SharedPreferences p=HolidayStore.prefs(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
  String date=today.toString();Set<String> sent=date.equals(p.getString("sentDate",""))?new HashSet<>(p.getStringSet("sent",Collections.emptySet())):new HashSet<>();
  Intent open=new Intent(c,MainActivity.class).putExtra("openHolidays",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent tap=PendingIntent.getActivity(c,54001,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  List<HolidayStore.Holiday> holidays=HolidayStore.all(c);for(int d=0;d<=2;d++)if(offset(c,d)){LocalDate target=today.plusDays(d);for(HolidayStore.Holiday h:holidays){if(!target.equals(h.date(target.getYear()))||HolidayStore.muted(c,h)||!HolidayStore.categoryEnabled(c,h.category))continue;String key=h.id+":"+target+":"+d;if(sent.contains(key))continue;String title=(d==0?"Сьогодні":d==1?"Завтра":"Через 2 дні")+" — "+h.name;String text=HolidayStore.label(h.category)+" · "+target.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"));Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_my_calendar).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(tap).build();try{nm.notify("holiday:"+key,1,n);sent.add(key);p.edit().putString("sentDate",date).putStringSet("sent",new HashSet<>(sent)).apply();}catch(SecurityException ignored){}}}
  return true;
 }
 @Override public void onReceive(Context c,Intent i){if(ACTION.equals(i.getAction())){try{if(deliver(c))HolidayStore.prefs(c).edit().putString("lastRun",LocalDate.now().toString()).apply();}finally{schedule(c);}}else{schedule(c);HolidaySyncJob.ensure(c);}}
}
