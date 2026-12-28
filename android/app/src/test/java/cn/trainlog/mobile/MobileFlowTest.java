package cn.trainlog.mobile;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Looper;
import android.provider.MediaStore;
import java.util.function.BooleanSupplier;
import static org.robolectric.Shadows.shadowOf;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static org.junit.Assert.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.annotation.*;
import org.json.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w393dp-h980dp-normal-long-port-xhdpi",shadows=MobileFlowTest.NativePaths.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MobileFlowTest {
    // AndroidX 用斜杠比较路径。让桌面测试使用宿主系统的分隔符，仍限定在配置的根目录内。
    @Implements(className="androidx.core.content.FileProvider$SimplePathStrategy",isInAndroidSdk=false)
    public static class NativePaths {
        @Implementation protected boolean belongsToRoot(String path,String root){
            return new File(path).toPath().normalize().startsWith(new File(root).toPath().normalize());
        }
    }
    private MainActivity a;
    private Logbook b;
    private TestApi server;
    private static final String TASK_ID="008d1555-c388-4122-b7e1-9fcd9d817a05";
    private class TestApi extends Api {
        volatile JSONObject submitted,recordSubmitted;
        volatile String recordMethod,recordPath;
        volatile int submissions,queries;volatile int unread=7;
        volatile String status="PROCESSING";
        boolean timeout;
        final List<JSONObject> training=new ArrayList<>(),food=new ArrayList<>();
        TestApi(){ super("https://example.org",obj("token","test-session")); }
        @Override Object call(String method,String path,JSONObject body) throws Exception{
            if(path.equals("/diet/recognize/async")){
                submitted=body;
                if(++submissions==1 && timeout) throw new IOException();
                return TASK_ID;
            }
            if(path.equals("/diet/tasks/"+TASK_ID)){
                queries++;
                if(status.equals("SUCCESS")&&food.isEmpty())
                    food.add(obj("foodName","米饭","eatenDate",str(submitted,"eatenDate"),"mealType","LUNCH","calories",199));
                return obj("status",status,"errorMessage","未能识别餐食");
            }
            if(path.startsWith(RECORDS+"?"))return obj("items",new JSONArray(training),"total",training.size(),"totalPages",1);
            if(path.equals("/workouts/notifications/unread"))return unread;
            if(path.equals("/exercises"))return new JSONArray().put(obj("id",88,"name","前端新增划船","category","CARDIO","muscleGroup","CARDIO","difficulty","BEGINNER","equipment","划船机"));
            if((path.equals(RECORDS)&&method.equals("POST"))||(path.startsWith(RECORDS+"/")&&method.equals("PUT"))){
                recordMethod=method;recordPath=path;recordSubmitted=parse(body.toString());set(body,"id",method.equals("POST")?training.size()+1:Integer.parseInt(path.substring(path.lastIndexOf('/')+1)));if(method.equals("PUT"))training.removeIf(row->str(row,"id").equals(str(body,"id")));training.add(body);return body;
            }
            if(path.equals(SESSION)){
                for(JSONObject o:list(body.optJSONArray("records"))){
                    set(o,"id",training.size()+1); set(o,"trainingDate",str(body,"trainingDate")); training.add(o);
                }
            }else if(path.equals(FOOD)){
                set(body,"id",1); food.add(body);
            }else if(path.equals(FOOD+"/1")&&"DELETE".equals(method)) food.clear();
            return null;
        }
        @Override Snapshot load(LocalDate date){
            Snapshot s=new Snapshot(); s.user=b.user;
            s.food=new ArrayList<>(food); s.training=new ArrayList<>(training);
            s.plans=b.plans; s.weekly=b.weekly; s.awards=b.awards;
            return s;
        }
    }
    private void settle(BooleanSupplier done) throws Exception{
        long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
        do {
            shadowOf(Looper.getMainLooper()).idle();
            if(done.getAsBoolean()) return;
            Thread.sleep(15);
        }while(System.nanoTime()<end);
        fail("等待异步操作超时");
    }
    @Before public void start(){
        a=Robolectric.buildActivity(MainActivity.class).setup().get();
        b=a.book;
        assertEquals(Page.LOGIN,a.page);
        server=new TestApi(); a.api=server;
        b.login(server.server,obj("id",1));
        b.plans.add(obj("id",1,"name","每周三练","active",true,"goal","MAINTAIN",
            "items",new JSONArray().put(item(Sport.CHEST)).put(item(Sport.BACK)).put(item(Sport.LEG))));
        a.open(Page.HOME);
    }
    private void draw(String name,int dp,int height) throws IOException {
        View root=a.findViewById(android.R.id.content);
        int w=dp*2,h=height*2;
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        root.layout(0,0,w,h);
        Bitmap screen=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(screen);
        canvas.drawColor(Ui.BG);
        root.draw(canvas);
        File dir=new File("build/screens");dir.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            assertTrue(screen.compress(Bitmap.CompressFormat.PNG,100,out));
        }
        screen.recycle();
    }
    @Test public void mainScreensRender() throws Exception {
        for(Page page:Page.values()){
            if(page==Page.WORKOUT||page==Page.LOGIN||page==Page.VERIFY) continue;
            a.open(page);
            draw(page.name(),393,803);
        }
        a.open(Page.HOME);
        draw("compact",320,600);
        View action=find(a.findViewById(android.R.id.content),"开始训练");
        assertTrue(action.getParent() instanceof LinearLayout);
        View card=(View)action.getParent().getParent().getParent();
        assertTrue(card.getWidth()<=640 && card.getHeight()<500);
        assertTrue(card.getHeight()>=330);
        a.quick(); assertTrue(ShadowDialog.getLatestDialog().isShowing());
    }
    static View find(View view,String text){
        if(view instanceof TextView v && (text.contentEquals(v.getText())||(v.getHint()!=null&&text.contentEquals(v.getHint())))) return v;
        if(view instanceof ViewGroup group) for(int i=0;i<group.getChildCount();i++){
            View result=find(group.getChildAt(i),text);
            if(result!=null) return result;
        }
        return null;
    }
    static View sheet(){ return ShadowDialog.getLatestDialog().getWindow().getDecorView(); }
    static void click(View root,String label){
        View view=find(root,label);
        assertNotNull(label,view);
        while(!view.isClickable()) view=(View)view.getParent();
        assertTrue(view.performClick());
    }
    @Test public void mobileDockAndRoleNavigation(){
        View root=a.findViewById(android.R.id.content);
        click(root,"计划");assertEquals(Page.PLAN,a.page);
        click(root,"概览");assertEquals(Page.HOME,a.page);
        click(root,"更多");assertNotNull(find(sheet(),"教练邀请与授权"));
        assertNull(find(sheet(),"教练工作台"));assertNull(find(sheet(),"管理后台"));
        ShadowDialog.getLatestDialog().dismiss();
        a.open(Page.COACH);assertEquals(Page.ME,a.page);
        set(b.user,"role","COACH");a.open(Page.HOME);
        click(root,"更多");assertNotNull(find(sheet(),"教练工作台"));
        click(sheet(),"教练工作台");assertEquals(Page.COACH,a.page);
        set(b.user,"role","ADMIN");a.open(Page.HOME);
        click(root,"更多");assertNotNull(find(sheet(),"管理后台"));
        assertNull(find(sheet(),"教练工作台"));ShadowDialog.getLatestDialog().dismiss();
    }
    @Test public void strengthToRecordAndMeal() throws Exception {
        View root=a.findViewById(android.R.id.content);
        click(root,"开始训练");
        ((EditText)find(sheet(),"1 至 1440")).setText("45");
        ((EditText)find(sheet(),"自重")).setText("25");
        click(sheet(),"＋  添加一组"); click(sheet(),"加入本次训练");
        assertEquals(Page.WORKOUT,a.page);
        assertEquals(1,b.draft().getJSONArray("records").length());
        draw("workout",393,803);
        a.back(); click(root,"继续训练"); click(root,"完成并保存");
        settle(()->b.week().size()==1);
        assertEquals(500,volume(b.week().get(0)),.01);
        assertEquals(1,completed(b.tasks()));
        a.diet.edit(Meal.LUNCH,null);
        ((EditText)find(sheet(),"例如  鸡蛋三明治")).setText("午餐");
        ((EditText)find(sheet(),"0 至 5000")).setText("360");
        click(sheet(),"保存记录");
        settle(()->b.meals().size()==1);
        assertEquals(360,sum(b.meals(),"calories"),.01);
        assertEquals(1,b.week().size());
        a.save(FOOD+"/1","DELETE",null,()->{});
        settle(()->b.meals().isEmpty());
    }
    @Test public void creditDatesAndAccountIsolation(){
        b.date=LocalDate.of(2026,12,27);
        b.plans=Collections.singletonList(obj("active",true,"items",new JSONArray().put(item(Sport.INCLINE)).put(item(Sport.INCLINE))));
        for(int n=1;n<=3;n++) b.training.add(obj("id",n,"trainingDate","2026-12-25","type","INCLINE"));
        assertEquals(1,completed(b.tasks()));
        b.training.add(obj("id",4,"trainingDate","2026-12-26","type","INCLINE"));
        assertEquals(2,completed(b.tasks()));
        b.draft(obj("title","本机草稿"));
        b.login("https://example.org",obj("id",7));
        assertEquals(0,b.draft().length()); assertTrue(b.training.isEmpty());
        b.login(server.server,obj("id",1)); assertEquals("本机草稿",str(b.draft(),"title"));
    }
    @Test public void trainingAndMealProduceDashboard() throws Exception {
        server.call("POST",SESSION,obj("trainingDate",b.date.toString(),
            "records",new JSONArray().put(obj("title","上斜哑铃卧推","type","CHEST","durationMinutes",28,"calories",172))
                .put(obj("title","哑铃飞鸟","type","CHEST","durationMinutes",17,"calories",94))));
        server.call("POST",FOOD,obj("foodName","燕麦牛奶","mealType",Meal.BREAKFAST.name(),
            "calories",380,"protein",18,"carbs",50,"fat",12,"eatenDate",b.date.toString()));
        server.call("POST",FOOD,obj("foodName","鸡肉饭","mealType",Meal.LUNCH.name(),
            "calories",670,"protein",40,"carbs",78,"fat",22,"eatenDate",b.date.toString()));
        server.load(b.date).install(b);
        a.open(Page.HOME);
        assertEquals(1,completed(b.tasks()));
        View root=a.findViewById(android.R.id.content);
        assertNotNull(find(root,"45")); assertNotNull(find(root,"266")); assertNotNull(find(root,"1050"));
        draw("example",393,895);
        View hero=(View)find(root,"开始训练").getParent().getParent().getParent();
        assertTrue(hero.getHeight()<500 && hero.getHeight()>330);
        set(b.user,"dailyCalories",2100);
        a.open(Page.DIET);
        draw("meal",393,895);
        a.open(Page.LIBRARY);
        draw("moves",393,895);
        Bitmap gallery=Bitmap.createBitmap(3*786+4*38,1790+76,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(gallery); c.drawColor(0xffdde6f5);
        int x=38;
        for(String file:new String[]{"example","moves","meal"}){
            Bitmap image=BitmapFactory.decodeFile(new File("build/screens/"+file+".png").getAbsolutePath());
            c.drawBitmap(image,x,38,null); image.recycle();
            x+=824;
        }
        try(FileOutputStream out=new FileOutputStream("build/screens/TrainLog-Preview.png")){
            assertTrue(gallery.compress(Bitmap.CompressFormat.PNG,100,out));
        }
        gallery.recycle();
    }
    @Test public void recordCrudAndCatalogParity() throws Exception{
        a.open(Page.HISTORY);settle(()->find(a.findViewById(android.R.id.content),"共 0 条记录")!=null);
        click(a.findViewById(android.R.id.content),"快速记录");
        click(sheet(),"保存记录");settle(()->server.recordSubmitted!=null&&b.training.size()==1);
        assertEquals("POST",server.recordMethod);assertEquals("CHEST",str(server.recordSubmitted,"type"));assertEquals(4,server.recordSubmitted.optInt("sets"));assertTrue(b.draft().length()==0);
        a.workouts.quickRecord(b.training.get(0));click(sheet(),"保存记录");settle(()->"PUT".equals(server.recordMethod)&&a.sheets.isEmpty());assertEquals(RECORDS+"/1",server.recordPath);
        a.open(Page.LIBRARY);settle(()->find(a.findViewById(android.R.id.content),"前端新增划船")!=null);
        assertEquals("ROWING",str(a.workouts.catalog().get(0),"type"));assertEquals("88",str(a.workouts.catalog().get(0),"serverId"));
    }
    @Test public void newHomeAwardsAndLibraryControls() throws Exception{
        View root=a.findViewById(android.R.id.content);
        settle(()->find(root,"7")!=null);server.unread=0;a.dashboard.refreshNotices();settle(()->find(root,"7")==null);
        b.awards=new ArrayList<>(Arrays.asList(obj("code","FIRST_TRAINING","title","首练测试","description","完成一次","progress",1,"target",1,"unlocked",true),obj("code","STREAK_7","title","连续测试","description","连续七天","progress",3,"target",7,"unlocked",false)));
        a.open(Page.AWARDS);assertNotNull(find(root,"50%"));click(root,"待解锁 1");assertNotNull(find(root,"连续测试"));assertNull(find(root,"首练测试"));draw("awards-populated",393,803);
        a.open(Page.LIBRARY);settle(()->find(root,"前端新增划船")!=null);click(root,"列表");assertFalse(b.local.getBoolean("libraryGrid",true));assertNotNull(find(root,"前端新增划船"));click(root,"网格");assertTrue(b.local.getBoolean("libraryGrid",false));
        a.open(Page.ATLAS);click(root,"全部");EditText search=(EditText)find(root,"搜索动作、器械或肌群");search.setText("前端新增");assertNotNull(find(root,"前端新增划船"));search.setText("不存在的动作");assertNull(find(root,"前端新增划船"));
        BodyView.Frame frame=BodyView.render(a,350,460,0,1,86,"",Collections.emptyMap());int opaque=0;Set<Integer> ids=new HashSet<>();for(byte raw:frame.ids()){int id=raw&255;if(id>0){opaque++;ids.add(id);}}assertTrue(opaque>15000);assertTrue(ids.size()>5);try(FileOutputStream out=new FileOutputStream("build/screens/body-model.png")){assertTrue(frame.pixels().compress(Bitmap.CompressFormat.PNG,100,out));}frame.pixels().recycle();
    }
    @Test public void groupTimersAndActionOrder() throws Exception{
        View root=a.findViewById(android.R.id.content);click(root,"开始训练");((EditText)find(sheet(),"1 至 1440")).setText("30");click(sheet(),"＋  添加一组");
        View form=sheet();click(form,"计时");assertNotNull(find(sheet(),"第 1 组 · 休息"));ShadowDialog.getLatestDialog().dismiss();shadowOf(Looper.getMainLooper()).idle();
        click(form,"加入本次训练");assertEquals(Page.WORKOUT,a.page);assertNotNull(find(root,"60 秒"));click(root,"60 秒");assertNotNull(find(sheet(),"胸部训练 · 第 1 组 · 休息"));ShadowDialog.getLatestDialog().dismiss();
        assertTrue(a.workouts.addSelected(Arrays.asList(obj("name","测试划船","type","BACK"))));click(root,"下移");assertEquals("测试划船",str(b.draft().optJSONArray("records").optJSONObject(0),"title"));a.workouts.rest();assertNotNull(find(sheet(),"休息计时"));ShadowDialog.getLatestDialog().dismiss();
    }
    @Test public void historyReuseDropsServerIdentifiersAndCalories(){
        JSONObject record=obj("id",10,"taskId",11,"sessionId",12,"exerciseId",88,"calories",200,"calorieSource","AI","trainingDate","2026-12-01","title","卧推","sets",3);
        JSONObject copy=Training.reusable(record);assertFalse(copy.has("id"));assertFalse(copy.has("sessionId"));assertFalse(copy.has("taskId"));assertFalse(copy.has("calories"));assertEquals(88,copy.optInt("exerciseId"));assertEquals(3,copy.optInt("sets"));assertEquals(200,record.optInt("calories"));
        String query=RecordHistory.query(2,"卧推 &", "CHEST",LocalDate.of(2026,12,1),LocalDate.of(2026,12,28));assertTrue(query.contains("page=2&size=10"));assertTrue(query.contains("%26"));assertTrue(query.contains("type=CHEST&from=2026-12-01&to=2026-12-28"));
    }
    @Test public void heatMapCountsDistinctDaysAndAtlasDraft(){
        JSONObject shoulder=obj("id","anterior","group","SHOULDER","label","前束","moves","哑铃肩推");
        List<JSONObject> records=Arrays.asList(obj("trainingDate","2026-12-26","type","SHOULDER","title","肩前束训练"),obj("trainingDate","2026-12-26","type","SHOULDER","title","哑铃肩推"),obj("trainingDate","2026-12-27","type","SHOULDER","title","肩推 25kg"),obj("trainingDate","2026-12-27","type","CHEST","title","肩推"));
        assertEquals(Integer.valueOf(2),Atlas.trainingDays(records,Arrays.asList(shoulder),Collections.emptyList()).get("anterior"));
        assertEquals(2,Atlas.heatLevel(2,7));assertEquals(1,Atlas.heatLevel(2,14));
        assertTrue(a.workouts.addSelected(Arrays.asList(obj("serverId",99,"name","肩推","type","SHOULDER"))));
        JSONObject row=b.draft().optJSONArray("records").optJSONObject(0);assertEquals(99,row.optInt("exerciseId"));assertTrue(row.optBoolean("needsInput"));assertTrue(row.isNull("durationMinutes"));assertEquals(Page.WORKOUT,a.page);
    }
    @Test public void addressHandling(){
        assertEquals("https://host.example:443",Api.normalize("https://host.example:443/api/"));
        for(String url:new String[]{"http://example.com","https://a@b","https://example.com/#x","https://example.com/test"})
            assertThrows(IllegalArgumentException.class,()->Api.normalize(url));
    }

    @Test public void logoutExpiryAndBackCannotOpenProtectedPages() throws Exception{
        a.open(Page.ME);
        a.quick();
        assertTrue(a.expired(new Api.Error("expired",true)));
        assertNull(a.api); assertNull(b.draftKey); assertTrue(a.sheets.isEmpty());
        View root=a.findViewById(android.R.id.content);
        for(Page page:Page.values()){
            a.push(page); assertEquals(Page.LOGIN,a.page);
            assertNull(find(root,"开始训练")); assertNotNull(find(root,"登录"));
        }
        draw("login",393,803);
        click(root,"还没有账号？注册");
        assertNotNull(find(root,"确认密码")); a.back();
        assertEquals(Page.LOGIN,a.page); assertNull(find(root,"确认密码"));
        a.back(); assertTrue(a.isFinishing());
    }
    @Test public void cameraUploadAndRecovery() throws Exception{
        a.open(Page.DIET);
        View root=a.findViewById(android.R.id.content);
        click(root,"拍照识别"); assertNotNull(shadowOf(a).getNextStartedActivityForResult());
        a.onActivityResult(MealCamera.TAKE,Activity.RESULT_CANCELED,null);
        assertEquals(0,new File(a.getCacheDir(),"meal-camera").listFiles().length);
        click(root,"拍照识别");
        Intent capture=shadowOf(a).getNextStartedActivityForResult().intent;
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE,capture.getAction());
        Uri uri=capture.getClipData().getItemAt(0).getUri();
        assertEquals("content",uri.getScheme());
        assertEquals(a.getPackageName()+".camera",uri.getAuthority());
        assertTrue((capture.getFlags()&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)!=0);
        File[] files=new File(a.getCacheDir(),"meal-camera").listFiles();
        assertEquals(1,files.length);
        writePhoto(files[0]);
        a.onActivityResult(MealCamera.TAKE,Activity.RESULT_OK,null);
        settle(()->!a.sheets.isEmpty());
        assertFalse(files[0].exists()); assertNull(server.submitted);
        click(sheet(),"午餐"); click(sheet(),"确认并识别");
        settle(()->find(root,"正在识别中")!=null);
        assertEquals(b.date.toString(),server.submitted.getString("eatenDate"));
        assertEquals("LUNCH",server.submitted.getString("mealType"));
        assertFalse(server.submitted.getString("requestId").isEmpty());
        String url=server.submitted.getString("imageBase64");
        assertTrue(url.startsWith("data:image/jpeg;base64,"));
        assertTrue(url.length()<900000);
        byte[] bytes=android.util.Base64.decode(url.substring(url.indexOf(',')+1),0);
        Bitmap photo=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
        assertEquals(1280,photo.getWidth()); assertEquals(640,photo.getHeight());
        a.open(Page.TRAIN); a.open(Page.DIET);
        assertNotNull(find(root,"正在识别中"));
        a.diet.camera.pause(); a.diet.camera.reset();
        b.login(server.server,obj("id",2)); a.diet.camera.resume(); a.open(Page.DIET);
        assertNull(find(root,"正在识别中")); assertEquals(0,server.queries);
        b.login(server.server,obj("id",1)); server.status="SUCCESS";
        a.diet.camera.resume(); settle(()->b.meals().size()==1);
        assertEquals(199,sum(b.meals(),"calories"),.01);
        assertNull(find(root,"正在识别中")); assertEquals(1,server.submissions);
        assertFalse(b.local.contains("diet.task."+b.draftKey));
    }
    void writePhoto(File file) throws Exception{
        Bitmap input=Bitmap.createBitmap(2400,1200,Bitmap.Config.ARGB_8888);
        input.eraseColor(0xff73aa80);
        try(FileOutputStream out=new FileOutputStream(file)){ assertTrue(input.compress(Bitmap.CompressFormat.JPEG,95,out)); }
        input.recycle();
    }
    @Test public void galleryCancelRetryAndFailure() throws Exception{
        a.open(Page.DIET);
        View root=a.findViewById(android.R.id.content);
        click(root,"从相册选择"); shadowOf(a).getNextStartedActivityForResult();
        a.onActivityResult(MealCamera.PICK,Activity.RESULT_CANCELED,null);
        assertTrue(a.sheets.isEmpty());
        click(root,"从相册选择");
        Intent gallery=shadowOf(a).getNextStartedActivityForResult().intent;
        assertEquals(Intent.ACTION_GET_CONTENT,gallery.getAction()); assertEquals("image/*",gallery.getType());
        File file=new File(a.getCacheDir(),"album.jpg"); writePhoto(file);
        Uri uri=Uri.parse("content://media/external/images/media/17");
        byte[] image=java.nio.file.Files.readAllBytes(file.toPath());
        shadowOf(a.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(image));
        a.onActivityResult(MealCamera.PICK,Activity.RESULT_OK,new Intent().setData(uri));
        settle(()->!a.sheets.isEmpty()); assertNull(server.submitted);
        server.timeout=true; server.status="FAILED"; click(sheet(),"确认并识别");
        settle(()->find(root,"重试提交")!=null);
        String id=server.submitted.getString("requestId"); click(root,"重试提交");
        settle(()->find(root,"正在识别中")!=null);
        assertEquals(id,server.submitted.getString("requestId"));
        click(root,"刷新");
        settle(()->find(root,"未能识别餐食")!=null);
        assertTrue(b.meals().isEmpty()); assertTrue(file.exists());
    }
    @Test public void restoredSessionStaysLockedUntilVerified() throws Exception{
        a.logout(false);
        Api restored=new Api(server.server,obj("token","test-session")){
            int attempts;
            @Override Object get(String path) throws Exception{
                if(++attempts==1) throw new IOException();
                return obj("id",72);
            }
            @Override Snapshot load(LocalDate date){return MobileFlowTest.this.server.load(date);}
        };
        org.robolectric.util.ReflectionHelpers.setField(a,"restoring",restored);
        a.verifySession();
        View root=a.findViewById(android.R.id.content);
        assertEquals(Page.VERIFY,a.page); assertNull(a.api);
        settle(()->find(root,"重新连接")!=null);
        a.open(Page.DIET); assertEquals(Page.VERIFY,a.page);
        assertNull(find(root,"拍照识别")); click(root,"重新连接");
        settle(()->a.page==Page.HOME);
        assertSame(restored,a.api); assertEquals("72",str(b.user,"id"));
        a.logout(false); assertEquals(Page.LOGIN,a.page);
    }
}
