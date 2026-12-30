package org.morningbrief.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cache dated previews only. Always link straight to the publisher's daily reading. */
final class DailyReadings {
    static final String[] SIGNS={"Aries","Taurus","Gemini","Cancer","Leo","Virgo","Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces"};
    static final String DEVOTION="https://www.biblegateway.com/devotionals/morning-and-evening/today";
    static int sign(Context c){
        int sign=SettingsStore.prefs(c).getInt("daily_sign",0);
        return sign>=0&&sign<SIGNS.length?sign:0;
    }
    static String url(int sign){
        return "https://www.horoscope.com/us/horoscopes/general/horoscope-general-daily-today.aspx?sign="+(sign+1);
    }
    static String key(boolean horoscope){return horoscope?"daily_horoscope":"daily_devotion";}
    static boolean enabled(Context c,boolean horoscope){return SettingsStore.prefs(c).getBoolean(key(horoscope),false);}
    private static String section(int sign){return sign<0?"devotion":"horoscope_"+sign;}
    static boolean needsRefresh(Context c){
        for(boolean h:new boolean[]{true,false})if(enabled(c,h)&&!LocalDate.now().toString().equals(
                SettingsStore.prefs(c).getString("daily_attempt_"+section(h?sign(c):-1),"")))return true;
        return false;
    }
    static String preview(Context c,boolean horoscope){
        SharedPreferences p=SettingsStore.prefs(c);
        String key=section(horoscope?sign(c):-1);
        return LocalDate.now().toString().equals(p.getString(key+"_date",""))?p.getString(key+"_excerpt",""):"";
    }
    static String extract(String html,LocalDate date,boolean horoscope){
        Matcher start=Pattern.compile(horoscope?"(?i)class=[\"']main-horoscope[^\"']*[\"']":"(?i)class=[\"'][^\"']*devotional-(?:content|text|body)[^\"']*[\"']").matcher(html);
        if(!start.find())return "";
        String article=html.substring(start.end(),Math.min(html.length(),start.end()+16000));
        String dateLong=date.format(DateTimeFormatter.ofPattern("MMMM d, yyyy",Locale.US));
        String dateShort=date.format(DateTimeFormatter.ofPattern("MMM d, yyyy",Locale.US));
        String excerpt=html.substring(Math.max(0,start.start()-2200),Math.min(html.length(),start.end()+1300));
        if(!excerpt.contains(dateLong)&&!excerpt.contains(dateShort))return "";
        Matcher paragraphs=Pattern.compile("(?is)<p\\b[^>]*>(.*?)</p>").matcher(article);
        while(paragraphs.find()){
            String plain=FeedReader.plain(paragraphs.group(1)).replace(dateLong,"").replace(dateShort,"").replaceFirst("^\\s*[-–—]?\\s*","");
            if(plain.length()<50||plain.matches("(?i).*(sign up|subscribe|privacy policy|advertisement).*"))continue;
            int stop=plain.length()>190?plain.lastIndexOf(' ',190):-1;
            return stop>0?plain.substring(0,stop)+"…":plain.substring(0,Math.min(190,plain.length()));
        }
        return "";
    }
    static void refresh(Context c,boolean horoscope,boolean manual){
        int sign=horoscope?sign(c):-1;
        String key=section(sign);
        if(!DailyRefresh.begin(c,key,manual,0))return;
        try{
            LocalDate today=LocalDate.now();
            String text=extract(Net.getString(horoscope?url(sign):DEVOTION,1200000),today,horoscope);
            if(!text.isEmpty())SettingsStore.prefs(c).edit().putString(key+"_date",today.toString())
                .putString(key+"_excerpt",text).apply();
        }catch(Exception ignored){/* The sign-specific and daily links work independently. */}
        finally{DailyRefresh.end(key);}
    }
}
