package org.morningbrief.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The daily back page, with individually selectable comic and puzzle sources. */
final class FunniesPuzzles {
    private static final class Game {
        final String id,title,provider,description,url;
        final boolean initial;
        Game(String i,String t,String p,String d,String u,boolean on){id=i;title=t;provider=p;description=d;url=u;initial=on;}
    }
    private static final Game[] GAMES={
        new Game("crossword","Mini Crossword","Play Mini Crossword","A bite-sized daily crossword.","https://www.playminicrossword.com/",true),
        new Game("sudoku","Sudoku","Daily Logic Puzzles","Three daily difficulty levels.","https://dailylogicpuzzles.com/sudoku/",true),
        new Game("nonogram","Nonogram","Daily Logic Puzzles","Reveal a picture using row and column clues.","https://dailylogicpuzzles.com/nonogram/",true),
        new Game("minesweeper","Minesweeper","Daily Logic Puzzles","Deduce the locations of hidden mines.","https://dailylogicpuzzles.com/minesweeper/",true),
        new Game("waffle","Waffle","Waffle Studio","Swap letters to complete a grid of words.","https://wafflegame.net/daily",false),
        new Game("worldle","Worldle","Teuteuf Games","Identify a country by its silhouette.","https://worldle.teuteuf.fr/",false),
        new Game("statele","Statele","Teuteuf Games","Identify a US state by its outline.","https://statele.teuteuf.fr/",false),
        new Game("wheretaken","WhereTaken","Teuteuf Games","Find the country in a photograph.","https://wheretaken.com/",false),
        new Game("whentaken","WhenTaken","Teuteuf Games","Place historical photos in time and on the map.","https://whentaken.com/",false),
        new Game("travle","Travle","Teuteuf Games","Connect two countries by crossing borders.","https://travle.earth/",false),
        new Game("angle","Angle","Teuteuf Games","Estimate the angle in degrees.","https://angle.wtf/",false),
        new Game("emovi","Emovi","Teuteuf Games","Decode a movie title from emoji.","https://emovi.teuteuf.fr/",false),
        new Game("mapster","Mapster","Teuteuf Games","Draw a country from memory.","https://mapster.teuteuf.fr/",false),
        new Game("flagle","Flagle","Teuteuf Games","Identify the flag as clues appear.","https://www.flagle.io/",false),
        new Game("chess","Daily Chess Puzzle","Lichess","Find the best moves in a tactical position.","https://lichess.org/training/daily",false),
        new Game("mancala","Mancala","Coffee Break","Play the daily board or take on a friend.","https://www.dailymancala.com/",false),
        new Game("tangram","Tangram","Coffee Break","Make a silhouette from seven shapes.","https://www.playtangramgame.com/",false),
        new Game("reactiontest","Reaction Test","Coffee Break","Tap as soon as the signal turns green.","https://www.reactiontestonline.com/",false),
        new Game("wend","Wend","Coffee Break","Trace words winding through the grid.","https://www.playwendgame.com/",false),
        new Game("wordsearch","Word Search","Coffee Break","Find hidden words in a letter grid.","https://www.playwordsearchonline.com/",false),
        new Game("wordscramble","Word Scramble","Coffee Break","Unscramble letters to reveal the word.","https://www.playwordscramble.com/",false),
        new Game("cryptogram","Cryptogram","Coffee Break","Solve the daily quotation.","https://www.cryptogramfree.com/",false),
        new Game("zip","Zip","Coffee Break","Visit each number in order with one path.","https://www.zipgameunlimited.com/",false),
        new Game("queens","Queens","Coffee Break","Place one queen in each region, row and column.","https://www.playqueensgame.com/",false),
        new Game("tango","Tango","Coffee Break","Balance suns and moons using the clues.","https://www.tango-unlimited.com/",false),
        new Game("patches","Patches","Coffee Break","Split the board into patches with one clue each.","https://www.patchesgame.org/",false),
        new Game("starbattle","Star Battle","Coffee Break","Place stars without letting them touch.","https://www.starbattlepuzzles.com/",false),
        new Game("sumbreak","Sumbreak","Coffee Break","Merge matching tiles to clear the board.","https://www.playsumbreak.com/",false),
        new Game("shikaku","Shikaku","Coffee Break","Divide the board into rectangles of the right size.","https://www.shikakupuzzles.com/",false),
        new Game("binairo","Binairo","Coffee Break","Balance zeros and ones across the grid.","https://www.binairopuzzles.com/",false),
        new Game("minisudoku","Mini Sudoku","Coffee Break","A compact number puzzle for a short break.","https://www.playminisudoku.com/",false),
        new Game("killersudoku","Killer Sudoku","Coffee Break","Use cage totals to solve the Sudoku.","https://www.killersudokupuzzles.com/",false)
    };
    static int gameCount(){return GAMES.length;}
    private final MainActivity activity;
    private final ReaderStyle style;
    private final LinearLayout screen;
    private boolean busy;
    private ScrollView pageScroll;
    FunniesPuzzles(MainActivity activity,boolean dark){
        this.activity=activity;style=new ReaderStyle(activity,dark,ReaderStyle.LEISURE);
        screen=new LinearLayout(activity);screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(style.paper);
        draw();
    }
    View view(){return screen;}
    private SharedPreferences prefs(){return SettingsStore.prefs(activity);}
    private boolean enabled(Game g){
        boolean def=g.initial;
        if("crossword".equals(g.id))def=prefs().getBoolean("funnies_show_crossword",true);
        if("sudoku".equals(g.id)||"nonogram".equals(g.id)||"minesweeper".equals(g.id))def=prefs().getBoolean("funnies_show_logic",true);
        return prefs().getBoolean("puzzle_enabled_"+g.id,def);
    }
    private int dp(int n){return style.dp(n);}
    private void section(LinearLayout column,String label){
        TextView t=style.text(label,12,false,style.ink);
        t.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        t.setLetterSpacing(.10f);t.setPadding(0,dp(14),0,dp(8));column.addView(t);
        View line=new View(activity);line.setBackgroundColor(style.rule);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.bottomMargin=dp(12);column.addView(line,lp);
    }
    void render(){draw();if(ComicEdition.needsRefresh(activity))collect(false);}
    private void collect(boolean manual){
        if(busy)return;busy=true;draw();
        new Thread(()->{
            try{ComicEdition.refresh(activity.getApplicationContext(),manual);}
            finally{activity.runOnUiThread(()->{busy=false;if(!activity.isFinishing()&&!activity.isDestroyed())render();});}
        },"daily-comics").start();
    }
    private void draw(){
        int oldY=pageScroll==null?0:pageScroll.getScrollY();
        screen.removeAllViews();
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);pageScroll=scroll;
        LinearLayout column=new LinearLayout(activity);column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16),dp(16),dp(16),dp(28));
        TextView date=style.text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy",Locale.US)).toUpperCase(Locale.US),12,false,style.muted);
        date.setGravity(Gravity.CENTER);date.setLetterSpacing(.08f);date.setPadding(0,dp(5),0,dp(12));column.addView(date);
        String today=LocalDate.now().toString();
        boolean readings=DailyReadings.enabled(activity,true)||DailyReadings.enabled(activity,false);
        if(readings){
            section(column,"DAILY READINGS");
            if(DailyReadings.enabled(activity,true)){
                int sign=DailyReadings.sign(activity);
                column.addView(style.card("Horoscope.com",DailyReadings.SIGNS[sign]+" · Today’s horoscope",
                    DailyReadings.preview(activity,true),false,"Read horoscope",()->open(DailyReadings.url(sign)),null,null));
            }
            if(DailyReadings.enabled(activity,false))
                column.addView(style.card("Bible Gateway · Charles Spurgeon","Morning and Evening",
                    DailyReadings.preview(activity,false),false,"Read devotion",()->open(DailyReadings.DEVOTION),null,null));
        }
        boolean comics=false;
        for(ComicEdition.Source source:ComicEdition.SOURCES)
            if(ComicEdition.enabled(activity,source)&&today.equals(ComicEdition.edition(activity,source))&&ComicEdition.items(activity,source).length()>0)comics=true;
        boolean classic=prefs().getBoolean("classic_farside",false);
        boolean archive=prefs().getBoolean("archive_gmg",false);
        if(comics||classic||archive){
            section(column,"FUNNIES & COMICS");
            for(ComicEdition.Source source:ComicEdition.SOURCES){
                if(!ComicEdition.enabled(activity,source)||!today.equals(ComicEdition.edition(activity,source)))continue;
                JSONArray items=ComicEdition.items(activity,source);
                for(int i=0;i<items.length();i++){
                    JSONObject o=items.optJSONObject(i);if(o!=null)column.addView(comicCard(source,o,false));
                }
            }
            if(classic)column.addView(style.card("Classic cartoons","The Far Side","Gary Larson’s Daily Dose.",
                false,"Read on website",()->open("https://www.thefarside.com/"),null,null));
            if(archive)column.addView(style.card("Archive","Garfield Minus Garfield","Browse older strips by Dan Walsh.",
                false,"Browse archive",()->open("https://garfieldminusgarfield.net/archive"),null,null));
        }
        boolean memes=false;
        for(MemeEdition.Series series:MemeEdition.SERIES){
            if(!series.enabled(activity))continue;
            String url=MemeEdition.current(activity,series);
            if(url.isEmpty())continue;
            if(!memes)section(column,"MEMES");
            memes=true;
            String title=series.shortcut()?series.name:prefs().getString("meme_title_"+series.id,series.name);
            column.addView(style.card(series.publisher(),title,"",false,series.shortcut()?"View posts":"Open collection",
                ()->open(url),null,null));
        }
        boolean games=false;for(Game g:GAMES)if(enabled(g))games=true;
        if(games){
            section(column,"DAILY PUZZLES");
            for(Game g:GAMES)if(enabled(g))column.addView(style.card(g.provider,g.title,g.description,false,"Play",()->open(g.url),null,null));
        }
        if(!comics&&!games&&!memes&&!archive&&!classic&&!readings){
            TextView empty=style.text(busy?"Collecting today’s edition…":"Nothing to display in today’s edition.",16,false,style.muted);column.addView(empty);
        }
        scroll.addView(column);screen.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        if(oldY>0)scroll.post(()->scroll.scrollTo(0,oldY));
    }
    private View comicCard(ComicEdition.Source s,JSONObject o,boolean cached){
        LinearLayout card=new LinearLayout(activity);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16),dp(14),dp(16),dp(14));card.setBackground(style.cardSurface());
        TextView source=style.text(s.name.toUpperCase(Locale.US)+(cached?" · CACHED":""),11,false,style.muted);
        source.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);source.setLetterSpacing(.08f);card.addView(source);
        String url=o.optString("url",s.home);
        TextView title=style.text(o.optString("title",s.name),20,true,style.ink);title.setPadding(0,dp(6),0,dp(8));card.addView(title);
        File file=ComicEdition.imageFile(activity,o.optString("file"));
        android.graphics.Bitmap bitmap=file==null?null:BitmapFactory.decodeFile(file.getAbsolutePath());
        boolean readable=bitmap!=null && readableComic(bitmap.getWidth(),bitmap.getHeight(),file.getName().endsWith("_preview.png"));
        Runnable visit=readable?()->readComic(s.name,url,file):()->open(url);
        if(file!=null){
            if(bitmap!=null){
                ImageView image=new ImageView(activity);image.setAdjustViewBounds(true);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImageBitmap(bitmap);image.setContentDescription("Comic by "+s.name);
                image.setOnClickListener(v->visit.run());card.addView(image,new LinearLayout.LayoutParams(-1,-2));
            }
        }
        TextView read=style.action(readable?"Read comic":"Read on website",visit);
        LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(-1,dp(44));action.topMargin=dp(12);card.addView(read,action);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);card.setLayoutParams(p);return card;
    }
    void showSettings(){
        SettingsPage page=new SettingsPage(activity,style);
        page.section("Leisure","Open a group to choose what appears in your edition. Changes save automatically.");
        page.group("Daily readings",()->{
            page.choice("Horoscopes","Daily reading for your sign from Horoscope.com.",DailyReadings.enabled(activity,true),
                on->prefs().edit().putBoolean(DailyReadings.key(true),on).apply());
            TextView signButton=style.action("Sign · "+DailyReadings.SIGNS[DailyReadings.sign(activity)],()->{});
            signButton.setOnClickListener(v->new AlertDialog.Builder(activity).setTitle("Choose your sign")
                .setSingleChoiceItems(DailyReadings.SIGNS,DailyReadings.sign(activity),(dialog,which)->{
                    prefs().edit().putInt("daily_sign",which).apply();
                    signButton.setText("Sign · "+DailyReadings.SIGNS[which]);dialog.dismiss();
                }).setNegativeButton("Cancel",null).show());
            page.body.addView(signButton,new LinearLayout.LayoutParams(-1,dp(48)));
            page.choice("Devotions","Morning and Evening by Charles Spurgeon, a Christian devotional from Bible Gateway.",
                DailyReadings.enabled(activity,false),on->prefs().edit().putBoolean(DailyReadings.key(false),on).apply());
        });
        page.group("Comics & archives",()->{
            page.section("Browse anytime","These links stay visible between new strips.");
            page.choice("The Far Side","Classic cartoons · The Daily Dose.",prefs().getBoolean("classic_farside",false),
                on->prefs().edit().putBoolean("classic_farside",on).apply());
            page.choice("Garfield Minus Garfield archive","Browse earlier strips by date.",prefs().getBoolean("archive_gmg",false),
                on->prefs().edit().putBoolean("archive_gmg",on).apply());
            page.section("Subscriptions","Only new strips appear in your daily edition.");
            for(ComicEdition.Source source:ComicEdition.SOURCES)
                page.choice(source.name,source.description,ComicEdition.enabled(activity,source),
                    on->prefs().edit().putBoolean("comic_enabled_"+source.id,on).apply());
        });
        page.group("Meme collections",()->{
            for(MemeEdition.Series series:MemeEdition.SERIES)
                page.choice(series.name,series.publisher()+(series.shortcut()?" · Opens creator’s posts.":" · New collections only."),
                    series.enabled(activity),on->prefs().edit().putBoolean(series.key(),on).apply());
        });
        page.group("Games & puzzles",()->{
            for(Game g:GAMES)page.choice(g.title,g.description+" · "+g.provider,enabled(g),
                on->prefs().edit().putBoolean("puzzle_enabled_"+g.id,on).apply());
        });
        page.section("Edition management","Check again for strips or collections posted later today.");
        page.action(busy?"Collecting…":"Update Leisure",()->{collect(true);activity.closeSettings();});
        page.action("Source diagnostics",()->{
            SettingsPage details=new SettingsPage(activity,style);
            details.section("Source diagnostics","Selected subscriptions and links to the original sites.");
            for(ComicEdition.Source source:ComicEdition.SOURCES)if(ComicEdition.enabled(activity,source)){
                String status=ComicEdition.status(activity,source);
                String date=ComicEdition.edition(activity,source);
                details.section(source.name,(status.isEmpty()?ComicEdition.items(activity,source).length()+" strips collected":status)+(date.isEmpty()?"":" · Edition "+date));
                details.action("Open website",()->open(source.home));
            }
            for(MemeEdition.Series series:MemeEdition.SERIES)if(series.enabled(activity)){
                details.section(series.name,series.shortcut()?"Creator page":prefs().getString("meme_status_"+series.id,"Not checked yet."));
                details.action("Open website",()->open(series.home));
            }
            details.action("Back to settings",this::showSettings);
            activity.openSettings(details,this::render);
        });
        activity.openSettings(page,this::render);
    }
    static boolean readableComic(int width,int height,boolean sampled){
        return !sampled && width>=800 && height>=200;
    }
    /** Modal reader leaves the back page and its scroll position intact. */
    private void readComic(String name,String url,File image){
        android.app.Dialog dialog=new android.app.Dialog(activity,android.R.style.Theme_Material_NoActionBar);
        LinearLayout layout=new LinearLayout(activity);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(style.paper);
        LinearLayout bar=new LinearLayout(activity);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(12),dp(8),dp(12),dp(8));
        bar.addView(style.action("‹ Back to Leisure",dialog::dismiss),new LinearLayout.LayoutParams(0,dp(48),1));
        LinearLayout.LayoutParams linkParams=new LinearLayout.LayoutParams(-2,dp(48));linkParams.leftMargin=dp(8);
        bar.addView(style.action("Website",()->open(url)),linkParams);layout.addView(bar);
        TextView title=style.text(name,18,true,style.ink);title.setPadding(dp(16),0,dp(16),dp(8));layout.addView(title);
        android.webkit.WebView reader=new android.webkit.WebView(activity);
        reader.setBackgroundColor(style.paper);
        reader.getSettings().setAllowFileAccess(false);
        reader.getSettings().setAllowContentAccess(false);
        reader.getSettings().setBuiltInZoomControls(true);
        reader.getSettings().setDisplayZoomControls(false);
        reader.getSettings().setSupportZoom(true);
        reader.getSettings().setUseWideViewPort(true);
        reader.getSettings().setLoadWithOverviewMode(true);
        reader.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        reader.setWebViewClient(new android.webkit.WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView v,android.webkit.WebResourceRequest req){
                String scheme=req.getUrl().getScheme();return !"https".equals(scheme)&&!"http".equals(scheme);
            }
        });
        layout.addView(reader,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(layout);
        dialog.setOnDismissListener(d->{reader.stopLoading();reader.destroy();});
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setLayout(-1,-1);
            dialog.getWindow().setStatusBarColor(style.paper);
            dialog.getWindow().setNavigationBarColor(style.paper);
        }
        if(image!=null){
            try{
                String data=android.util.Base64.encodeToString(java.nio.file.Files.readAllBytes(image.toPath()),android.util.Base64.NO_WRAP);
                String bg=String.format(Locale.US,"#%06X",style.paper&0xffffff);
                reader.loadDataWithBaseURL("https://morningbrief.local/","<html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='margin:0;background:"+bg+"'><img style='display:block;width:100%;height:auto' src='data:image/png;base64,"+data+"'></body></html>","text/html","UTF-8",null);
                return;
            }catch(Exception ignored){}
        }
        dialog.dismiss();
        open(url);
    }
    private void open(String url){
        try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(Exception e){Toast.makeText(activity,"Unable to open link",Toast.LENGTH_SHORT).show();}
    }
}
