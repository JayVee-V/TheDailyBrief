package org.morningbrief.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Independently persisted RSS queue. Opening a link NEVER marks it read. */
final class WeekendReading {
    private static final String FEEDS = "weekend_feeds_v1";
    private static final String QUEUE = "weekend_queue_v1";
    private static final String DISMISSED = "weekend_dismissed_v1";
    private static final String[] SUGGESTED_NAMES = {
            "The Conversation",
            "Atlas Obscura",
            "Ars Technica — Features",
            "RetroRGB",
            "Quanta Magazine",
            "Literary Hub",
            "Longreads",
            "JSTOR Daily",
            "Hackaday",
            "Open Culture",
            "Kottke.org",
            "Aeon",
            "NASA",
            "Space.com",
            "The Verge",
            "404 Media",
            "Nature",
            "ScienceDaily",
            "Ars Technica — Gaming",
            "Budget Bytes",
            "Bon Appétit",
            "Smitten Kitchen",
            "Apartment Therapy",
            "Design Milk",
            "Colossal",
            "Outside",
            "BBC Sport",
            "The Guardian — Sport",
            "KFF Health News",
            "Psychology Today",
            "ScienceDaily — Health",
            "Variety",
            "Pitchfork",
            "Vogue",
            "Travel + Leisure",
            "Scary Mommy",
            "Motor1 — Reviews",
            "Investopedia",
            "Religion News Service",
            "Grist",
            "Eater",
            "Minimalist Baker"
    };
    private static final String[] SUGGESTED_URLS = {
            "https://theconversation.com/us/articles.atom",
            "https://www.atlasobscura.com/feeds/latest",
            "https://feeds.arstechnica.com/arstechnica/features",
            "https://retrorgb.com/category/retrorgb/feed",
            "https://www.quantamagazine.org/feed/",
            "https://lithub.com/feed/",
            "https://longreads.com/feed/",
            "https://daily.jstor.org/feed/",
            "https://hackaday.com/blog/feed/",
            "https://www.openculture.com/feed",
            "https://kottke.org/index.xml",
            "https://aeon.co/feed.rss",
            "https://www.nasa.gov/feed/",
            "https://www.space.com/feeds/all",
            "https://www.theverge.com/rss/index.xml",
            "https://www.404media.co/rss/",
            "https://www.nature.com/nature.rss",
            "https://www.sciencedaily.com/rss/all.xml",
            "https://feeds.arstechnica.com/arstechnica/gaming",
            "https://www.budgetbytes.com/feed/",
            "https://www.bonappetit.com/feed/rss",
            "https://smittenkitchen.com/feed/",
            "https://www.apartmenttherapy.com/main/atom.xml",
            "https://design-milk.com/feed/",
            "https://www.thisiscolossal.com/feed/",
            "https://www.outsideonline.com/rss/all/rss.xml",
            "https://feeds.bbci.co.uk/sport/rss.xml",
            "https://www.theguardian.com/uk/sport/rss",
            "https://kffhealthnews.org/feed/",
            "https://www.psychologytoday.com/us/front/feed",
            "https://www.sciencedaily.com/rss/health_medicine.xml",
            "https://variety.com/feed/",
            "https://pitchfork.com/feed/feed-news/rss",
            "https://www.vogue.com/feed/rss",
            "https://feeds.distribution.dotdashmeredith.com/v3/rss/5d9fe66b-8748-4de3-9923-9d22d2ad553f",
            "https://www.scarymommy.com/rss",
            "https://www.motor1.com/rss/reviews/all/",
            "https://feeds-api.dotdashmeredith.com/v1/rss/google/f8466ec3-5044-46bc-94b7-2df65f770eff",
            "https://religionnews.com/feed/",
            "https://grist.org/feed/",
            "https://www.eater.com/rss/index.xml",
            "https://minimalistbaker.com/feed/"
    };
    private static final String[] SUGGESTED_DESCRIPTIONS = {
            "Ideas and analysis written by academics and researchers.",
            "Unusual history, forgotten places, and curious discoveries.",
            "In-depth reporting and features about technology and science.",
            "Retro gaming hardware, preservation, mods, and projects.",
            "Deep reporting on mathematics, physics, and biology.",
            "Book culture, authors, essays, and literary criticism.",
            "Selected long-form essays, reportage, and personal writing.",
            "Accessible stories about history, culture, and scholarship.",
            "Homebrew electronics, inventive builds, and maker projects.",
            "Free educational resources, culture, films, and lectures.",
            "Interesting links and observations about the wider web.",
            "Philosophy, psychology, culture, and thoughtful essays.",
            "Space exploration, scientific missions, and discoveries.",
            "Spaceflight news, astronomy, and observational science.",
            "Consumer technology, internet culture, and digital life.",
            "Independent investigations of technology and the internet.",
            "Scientific research and discoveries across disciplines.",
            "Updates and summaries from a wide range of scientific fields.",
            "Games, gaming culture, and the technology behind them.",
            "Affordable recipes, practical cooking tips, and meal planning.",
            "Recipes, food culture, and creative cooking ideas.",
            "Approachable home cooking, baking, and tested recipes.",
            "Home tours, decorating, organizing, and small-space living.",
            "Architecture, interior design, objects, and creative spaces.",
            "Visual art, photography, craft, and remarkable creative work.",
            "Outdoor adventures, hiking, fitness, and nature.",
            "Sports reporting, competitions, and athlete stories.",
            "Sports features, commentary, and reporting.",
            "Investigative reporting on health care and policy.",
            "Psychology, relationships, behavior, and well-being.",
            "Accessible updates about health and medical research.",
            "Film, TV, entertainment, and the people behind productions.",
            "Music journalism, new releases, and artist coverage.",
            "Fashion, style, beauty, and cultural trends.",
            "Destinations, travel stories, and trip inspiration.",
            "Candid parenting, family life, and lifestyle writing.",
            "Car reviews, road tests, and automotive features.",
            "Money, investing, business, and financial explainers.",
            "Religion, spirituality, faith communities, and society.",
            "Climate, environmental solutions, and sustainability reporting.",
            "Restaurants, dining culture, chefs, and food trends.",
            "Simple recipes, often plant-based and allergy-conscious."
    };
    private static final int MAX_NEW_PER_FEED = 5;
    private static final long MAX_INITIAL_AGE_MS = 21L * 24 * 60 * 60 * 1000;
    private final MainActivity activity;
    private final LinearLayout screen;
    private final int ink;
    private final int muted;
    private final int background;
    private final ReaderStyle style;
    private boolean busy = false;

