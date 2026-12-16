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

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
