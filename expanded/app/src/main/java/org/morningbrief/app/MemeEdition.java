package org.morningbrief.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** One fresh collection per series. A publisher link is always available in diagnostics. */
final class MemeEdition {
    static final class Series {
        final String id,name,author,home,match;
        final boolean imgur;
        Series(String id,String name,String author,String home,String match){
            this.id=id;this.name=name;this.author=author;this.home=home;this.match=match;
            imgur=home.startsWith("https://imgur.com/");
        }
        String key(){return id.equals("deafkitten")?"funnies_show_memes":"meme_enabled_"+id;}
        boolean enabled(Context c){return SettingsStore.prefs(c).getBoolean(key(),id.equals("deafkitten"));}
        boolean shortcut(){return imgur&&BuildConfig.IMGUR_CLIENT_ID.isEmpty();}
        String publisher(){return imgur?"Imgur · "+author:author;}
    }
    static Series creator(String user,String name,String match){
        return new Series(user,name,user,"https://imgur.com/user/"+user+"/posts",match);
    }
    static final Series[] SERIES={
        creator("deafkitten","deafkitten",""),
        creator("CodyBurkett","Return of the Meme","return of the meme"),
        creator("MemeMuseumCurator","Carefully Curated Crap","carefully curated crap"),
        creator("DrGreenskies","Random Stolen Meme Dump Sunday","random stolen meme dump sunday"),
        creator("JebidiahBeetus","Meme dump","meme dump"),
        new Series("morning","The Morning Commute","Thunder Dungeon","https://thunderdungeon.com/category/daily/","morning commute"),
        new Series("nightcap","The Nightcap","Thunder Dungeon","https://thunderdungeon.com/category/daily/","nightcap"),
        new Series("nerd","Nerd & Gaming","Thunder Dungeon","https://thunderdungeon.com/category/nerd-memes/",""),
        new Series("pics","Pic Dumps","Pleated Jeans","https://pleated-jeans.com/category/pic-dumps/",""),
        new Series("cats","Caturday","Cheezburger","https://icanhas.cheezburger.com/","caturday")
    };
    static boolean needsRefresh(Context c){
        for(Series s:SERIES)if(s.enabled(c)&&!s.shortcut()&&!LocalDate.now().toString().equals(
                SettingsStore.prefs(c).getString("daily_attempt_meme_"+s.id,"")))return true;
        return false;
    }
    static String current(Context c,Series s){
        if(s.shortcut())return s.home;
        SharedPreferences p=SettingsStore.prefs(c);
        return LocalDate.now().toString().equals(p.getString("meme_day_"+s.id,""))?p.getString("meme_url_"+s.id,""):"";
    }
    private static final Pattern ANCHOR=Pattern.compile("(?is)<a\\s[^>]*?href\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>(.*?)</a>");
    private static List<Story> website(Series s)throws Exception{
        if(!s.id.equals("cats")){
            try{
                List<Story> feed=FeedReader.read(new SourceConfig(s.name,s.home+"feed/",s.home,"direct"));
                if(pick(s,feed)!=null)return feed;
            }catch(Exception ignored){/* Some categories only have an HTML index. */}
        }
        List<Story> out=new ArrayList<>();
        Matcher m=ANCHOR.matcher(Net.getString(s.home,1800000));
        while(m.find()&&out.size()<150){
            Story item=new Story();
            try{item.url=new URL(new URL(s.home),m.group(1)).toString();}catch(Exception malformed){continue;}
            item.title=FeedReader.plain(m.group(2));
            if(!item.title.isEmpty())out.add(item);
        }
        return out;
    }
    private static List<Story> albums(Series s)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL("https://api.imgur.com/3/account/"+s.author+"/submissions/0/newest").openConnection();
        connection.setConnectTimeout(12000);connection.setReadTimeout(16000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization","Client-ID "+BuildConfig.IMGUR_CLIENT_ID);
        ArrayList<Story> posts=new ArrayList<>();
        try(java.io.InputStream in=connection.getInputStream();java.io.ByteArrayOutputStream buf=new java.io.ByteArrayOutputStream()){
            byte[] block=new byte[8192];int count;
            while((count=in.read(block))!=-1){
                if(buf.size()+count>5000000)throw new java.io.IOException("Oversized response");
                buf.write(block,0,count);
            }
            JSONArray data=new JSONObject(buf.toString("UTF-8")).getJSONArray("data");
            for(int i=0;i<data.length();i++){
                JSONObject row=data.getJSONObject(i);
                if(!row.optBoolean("is_album")||!row.optString("id").matches("[A-Za-z0-9]+"))continue;
                Story item=new Story();item.title=row.optString("title");item.url="https://imgur.com/gallery/"+row.getString("id");
                item.publishedEpoch=1000L*row.optLong("datetime");posts.add(item);
            }
        }finally{connection.disconnect();}
        return posts;
    }
    static Story pick(Series s,List<Story> items){
        Story newest=null;
        for(Story item:items){
            Uri uri=Uri.parse(item.url);
            String path=uri.getPath(),host=uri.getHost();
            if(!"https".equals(uri.getScheme())||host==null||path==null)continue;
            if(s.id.equals("cats")){
                if(!host.equals("cheezburger.com")||!path.matches("/\\d+/.*lolcats?.*"))continue;
            }else if(!host.equals(Uri.parse(s.home).getHost())||
                    !path.matches(s.imgur?"/gallery/[A-Za-z0-9]+":"/20\\d\\d/\\d\\d/\\d\\d/[^/]+/?"))continue;
            String title=item.title.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+"," ");
            if(!title.contains(s.match)||title.matches(".*\\b(part|pt) (?:[2-9]|\\d{2,}|ii|iii|iv)\\b.*"))continue;
            if(newest==null||item.publishedEpoch>newest.publishedEpoch)newest=item;
        }
        return newest;
    }
    static void refresh(Context c,Series s,boolean manual){
        String gate="meme_"+s.id;
        if(s.shortcut()||!DailyRefresh.begin(c,gate,manual,0))return;
        SharedPreferences p=SettingsStore.prefs(c);
        try{
            Story chosen=pick(s,s.imgur?albums(s):website(s));
            SharedPreferences.Editor edit=p.edit();
            Set<String> seen=new HashSet<>(p.getStringSet("meme_seen_"+s.id,Collections.emptySet()));
            if(chosen!=null&&seen.add(SavedNews.key(chosen.url))){
                edit.putString("meme_url_"+s.id,chosen.url).putString("meme_title_"+s.id,chosen.title)
                    .putString("meme_day_"+s.id,LocalDate.now().toString()).putStringSet("meme_seen_"+s.id,seen);
            }
            edit.putString("meme_status_"+s.id,chosen==null?"No matching collection found.":"Checked today.").apply();
        }catch(Exception e){p.edit().putString("meme_status_"+s.id,"Collection unavailable.").apply();}
        finally{DailyRefresh.end(gate);}
    }
}
