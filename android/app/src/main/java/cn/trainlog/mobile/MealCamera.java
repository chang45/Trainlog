package cn.trainlog.mobile;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.time.LocalDate;
import java.util.UUID;
import org.json.JSONObject;
import static cn.trainlog.mobile.Logbook.*;

// 只把相机临时文件授权给系统相机。再次进入应用后，等同一账号通过验证再处理回传。
final class MealCamera extends Ui {
    static final int TAKE=710,PICK=711;
    private static final int GRANT=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static final String SUBMIT="/diet/recognize/async", TASK="/diet/tasks/";
    private boolean foreground,working;
    private String owner,path;
    private LocalDate date;
    private Meal meal;
    private Uri returned;
    private JSONObject pending;
    private String notice="";
    private boolean failed;
    private final Runnable poll=this::check;
    private Upload retry;

    private record Upload(String id,LocalDate date,Meal meal,byte[] bytes){
        JSONObject body(){
            return obj("requestId",id,"eatenDate",date.toString(),"mealType",meal.name(),"imageBase64",MealPhoto.dataUrl(bytes));
        }
    }

    MealCamera(MainActivity a){ super(a); }
    private String key(){ return "diet.task."+b.draftKey; }
    private void refresh(){ if(a.page==MainActivity.Page.DIET) a.render(true); }
    private void actionButton(LinearLayout parent,int icon,String label,int color,int bg,boolean take){
        LinearLayout button=flex(parent,row());
        surface(button,bg,16); button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(52)); pad(button,4,9);
        add(button,icon(icon,color),22,22,0); gap(button,7);
        add(button,center(label,15,color,true),AUTO,AUTO,0);
        tap(button,()->start(take,null));
    }
    void controls(LinearLayout p){
        gap(p,14);
        if(working || pending!=null){
            LinearLayout card=card(p); pad(card,14,13);
            LinearLayout top=add(card,row());
            add(top,new ProgressBar(a),30,30,0); gap(top,12);
            LinearLayout info=flex(top,col());
            add(info,text(working?notice:"正在识别中",16,BLUE,true));
            if(pending!=null){
                gap(info,4);
                add(info,text(str(pending,"label")+" · "+notice,13,MUTED,false));
                add(top,link("刷新",this::check),AUTO,AUTO,0);
            }
            return;
        }
        if(retry!=null){
            LinearLayout box=card(p);
            add(box,text(notice,14,RED,true)); gap(box,8);
            LinearLayout row=add(box,row());
            flex(row,primary("重试提交",()->{ if(retry!=null) submit(retry); }));
            flex(row,link("放弃重试",()->{retry=null;notice="";refresh();}));
            return;
        }
        LinearLayout actions=add(p,row());
        actionButton(actions,R.drawable.ic_camera,"拍照识别",PAPER,BLUE,true);
        gap(actions,10);
        actionButton(actions,R.drawable.ic_gallery,"从相册选择",BLUE,LIGHT,false);
        if(!notice.isEmpty()){
            gap(p,10);
            LinearLayout info=add(p,row()); pad(info,12,5); surface(info,failed?WARM:MINT,14);
            flex(info,text(notice,13,failed?RED:GREEN,true));
            add(info,action(R.drawable.ic_close,"关闭提示",()->{notice="";refresh();}),38,38,0);
        }
    }
    void start(boolean take,Meal selected){
        if(a.api==null) return;
        if(working||pending!=null||retry!=null||owner!=null){ a.toast("请先处理当前识别任务"); return; }
        owner=b.draftKey; date=b.date; meal=selected;
        try{
            if(take){
                File folder=new File(a.getCacheDir(),"meal-camera");
                if(!folder.isDirectory()&&!folder.mkdirs()) throw new IOException();
                File file=File.createTempFile("meal-",".jpg",folder);
                path=file.getName();
                Uri uri=uri(file);
                Intent capture=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                capture.putExtra(MediaStore.EXTRA_OUTPUT,uri);
                capture.setClipData(ClipData.newRawUri("meal",uri));
                capture.addFlags(GRANT);
                a.startActivityForResult(capture,TAKE);
            }else{
                Intent pick=new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                a.startActivityForResult(pick,PICK);
            }
        }catch(IOException|IllegalArgumentException|SecurityException|ActivityNotFoundException e){
            clearCapture();
            a.toast(take?"无法打开相机，请从相册选择":"无法打开相册，请检查系统图片选择器");
        }
    }
    private Uri uri(File file){ return FileProvider.getUriForFile(a,a.getPackageName()+".camera",file); }
    private File file(){ return new File(new File(a.getCacheDir(),"meal-camera"),path); }
    private void clearCapture(){
        if(path!=null){
            File captured=file();
            try{ a.revokeUriPermission(uri(captured),GRANT); }catch(IllegalArgumentException|SecurityException ignored){}
            captured.delete();
        }
        path=null; returned=null; owner=null; date=null; meal=null;
    }
    void save(Bundle out){
        if(owner==null) return;
        out.putString("photo.owner",owner); out.putString("photo.path",path);
        out.putString("photo.date",date.toString());
        if(meal!=null) out.putString("photo.meal",meal.name());
        if(returned!=null) out.putString("photo.uri",returned.toString());
    }
    void restore(Bundle state){
        owner=state.getString("photo.owner");
        if(owner==null) return;
        path=state.getString("photo.path");
        if(path!=null&&!path.matches("meal-[a-zA-Z0-9_-]+[.]jpg")){ owner=null;path=null;return; }
        date=LocalDate.parse(state.getString("photo.date"));
        if(state.containsKey("photo.meal")) meal=Meal.valueOf(state.getString("photo.meal"));
        if(state.containsKey("photo.uri")) returned=Uri.parse(state.getString("photo.uri"));
    }
    void result(int code,int result,Intent data){
        if((code!=TAKE&&code!=PICK)||owner==null) return;
        if(result!=Activity.RESULT_OK){clearCapture();return;}
        if(code==TAKE && path!=null && file().length()>0) returned=uri(file());
        else if(data!=null) returned=data.getData();
        if(returned==null||!"content".equals(returned.getScheme())){
            clearCapture(); a.toast("未能获取图片，请重新选择");return;
        }
        prepare();
    }
    private void prepare(){
        if(a.api==null||returned==null||working||!foreground) return;
        if(!owner.equals(b.draftKey)){clearCapture();return;}
        Api target=a.api; Uri input=returned;
        notice="正在处理图片…"; working=true; refresh();
        a.execute(()->{
            byte[] jpeg=MealPhoto.jpeg(a.getContentResolver(),input);
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inSampleSize=2;
            Bitmap preview=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,options);
            if(preview==null) throw new IOException();
            return new Preview(jpeg,preview);
        },image->{
            if(target!=a.api) return;
            LocalDate captured=date; Meal selected=meal;
            clearCapture(); working=false; notice=""; refresh();
            confirmPhoto(image,captured,selected);
        },err->{
            if(target!=a.api) return;
            clearCapture(); working=false; failed=true; notice="图片读取失败，请换一张照片"; refresh();
        });
    }
    private record Preview(byte[] bytes,Bitmap bitmap){}
    private void confirmPhoto(Preview photo,LocalDate captured,Meal selected){
        Sheet sheet=new Sheet("确认餐食");
        LinearLayout p=sheet.box;
        gap(p,8);
        ImageView image=add(p,new ImageView(a),FULL,192,0);
        image.setImageBitmap(photo.bitmap()); image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        surface(image,BG,18); gap(p,12);
        LocalDate[] chosen={captured};
        TextView day=add(p,link(day(captured),()->{}));
        tap(day,()->pickDate(chosen[0],when->{chosen[0]=when; day.setText(day(when));}));
        Meal[] choice=a.diet.mealChoices(p,selected);
        gap(p,14); add(p,text("确认后上传图片，识别结果将自动记入所选餐次。热量与营养素为估算值，可在记录中修改。",13,MUTED,false));
        sheet.submit("确认并识别",()->{
            if(working || pending!=null || a.api==null) return;
            sheet.close();
            if(!chosen[0].equals(b.date)) a.choose(chosen[0]);
            submit(new Upload(UUID.randomUUID().toString(),chosen[0],choice[0],photo.bytes()));
        });
        sheet.show();
    }
    // 提交超时沿用同一请求号。取得任务号后只查进度，记录由后端事务写入。
    private void submit(Upload upload){
        if(working || a.api==null || pending!=null) return;
        Api target=a.api; String storage=key();
        working=true; failed=false; retry=null; notice="正在提交图片…"; refresh();
        a.execute(()->{
            Object id=target.call("POST",SUBMIT,upload.body());
            if(!(id instanceof String taskId) || !valid(taskId)) throw new IOException();
            JSONObject task=obj("taskId",taskId,"label",md(upload.date())+" "+upload.meal().title);
            b.local.edit().putString(storage,task.toString()).apply();
            return task;
        },task->{
            if(a.api!=target) return;
            pending=task; working=false; notice="已提交，可切换页面"; refresh(); schedule(750);
        },e->{
            if(a.api!=target) return;
            working=false;
            if(a.expired(e)) return;
            failed=true;notice=a.message(e);
            if(!(e instanceof Api.Error)) retry=upload;
            refresh();
        });
    }
    private static boolean valid(String id){return id.matches("[a-fA-F0-9-]{1,64}");}
    private boolean querying;
    private void schedule(long delay){
        a.main.removeCallbacks(poll);
        if(pending!=null&&foreground&&!querying) a.main.postDelayed(poll,delay);
    }
    private void check(){
        if(a.api==null||pending==null||!foreground||querying) return;
        a.main.removeCallbacks(poll);
        Api target=a.api; JSONObject task=pending; String id=str(task,"taskId"); querying=true;
        a.execute(()->(JSONObject)target.get(TASK+id),result->{
            if(a.api!=target || pending!=task) return;
            querying=false;
            switch(str(result,"status")){
                case "SUCCESS" -> complete(false,str(task,"label")+"已记入饮食记录");
                case "FAILED" -> {
                    String error=str(result,"errorMessage");
                    complete(true,error.isEmpty()?"识别失败，请换一张清晰的餐食照片":error);
                }
                default -> {
                    update(result!=null&&result.optInt("attemptCount")>1?"服务正在重试":"完成后自动记入");
                    schedule(3000);
                }
            }
        },err->{
            if(a.api!=target||pending!=task) return;
            querying=false;
            if(a.expired(err)) return;
            if(err instanceof Api.Error e && e.missing){complete(true,"未找到识别任务，请核对饮食记录");return;}
            update("连接中断，稍后重试"); schedule(10000);
        });
    }
    private void update(String message){
        if(!message.equals(notice)){ notice=message;refresh(); }
    }
    private void complete(boolean error,String message){
        b.local.edit().remove(key()).apply(); pending=null; failed=error; notice=message;
        if(foreground && a.page!=MainActivity.Page.DIET) a.toast(message);
        refresh();
        if(!error) a.sync();
    }
    void resume(){
        foreground=true;
        authenticated();
    }
    void authenticated(){
        if(a.api==null) return;
        if(pending==null){
            JSONObject task=parse(b.local.getString(key(),"{}"));
            if(valid(str(task,"taskId"))){
                pending=task; notice="正在更新进度"; refresh();
            }
        }
        prepare(); schedule(0);
    }
    void pause(){ foreground=false; a.main.removeCallbacks(poll); }
    void reset(){
        a.main.removeCallbacks(poll); clearCapture();
        pending=null; retry=null; notice=""; failed=false; working=false; querying=false;
    }
}
