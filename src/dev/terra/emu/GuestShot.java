package dev.terra.emu;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;

/** Publish only a completely written frame. No shared storage permissions required on API 29+. */
final class GuestShot {
    static Uri write(ContentResolver store,Bitmap bitmap,String title)throws IOException {
        ContentValues meta=new ContentValues();
        meta.put(MediaStore.Images.Media.DISPLAY_NAME,title+"-"+System.currentTimeMillis()+".png");
        meta.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TerraEmu");
        meta.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
        meta.put(MediaStore.Images.Media.IS_PENDING,1);
        Uri photo=store.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,meta);
        if(photo==null)throw new IOException("Хранилище недоступно");
        boolean published=false;
        try{
            try(OutputStream stream=store.openOutputStream(photo,"w")){
                if(stream==null||!bitmap.compress(Bitmap.CompressFormat.PNG,100,stream))
                    throw new IOException("Ошибка записи PNG");
            }
            meta.clear();meta.put(MediaStore.Images.Media.IS_PENDING,0);
            if(store.update(photo,meta,null,null)!=1)throw new IOException("Не удалось сохранить снимок");
            published=true;return photo;
        }finally{
            if(!published)store.delete(photo,null,null);
        }
    }
}
