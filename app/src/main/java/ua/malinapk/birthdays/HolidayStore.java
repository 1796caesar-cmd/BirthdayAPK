package ua.malinapk.birthdays;

import android.content.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

final class HolidayStore {
 static final String URL="https://raw.githubusercontent.com/1796caesar-cmd/BirthdayAPK/main/app/src/main/assets/holidays.json";
 static final String[] CATEGORIES={"state","religious","professional","international","forestry","environment","memorial","thematic","custom"};
 static final String[] LABELS={"Державне свято","Релігійне свято","Професійне свято","Міжнародний день","Лісівниче свято","Екологічна дата","Пам’ятна дата","Тематичне свято","Власне свято"};
 static final int[] COLORS={0xff2563eb,0xff9333ea,0xffc2410c,0xff0891b2,0xff166534,0xff65a30d,0xff64748b,0xffdb2777,0xffa16207};
 static int color(String category){int i=Arrays.asList(CATEGORIES).indexOf(category);return COLORS[i<0?8:i];}
 static boolean starred(Context c,String category){return prefs(c).getBoolean("star_"+category,false);}
 static void star(Context c,String category,boolean value){prefs(c).edit().putBoolean("star_"+category,value).apply();}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("holidays",0);}
 static String label(String category){int i=Arrays.asList(CATEGORIES).indexOf(category);return i<0?LABELS[8]:LABELS[i];}
 static final class Holiday {
  final String id,name,category,rule; final int month,day,nth,weekday,offset;
  Holiday(JSONObject o)throws JSONException{
   id=o.getString("id");name=o.getString("name");category=o.getString("category");rule=o.optString("rule","fixed");month=o.optInt("month");day=o.optInt("day");nth=o.optInt("nth");weekday=o.optInt("weekday");offset=o.optInt("offset");
   if(!id.matches("[a-zA-Z0-9_-]{1,100}")||name.trim().isEmpty()||name.length()>240||!Arrays.asList(CATEGORIES).contains(category))throw new JSONException("Invalid holiday");
   if(rule.equals("fixed")){try{MonthDay.of(month,day);}catch(DateTimeException e){throw new JSONException("Invalid date");}}
   else if(rule.equals("nth")){if(month<1||month>12||weekday<1||weekday>7||!(nth==-1||nth>=1&&nth<=4))throw new JSONException("Invalid weekday rule");}
   else if(!rule.equals("easter")||offset < -100||offset>100)throw new JSONException("Invalid rule");
  }
  LocalDate date(int year){if(rule.equals("easter"))return easter(year).plusDays(offset);if(rule.equals("nth")){LocalDate first=LocalDate.of(year,month,1);return first.with(nth==-1?TemporalAdjusters.lastInMonth(DayOfWeek.of(weekday)):TemporalAdjusters.dayOfWeekInMonth(nth,DayOfWeek.of(weekday)));}return MonthDay.of(month,day).isValidYear(year)?LocalDate.of(year,month,day):null;}
 }
 // Julian paschalion, converted to the Gregorian civil date, including century corrections.
 static LocalDate easter(int y){int a=y%4,b=y%7,c=y%19,d=(19*c+15)%30,e=(2*a+4*b-d+34)%7;int v=d+e+114;return LocalDate.of(y,v/31,v%31+1).plusDays(y/100-y/400-2);}
 static String read(InputStream in)throws IOException{try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=input.read(b))!=-1){if(out.size()+n>1_000_000)throw new IOException("Calendar too large");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 static List<Holiday> parse(String raw)throws JSONException{JSONArray a=new JSONArray(raw);List<Holiday> list=new ArrayList<>();Set<String> ids=new HashSet<>();for(int i=0;i<a.length();i++){Holiday h=new Holiday(a.getJSONObject(i));if(!ids.add(h.id))throw new JSONException("Duplicate ID");list.add(h);}return list;}
 static List<Holiday> base(Context c){String cached=prefs(c).getString("remote",null);if(cached!=null)try{return parse(cached);}catch(Exception ignored){}try{return parse(read(c.getAssets().open("holidays.json")));}catch(Exception ignored){return new ArrayList<>();}}
 static List<Holiday> all(Context c){List<Holiday> a=base(c);try{a.addAll(parse(prefs(c).getString("custom","[]")));}catch(Exception ignored){}return a;}
 static boolean muted(Context c,Holiday h){return prefs(c).getStringSet("muted",Collections.emptySet()).contains(h.id);}
 static void mute(Context c,Holiday h,boolean value){Set<String> s=new HashSet<>(prefs(c).getStringSet("muted",Collections.emptySet()));if(value)s.add(h.id);else s.remove(h.id);prefs(c).edit().putStringSet("muted",s).apply();}
 static boolean categoryEnabled(Context c,String category){return prefs(c).getBoolean("category_"+category,true);}
 static synchronized void saveCustom(Context c,Holiday old,String name,LocalDate date,String category)throws JSONException{JSONArray a=new JSONArray(prefs(c).getString("custom","[]")),b=new JSONArray();String id=old==null?"custom-"+UUID.randomUUID():old.id;for(int i=0;i<a.length();i++)if(!a.getJSONObject(i).getString("id").equals(id))b.put(a.getJSONObject(i));JSONObject o=new JSONObject().put("id",id).put("name",name).put("category",category).put("month",date.getMonthValue()).put("day",date.getDayOfMonth());new Holiday(o);b.put(o);prefs(c).edit().putString("custom",b.toString()).apply();}
 static synchronized void deleteCustom(Context c,Holiday h)throws JSONException{JSONArray a=new JSONArray(prefs(c).getString("custom","[]")),b=new JSONArray();for(int i=0;i<a.length();i++)if(!a.getJSONObject(i).getString("id").equals(h.id))b.put(a.getJSONObject(i));prefs(c).edit().putString("custom",b.toString()).apply();mute(c,h,false);}
 static void refresh(Context c)throws Exception{
  HttpURLConnection conn=(HttpURLConnection)new URL(URL).openConnection();conn.setConnectTimeout(12000);conn.setReadTimeout(15000);conn.setRequestProperty("User-Agent","BirthdayAPK");conn.setRequestProperty("Cache-Control","no-cache");
  try{if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());String raw=read(conn.getInputStream());List<Holiday> list=parse(raw);if(list.isEmpty())throw new IOException("Empty calendar");for(Holiday h:list)if(h.id.startsWith("custom-"))throw new IOException("Reserved ID");if(Thread.currentThread().isInterrupted())throw new InterruptedException();prefs(c).edit().putString("remote",raw).putLong("lastSync",System.currentTimeMillis()).apply();}finally{conn.disconnect();}
 }
}
