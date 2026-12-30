package org.morningbrief.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;

import java.io.FileOutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Runs with am instrument on a fresh test installation. */
public final class ReleaseRegressionTests extends Instrumentation {
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            checkFeedLinks();
            checkWorldEdition();
            checkMedia();
            check(FunniesPuzzles.readableComic(1000,400,false),"Full comic lost");
            check(!FunniesPuzzles.readableComic(640,300,false)
                    && !FunniesPuzzles.readableComic(1000,400,true),"Preview opened in viewer");
            checkShelfMerge();
            checkLocalPersistence(getTargetContext());
            checkLocalCards(getTargetContext());
            checkNews();
            checkLeisure();
            checkLayout();
            result.putString("stream", "NewPaper regression checks passed");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private static void checkFeedLinks() throws Exception {
        SourceConfig source = new SourceConfig("Test", "https://example.org/feed", "", "direct");
        URL response = new URL("https://example.org/feeds/latest.atom");
        String atom = "<feed xmlns='http://www.w3.org/2005/Atom' xml:base='../news/'>"
            + "<entry><title>Atom story</title><link href='story' rel='alternate'/>"
            + "<link href='entry.atom' rel='self'/><link href='audio.mp3' rel='enclosure'/>"
            + "</entry><entry><title>Default alternate</title><link href='second'/></entry></feed>";
        List<Story> atomStories = FeedReader.parse(source, atom.getBytes(StandardCharsets.UTF_8), response);
        check(atomStories.size() == 2, "Atom entries missing");
        check(atomStories.get(0).url.equals("https://example.org/news/story"), "Atom alternate link lost");
        check(atomStories.get(1).url.equals("https://example.org/news/second"), "Default Atom link lost");

        String rss = "<rss version='2.0'><channel><item><title>RSS story</title>"
            + "<link>../rss-story?a=1&amp;b=2</link></item></channel></rss>";
        List<Story> rssStories = FeedReader.parse(source, rss.getBytes(StandardCharsets.UTF_8), response);
        check(rssStories.size() == 1, "RSS story missing");
        check(rssStories.get(0).url.equals("https://example.org/rss-story?a=1&b=2"), "RSS link lost");
    }

    private static org.json.JSONObject worldItem(String title,String path,String source,int index,long time)throws Exception{
        return new org.json.JSONObject().put("title",title).put("url","https://example.org/"+path)
            .put("source",source).put("sourceIndex",index).put("time",time);
    }
    private static void checkWorldEdition()throws Exception{
        long now=System.currentTimeMillis();
        var a=worldItem("Ukraine leaders agree new ceasefire deal","a","BBC News",0,now-1000);
        var b=worldItem("Ukraine leaders agree ceasefire deal today","b","France 24",1,now-2000);
        var c=worldItem("Kenya announces new drought relief program","c","Africanews",4,now-3000);
        var old=worldItem("Old story","old","Dawn",6,now-49L*3600000);
        var us=worldItem("US Congress holds budget vote","us","BBC News",0,now-1000);
        check(!WorldNews.relevant(us.optString("title"),us.optString("url"),""),"Domestic news passed World filter");
        check(WorldNews.relevant("US Congress votes on Ukraine aid",us.optString("url"),""),"International US story was rejected");
        var selected=WorldNews.select(List.of(a,b,c,old),List.of(),Set.of(),new org.json.JSONArray(),now);
        check(selected.items.size()==2&&selected.grouped==1,"World duplicate or age filtering failed");
        check(!selected.items.get(0).optString("also").isEmpty(),"World corroboration missing");
        var repeated=WorldNews.select(List.of(a,c),List.of(),Set.of("u:"+SavedNews.key(a.optString("url"))),new org.json.JSONArray().put(c),now);
        check(repeated.items.isEmpty()&&repeated.repeats==1&&repeated.crossDuplicates==1,"World history/National overlap failed");
        List<org.json.JSONObject> many=new ArrayList<>();
        for(int i=0;i<30;i++)many.add(worldItem("Story "+i,"story"+i,"RNZ",8,now-i));
        check(WorldNews.select(many,List.of(),Set.of(),new org.json.JSONArray(),now).items.size()==15,"World initial target failed");
    }

    private static void checkMedia() throws Exception {
        String xml="<feed xmlns='http://www.w3.org/2005/Atom' xmlns:m='http://search.yahoo.com/mrss/'>"
                +"<entry><title>Real headline</title><link href='/article'/>"
                +"<m:content url='/full.jpg'><m:title>Photo caption</m:title></m:content>"
                +"<m:thumbnail url='/small.jpg'/><m:title>Credit</m:title>"
                +"<updated>2026-12-15T10:00:00Z</updated><published>2026-12-13T10:00:00Z</published></entry></feed>";
        Story story=FeedReader.parse(new SourceConfig(),xml.getBytes(StandardCharsets.UTF_8),
                new URL("https://example.org/feed")).get(0);
        check(story.title.equals("Real headline"),"Photo text in headline");
        check(story.imageUrl.equals("https://example.org/full.jpg"),"Lost full image");
        check(story.publishedEpoch==java.time.Instant.parse("2026-12-13T10:00:00Z").toEpochMilli(),"Publication time lost");
        check(!WorldNews.relevant("Watch: football","https://example.org/x",""),"Video passed");
    }

