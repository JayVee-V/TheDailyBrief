package org.morningbrief.app;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

/** The same newspaper typography, links and shelf behavior for every news section. */
final class NewsView extends WebView {
    private static final String ORIGIN="https://morningbrief.local/";
    private static final String POLICY="<meta http-equiv='Content-Security-Policy' "
        +"content=\"default-src 'none'; img-src https: data:; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'\">"
        +"<meta name='referrer' content='no-referrer'>";
    private String document="";
    private boolean ready;

    NewsView(Context context,String section,Runnable onSave){
        super(context);
        setBackgroundColor(new ReaderStyle(context,SettingsStore.useDark(context)).paper);
        getSettings().setAllowFileAccess(false);
        getSettings().setAllowContentAccess(false);
        getSettings().setDomStorageEnabled(false);
        // Only our local document can run the in-place update below. All publisher links open externally.
        getSettings().setJavaScriptEnabled(true);
        setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView view,String url){
                if(ORIGIN.equals(url))ready=true;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                Uri uri=request.getUrl();
                if(uri==null||!request.isForMainFrame())return true;
                if("morningbrief.local".equals(uri.getHost())){
                    if("https".equals(uri.getScheme())&&"/save".equals(uri.getPath())){
                        long date=0;
                        try{date=Long.parseLong(uri.getQueryParameter("date"));}catch(NumberFormatException ignored){}
                        boolean ok=SavedNews.save(context,uri.getQueryParameter("source"),uri.getQueryParameter("title"),
                                uri.getQueryParameter("summary"),uri.getQueryParameter("url"),date,section);
                        Toast.makeText(context,ok?"Moved to Features":"Unable to save article",Toast.LENGTH_SHORT).show();
                        if(ok)onSave.run();
                    }
                    return true;
                }
                if("https".equals(uri.getScheme())||"http".equals(uri.getScheme())){
                    try{context.startActivity(new Intent(Intent.ACTION_VIEW,uri));}
                    catch(Exception ex){Toast.makeText(context,"Unable to open article",Toast.LENGTH_SHORT).show();}
                }
                return true;
            }
        });
    }

    void display(String html){
        if(document.equals(html))return;
        boolean replace=ready&&document.contains("<main>")&&html.contains("<main>")
                &&document.substring(0,document.indexOf("<main>")).equals(html.substring(0,html.indexOf("<main>")));
        document=html;
        if(replace){
            String script="(function(){if(location.origin!=='https://morningbrief.local')return;"
                +"const main=document.querySelector('main'),y=window.scrollY;"
                +"const next=new DOMParser().parseFromString("+org.json.JSONObject.quote(html)+",'text/html').querySelector('main');"
                +"if(!main||!next)return;"
                +"if(main.querySelector('.illness details[open]')&&next.querySelector('.illness details'))"
                +"next.querySelector('.illness details').open=true;"
                +"main.replaceWith(next);window.scrollTo(0,y);})();";
            evaluateJavascript(script,null);
            return;
        }
        ready=false;
        String safe=html.contains("<head>")?html.replace("<head>","<head>"+POLICY):POLICY+html;
        loadDataWithBaseURL(ORIGIN,safe,"text/html","UTF-8",null);
    }
}
