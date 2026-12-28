package cn.trainlog.mobile;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;
import okhttp3.*;
import okio.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;

final class Attachments extends Section {
    private static final int PHOTO=811,CSV=812,VIDEO=813,MEAL=814;
    static final OkHttpClient http=new OkHttpClient.Builder().connectTimeout(8,TimeUnit.SECONDS)
        .writeTimeout(120,TimeUnit.SECONDS).readTimeout(90,TimeUnit.SECONDS).followRedirects(false)
        .followSslRedirects(false).retryOnConnectionFailure(false).build();
    private Api owner;
    private String path;
    private int waiting;
    private Consumer<String> callback;
    private Bitmap cached;
    private String cachedUrl="";
    Attachments(MainActivity a){super(a);}
    void reset(){owner=null;waiting=0;callback=null;cached=null;cachedUrl="";}
    private void choose(int code,String url,Consumer<String> after){
        Intent intent=code==CSV?new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
            .putExtra(Intent.EXTRA_TITLE,"TrainLog-"+LocalDate.now()+".csv"):
            new Intent(Intent.ACTION_GET_CONTENT).setType(code==VIDEO?"video/*":"image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        owner=a.api;path=url;callback=after;waiting=code;
        try{a.startActivityForResult(intent,code);}
        catch(ActivityNotFoundException|SecurityException e){reset();a.toast("无法打开系统文件选择器");}
    }
    void chooseAvatar(){choose(PHOTO,"/common/upload",null);}
    void export(int days){
        LocalDate today=LocalDate.now();
        export(today.minusDays(days-1),today);
    }
    void export(LocalDate from,LocalDate to){
        String dates=(from==null?"":"from="+from)+(to==null?"":(from==null?"":"&")+"to="+to);
        choose(CSV,"/training/export"+(dates.isEmpty()?"":"?"+dates),null);
    }
    void video(Consumer<String> after){choose(VIDEO,"/admin/upload/video",after);}
    void meal(String url,Consumer<String> after){choose(MEAL,url,after);}
    void avatar(TextView initials){
        tap(initials,this::chooseAvatar);
        initials.setContentDescription("修改头像");
        String url=str(b.user,"avatarUrl");
        if(!url.startsWith("https://")) return;
        if(cached!=null&&url.equals(cachedUrl)){paint(initials,cached);return;}
        request(c->{
            // OSS 请求不附带 TrainLog 登录凭证。
            try(Response response=http.newCall(new Request.Builder().url(url).build()).execute()){
                if(!response.isSuccessful()||response.body()==null) throw new IOException();
                BufferedSource input=response.body().source();
                if(input.request(5242881)) throw new IOException();
                byte[] raw=input.readByteArray();
                BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
                opt.inJustDecodeBounds=false;opt.inSampleSize=1;
                while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>360)opt.inSampleSize*=2;
                return BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
            }
        },bmp->{if(bmp!=null&&url.equals(str(b.user,"avatarUrl"))){cached=bmp;cachedUrl=url;paint(initials,bmp);}},e->{});
    }
    private void paint(TextView initials,Bitmap image){
        int side=Math.min(image.getWidth(),image.getHeight());
        Bitmap square=Bitmap.createBitmap(image,(image.getWidth()-side)/2,(image.getHeight()-side)/2,side,side);
        initials.setText("");initials.setForeground(new android.graphics.drawable.BitmapDrawable(a.getResources(),square));
    }
    void result(int code,int result,Intent data){
        if(code!=waiting||owner==null||owner!=a.api)return;
        String url=path; Consumer<String> after=callback; waiting=0;owner=null;callback=null;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme())){a.toast("文件地址无效");return;}
        if((code==VIDEO||code==MEAL)&&!a.admin.allowed())return;
        Object version=b.user.opt("profileVersion");
        android.app.AlertDialog wait=new android.app.AlertDialog.Builder(a)
            .setMessage(code==CSV?"正在导出训练记录…":"正在上传…").setCancelable(false).show();
        a.sheets.add(wait);wait.setOnDismissListener(d->a.sheets.remove(wait));
        request(c->{
            Request.Builder builder=new Request.Builder().url(c.server+"/api"+url).header(c.header,c.token);
            if(code==CSV){
                try(Response res=http.newCall(builder.build()).execute()){
                    check(res);
                    if(res.body()==null||!res.header("Content-Type","").startsWith("text/csv")) throw new IOException();
                    try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException();
                        res.body().source().readAll(Okio.sink(out));
                    }
                }
                return "";
            }
            RequestBody file=code==VIDEO?clip(uri):RequestBody.create(MediaType.get("image/jpeg"),MealPhoto.jpeg(a.getContentResolver(),uri));
            String ext=code==VIDEO?switch(file.contentType().subtype()){
                case "quicktime"->".mov";case "webm"->".webm";case "ogg"->".ogg";default->".mp4";} : ".jpg";
            RequestBody parts=new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file","upload"+ext,file).build();
            builder.header("X-Request-Id",UUID.randomUUID().toString()).post(parts);
            try(Response res=http.newCall(builder.build()).execute()){
                check(res); if(res.body()==null) throw new IOException();
                JSONObject reply=new JSONObject(res.body().string());
                if(reply.optInt("code",-1)!=0)throw new Api.Error(str(reply,"message"),reply.optInt("code")==401);
                String value=str(reply,"data"); if(value.isEmpty())throw new IOException();
                if(code==PHOTO)return c.call("PUT","/auth/avatar",obj("avatarUrl",value,"profileVersion",version));
                return value;
            }
        },value->{
            wait.dismiss();
            if(code==CSV) a.toast("训练记录已导出");
            else if(code==PHOTO){
                if(value instanceof JSONObject user&&!user.isNull("id"))b.user=user;
                a.toast("头像已更新");a.render(true);a.sync();
            }else if(after!=null)after.accept(String.valueOf(value));
        },e->{wait.dismiss();a.toast(a.message(e));});
    }
    private void check(Response res)throws IOException{
        if(!res.isSuccessful()){
            String msg=str(parse(res.peekBody(4096).string()),"message");
            throw new Api.Error(msg.isEmpty()?"请求未完成（"+res.code()+"）":msg,res.code()==401);
        }
    }
    private RequestBody clip(Uri uri)throws IOException{
        String mime=a.getContentResolver().getType(uri);
        if(mime==null||!mime.matches("video/(mp4|webm|quicktime|ogg)")) throw new Api.Error("请选择 MP4、WebM、MOV 或 OGG 视频",false);
        return new RequestBody(){
            public MediaType contentType(){return MediaType.get(mime);}
            public void writeTo(BufferedSink sink)throws IOException{
                try(InputStream in=a.getContentResolver().openInputStream(uri)){
                    if(in==null)throw new IOException();
                    byte[] bytes=new byte[32768]; int count,total=0;
                    while((count=in.read(bytes))!=-1){
                        if((total+=count)>100*1024*1024)throw new Api.Error("视频不能超过 100 MB",false);
                        sink.write(bytes,0,count);
                    }
                }
            }
        };
    }
}
