package cn.trainlog.mobile;

import android.content.ContentResolver;
import android.graphics.*;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;
import java.io.*;

final class MealPhoto {
    private static final int EDGE=1280, LIMIT=600*1024;
    private MealPhoto(){}

    // 在工作线程按目标尺寸采样。只输出重新编码的像素，不传原图的定位等元数据。
    static byte[] jpeg(ContentResolver resolver,Uri uri) throws IOException {
        if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) throw new IOException();
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=resolver.openInputStream(uri)){ BitmapFactory.decodeStream(in,null,options); }
        int edge=Math.max(options.outWidth,options.outHeight);
        if(edge<1 || edge>32768) throw new IOException();
        int orientation=ExifInterface.ORIENTATION_NORMAL;
        try(InputStream in=resolver.openInputStream(uri)){
            if(in!=null) orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,orientation);
        }catch(IOException ignored){ /* 允许没有 EXIF 的相册图片。 */ }
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(edge/options.inSampleSize>=EDGE*2) options.inSampleSize*=2;
        Bitmap source;
        try(InputStream in=resolver.openInputStream(uri)){ source=BitmapFactory.decodeStream(in,null,options); }
        if(source==null) throw new IOException();
        try{
            int w=source.getWidth(),h=source.getHeight();
            float ratio=Math.min(1f,EDGE/(float)Math.max(w,h));
            Matrix matrix=new Matrix();
            matrix.setScale(ratio,ratio);
            switch(orientation){
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1,1);
                case ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1,-1);
                case ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90);
                case ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180);
                case ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270);
                case ExifInterface.ORIENTATION_TRANSPOSE -> {matrix.postRotate(90);matrix.postScale(-1,1);}
                case ExifInterface.ORIENTATION_TRANSVERSE -> {matrix.postRotate(270);matrix.postScale(-1,1);}
            }
            Bitmap output=Bitmap.createBitmap(source,0,0,w,h,matrix,true);
            try{
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                for(int quality:new int[]{86,73,58,42}){
                    bytes.reset();
                    if(output.compress(Bitmap.CompressFormat.JPEG,quality,bytes) && bytes.size()<=LIMIT) return bytes.toByteArray();
                }
                throw new IOException();
            }finally{ if(output!=source) output.recycle(); }
        }finally{ source.recycle(); }
    }

    static String dataUrl(byte[] photo){
        return "data:image/jpeg;base64,"+Base64.encodeToString(photo,Base64.NO_WRAP);
    }
}