    private static void checkShelfMerge() {
        WeekendReading.Card closed = card("closed");
        WeekendReading.Card kept = card("kept");
        WeekendReading.Card fresh = card("fresh");
        List<WeekendReading.Card> shelf = new ArrayList<>(List.of(kept));
        int added = WeekendReading.mergeCards(shelf, Set.of(WeekendReading.id(closed.url)),
            List.of(closed, kept, fresh), card -> false);
        check(added == 1 && shelf.contains(fresh) && !shelf.contains(closed), "Shelf merge resurrected a closed card");
    }

    private static WeekendReading.Card card(String name) {
        return new WeekendReading.Card("Test", name, "", "https://example.org/" + name, 1L);
    }

    private static void checkLocalPersistence(Context context) throws Exception {
        LocationInfo location = new LocationInfo();
        location.zip = "48201";
        SourceConfig original = new SourceConfig("Test", "https://example.org/feed", "", "direct");
        SettingsStore.saveLocalSettings(context, location, List.of(original), false, false, false, false);
        SettingsStore.LocalSettings settings = SettingsStore.localSettings(context);
        long now = System.currentTimeMillis();
        Story story = new Story();
        story.title = "Published";
        story.url = "https://example.org/story";
        SettingsStore.LocalEdition edition = new SettingsStore.LocalEdition(location, List.of(story),
            new WeatherData(), false, now, settings.key, "");
        edition.weather.aqi=42;
        edition.weather.wind=12;
        SettingsStore.saveLocalEdition(context, edition);
        android.util.AtomicFile file = SettingsStore.localEditionFile(context);
        FileOutputStream write = file.startWrite();
        write.write('{');
        file.failWrite(write);
        SettingsStore.LocalEdition recovered = SettingsStore.readLocalEdition(context);
        check(recovered.weather.aqi==42 && recovered.weather.wind==12,"Air data lost");
        check(recovered.timestamp == now && recovered.stories.size() == 1, "Interrupted write lost the edition");
        check(EditionEngine.canCarryForward(recovered, settings.key, now), "Same-day stories should carry forward");

        SourceConfig replacement = new SourceConfig("Replacement", "https://example.org/replacement", "", "direct");
        SettingsStore.saveLocalSettings(context, location, List.of(replacement), true, false, false, false);
        SettingsStore.saveFeedState(context, settings, List.of(original));
        SettingsStore.LocalSettings changed = SettingsStore.localSettings(context);
        check(changed.sources.get(0).feedUrl.equals(replacement.feedUrl) && changed.sports,
            "Old refresh overwrote new settings");
        check(!EditionEngine.canCarryForward(recovered, changed.key, now), "Old settings leaked into the edition");
        try {
            SettingsStore.saveLocalEdition(context, edition);
            throw new AssertionError("Old refresh committed after settings changed");
        } catch (IllegalStateException expected) {
            check(SettingsStore.readLocalEdition(context).timestamp == now, "Last good edition was lost");
        }
    }

