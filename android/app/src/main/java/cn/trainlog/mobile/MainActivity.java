package cn.trainlog.mobile;

import android.app.*;
import android.os.*;
import android.content.Intent;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static cn.trainlog.mobile.Ui.*;
import static cn.trainlog.mobile.Logbook.*;

public final class MainActivity extends Activity {
    enum Page { HOME, TRAIN, DIET, ME, LIBRARY, PLAN, HISTORY, WORKOUT, LOGIN, AWARDS, VERIFY, INSIGHTS, TREND, INBOX, CHAT, ASSISTANT, ATLAS, ADMIN, COACH, INVITATIONS, STUDENT }
    Logbook book;
    Api api;
    private Ui ui;
    Dashboard dashboard;
    RecordHistory history;
    Training workouts;
    Account account;
    Diet diet;
    Insights insights;
    Community community;
    Attachments files;
    Admin admin;
    Atlas atlas;
    Coach coach;
    MobileDock dock;
    LinearLayout toolbar,composer;
    boolean foreground;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    final Handler main=new Handler(Looper.getMainLooper());
    private LinearLayout root,nav;
    ScrollView scroll;
    private ProgressBar progress;
    private final Deque<Page> stack=new ArrayDeque<>();
    Page page=Page.LOGIN;
    private Api restoring;
    private Page resumePage=Page.HOME;
    private String verifyError="";
    private boolean busy;
    final Set<Dialog> sheets=new HashSet<>();
    private int revision;
    private String issue="";
    private final Runnable calorieRefresh=()->{if(api!=null&&foreground&&sheets.isEmpty())sync();else scheduleCalories();};
    private void scheduleCalories(){main.removeCallbacks(calorieRefresh);if(api!=null&&foreground&&book.training.stream().anyMatch(RecordHistory::pending))main.postDelayed(calorieRefresh,3500);}
    private LocalDate lastDate=LocalDate.now();

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        book=new Logbook(this);
        restoring=Api.restore(book);
        ui=new Ui(this);
        dashboard=new Dashboard(this); history=new RecordHistory(this); workouts=new Training(this); account=new Account(this); diet=new Diet(this);
        insights=new Insights(this); files=new Attachments(this); admin=new Admin(this);
        atlas=new Atlas(this); community=new Community(this); coach=new Coach(this); dock=new MobileDock(this);
        root=ui.col();
        root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        if(Build.VERSION.SDK_INT>=30) root.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(in.left,in.top,in.right,in.bottom); return i;
        });
        progress=ui.add(root,new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal),FULL,3,0);
        progress.setIndeterminate(true); progress.setVisibility(View.INVISIBLE);
        toolbar=ui.add(root,ui.col());
        scroll=ui.add(root,new ScrollView(this),FULL,0,1);
        scroll.setVerticalScrollBarEnabled(false); scroll.setFillViewport(true);
        composer=ui.add(root,ui.col());
        nav=ui.add(root,ui.row());
        nav.setBackgroundColor(BG);
        setContentView(root);
        if(state!=null && restoring!=null){
            book.date=LocalDate.parse(state.getString("date",lastDate.toString()));
            resumePage=Page.valueOf(state.getString("page","HOME"));
            diet.camera.restore(state);
            if(resumePage==Page.CHAT) resumePage=Page.INBOX;
            if(resumePage==Page.TREND) resumePage=Page.INSIGHTS;
        }
        if(restoring==null) render(false); else verifySession();
    }
    void verifySession(){
        Api target=restoring;
        int request=++revision;
        verifyError=""; render(false);
        execute(()->{
            JSONObject profile=(JSONObject)target.get("/auth/me");
            if(profile==null || str(profile,"id").isEmpty()) throw new Api.Error("请重新登录",true);
            return profile;
        },profile->{
            if(request!=revision||target!=restoring) return;
            activate(target,profile,resumePage);
        },err->{
            if(request!=revision||target!=restoring||expired(err)) return;
            verifyError=message(err); render(false);
        });
    }
    private void verifyView(LinearLayout p){
        ui.gap(p,82);
        ui.add(p,ui.center("TrainLog",30,BLUE,true)); ui.gap(p,22);
        if(verifyError.isEmpty()){
            ui.add(p,new ProgressBar(this),FULL,34,0); ui.gap(p,14);
            ui.add(p,ui.center("正在验证登录状态…",15,MUTED,false));
        }else{
            ui.add(p,ui.center(verifyError,15,MUTED,false)); ui.gap(p,20);
            ui.add(p,ui.primary("重新连接",this::verifySession));
            ui.add(p,ui.link("返回登录",()->logout(false)));
        }
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("date",book.date.toString()); out.putString("page",(page==Page.VERIFY?resumePage:page).name());
        diet.camera.save(out);
        super.onSaveInstanceState(out);
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        diet.camera.result(code,result,data); files.result(code,result,data);
    }
    @Override protected void onResume(){
        super.onResume();
        foreground=true; if(page==Page.HISTORY)history.refresh(); community.resume(); diet.camera.resume();
        if(api==null) return;
        scheduleCalories();if(page==Page.HOME)dashboard.refreshNotices();
        LocalDate now=LocalDate.now();
        if(!now.equals(lastDate)){
            if(book.date.equals(lastDate)&&page!=Page.WORKOUT) choose(now);
            lastDate=now;
        }
    }
    @Override protected void onPause(){
        foreground=false; dashboard.pauseNotices(); main.removeCallbacks(calorieRefresh); history.detach(); community.pause(); diet.camera.pause(); super.onPause();
    }
    @Override protected void onDestroy(){
        community.detach(); io.shutdownNow(); main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
    void toast(String msg){ Toast.makeText(this,msg,Toast.LENGTH_SHORT).show(); }
    void hideKeyboard(){
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        root.clearFocus();
    }
    void choose(LocalDate d){
        book.date=d;
        if(api!=null){
            book.food.clear();
            book.training.removeIf(row->{
                LocalDate when=LocalDate.parse(str(row,"trainingDate"));
                return when.isBefore(book.monday())||when.isAfter(book.monday().plusDays(6));
            });
            book.weekly.clear();
        }
        render(false); sync();
    }
    void push(Page target){ if(target!=page) stack.push(page); show(target); }
    void open(Page target){ stack.clear(); show(target); }
    private void show(Page target){
        hideKeyboard(); page=target; render(false);
        View pageContainer=scroll.getChildAt(0);
        pageContainer.setTranslationY(ui.dp(7));
        pageContainer.animate().translationY(0).setDuration(180).start();
    }
    void back(){
        if(api==null){
            if(page!=Page.LOGIN || !account.backToLogin()) finish();
        }
        else if(!stack.isEmpty()) show(stack.pop());
        else if(page!=Page.HOME) open(Page.HOME);
        else finish();
    }
    @Override public void onBackPressed(){ back(); }
    void render(boolean keep){
        if(api==null){
            stack.clear();
            page=restoring==null?Page.LOGIN:Page.VERIFY;
        }
        if(page==Page.ADMIN&&!admin.allowed()) page=Page.ME;
        if((page==Page.COACH||page==Page.STUDENT)&&!coach.allowed()) page=Page.ME;
        if(page==Page.STUDENT&&coach.student==null) page=Page.COACH;
        if(page==Page.CHAT && community.peer==null) page=Page.INBOX;
        if(page==Page.TREND && insights.move==null) page=Page.INSIGHTS;
        community.detach(); history.detach(); dashboard.pauseNotices();
        toolbar.removeAllViews(); composer.removeAllViews();
        int y=keep?scroll.getScrollY():0;
        scroll.removeAllViews();
        LinearLayout body=new LinearLayout(this){
            @Override protected void onMeasure(int width,int height){
                int available=Math.min(MeasureSpec.getSize(width),ui.dp(640));
                super.onMeasure(MeasureSpec.makeMeasureSpec(available,MeasureSpec.EXACTLY),height);
            }
        };
        body.setOrientation(LinearLayout.VERTICAL);
        int edge=getResources().getConfiguration().screenWidthDp<360?15:20;
        body.setPadding(ui.dp(edge),ui.dp(17),ui.dp(edge),ui.dp(34));
        scroll.addView(body,new FrameLayout.LayoutParams(FULL,AUTO,Gravity.CENTER_HORIZONTAL));
        if(!issue.isEmpty() && page!=Page.LOGIN){
            ui.add(body,ui.button(issue+"  ·  重试",RED,0xffffe9ec,this::sync)); ui.gap(body,14);
        }
        switch(page){
            case HOME -> dashboard.home(body);
            case TRAIN -> dashboard.train(body);
            case PLAN -> dashboard.plans(body);
            case HISTORY -> history.show(body);
            case WORKOUT -> workouts.editor(body);
            case LIBRARY -> workouts.library(body);
            case DIET -> diet.show(body);
            case ME -> account.me(body);
            case LOGIN -> account.login(body);
            case VERIFY -> verifyView(body);
            case AWARDS -> account.awards(body);
            case INSIGHTS -> insights.show(body);
            case TREND -> insights.trend(body);
            case INBOX -> community.inbox(body);
            case CHAT, ASSISTANT -> community.thread(body,page==Page.ASSISTANT);
            case ADMIN -> admin.show(body);
            case ATLAS -> atlas.show(body);
            case COACH -> coach.show(body);
            case INVITATIONS -> coach.invitations(body);
            case STUDENT -> coach.detail(body);
        }
        scroll.scrollTo(0,0);
        if(y>0) body.post(()->{ if(body.getParent()==scroll) scroll.scrollTo(0,y); });
        nav.removeAllViews();
        nav.setVisibility(api!=null&&page!=Page.WORKOUT&&page!=Page.CHAT&&page!=Page.ASSISTANT?View.VISIBLE:View.GONE);
        if(nav.getVisibility()==View.VISIBLE) dock.show(nav);
    }
    void quick(){
        if(api==null) return;
        Ui.Sheet sheet=ui.new Sheet("快速记录");
        boolean has=book.draft().length()>0;
        ui.entry(sheet.box,R.drawable.ic_workout,BLUE,LIGHT,has?"继续训练":"记录训练","动作、重量、次数与组间休息","",()->{
            sheet.close(); workouts.start(null);
        });
        ui.entry(sheet.box,R.drawable.ic_history,BLUE,LIGHT,"快速记录训练","独立记录一个训练动作","",()->{sheet.close();workouts.quickRecord(null);});
        ui.entry(sheet.box,R.drawable.ic_nutrition,GREEN,MINT,"记录饮食","热量与三大营养素","",()->{
            sheet.close(); diet.edit(null,null);
        });
        ui.entry(sheet.box,R.drawable.ic_camera,BLUE,LIGHT,"拍照识别","拍摄餐食，估算热量和营养素","",()->{
            sheet.close(); open(Page.DIET); diet.camera.start(true,null);
        });
        sheet.show();
    }
    void sync(){
        if(api==null) return;
        Api target=api;
        LocalDate date=book.date;
        int request=++revision;
        progress.setVisibility(View.VISIBLE);
        execute(()->target.load(date),snapshot->{
            if(request!=revision||api!=target) return;
            progress.setVisibility(View.INVISIBLE);
            boolean celebrate=book.awards.size()>0 && page!=Page.WORKOUT && sheets.isEmpty();
            Set<String> previous=new HashSet<>();
            for(JSONObject badge:book.awards) if(badge.optBoolean("unlocked")) previous.add(str(badge,"code"));
            snapshot.install(book); issue="";scheduleCalories();
            if(page==Page.ADMIN&&!admin.allowed()) open(Page.ME);
            if(celebrate) for(JSONObject badge:book.awards){
                if(badge.optBoolean("unlocked")&&!previous.contains(str(badge,"code"))){
                    account.celebrate(badge); break;
                }
            }
            if(page.ordinal()<=Page.AWARDS.ordinal() && page!=Page.WORKOUT && page!=Page.LOGIN && page!=Page.LIBRARY && page!=Page.HISTORY) render(true);
        },err->{
            if(request!=revision||api!=target) return;
            progress.setVisibility(View.INVISIBLE);
            if(expired(err)) return;
            issue="同步未完成";
            toast(message(err));
            if(page.ordinal()<=Page.AWARDS.ordinal() && page!=Page.WORKOUT && page!=Page.LOGIN && page!=Page.LIBRARY && page!=Page.HISTORY) render(true);
        });
    }
    boolean expired(Exception err){
        if(err instanceof Api.Error e && e.expired){
            logout(false); toast("登录已过期，请重新登录"); return true;
        }
        return false;
    }
    void logout(boolean remote){
        Api old=api; api=null; restoring=null; revision++; issue="";main.removeCallbacks(calorieRefresh);
        diet.camera.reset(); community.detach(); dashboard.pauseNotices(); workouts.clearTimers(); files.reset();
        community=new Community(this); insights=new Insights(this); admin=new Admin(this); atlas=new Atlas(this); coach=new Coach(this);
        workouts=new Training(this); history=new RecordHistory(this); dashboard=new Dashboard(this);
        for(Dialog sheet:new ArrayList<>(sheets)) sheet.dismiss();
        sheets.clear();
        progress.setVisibility(View.INVISIBLE);
        Api.forget(book.local);
        book.clearAccount(); open(Page.LOGIN);
        if(remote && old!=null) execute(()->old.call("POST","/auth/logout",null),v->{},e->toast("本机已退出，服务端未能注销"));
    }
    void signedIn(Api client,JSONObject profile){
        if(client.token.isEmpty() || str(profile,"id").isEmpty()) return;
        try{ client.remember(book.local); }catch(Exception e){ Api.forget(book.local); toast("此设备仅保持本次登录"); }
        activate(client,profile,Page.HOME);
    }
    private void activate(Api client,JSONObject profile,Page target){
        restoring=null;
        api=client; book.login(client.server,profile);
        if(target==Page.LOGIN || target==Page.VERIFY || (target==Page.WORKOUT && book.draft().length()==0)) target=Page.HOME;
        open(target); diet.camera.authenticated(); sync();
    }
    void save(String path,String method,JSONObject data,Runnable success){
        if(busy || api==null) return;
        Api target=api;
        busy=true;
        Dialog wait=new AlertDialog.Builder(this).setMessage("正在保存…").setCancelable(false).show();
        sheets.add(wait);
        wait.setOnDismissListener(d->sheets.remove(wait));
        execute(()->target.call(method,path,data),result->{
            busy=false; wait.dismiss();
            if(api!=target) return;
            if(PROFILE.equals(path) && result instanceof JSONObject o) book.user=o;
            success.run();
            if(api==target) sync();
        },err->{
            busy=false; wait.dismiss();
            if(api==target && !expired(err)) toast(message(err));
        });
    }
    String message(Exception e){
        if(e instanceof Api.Error) return e.getMessage();
        if(e instanceof javax.net.ssl.SSLException) return "无法验证服务器证书，请核对地址";
        if(e instanceof java.io.IOException) return "连接失败，请检查网络和服务地址";
        return "服务数据异常，请稍后重试";
    }
    <T> void execute(Callable<T> task,Consumer<T> success,Consumer<Exception> error){
        io.execute(()->{
            try{
                T value=task.call();
                main.post(()->{ if(!isDestroyed()&&!isFinishing()) success.accept(value); });
            }catch(Exception e){
                main.post(()->{ if(!isDestroyed()&&!isFinishing()) error.accept(e); });
            }
        });
    }
}
