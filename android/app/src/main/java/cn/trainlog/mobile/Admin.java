package cn.trainlog.mobile;

import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.time.LocalDate;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Admin extends Section {
    private static final String USERS="/admin/users",MOVES="/admin/exercises",TASKS="/admin/recognition-failures";
    private int tab,page=1;
    private boolean successes;
    private String query="";
    Admin(MainActivity a){super(a);}
    boolean allowed(){return a.api!=null&&"ADMIN".equals(str(b.user,"role"));}
    void show(LinearLayout p){
        if(!allowed())return;
        header(p,"管理中心","TrainLog 管理员",true,R.drawable.ic_refresh,"刷新",()->a.render(true));
        String[] labels={"用户","动作","识别任务","日志"};
        LinearLayout tabs=chips(p);
        for(int i=0;i<labels.length;i++){
            int n=i;chip(tabs,labels[i],tab==i,()->{tab=n;a.render(false);});
        }
        gap(p,15);
        switch(tab){
            case 0 -> users(p);
            case 1 -> exercises(p);
            case 2 -> tasks(p);
            default -> metrics(p);
        }
    }
    private void saved(Sheet sheet){
        if(sheet!=null)sheet.close();
        a.toast("已更新");
        if(a.page==ADMIN&&allowed())a.render(true);
    }
    private void users(LinearLayout p){
        LinearLayout r=add(p,row());
        EditText q=flex(r,input("搜索用户名或昵称",query,TEXT));surface(q,PAPER,14);gap(r,8);
        add(r,primary("搜索",()->{query=value(q);a.render(false);}),AUTO,AUTO,0);
        gap(p,12);LinearLayout box=add(p,col());
        rows(box,USERS+"?keyword="+Uri.encode(query),items->{
            if(items.isEmpty())blank(box,"没有匹配的用户");
            else paged(box,items,0,false);
        });
    }
    private void paged(LinearLayout box,List<JSONObject> items,int start,boolean moves){
        int end=Math.min(items.size(),start+20);
        LinearLayout card=card(box);pad(card,13,5);
        for(JSONObject item:items.subList(start,end)){
            if(card.getChildCount()>0)line(card);
            if(moves){
                entry(card,R.drawable.ic_workout,BLUE,LIGHT,str(item,"name"),str(item,"equipment"),
                    str(item,"videoUrl").isEmpty()?"无视频":"有视频",()->editExercise(item));
            }else{
                boolean enabled=item.optInt("enabled")==1;
                entry(card,R.drawable.ic_user,enabled?BLUE:RED,enabled?LIGHT:WARM,name(item),"@"+str(item,"username"),
                    !enabled?"已禁用":"ADMIN".equals(str(item,"role"))?"管理员":"正常",()->manage(item));
            }
        }
        if(end<items.size()){
            TextView load=add(box,link("查看更多  "+end+" / "+items.size(),()->{}));
            tap(load,()->{box.removeView(load);paged(box,items,end,moves);});
        }
    }
    private void manage(JSONObject user){
        String id=str(user,"id"),url=USERS+"/"+id;
        Sheet sheet=new Sheet(name(user));LinearLayout p=sheet.box;
        pair(p,"账号","@"+str(user,"username"));pair(p,"最近登录",stamp(user,"lastLoginAt"));
        if(!id.equals(str(b.user,"id"))&&!"ADMIN".equals(str(user,"role"))){
            boolean enabled=user.optInt("enabled")==1;
            String action=enabled?"禁用账号":"启用账号";
            add(p,button(action,enabled?RED:BLUE,BG,()->confirm(action,"确认操作账号 @"+str(user,"username")+" 吗？","确认",
                ()->change("PUT",url+"/enabled?enabled="+!enabled,null,v->saved(sheet)))));
            add(p,link("重置密码",()->{
                Sheet s=new Sheet("重置密码"); EditText first=field(s.box,"新密码","8 至 64 位，含字母和数字","",PASS);
                EditText repeat=field(s.box,"确认密码","再次输入密码","",PASS);
                s.submit("确认重置",()->{
                    if(a.account.checkPassword(first.getText().toString(),repeat))confirm("重置密码","确认重置 @"+str(user,"username")+" 的密码？","重置",()->
                        change("PUT",url+"/password",obj("newPassword",first.getText().toString()),v->{s.close();saved(sheet);}));
                });s.show();
            }));
            if(enabled&&!"COACH".equals(str(user,"role")))add(p,link("授予管理员权限",()->confirm("授予管理员权限",
                "此操作将允许 @"+str(user,"username")+" 管理用户和系统数据。","确认授权",()->
                    change("PUT",url+"/admin",null,v->saved(sheet)))));
        }
        gap(p,8);add(p,button("代传餐食照片",GREEN,MINT,()->{
            Sheet s=new Sheet("为 "+name(user)+" 记录饮食");
            LocalDate[] date={LocalDate.now()};
            TextView day=add(s.box,link(day(date[0]),()->{}));
            tap(day,()->pickDate(date[0],d->{date[0]=d;day.setText(day(d));}));
            Meal[] meal=a.diet.mealChoices(s.box,null);
            s.submit("选图并提交识别",()->a.files.meal(TASKS+"/upload?userId="+id+"&eatenDate="+date[0]+"&mealType="+meal[0].name(),
                task->{s.close();sheet.close();a.toast("识别任务已提交");}));
            s.show();
        }));sheet.show();
    }
    private void exercises(LinearLayout p){
        LinearLayout r=add(p,row()); EditText q=flex(r,input("搜索动作","",TEXT));surface(q,PAPER,14);
        gap(r,8);add(r,primary("新增",()->editExercise(null)),AUTO,AUTO,0);
        gap(p,12);LinearLayout box=add(p,col());
        rows(box,MOVES,items->{
            Runnable render=()->{
                box.removeAllViews();List<JSONObject> filtered=new ArrayList<>();
                for(JSONObject item:items)if(str(item,"name").contains(value(q)))filtered.add(item);
                if(filtered.isEmpty())blank(box,"暂无匹配动作");else paged(box,filtered,0,true);
            };Training.watch(q,render);render.run();
        });
    }
    private void editExercise(JSONObject old){
        Sheet s=new Sheet(old==null?"新增动作":"编辑动作");LinearLayout p=s.box;
        EditText title=field(p,"动作名称","请输入名称",str(old,"name"),TEXT);
        String[] group={old==null?"CHEST":str(old,"muscleGroup")},level={old==null?"BEGINNER":str(old,"difficulty")};
        label(p,"目标肌群");choices(p,new String[]{"胸部","肩部","背部","手臂","核心","臀部","腿部","有氧"},
            new String[]{"CHEST","SHOULDER","BACK","ARM","CORE","HIPS","LEG","CARDIO"},group);
        label(p,"难度");choices(p,new String[]{"入门","进阶","高级"},new String[]{"BEGINNER","INTERMEDIATE","ADVANCED"},level);
        EditText equipment=field(p,"器械","例如  哑铃",str(old,"equipment"),TEXT);
        EditText desc=field(p,"动作描述","动作说明",str(old,"description"),TEXT);
        EditText tips=field(p,"训练要点","动作细节",str(old,"tips"),TEXT);
        desc.setSingleLine(false);tips.setSingleLine(false);
        EditText video=field(p,"视频地址","选填",str(old,"videoUrl"),TEXT);
        add(p,link("上传教学视频",()->a.files.video(video::setText)));
        String path=old==null?MOVES:MOVES+"/"+str(old,"id");
        s.submit("保存动作",()->change(old==null?"POST":"PUT",path,obj("name",required(title,80),"muscleGroup",group[0],
            "category","CARDIO".equals(group[0])?"CARDIO":"STRENGTH","difficulty",level[0],"equipment",value(equipment),
            "description",value(desc),"tips",value(tips),"videoUrl",value(video),"coverUrl",str(old,"coverUrl")),v->saved(s)));
        if(old!=null)add(p,button("删除动作",RED,PAPER,()->confirm("删除动作",str(old,"name"),"删除",()->change("DELETE",path,null,v->saved(s)))));
        s.show();
    }
    private void tasks(LinearLayout p){
        LinearLayout stats=add(p,col());
        fetch(stats,TASKS+"/queue",o->{
            LinearLayout card=card(stats),r=add(card,row());
            metric(r,"待提交",str(o,"pending"),R.drawable.ic_clock,ORANGE);
            metric(r,"排队中",str(o,"queued"),R.drawable.ic_plan,BLUE);
            metric(r,"识别中",str(o,"processing"),R.drawable.ic_camera,GREEN);
        });
        section(p,successes?"成功记录":"失败记录",successes?"查看失败":"查看成功",()->{successes=!successes;page=1;a.render(false);});
        LinearLayout box=add(p,col());
        fetch(box,TASKS+(successes?"/successes":"")+"?page="+page,data->{
            List<JSONObject> items=list(data.optJSONArray("items"));
            if(items.isEmpty())blank(box,"暂无记录");
            for(JSONObject task:items){
                LinearLayout card=card(box);
                pair(card,"账号 #"+str(task,"userId"),stamp(task,"updatedAt"));
                String meal=switch(str(task,"mealType")){case "BREAKFAST"->"早餐";case "LUNCH"->"午餐";default->"晚餐";};
                add(card,text(meal+"   ·   尝试 "+task.optInt("attemptCount")+" 次",14,MUTED,false));
                if(!successes){
                    gap(card,6);add(card,text(str(task,"errorMessage"),13,RED,false));
                    if(task.optBoolean("retryable"))add(card,link("重新识别",()->confirm("重新识别","为账号 #"+str(task,"userId")+" 重试此任务？","重试",()->
                        change("POST",TASKS+"/"+Uri.encode(str(task,"taskId"))+"/retry?manualRetries="+task.optInt("manualRetries"),null,v->saved(null)))));
                }else pair(card,"饮食记录","#"+str(task,"recordId"));
                gap(box,10);
            }
            LinearLayout r=add(box,row());
            if(page>1)flex(r,link("上一页",()->{page--;a.render(false);}));
            if(page<data.optInt("totalPages"))flex(r,link("下一页",()->{page++;a.render(false);}));
        });
    }
    private void metrics(LinearLayout p){
        LinearLayout box=add(p,col());
        fetch(box,"/admin/operation-logs/metrics",v->{
            LinearLayout card=card(box);add(card,text("操作日志",18,INK,true));gap(card,12);
            pair(card,"已提交",str(v,"submitted"));pair(card,"已保存",str(v,"persisted"));pair(card,"拒绝",str(v,"rejected"));
            pair(card,"写入失败",str(v,"writeFailed"));pair(card,"工作线程",str(v,"active"));
            pair(card,"队列占用",str(v,"queued")+" / "+str(v,"queueCapacity"));
            progress(card,v.optDouble("queued",0)/Math.max(1,v.optInt("queueCapacity")),BLUE);
        });
    }
}
