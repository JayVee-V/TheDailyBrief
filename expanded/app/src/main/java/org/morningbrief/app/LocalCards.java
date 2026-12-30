package org.morningbrief.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.morningbrief.app.EditionBuilder.esc;

/** CDC emergency department visits. Keep area and state series separate, including in the cache. */
final class LocalCards {
    private static final String ENDPOINT="https://data.cdc.gov/resource/rdmq-nq56.json";
    private static final String[] VIRUSES={"Flu","RSV","COVID-19"};
    private static final String[] FIELDS={"influenza","rsv","covid"};
    private static final String[] LEVELS={"ed_flu_level","ed_rsv_level","ed_covid_level"};
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("MMM d, yyyy",Locale.US);
    private LocalCards(){}
    static boolean weather(Context c){return SettingsStore.prefs(c).getBoolean("local_weather",true);}
    static boolean pollen(Context c){return SettingsStore.prefs(c).getBoolean("local_pollen",true);}
    static boolean illness(Context c){return SettingsStore.prefs(c).getBoolean("local_illness",true);}
    static String county(LocationInfo loc){
        return loc.county.trim().replaceFirst("(?i) (county|parish|borough|census area|municipality)$","");
    }
    static String area(LocationInfo loc){return loc.zip+"|"+loc.state+"|"+loc.county;}

    static String query(LocationInfo loc,boolean state){
        return Uri.parse(ENDPOINT).buildUpon().appendQueryParameter("geography",loc.state.trim())
                .appendQueryParameter("county",state?"All":county(loc))
                .appendQueryParameter("$order","week_end DESC").appendQueryParameter("$limit","6").build().toString();
    }

    private static JSONArray download(LocationInfo loc,boolean state)throws Exception{
        return new JSONArray(Net.getString(query(loc,state),100_000));
    }
    private static String label(JSONObject row,String key){
        String value=row.isNull(key)?"":row.optString(key).trim();
        return value.isEmpty()||value.equalsIgnoreCase("Data Unavailable")||value.equalsIgnoreCase("N/A")
                ?"—":value;
    }
    private static double percent(JSONObject row,int i){
        double value=row.optDouble("percent_visits_"+FIELDS[i],-1);
        return value>=0&&value<=100?value:-1;
    }
    private static LocalDate date(JSONObject row){
        return LocalDate.parse(row.optString("week_end").substring(0,10));
    }
    static boolean usable(JSONArray rows,LocationInfo loc,boolean state,LocalDate today){
        JSONObject row=rows.optJSONObject(0);
        if(row==null||!loc.state.equalsIgnoreCase(row.optString("geography")))return false;
        if(state){
            if(!"State".equalsIgnoreCase(row.optString("trend_source"))||!"All".equalsIgnoreCase(row.optString("county")))return false;
        }else if(!county(loc).equalsIgnoreCase(row.optString("county"))||
                !"HSA".equalsIgnoreCase(row.optString("trend_source")))return false;
        try{
            if(date(row).isAfter(today)||date(row).isBefore(today.minusDays(21)))return false;
        }catch(RuntimeException invalid){return false;}
        for(int i=0;i<FIELDS.length;i++)
            if(percent(row,i)>=0||!"—".equals(label(row,LEVELS[i]))||!"—".equals(label(row,"ed_trends_"+FIELDS[i])))return true;
        return false;
    }

    static void refresh(Context context,boolean manual,Runnable done){
        Context c=context.getApplicationContext();
        LocationInfo loc=SettingsStore.getLocation(c);
        if(!illness(c)||loc.state.trim().isEmpty())return;
        String section="illness_"+area(loc);
        if(!DailyRefresh.begin(c,section,manual,0))return;
        new Thread(()->{
            SharedPreferences prefs=SettingsStore.prefs(c);
            try{
                JSONArray rows=new JSONArray();
                if(!county(loc).isEmpty()){
                    try{rows=download(loc,false);}catch(Exception unavailable){/* Try statewide data. */}
                }
                if(!usable(rows,loc,false,LocalDate.now()))rows=download(loc,true);
                if(area(SettingsStore.getLocation(c)).equals(area(loc))){
                    SharedPreferences.Editor save=prefs.edit().putString("illness_area",area(loc));
                    if(usable(rows,loc,false,LocalDate.now())||usable(rows,loc,true,LocalDate.now()))
                        save.putString("illness_weeks",rows.toString());
                    else save.remove("illness_weeks");
                    save.putBoolean("illness_cached",false).apply();
                }
            }catch(Exception failed){
                if(area(loc).equals(area(SettingsStore.getLocation(c))))
                    prefs.edit().putBoolean("illness_cached",true).apply();
            }finally{
                DailyRefresh.end(section);
                done.run();
            }
        },"local-illness").start();
    }

