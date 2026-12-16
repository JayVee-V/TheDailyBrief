package org.morningbrief.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.widget.ImageView;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Bound decoding and defer work until a card is actually visible. */
final class StoryImages {
    private static final ExecutorService pool=Executors.newFixedThreadPool(3);
    private static final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<String,Bitmap>(8*1024*1024){
        @Override protected int sizeOf(String key,Bitmap image){return image.getByteCount();}
    };

    static void bind(ImageView photo,String url){
        // Keep a zero-height anchor until we have a usable photo.
        int height=photo.getLayoutParams().height;
        photo.getLayoutParams().height=0;
        photo.setVisibility(View.VISIBLE);
        View card=(View)photo.getParent();
        class Visible implements android.view.ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
            public void onViewAttachedToWindow(View v){v.getViewTreeObserver().addOnPreDrawListener(this);}
            public void onViewDetachedFromWindow(View v){v.getViewTreeObserver().removeOnPreDrawListener(this);}
            @Override public boolean onPreDraw(){
                if(!card.getGlobalVisibleRect(new android.graphics.Rect()))return true;
                card.getViewTreeObserver().removeOnPreDrawListener(this);
                card.removeOnAttachStateChangeListener(this);
                load(new WeakReference<>(photo),url,height);
                return true;
            }
        }
        card.addOnAttachStateChangeListener(new Visible());
    }

    private static void load(WeakReference<ImageView> target,String url,int height){
        pool.execute(()->{
            if(target.get()==null)return;
            try{
                Bitmap bitmap=cache.get(url);
                if(bitmap==null){
                    byte[] data=Net.getBytes(url,3_000_000);
                    BitmapFactory.Options options=new BitmapFactory.Options();
                    options.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(data,0,data.length,options);
                    if(options.outWidth<240 || options.outHeight<100)return;
                    options.inJustDecodeBounds=false;
                    options.inSampleSize=1;
                    while(options.outWidth/options.inSampleSize>960 || options.outHeight/options.inSampleSize>960)
                        options.inSampleSize*=2;
                    bitmap=BitmapFactory.decodeByteArray(data,0,data.length,options);
                    if(bitmap==null)return;
                    cache.put(url,bitmap);
                }
                Bitmap result=bitmap;
                ImageView view=target.get();
                if(view!=null)view.post(()->{
                    view.setImageBitmap(result);
                    view.getLayoutParams().height=height;
                    view.requestLayout();
                });
            }catch(Exception ignored){ /* Text and actions remain available offline. */ }
        });
    }
}
