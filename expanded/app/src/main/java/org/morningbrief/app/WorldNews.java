package org.morningbrief.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.Executors;

/** Separate international edition, with its own source choices and cache. */
final class WorldNews {
    private static final String PREF = "world_edition_v1";
    private static final String[] NAMES = {"BBC News", "France 24", "Deutsche Welle", "Al Jazeera", "Africanews", "CNA", "Dawn", "MercoPress", "RNZ"};
    private static final String[] URLS = {
        "https://feeds.bbci.co.uk/news/world/rss.xml",
        "https://www.france24.com/en/rss",
        "https://rss.dw.com/rdf/rss-en-world",
        "https://www.aljazeera.com/xml/rss/all.xml",
        "https://www.africanews.com/feed/rss",
        "https://www.channelnewsasia.com/api/v1/rss-outbound-feed?_format=xml&category=6511",
        "https://www.dawn.com/feeds/home",
        "https://en.mercopress.com/rss/latin-america",
        "https://www.rnz.co.nz/rss/pacific.xml"
    };
    private static final String[] NOTES = {
        "UK international news", "French international news broadcaster",
        "German international news broadcaster", "International news from Qatar",
        "Pan-African news", "Asian news from Singapore",
        "English-language reporting from Pakistan", "Latin American news agency",
        "New Zealand and Pacific news"
    };
    private static final String[] SOURCE_REGIONS = {"Global","Global","Global","Global","Africa","East and Southeast Asia","South Asia","Latin America","Oceania"};
    private static final int TARGET = 15, MAX = 20;
    private final Context context;
    private final LinearLayout body;
    private final boolean dark;
    private final int ink, muted;
    private final ReaderStyle style;
    private volatile boolean loading;
    WorldNews(Context context, boolean dark) {
        this.context = context; this.dark = dark;
        style = new ReaderStyle(context,dark);
        ink = style.ink; muted = style.muted;
        ScrollView scroll = new ScrollView(context);
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(style.dp(16), style.dp(16), style.dp(16), style.dp(28));
        body.setBackgroundColor(style.paper);
        scroll.setFillViewport(true);
        scroll.addView(body);
        this.scroll = scroll;
    }
    private final ScrollView scroll;
    View view() { return scroll; }
    private android.content.SharedPreferences prefs() { return context.getSharedPreferences(PREF, 0); }
    private TextView text(String value, int size, boolean bold) {
        TextView v = new TextView(context);
        v.setText(value); v.setTextSize(size); v.setTextColor(ink);
        v.setPadding(0, 8, 0, 8);
        if (bold) v.setTypeface(android.graphics.Typeface.SERIF, 1);
        return v;
    }
    void render() {
        int oldY=scroll.getScrollY();
        body.removeAllViews();
        long updated = prefs().getLong("updated", 0);
        body.addView(text(updated == 0 ? "No edition yet" :
            "Edition: " + new SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US).format(new Date(updated))
            + (!sameDay(updated,System.currentTimeMillis()) ? " · Cached / older edition" : ""), 12, false));
        long checked=prefs().getLong("checked",0);
        String outcome=prefs().getString("outcome","");
        if(loading) body.addView(style.text("Updating world edition…",13,false,muted));
        else if(!outcome.isEmpty()) {
            String when=checked==0?"":" · Checked "+new SimpleDateFormat("EEE, MMM d · h:mm a",Locale.US).format(new Date(checked));
            TextView note=style.text(outcome+when,13,false,muted);
            note.setPadding(0,0,0,style.dp(12));body.addView(note);
        }
        try {
            JSONArray entries = new JSONArray(prefs().getString("stories", "[]"));
            boolean lead=true;
            for(int i=0;i<entries.length();i++){
                JSONObject item=entries.getJSONObject(i);
                final String url=item.optString("url");
                if(SavedNews.moved(context,url))continue;
                String source=item.optString("source");
                long published=item.optLong("time",0);
                if(published>0)source+=" · "+new SimpleDateFormat("MMM d, h:mm a",Locale.US).format(new Date(published));
                String also=item.optString("also");
                String summary=item.optString("summary");
                
                LinearLayout cardGroup=new LinearLayout(context);cardGroup.setOrientation(LinearLayout.VERTICAL);
                cardGroup.addView(style.illustrated(item.optString("image"),source,item.optString("title"),summary,lead,"Read",()->open(url),"Save",()->{
                    if(SavedNews.save(context,item.optString("source"),item.optString("title"),item.optString("summary"),url,item.optLong("time"),"World")){
                        android.widget.Toast.makeText(context,"Moved to Features",android.widget.Toast.LENGTH_SHORT).show();render();
                    }else android.widget.Toast.makeText(context,"Unable to save article",android.widget.Toast.LENGTH_SHORT).show();
                }));
                if(!also.isEmpty()){
                    TextView related=style.text("Also reporting: "+also,12,false,muted);
                    related.setPadding(0,0,0,style.dp(12));cardGroup.addView(related);
                }
                body.addView(cardGroup);
                lead=false;
            }
            if(lead&&!loading)body.addView(style.text("No stories to display in this edition. Use Settings to check sources or manually update.",16,false,muted));
        }catch(Exception ignored){}
        if(oldY>0)scroll.post(()->scroll.scrollTo(0,oldY));
        if (!loading) update(false);
    }
    private void open(String url) {
        try { context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch(Exception ignored){}
    }
    void showSettings(){
        MainActivity activity=(MainActivity)context;
        SettingsPage page=new SettingsPage(context,style);
        page.section("News sources","Select English-language publications for World. All use direct publisher feeds. Source changes take effect on the next edition update.");
        for(int i=0;i<NAMES.length;i++){
            final int index=i;
            String delivery=" · Publisher feed";
            page.choice(NAMES[i],NOTES[i]+delivery,prefs().getBoolean("source_"+i,true),
                checked->{synchronized(WorldNews.class){prefs().edit().putBoolean("source_"+index,checked).apply();}});
        }
        page.section("Edition management","Automatic editions are checked once per day. Update manually when needed.");
        page.action(loading?"Updating…":"Update edition",()->{update(true);activity.closeSettings();});
        page.action("Source diagnostics",()->{
            String report=prefs().getString("status","No refresh completed yet.");
            SettingsPage diagnostics=new SettingsPage(context,style);
            diagnostics.section("Source diagnostics",report);
            diagnostics.action("Back to settings",this::showSettings);
            activity.openSettings(diagnostics,this::render);
        });
        activity.openSettings(page,this::render);
    }
    private static android.content.SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF,0);
    }
    static long lastEdition(Context c) { return prefs(c).getLong("updated",0); }

    private void update(boolean manual) {
        if(loading || !DailyRefresh.begin(context,DailyRefresh.WORLD,manual,lastEdition(context)))return;
        loading=true;
        render();
        new Thread(()->{
            try { fetchEdition(context.getApplicationContext()); }
            catch(Exception e) { recordFailure(context,e); }
            finally {
                DailyRefresh.end(DailyRefresh.WORLD);
                ((android.app.Activity)context).runOnUiThread(()->{loading=false;render();});
            }
        },"world-daily-edition").start();
    }

    static void refreshScheduled(Context c) {
        if(!DailyRefresh.begin(c,DailyRefresh.WORLD,false,lastEdition(c)))return;
        try { fetchEdition(c); }
        catch(Exception e) { recordFailure(c,e); }
        finally { DailyRefresh.end(DailyRefresh.WORLD); }
    }


    private static boolean[] enabled(Context c) {
        boolean[] selected=new boolean[NAMES.length];
        for(int i=0;i<selected.length;i++)selected[i]=prefs(c).getBoolean("source_"+i,true);
        return selected;
    }

    private static void fetchEdition(Context c) {
        final long now=System.currentTimeMillis();
        final long previousEdition=lastEdition(c);
        final boolean[] selected=enabled(c);
        final boolean sameEdition=sameDay(previousEdition,now);
        JSONArray previous=readArray(prefs(c).getString("stories","[]"));
        Set<String> history=new HashSet<>(prefs(c).getStringSet("published_keys",Collections.emptySet()));
        ArrayList<JSONObject> retained=new ArrayList<>();
        for(int i=0;i<previous.length();i++){
            JSONObject item=previous.optJSONObject(i);
            if(item==null)continue;
            remember(history,item);
            int index=item.optInt("sourceIndex",-1);
            if(sameEdition&&index>=0&&index<selected.length&&selected[index]
                &&recent(item.optLong("time"),now)&&retained.size()<MAX)retained.add(item);
        }

        ArrayList<JSONObject> found=new ArrayList<>();
        ArrayList<String> diagnostics=new ArrayList<>();
        java.util.concurrent.atomic.AtomicInteger successful=new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.ExecutorService feeds=Executors.newFixedThreadPool(5);
        ArrayList<java.util.concurrent.Future<String>> jobs=new ArrayList<>();
        for(int i=0;i<NAMES.length;i++){
            if(!selected[i])continue;
            final int index=i;
            jobs.add(feeds.submit(()->{
                int accepted=0,stale=0,irrelevant=0,invalid=0;
                try {
                    List<Story> stories=FeedReader.read(new SourceConfig(NAMES[index],URLS[index],"","direct"));
                    if(stories.isEmpty())return NAMES[index]+": no parseable articles";
                    successful.incrementAndGet();
                    for(Story st:stories){
                        if(st.title==null||st.title.trim().isEmpty()||st.url==null||!st.url.startsWith("https://")
                            ||st.publishedEpoch<=0||st.publishedEpoch>now+3600000L){invalid++;continue;}
                        if(!recent(st.publishedEpoch,now)){stale++;continue;}
                        if(!relevant(st.title,st.url,st.summary)){irrelevant++;continue;}
                        JSONObject item=new JSONObject();
                        item.put("image",st.imageUrl).put("title",st.title).put("url",st.url).put("summary",st.summary==null?"":st.summary)
                            .put("source",NAMES[index]).put("sourceIndex",index).put("time",st.publishedEpoch);
                        synchronized(found){found.add(item);}
                        if(++accepted>=40)break;
                    }
                    return NAMES[index]+": "+stories.size()+" retrieved, "+accepted+" candidates, "+stale+" older than 48h, "+irrelevant+" filtered, "+invalid+" invalid";
                }catch(Exception e){return NAMES[index]+": "+e.getClass().getSimpleName()+" — "+e.getMessage();}
            }));
        }
        feeds.shutdown();
        for(java.util.concurrent.Future<String> future:jobs){
            try{diagnostics.add(future.get());}catch(Exception e){diagnostics.add("Source failed: "+e.getMessage());}
        }
        JSONArray national=readArray(c.getSharedPreferences("national_edition_v1",0).getString("stories","[]"));
        found.removeIf(item->SavedNews.moved(c,item.optString("url")));
        Selection result=select(found,retained,history,national,now);
        synchronized(WorldNews.class){
        android.content.SharedPreferences.Editor edit=prefs(c).edit().putLong("checked",now);
        String outcome;
        if(!Arrays.equals(selected,enabled(c))){
            outcome="Sources changed during refresh · update again";
        }else if(jobs.isEmpty()){
            outcome="No world sources selected";
            edit.putString("stories","[]").putLong("updated",now);
        }else if(successful.get()==0){
            outcome=previousEdition==0?"Feeds unavailable · no edition available":"Feeds unavailable · showing last available edition";
        }else{
            for(JSONObject item:result.items)remember(history,item);
            history.addAll(result.publishedAlternates);
            JSONArray entries=new JSONArray();
            for(JSONObject item:result.items)entries.put(item);
            edit.putString("stories",entries.toString()).putLong("updated",now)
                .putStringSet("published_keys",new HashSet<>(history));
            outcome=entries.length()==0?"No new stories for this edition":entries.length()+" stories in today's edition";
        }
        Map<String,Integer> distribution=new TreeMap<>(),regions=new TreeMap<>();
        for(JSONObject item:result.items){
            distribution.merge(item.optString("source"),1,Integer::sum);
            regions.merge(region(item),1,Integer::sum);
        }
        edit.putString("outcome",outcome).putString("status",outcome+"\n"
            +result.repeats+" previously published; "+result.crossDuplicates+" already in National; "
            +result.grouped+" duplicates grouped.\nCandidate selection: "+result.items.size()
            +"\nPublishers: "+distribution+"\nEstimated regions (publisher fallback): "+regions+"\n"
            +String.join("\n",diagnostics)).apply();
        }
    }

    static boolean recent(long time,long now){
        return time>0&&time<=now+3600000L&&now-time<=48L*3600000L;
    }
    private static boolean matches(String text,String pattern){
        return java.util.regex.Pattern.compile(pattern,java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find();
    }
    static boolean relevant(String title,String url,String summary){
        String path=url.toLowerCase(Locale.US);
        if(matches(path,"/(opinion|opinions|editorial|editorials|sport|sports|entertainment|celebrity|lifestyle|galleries|photo-gallery|puzzles)(/|[?#])"))return false;
        if(matches(title,"^(opinion|editorial|letters to the editor|podcast|quiz|in pictures|photos|watch|listen|video)\\s*[:|—]"))return false;
        if(matches(title,"\\b(horoscope|crossword|celebrity gossip|premier league scores|daily quiz)\\b"))return false;
        String text=title+" "+(summary==null?"":summary);
        boolean domestic=matches(text,"\\b(us supreme court|u\\.s\\. supreme court|us congress|u\\.s\\. congress|house republicans|house democrats|us government shutdown|u\\.s\\. government shutdown|us midterms|american voters|us immigration enforcement|us domestic policy)\\b");
        boolean international=matches(text,"\\b(international|global|foreign|diplomac\\w*|tariff\\w*|trade|nato|united nations|europe\\w*|asia\\w*|africa\\w*|china|chinese|russia\\w*|ukrain\\w*|mexic\\w*|canad\\w*|gaza|israel\\w*|iran\\w*|japan\\w*|india\\w*|pakistan\\w*|border|world)\\b");
        return !domestic||international;
    }

    private static String region(JSONObject item){
        String title=item.optString("title");
        if(matches(title,"\\b(ukrain\\w*|russia\\w*|europe\\w*|german\\w*|france|french|britain|british|uk|poland|italy|spain|eu|nato|balkans|sweden|norway|finland)\\b"))return "Europe";
        if(matches(title,"\\b(gaza|israel\\w*|palestin\\w*|iran\\w*|iraq\\w*|syria\\w*|leban\\w*|yemen\\w*|saudi\\w*|qatar|middle east|turkey|türkiye)\\b"))return "Middle East";
        if(matches(title,"\\b(africa\\w*|sudan\\w*|congo\\w*|kenya\\w*|nigeria\\w*|ethiopia\\w*|somalia\\w*|ghana\\w*|sahel|egypt\\w*|senegal\\w*|mali|morocco|uganda\\w*)\\b"))return "Africa";
        if(matches(title,"\\b(china|chinese|japan\\w*|korea\\w*|taiwan\\w*|thailand|vietnam\\w*|myanmar|indonesia\\w*|philippin\\w*|singapor\\w*|malaysia\\w*|asean)\\b"))return "East and Southeast Asia";
        if(matches(title,"\\b(india\\w*|pakistan\\w*|bangladesh\\w*|nepal\\w*|sri lanka|afghan\\w*)\\b"))return "South Asia";
        if(matches(title,"\\b(brazil\\w*|argentin\\w*|chile\\w*|peru\\w*|colombia\\w*|venezuela\\w*|mexic\\w*|latin america|cuba\\w*|haiti\\w*|uruguay\\w*|ecuador\\w*)\\b"))return "Latin America";
        if(matches(title,"\\b(pacific islands|new zealand|australia\\w*|fiji\\w*|samoa\\w*|tonga\\w*|vanuatu|papua new guinea|solomon islands)\\b"))return "Oceania";
        if(matches(title,"\\b(canada|canadian)\\b"))return "North America";
        int index=item.optInt("sourceIndex",-1);
        return index>=0&&index<SOURCE_REGIONS.length?SOURCE_REGIONS[index]:"Global";
    }

    private static String topic(JSONObject item){
        String t=item.optString("title");
        if(matches(t,"\\b(war|attack\\w*|missile\\w*|military|army|bomb\\w*|ceasefire|strike\\w*|invasion|conflict|troops)\\b"))return "Conflict";
        if(matches(t,"\\b(econom\\w*|trade|tariff\\w*|inflation|market\\w*|bank\\w*|budget|debt|investment\\w*|jobs)\\b"))return "Economy";
        if(matches(t,"\\b(climate|flood\\w*|storm\\w*|drought\\w*|earthquake\\w*|wildfire\\w*|environment\\w*)\\b"))return "Environment";
        if(matches(t,"\\b(science|scientist\\w*|research\\w*|space|health|disease|vaccine\\w*|technology|discovery)\\b"))return "Science and health";
        if(matches(t,"\\b(election\\w*|vote\\w*|government\\w*|president\\w*|minister\\w*|parliament\\w*|diplomat\\w*|summit\\w*|sanction\\w*|treaty)\\b"))return "Politics";
        return "Society";
    }

    private static double baseScore(JSONObject item,long now){
        double age=Math.max(0,(now-item.optLong("time"))/3600000.0);
        double score=12-Math.min(age,48)*0.20-(age>24?4:0);
        String t=item.optString("title");
        if(matches(t,"\\b(election|ceasefire|peace deal|earthquake|emergency|outbreak|treaty|invasion|summit|sanctions|resigns|court rules|trade agreement)\\b"))score+=3;
        return score;
    }
    private static Set<String> words(JSONObject item){
        Set<String> out=new HashSet<>(Arrays.asList(normalizedTitle(item).split(" ")));
        out.removeAll(Arrays.asList("","a","an","the","in","on","of","to","for","and","is","at","with","by","as","from","after","says","say","new","are","has","over","will","its","be"));
        return out;
    }
    static boolean duplicate(JSONObject a,JSONObject b){
        String u=urlKey(a),t=normalizedTitle(a);
        if((!u.isEmpty()&&u.equals(urlKey(b)))||(!t.isEmpty()&&t.equals(normalizedTitle(b))))return true;
        Set<String> x=words(a),y=words(b),overlap=new HashSet<>(x);
        overlap.retainAll(y);
        return overlap.size()>=4&&overlap.size()>=Math.min(x.size(),y.size())*0.70
            &&overlap.size()>=Math.max(x.size(),y.size())*0.50;
    }
    static final class Selection{
        final ArrayList<JSONObject> items=new ArrayList<>();
        final Set<String> publishedAlternates=new HashSet<>();
        int repeats,crossDuplicates,grouped;
    }
    private static final class Group{
        final JSONObject primary;
        final ArrayList<JSONObject> alternate=new ArrayList<>();
        final Set<String> publishers=new LinkedHashSet<>();
        Group(JSONObject item){primary=item;publishers.add(item.optString("source"));}
        void add(JSONObject item){alternate.add(item);publishers.add(item.optString("source"));}
    }
    static Selection select(List<JSONObject> candidates,List<JSONObject> retained,Set<String> history,JSONArray national,long now){
        Selection out=new Selection();
        out.items.addAll(retained);
        List<JSONObject> sorted=new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingDouble((JSONObject x)->baseScore(x,now)).reversed()
            .thenComparing(Comparator.comparingLong((JSONObject x)->x.optLong("time")).reversed())
            .thenComparing(x->x.optString("source")).thenComparing(x->x.optString("url")));
        ArrayList<Group> groups=new ArrayList<>();
        for(JSONObject item:sorted){
            if(!recent(item.optLong("time"),now)||wasPublished(history,item)){out.repeats++;continue;}
            boolean cross=false;
            for(int i=0;i<national.length();i++){
                JSONObject n=national.optJSONObject(i);
                if(n!=null&&duplicate(item,n)){cross=true;break;}
            }
            if(cross){out.crossDuplicates++;continue;}
            if(retained.stream().anyMatch(x->duplicate(x,item))){out.grouped++;continue;}
            Group existing=null;
            for(Group group:groups)if(duplicate(group.primary,item)){existing=group;break;}
            if(existing!=null){existing.add(item);out.grouped++;}
            else groups.add(new Group(item));
        }
        Map<String,Integer> publishers=new HashMap<>(),regions=new HashMap<>(),topics=new HashMap<>();
        for(JSONObject item:retained){
            publishers.merge(item.optString("source"),1,Integer::sum);
            regions.merge(region(item),1,Integer::sum);
            topics.merge(topic(item),1,Integer::sum);
        }
        int limit=retained.isEmpty()?TARGET:MAX;
        while(!groups.isEmpty()&&out.items.size()<limit){
            Group best=null;double high=-Double.MAX_VALUE;
            for(Group group:groups){
                JSONObject item=group.primary;
                double breadth = out.items.size() < 6 && !regions.containsKey(region(item))
                    && !"Global".equals(region(item)) ? 2.5 : 0;
                double score=breadth+baseScore(item,now)+Math.min(3,group.publishers.size()-1)*2.0
                    -publishers.getOrDefault(item.optString("source"),0)*2.0
                    -regions.getOrDefault(region(item),0)*1.25-topics.getOrDefault(topic(item),0)*0.8;
                if(score>high){high=score;best=group;}
            }
            groups.remove(best);
            JSONObject item=best.primary;
            Set<String> others=new LinkedHashSet<>(best.publishers);
            others.remove(item.optString("source"));
            try{item.put("also",String.join(", ",others));}catch(Exception ignored){}
            for(JSONObject alternate:best.alternate)remember(out.publishedAlternates,alternate);
            out.items.add(item);
            publishers.merge(item.optString("source"),1,Integer::sum);
            regions.merge(region(item),1,Integer::sum);
            topics.merge(topic(item),1,Integer::sum);
        }
        return out;
    }

    private static void recordFailure(Context c,Exception e){
        prefs(c).edit().putLong("checked",System.currentTimeMillis())
            .putString("outcome","Refresh failed · edition unchanged")
            .putString("status","Refresh failed: "+e.getMessage()).apply();
    }
    private static boolean sameDay(long a,long b){
        if(a<=0||b<=0)return false;
        java.time.ZoneId zone=java.time.ZoneId.systemDefault();
        return java.time.Instant.ofEpochMilli(a).atZone(zone).toLocalDate().equals(
            java.time.Instant.ofEpochMilli(b).atZone(zone).toLocalDate());
    }
    private static JSONArray readArray(String raw){
        try{return new JSONArray(raw);}catch(Exception e){return new JSONArray();}
    }
    private static String normalizedTitle(JSONObject item){
        return item.optString("title").toLowerCase(Locale.US).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    private static String urlKey(JSONObject item){
        return SavedNews.key(item.optString("url"));
    }
    private static boolean wasPublished(Set<String> keys,JSONObject item){
        String u=urlKey(item),t=normalizedTitle(item);
        return (!u.isEmpty()&&keys.contains("u:"+u))||(!t.isEmpty()&&keys.contains("t:"+t));
    }
    private static void remember(Set<String> keys,JSONObject item){
        String u=urlKey(item),t=normalizedTitle(item);
        if(!u.isEmpty())keys.add("u:"+u);
        if(!t.isEmpty())keys.add("t:"+t);
    }
}