    WeekendReading(MainActivity activity, boolean dark) {
        this.activity = activity;
        style = new ReaderStyle(activity,dark,ReaderStyle.FEATURES);
        ink = dark ? Color.rgb(240,239,232) : Color.rgb(17,17,17);
        muted = dark ? Color.rgb(184,184,176) : Color.rgb(88,88,82);
        background = dark ? Color.rgb(16,17,15) : Color.rgb(250,250,246);
        screen = new LinearLayout(activity);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(background);
        render();
    }

    View view() { return screen; }

    private static final class Feed {
        String name, url;
        boolean enabled;
        Feed(String n, String u, boolean e) { name=n; url=u; enabled=e; }
    }
    static final class Card {
        String source, title, summary, url, image="";
        long date;
        Card(String s, String t, String d, String u, long p) {
            source=s; title=t; summary=d; url=u; date=p;
        }
    }
    private String stored(String key, String fallback) {
        return SettingsStore.prefs(activity).getString(key, fallback);
    }
    private void put(String key, String value) {
        SettingsStore.prefs(activity).edit().putString(key, value).apply();
    }
    private List<Feed> feeds() {
        List<Feed> list = new ArrayList<>();
        String raw = stored(FEEDS, "");
        if (!raw.isEmpty()) {
            try {
                JSONArray a = new JSONArray(raw);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    String u = o.optString("url", "");
                    if (!u.isEmpty()) list.add(new Feed(o.optString("name", "Feed"), u,
                            o.optBoolean("enabled", false)));
                }
            } catch (Exception ignored) {}
        }
        // Append new suggestions to existing installs without changing any existing toggle.
        for (int i = 0; i < SUGGESTED_URLS.length; i++) {
            boolean exists = false;
            for (Feed f : list) if (f.url.equals(SUGGESTED_URLS[i])) { exists = true; break; }
            if (!exists) list.add(new Feed(SUGGESTED_NAMES[i], SUGGESTED_URLS[i],
                    raw.isEmpty() && i < 2));
        }
        return list;
    }
    private void saveFeeds(List<Feed> list) {
        JSONArray a=new JSONArray();
        try {
            for(Feed f:list) {
                JSONObject o=new JSONObject();
                o.put("name",f.name);o.put("url",f.url);o.put("enabled",f.enabled);a.put(o);
            }
        }catch(Exception ignored){}
        put(FEEDS,a.toString());
    }
    private List<Card> cards() {
        List<Card> result=new ArrayList<>();
        try {
            JSONArray a=new JSONArray(stored(QUEUE,"[]"));
            for(int i=0;i<a.length();i++) {
                JSONObject o=a.optJSONObject(i);if(o==null)continue;
                Card card=new Card(o.optString("source"),o.optString("title"),
                        o.optString("summary"),o.optString("url"),o.optLong("date"));
                card.image=o.optString("image");result.add(card);
            }
        }catch(Exception ignored){}
        return result;
    }
    private void saveCards(List<Card> list) {
        JSONArray a=new JSONArray();
        try {
            for(Card c:list) {
                JSONObject o=new JSONObject();
                o.put("source",c.source);o.put("title",c.title);
                o.put("image",c.image);o.put("summary",c.summary);o.put("url",c.url);o.put("date",c.date);a.put(o);
            }
        }catch(Exception ignored){}
        put(QUEUE,a.toString());
    }
    private Set<String> dismissed() {
        Set<String> ids=new HashSet<>();
        try {
            JSONArray a=new JSONArray(stored(DISMISSED,"[]"));
            for(int i=0;i<a.length();i++)ids.add(a.optString(i));
        }catch(Exception ignored){}
        return ids;
    }
    private void saveDismissed(Set<String> ids) {
        JSONArray a=new JSONArray();
        for(String id:ids)a.put(id);
        put(DISMISSED,a.toString());
    }
    static String id(String url) {
        // Ignore common tracking parameters while retaining identity across refreshes.
        try {
            Uri u=Uri.parse(url);
            String host=u.getHost()==null?"":u.getHost().toLowerCase();
            String path=u.getPath()==null?"":u.getPath();
            return host+path.replaceAll("/+$","");
        }catch(Exception e){return url;}
    }
    private int dp(int v) { return Math.round(v*activity.getResources().getDisplayMetrics().density); }
    private TextView text(String value,int sp,boolean bold,int color) {
        TextView t=new TextView(activity);
        t.setText(value); t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(android.graphics.Typeface.SERIF,android.graphics.Typeface.BOLD);
        return t;
    }
    private void openArticle(Card card) {
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(card.url))); }
        catch (Exception e) { Toast.makeText(activity, "Unable to open article", Toast.LENGTH_SHORT).show(); }
    }

    private ScrollView readingScroll;
    void render() {
        int oldY=readingScroll==null?0:readingScroll.getScrollY();
        screen.removeAllViews();

        ScrollView sc = new ScrollView(activity);readingScroll=sc;
        sc.setFillViewport(true);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(16), dp(16), dp(28));
        TextView header = text("Your reading shelf", 16, true, ink);
        column.addView(header);
        List<Card> list = cards();
        List<JSONObject> saved = SavedNews.items(activity);
        java.util.Set<String> savedKeys=new java.util.HashSet<>();
        for(JSONObject item:saved)savedKeys.add(SavedNews.key(item.optString("url")));
        list.removeIf(c->savedKeys.contains(SavedNews.key(c.url)));
        TextView help = text((list.size()+saved.size()) + ((list.size()+saved.size())==1?" article waiting":" articles waiting"), 13, false, muted);
        help.setPadding(0, dp(6), 0, dp(20));
        column.addView(help);

        if (list.isEmpty() && saved.isEmpty()) {
            boolean enabled=feeds().stream().anyMatch(f->f.enabled);
            String action=busy?"Collecting…":enabled?"Get new stories":"Choose sources";
            column.addView(style.card("Features",enabled?"You’re all caught up.":"Choose your reading sources",
                    enabled?"":"Select a publication to start collecting stories.",false,action,()->{
                        if(busy)return;
                        if(enabled)collect();else showSettings();
                    },null,null));
        }
        for(JSONObject item:saved){
            String url=item.optString("url");
            column.addView(style.card("Saved from "+item.optString("section")+" · "+item.optString("source"),
                item.optString("title"),item.optString("summary"),false,"Read",()->{
                    openArticle(new Card(item.optString("source"),item.optString("title"),item.optString("summary"),url,item.optLong("date")));
                },"Clear card",()->{
                    SavedNews.close(activity,url);
                    List<Card> remaining=cards();remaining.removeIf(c->SavedNews.key(c.url).equals(SavedNews.key(url)));saveCards(remaining);
                    Set<String> ids=dismissed();ids.add(id(url));saveDismissed(ids);render();
                }));
        }
        for(Card c:list){
            column.addView(style.illustrated(c.image,c.source,c.title,c.summary,false,"Read",()->openArticle(c),"Clear card",()->dismiss(c)));
        }
        sc.addView(column);
        screen.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        if(oldY>0)sc.post(()->sc.scrollTo(0,oldY));
    }
    private void dismiss(Card card) {
        List<Card> list=cards();
        list.removeIf(c->id(c.url).equals(id(card.url)));
        saveCards(list);
        Set<String> ids=dismissed();ids.add(id(card.url));saveDismissed(ids);
        render();
        Toast.makeText(activity,"Removed from Features",Toast.LENGTH_SHORT).show();
    }
    private String descriptionFor(Feed feed) {
        for (int i = 0; i < SUGGESTED_URLS.length; i++) {
            if (SUGGESTED_URLS[i].equals(feed.url)) return SUGGESTED_DESCRIPTIONS[i];
        }
        return "Custom RSS/Atom feed · " + Uri.parse(feed.url).getHost();
    }

    void showSettings(){
        SettingsPage page=new SettingsPage(activity,style);
        List<Feed> list=feeds();
        page.group("Choose feature sources",()->{
            page.section("Feature sources","Choose the publications that contribute to your reading shelf.");
            for(Feed feed:new ArrayList<>(list)){
                page.choice(feed.name,descriptionFor(feed),feed.enabled,on->{feed.enabled=on;saveFeeds(list);});
                if(!isSuggested(feed.url))page.action("Remove "+feed.name,()->{list.remove(feed);saveFeeds(list);showSettings();});
            }
            page.action("Add RSS feed",this::addFeed);
        });
        page.section("Reading shelf","Collect new articles without removing saved ones.");
        page.action(busy?"Collecting…":"Collect new articles",()->{collect();activity.closeSettings();});
        activity.openSettings(page,this::render);
    }
    private static boolean isSuggested(String u) {
        for(String s:SUGGESTED_URLS)if(s.equals(u))return true;
        return false;
    }
    private void addFeed() {
        LinearLayout box=new LinearLayout(activity);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),0,dp(20),0);
        EditText name=new EditText(activity);name.setHint("Publication name");box.addView(name);
        EditText url=new EditText(activity);url.setHint("https://example.com/feed.xml");
        url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);box.addView(url);
        new AlertDialog.Builder(activity).setTitle("Add RSS / Atom feed").setView(box)
                .setNegativeButton("Cancel",null).setPositiveButton("Validate and add",(d,w)->{
                    String n=name.getText().toString().trim(),u=url.getText().toString().trim();
                    Uri parsed=Uri.parse(u);
                    if(n.isEmpty()||!"https".equalsIgnoreCase(parsed.getScheme())||parsed.getHost()==null){
                        Toast.makeText(activity,"Enter a name and HTTPS feed URL",Toast.LENGTH_LONG).show();return;
                    }
                    new Thread(()->{
                        try {
                            SourceConfig src=new SourceConfig(n,u,u,"direct");
                            FeedReader.read(src); // A valid empty feed is allowed.
                            activity.runOnUiThread(()->{
                                List<Feed> fs=feeds();
                                for(Feed f:fs)if(f.url.equals(u)){
                                    Toast.makeText(activity,"Feed already added",Toast.LENGTH_SHORT).show();return;
                                }
                                fs.add(new Feed(n,u,true));saveFeeds(fs);render();
                                if(activity.isSettingsOpen())showSettings();
                                Toast.makeText(activity,"Feed added",Toast.LENGTH_SHORT).show();
                            });
                        }catch(Exception e){
                            activity.runOnUiThread(()->Toast.makeText(activity,
                                    "Could not read RSS/Atom feed: "+e.getMessage(),Toast.LENGTH_LONG).show());
                        }
                    },"validate-weekend-feed").start();
                }).show();
    }
    private int mergeCollected(List<Card> collected) {
        List<Card> shelf = cards();
        int added = mergeCards(shelf, dismissed(), collected, card -> SavedNews.moved(activity, card.url));
        if (added > 0) saveCards(shelf);
        return added;
    }

    static int mergeCards(List<Card> shelf, Set<String> dismissed, List<Card> collected,
                          java.util.function.Predicate<Card> alreadySaved) {
        Set<String> seen = new HashSet<>(dismissed);
        for (Card card : shelf) seen.add(id(card.url));
        int before = shelf.size();
        for (Card card : collected) {
            if (!alreadySaved.test(card) && seen.add(id(card.url))) shelf.add(card);
        }
        if (shelf.size() != before) shelf.sort((a, b) -> Long.compare(b.date, a.date));
        return shelf.size() - before;
    }

    void collect() {
        if(busy)return;
        busy=true;render();
        Set<String> seen=dismissed();
        for (Card card : cards()) seen.add(id(card.url));
        new Thread(()->{
            int failures=0;
            List<Card> collected=new ArrayList<>();
            long now = System.currentTimeMillis();
            for(Feed f:feeds()) {
                if(!f.enabled)continue;
                try {
                    SourceConfig source=new SourceConfig(f.name,f.url,f.url,"direct");
                    List<Story> incoming = FeedReader.read(source);
                    incoming.sort((a,b)->Long.compare(b.publishedEpoch,a.publishedEpoch));
                    int fromFeed = 0;
                    for(Story st:incoming) {
                        if(fromFeed >= MAX_NEW_PER_FEED)break;
                        if(st.url==null||!st.url.startsWith("http"))continue;
                        if(st.publishedEpoch > 0 && now-st.publishedEpoch > MAX_INITIAL_AGE_MS)continue;
                        if (seen.add(id(st.url))) {
                            Card card=new Card(st.source,st.title,st.summary,st.url,st.publishedEpoch);
                            card.image=st.imageUrl;collected.add(card);
                            fromFeed++;
                        }
                    }
                }catch(Exception ignored){failures++;}
            }
            int errors=failures;
            activity.runOnUiThread(()->{
                int count=mergeCollected(collected);
                busy=false;render();
                Toast.makeText(activity,"Collected "+count+" articles"+(errors>0?" · "+errors+" feed(s) failed":""),
                        Toast.LENGTH_LONG).show();
            });
        },"collect-weekend").start();
    }
}
