package org.morningbrief.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared native card palette, type and actions; Local uses the matching CSS. */
final class ReaderStyle {
    final Context context;
    static final int LOCAL=0,NATIONAL=1,WORLD=2,FEATURES=3,LEISURE=4;
    private static final int[] TABS={0xff35654a,0xff924449,0xff355e94,0xffe5bf64,0xff6a5199};
    private static final int[] LINES={0xff4a725b,0xff834e50,0xff496a91,0xff877040,0xff70598e};
    private static final int[] LIGHT_LINES={0xff86ae94,0xffca9293,0xff8daacf,0xffb59649,0xffac95c9};
    final int paper,ink,muted,panel,rule,outline;
    static int tab(int n){return TABS[n];}
    static int tabInk(int n){return n==FEATURES?0xff251e0b:Color.WHITE;}
    static int outline(int n,boolean dark){return (dark?LINES:LIGHT_LINES)[n];}
    static String cssLine(int n,boolean dark){
        return String.format(java.util.Locale.US,"#%06x",outline(n,dark)&0xffffff);
    }
    ReaderStyle(Context c,boolean dark){this(c,dark,LOCAL);}
    ReaderStyle(Context c,boolean dark,int section){
        outline=outline(section,dark);
        context=c;paper=dark?0xff10110f:0xfffafaf6;
        ink=dark?0xfff0efe8:0xff111111;muted=dark?0xffb8b8b0:0xff585852;
        panel=dark?0xff252725:0xffefefe9;rule=dark?0xff44453f:0xffd8d8cf;
    }
    int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    TextView text(String value,int size,boolean serif,int color){
        TextView t=new TextView(context);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(serif)t.setTypeface(Typeface.SERIF,Typeface.BOLD);
        return t;
    }
    GradientDrawable surface(int fill,int radius,boolean border){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));
        if(border)d.setStroke(dp(1),rule);return d;
    }
    GradientDrawable cardSurface(){
        GradientDrawable d=surface(panel,14,false);
        d.setStroke(dp(1),outline);
        return d;
    }
    TextView action(String label,Runnable run){
        TextView v=text(label,14,false,ink);
        v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12),0,dp(12),0);v.setBackground(surface(paper,8,true));
        if ("Clear card".equals(label)) {
            v.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->{
                int available=r-l-v.getPaddingLeft()-v.getPaddingRight();
                String fitted=v.getPaint().measureText("Clear card")<=available?"Clear card":"Clear";
                if(!fitted.contentEquals(v.getText()))v.setText(fitted);
            });
        }
        v.setOnClickListener(w->run.run());return v;
    }
    View card(String source,String title,String summary,boolean lead,String first,Runnable read,String second,Runnable other){
        return card(source, title, summary, lead, lead ? 27 : 20, first, read, second, other);
    }

    View illustrated(String image,String source,String title,String summary,boolean lead,String first,Runnable read,String second,Runnable other){
        LinearLayout card=(LinearLayout)card(source,title,summary,lead,first,read,second,other);
        if(image!=null && image.startsWith("https://")){
            android.widget.ImageView photo=new android.widget.ImageView(context);
            photo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            photo.setVisibility(View.GONE);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(lead?184:138));
            params.bottomMargin=dp(12);
            card.addView(photo,0,params);
            StoryImages.bind(photo,image);
        }
        return card;
    }

    private View card(String source,String title,String summary,boolean lead,int headlineSize,String first,Runnable read,String second,Runnable other){
        LinearLayout card=new LinearLayout(context);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16),dp(14),dp(16),dp(14));card.setBackground(cardSurface());
        TextView eyebrow=text((lead?"TOP STORY · ":"")+source.toUpperCase(java.util.Locale.US),11,false,muted);
        eyebrow.setTypeface(Typeface.DEFAULT,Typeface.BOLD);eyebrow.setLetterSpacing(.08f);card.addView(eyebrow);
        TextView headline=text(title,headlineSize,true,ink);headline.setPadding(0,dp(6),0,dp(8));card.addView(headline);
        if(summary!=null&&!summary.trim().isEmpty()){
            String brief=summary.length()> (lead?420:210)?summary.substring(0,lead?417:207)+"…":summary;
            TextView copy=text(brief,14,false,muted);copy.setLineSpacing(dp(2),1);copy.setPadding(0,0,0,dp(12));card.addView(copy);
        }
        LinearLayout actions=new LinearLayout(context);actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.addView(action(first,read),new LinearLayout.LayoutParams(0,dp(44),1));
        if(second!=null&&other!=null){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.leftMargin=dp(8);actions.addView(action(second,other),p);}
        card.addView(actions);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);card.setLayoutParams(p);return card;
    }
}
