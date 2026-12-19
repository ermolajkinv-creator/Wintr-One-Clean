package dev.wintr.suite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.util.Base64;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/** Read only the chosen image. Copy pixels without the URI, GPS or other EXIF tags. */
public final class PickedPhoto {
    private static final int REQUEST = 5319;
    private PickedPhoto() {}
    public static void open(Activity owner) {
        try {
            owner.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQUEST);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(owner,"Нет приложения для выбора фотографии",Toast.LENGTH_SHORT).show();
        }
    }

    public static boolean read(Activity owner, int code, int result, Intent data, int max,
                               Consumer<String> callback) {
        if(code!=REQUEST) return false;
        Uri uri=data==null?null:data.getData();
        if(result!=Activity.RESULT_OK || uri==null || !"content".equals(uri.getScheme())) return true;
        new Thread(()->{
            try {
                Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(owner.getContentResolver(),uri),
                    (decoder,info,source)->{
                        int w=info.getSize().getWidth(), h=info.getSize().getHeight();
                        double scale=Math.min(1.0,(double)max/Math.max(w,h));
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                    });
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                b.compress(Bitmap.CompressFormat.JPEG,90,out);
                b.recycle();
                String image="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
                owner.runOnUiThread(()->{if(!owner.isDestroyed())callback.accept(image);});
            } catch(Exception e) {
                owner.runOnUiThread(()->{if(!owner.isDestroyed())Toast.makeText(owner,"Не удалось открыть фото",Toast.LENGTH_SHORT).show();});
            }
        },"picked-photo").start();
        return true;
    }
}