    static String report(Context context,LocationInfo loc){
        SharedPreferences p=SettingsStore.prefs(context);
        JSONArray rows=new JSONArray();
        if(area(loc).equals(p.getString("illness_area",""))){
            try{rows=new JSONArray(p.getString("illness_weeks","[]"));}catch(Exception ignored){}
        }
        return html(loc,rows,LocalDate.now(),p.getBoolean("illness_cached",false));
    }

    static String html(LocationInfo loc,JSONArray rows,LocalDate today,boolean cached){
        StringBuilder b=new StringBuilder("<section class='card weather illness'><div class='weather-title'>Respiratory illness</div>");
        boolean state=usable(rows,loc,true,today);
        if(!state&&!usable(rows,loc,false,today))
            return b.append("No recent report available for ").append(esc(loc.label())).append(".</section>").toString();
        JSONObject latest=rows.optJSONObject(0);
        String region=state?loc.state+" · Statewide":loc.county+" · Health service area";
        b.append("<b>").append(esc(region)).append("</b><br><small>Emergency visits · Week ending ")
            .append(date(latest).format(DATE)).append(cached?" · Cached":"").append("</small>")
            .append("<table><tr><th>Virus</th><th>Activity</th><th>Trend</th></tr>");
        double maximum=0.01;
        for(int i=0;i<FIELDS.length;i++){
            String level=label(latest,LEVELS[i]);
            if("—".equals(level)&&percent(latest,i)>=0)level=percent(latest,i)+"% of visits";
            b.append("<tr><th>").append(VIRUSES[i]).append("</th><td>").append(esc(level))
                .append("</td><td>").append(esc(label(latest,"ed_trends_"+FIELDS[i]))).append("</td></tr>");
        }
        b.append("</table><details><summary>View ").append(state?"statewide":"local")
            .append(" trends</summary>");
        if(!state)b.append("<p>").append(esc(latest.optString("hsa",""))).append(" · May include neighboring counties.</p>");
        b.append("<small>Share of all emergency visits. A dash means no data.</small>")
            .append("<table><tr><th>Week ending</th><th>Flu</th><th>RSV</th><th>COVID-19</th></tr>");
        for(int k=0;k<rows.length();k++){
            JSONObject row=rows.optJSONObject(k);
            if(row!=null)for(int i=0;i<3;i++)maximum=Math.max(maximum,percent(row,i));
        }
        for(int k=0;k<rows.length();k++){
            JSONObject row=rows.optJSONObject(k);
            if(row==null||!row.optString("trend_source").equals(latest.optString("trend_source"))
                    ||!row.optString("county").equals(latest.optString("county"))
                    ||!row.optString("geography").equals(latest.optString("geography")))continue;
            LocalDate d;
            try{d=date(row);}catch(RuntimeException malformed){continue;}
            b.append("<tr><td>").append(d.format(DateTimeFormatter.ofPattern("MMM d",Locale.US))).append("</td>");
            for(int i=0;i<3;i++){
                double v=percent(row,i);
                b.append("<td>");
                if(v<0)b.append("—");
                else b.append(v).append("%<span class='bar' style='width:").append(Math.round(100*v/maximum)).append("%'></span>");
                b.append("</td>");
            }
            b.append("</tr>");
        }
        return b.append("</table></details><small><a href='https://data.cdc.gov/d/rdmq-nq56'>CDC · Emergency department data ↗</a></small></section>").toString();
    }
}
