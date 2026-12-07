package ua.malinapk.birthdays;
import android.app.*;
import android.content.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class HolidayReceiver extends BroadcastReceiver {
 static final String ACTION="ua.malinapk.birthdays.HOLIDAY_ALARM",CHANNEL="holidays";
 static SharedPreferences p(Context c){return HolidayStore.prefs(c);}
 static void channel(Context c){NotificationChannel n=new NotificationChannel(CHANNEL,"Свята",NotificationManager.IMPORTANCE_HIGH);n.setDescription("Нагадування про свята і пам’ятні дати");c.getSystemService(NotificationManager.class).createNotificationChannel(n);}
 static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,54001,new Intent(c,HolidayReceiver.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 // Migrate the original three offsets, common time and master switch only once.
 static synchronized void migrate(Context c){SharedPreferences p=p(c);if(p.contains("holidayRuleIds"))return;SharedPreferences.Editor e=p.edit();boolean master=p.getBoolean("enabled",true);String last=p.getString("lastRun","");for(int id=0;id<3;id++){e.putInt("ruleDays"+id,id).putInt("ruleHour"+id,p.getInt("hour",8)).putInt("ruleMinute"+id,p.getInt("minute",0)).putBoolean("ruleOn"+id,master&&p.getBoolean("offset"+id,true)).putString("ruleLast"+id,last);}e.putString("holidayRuleIds","0,1,2").putInt("holidayNextId",3).apply();}
 static List<Integer> rules(Context c){migrate(c);List<Integer> ids=new ArrayList<>();for(String s:p(c).getString("holidayRuleIds","").split(","))try{int id=Integer.parseInt(s);if(id>=0&&!ids.contains(id))ids.add(id);}catch(NumberFormatException ignored){}return ids;}
 static int offset(Context c,int id){return p(c).getInt("ruleDays"+id,0);}
 static LocalTime time(Context c,int id){return LocalTime.of(p(c).getInt("ruleHour"+id,8),p(c).getInt("ruleMinute"+id,0));}
 static boolean enabled(Context c,int id){return p(c).getBoolean("ruleOn"+id,true);}
 static String dayLabel(int d){return d==0?"У день свята":"За "+d+" "+ReminderReceiver.dayWord(d);}
 static void setEnabled(Context c,int id,boolean on){p(c).edit().putBoolean("ruleOn"+id,on).apply();schedule(c);}
 static synchronized void saveRule(Context c,int id,int days,LocalTime time){List<Integer> ids=rules(c);SharedPreferences.Editor e=p(c).edit();if(id<0){id=Math.max(3,p(c).getInt("holidayNextId",3));while(ids.contains(id))id++;ids.add(id);e.putString("holidayRuleIds",ReminderReceiver.encode(ids)).putInt("holidayNextId",id+1).putBoolean("ruleOn"+id,true);}else if(days!=offset(c,id)||!time.equals(time(c,id)))e.remove("ruleLast"+id);e.putInt("ruleDays"+id,days).putInt("ruleHour"+id,time.getHour()).putInt("ruleMinute"+id,time.getMinute()).apply();schedule(c);}
 static synchronized void removeRule(Context c,int id){List<Integer> ids=rules(c);ids.remove(Integer.valueOf(id));p(c).edit().putString("holidayRuleIds",ReminderReceiver.encode(ids)).remove("ruleDays"+id).remove("ruleHour"+id).remove("ruleMinute"+id).remove("ruleOn"+id).remove("ruleLast"+id).apply();schedule(c);}
 static boolean canNotify(Context c){NotificationManager nm=c.getSystemService(NotificationManager.class);channel(c);return nm.areNotificationsEnabled()&&nm.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;}
 static synchronized void schedule(Context c){AlarmManager am=c.getSystemService(AlarmManager.class);PendingIntent pi=alarm(c);am.cancel(pi);LocalDateTime now=LocalDateTime.now(),earliest=null;LocalDate today=now.toLocalDate();boolean allowed=canNotify(c);for(int id:rules(c)){if(!enabled(c,id))continue;LocalDateTime next=today.atTime(time(c,id));boolean done=today.toString().equals(p(c).getString("ruleLast"+id,""));if(done)next=next.plusDays(1);else if(!next.isAfter(now))next=allowed?now.plusSeconds(3):next.plusDays(1);if(earliest==null||next.isBefore(earliest))earliest=next;}if(earliest==null){pi.cancel();return;}ReminderReceiver.setAlarm(c,am,pi,earliest);}
 static synchronized void deliver(Context c){if(!canNotify(c))return;LocalDateTime now=LocalDateTime.now();LocalDate today=now.toLocalDate();String date=today.toString();SharedPreferences p=p(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
  Set<String> sent=date.equals(p.getString("holidaySentDate",""))?new HashSet<>(p.getStringSet("holidaySent",Collections.emptySet())):new HashSet<>();
  Intent open=new Intent(c,MainActivity.class).putExtra("openHolidays",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent tap=PendingIntent.getActivity(c,54001,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  List<HolidayStore.Holiday> holidays=HolidayStore.all(c);for(int id:rules(c)){if(!enabled(c,id)||now.toLocalTime().isBefore(time(c,id))||date.equals(p.getString("ruleLast"+id,"")))continue;int d=offset(c,id);LocalDate target=today.plusDays(d);boolean complete=true;for(HolidayStore.Holiday h:holidays){if(!target.equals(h.date(target.getYear()))||HolidayStore.muted(c,h)||!HolidayStore.categoryEnabled(c,h.category))continue;String key=h.id+":"+target+":"+d+":"+time(c,id);if(sent.contains(key))continue;String title=(d==0?"Сьогодні":d==1?"Завтра":"Через "+d+" "+ReminderReceiver.dayWord(d))+" — "+h.name;String text=(HolidayStore.starred(c,h.category)?"★ ":"")+HolidayStore.label(h.category)+" · "+target.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"));Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_my_calendar).setColor(HolidayStore.color(h.category)).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(tap).build();try{nm.notify("holiday:"+key,1,n);sent.add(key);p.edit().putString("holidaySentDate",date).putStringSet("holidaySent",new HashSet<>(sent)).apply();}catch(SecurityException ignored){complete=false;}}
   if(complete)p.edit().putString("ruleLast"+id,date).apply();}
 }
 @Override public void onReceive(Context c,Intent i){if(ACTION.equals(i.getAction())){try{deliver(c);}finally{schedule(c);}}else{schedule(c);HolidaySyncJob.ensure(c);}}
}