    private static void checkLocalCards(Context context)throws Exception{
        LocationInfo loc=new LocationInfo();
        loc.zip="49503";loc.county="Kent County";loc.state="Michigan";
        java.time.LocalDate day=java.time.LocalDate.of(2026,12,30);
        org.json.JSONObject example=new org.json.JSONObject().put("week_end","2026-12-26T00:00:00.000")
            .put("county","Kent").put("geography","Michigan").put("trend_source","HSA")
            .put("ed_flu_level","High").put("ed_trends_influenza","Increasing").put("percent_visits_influenza","3.4");
        org.json.JSONArray data=new org.json.JSONArray().put(example);
        String local=LocalCards.html(loc,data,day,false);
        check(local.contains("View local trends")&&local.contains("Kent County")&&local.contains("3.4%")
            &&local.contains("Increasing")&&local.contains("—")&&!local.contains("Low"),"Incorrect local report");
        check(LocalCards.query(loc,false).contains("county=Kent")&&!LocalCards.query(loc,false).contains(loc.zip),"Unexpected CDC location");
        check(!LocalCards.usable(data,loc,false,day.plusDays(40)),"Stale report accepted");
        check(!LocalCards.usable(data,loc,false,day.minusDays(7)),"Future report accepted");
        String area=LocalCards.area(loc);
        loc.zip="48201";loc.county="Wayne County";
        check(!LocalCards.area(loc).equals(area)&&!LocalCards.usable(data,loc,false,day),"ZIP change kept previous county");
        example.put("county","All").put("trend_source","State");
        String statewide=LocalCards.html(loc,data,day,true);
        check(statewide.contains("Statewide")&&statewide.contains("View statewide trends")&&statewide.contains("Cached"),
            "Statewide fallback failed");
        example.put("week_end","bad date");
        check(!LocalCards.usable(data,loc,true,day),"Accepted invalid date");
        check(LocalCards.html(loc,new org.json.JSONArray(),day,false).contains("No recent report"),"Missing data misrepresented");
        SettingsStore.saveLocalSettings(context,loc,List.of(new SourceConfig("Local","https://example.org/feed","","direct")),
            false,false,false,false);
        SettingsStore.LocalEdition edition=SettingsStore.readLocalEdition(context);
        for(int mask=0;mask<8;mask++){
            SettingsStore.prefs(context).edit().putBoolean("local_weather",(mask&1)!=0).putBoolean("local_pollen",(mask&2)!=0)
                .putBoolean("local_illness",(mask&4)!=0).commit();
            String page=EditionBuilder.local(context,edition,List.of());
            check(page.contains("class='weather-title'>WEATHER")==((mask&1)!=0),"Weather switch "+mask);
            check(page.contains("pollen.com/forecast/current/pollen/48201")==((mask&2)!=0),"Pollen switch "+mask);
            check(page.contains("Respiratory illness")==((mask&4)!=0),"Illness switch "+mask);
        }
    }
    private static void checkNews(){
        long stamp=java.time.ZonedDateTime.of(2026,12,30,8,15,0,0,java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        Story lead=new Story();lead.title="A photo and a <headline>";lead.source="Publisher";lead.publishedEpoch=stamp;
        lead.url="https://example.org/lead";lead.imageUrl="https://example.org/image.jpg";
        Story plain=new Story();plain.title="This long title has no photo and no date and should wrap the same way across sections";
        plain.source="No time";plain.url="https://example.org/second";plain.also="A & B";
        String first=null;
        for(int section=0;section<3;section++){
            String html=EditionBuilder.render(null,List.of(lead,plain),stamp,"dark",section,"","");
            check(html.contains(ReaderStyle.cssLine(section,true)),"Missing section accent");
            String body=html.substring(html.indexOf("<main>"));
            check(first==null||first.equals(body),"Different story layouts");first=body;
            check(body.contains("Publisher · Dec 30, 8:15 AM")&&body.contains(">No time</div>"),"Missing or invented time");
            check(body.contains("Also reporting · A &amp; B")&&body.contains("&lt;headline&gt;")&&body.contains("class='lead-img'")
                &&body.contains(">Read</a>")&&body.contains(">Save</a>"),"Missing story components");
        }
    }
    private static void checkLeisure()throws Exception{
        check(FunniesPuzzles.gameCount()==32,"Games missing");
        check(ComicEdition.SOURCES.length==32,"Subscriptions missing");
        String root="https://mezzacotta.net/garfield/?comic=";
        check(!ComicEdition.comicKey(root+"1").equals(ComicEdition.comicKey(root+"2")),"Strip numbers collapsed");
        String rss="<rss><channel><item><title></title><link>https://garfieldminusgarfield.net/post/123</link></item></channel></rss>";
        SourceConfig source=new SourceConfig("Garfield Minus Garfield","https://garfieldminusgarfield.net/rss","","comic");
        List<Story> items=FeedReader.parse(source,rss.getBytes(StandardCharsets.UTF_8),new URL(source.feedUrl));
        check(items.size()==1&&source.name.equals(items.get(0).title),"Titleless strip missing");
        Story post=new Story();post.url="https://imgur.com/gallery/ABCD";post.title="Random Stolen Meme Dump Sunday part 2";
        Story start=new Story();start.url="https://imgur.com/gallery/WXYZ";start.title="Random Stolen Meme Dump Sunday part 1";
        check(MemeEdition.pick(MemeEdition.SERIES[3],List.of(post,start))==start,"Multipart collection");
        check(MemeEdition.pick(MemeEdition.SERIES[1],List.of(start))==null,"Unrelated collection");
        check(DailyReadings.url(0).endsWith("sign=1")&&DailyReadings.url(11).endsWith("sign=12"),"Sign selection");
        String preview="<div class='main-horoscope'><p>Dec 30, 2026 - A sample daily reading of sufficient length to check the date filter.</p></div>";
        java.time.LocalDate date=java.time.LocalDate.of(2026,12,30);
        check(DailyReadings.extract(preview,date,true).startsWith("A sample")&&DailyReadings.extract(preview,date.plusDays(1),true).isEmpty(),"Undated preview");
    }
    private void checkLayout(){
        final java.util.concurrent.atomic.AtomicReference<Throwable> failure=new java.util.concurrent.atomic.AtomicReference<>();
        runOnMainSync(()->{
            try{
                ReaderStyle style=new ReaderStyle(getTargetContext(),true,ReaderStyle.FEATURES);
                for(float size:new float[]{14,24}){
                    android.widget.TextView clear=style.action("Clear card",()->{});
                    clear.setTextSize(size);
                    int width=(int)Math.ceil(clear.getPaint().measureText("Clear card"))+style.dp(24);
                    clear.layout(0,0,width,style.dp(48));
                    check(clear.getText().toString().equals("Clear card"),"Roomy clear button");
                    clear.layout(0,0,width-6,style.dp(48));
                    check(clear.getText().toString().equals("Clear"),"Narrow clear button");
                }
            }catch(Throwable e){failure.set(e);}
        });
        if(failure.get()!=null)throw new AssertionError(failure.get());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
