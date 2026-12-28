package cn.trainlog.mobile;

import android.widget.*;
import org.json.*;
import java.time.*;
import java.util.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

/** 教练端复用网页版的授权、计划和周任务接口，不在客户端推算完成状态。 */
final class Coach extends Section {
    private static final String ROOT="/coach", INVITES=ROOT+"/invitations", STUDENTS=ROOT+"/students";
    private String filter="";
    JSONObject student;
    private LocalDate week=LocalDate.now().with(DayOfWeek.MONDAY);
    Coach(MainActivity a){super(a);}
    boolean allowed(){return a.api!=null&&"COACH".equals(str(b.user,"role"));}
    private void refresh(){if(a.page==COACH||a.page==INVITATIONS||a.page==STUDENT)a.render(true);}
    private void banner(LinearLayout p,String title,String subtitle){
        LinearLayout block=add(p,col()); surface(block,0xff193c2b,23); pad(block,21,21);
        add(block,text(title,25,PAPER,true)); gap(block,7); add(block,text(subtitle,14,0xffd1e0d2,false)); gap(p,12);
    }
    void show(LinearLayout p){
        if(!allowed())return;
        header(p,"教练工作台","学员管理与训练安排",true,R.drawable.ic_plus,"邀请学员",this::invite);
        banner(p,"本周学员训练","查看完成情况，安排训练计划");
        add(p,button("邀请记录",GREEN,MINT,()->a.push(INVITATIONS)));gap(p,12);
        LinearLayout filters=chips(p); String[] keys={"","UNPLANNED","INACTIVE"}, labels={"全部学员","待安排计划","最近未训练"};
        for(int i=0;i<keys.length;i++){String key=keys[i];chip(filters,labels[i],filter.equals(key),()->{filter=key;refresh();});}
        gap(p,12); LinearLayout result=add(p,col());
        rows(result,STUDENTS+(filter.isEmpty()?"":"?filter="+filter),items->{
            LinearLayout overview=card(result),r=add(overview,row());
            metric(r,"学员人数",""+items.size(),R.drawable.ic_user,GREEN);
            metric(r,"本周完成",fmt(sum(items,"completed"))+"/"+fmt(sum(items,"planned")),R.drawable.ic_check,GREEN);
            gap(result,14);
            if(items.isEmpty()){empty(card(result),"暂无学员","邀请学员后，在这里查看训练进度");return;}
            for(JSONObject item:items){
                LinearLayout box=card(result); int n=item.optInt("completed"),total=item.optInt("planned");
                entry(box,R.drawable.ic_user,GREEN,MINT,name(item),"@"+str(item,"username"),n+" / "+total,null);
                progress(box,total==0?0:(double)n/total,GREEN);gap(box,8);
                add(box,text("最近训练："+(str(item,"lastTrainingDate").isEmpty()?"暂无记录":str(item,"lastTrainingDate")),13,MUTED,false));
                tap(box,()->{student=item;week=LocalDate.now().with(DayOfWeek.MONDAY);a.push(STUDENT);});gap(result,10);
            }
        });
    }
    private void invite(){
        Sheet s=new Sheet("邀请学员"); EditText username=field(s.box,"学员用户名","输入登录用户名","",TEXT);
        s.submit("发送邀请",()->change("POST",INVITES,obj("username",required(username,50)),v->{s.close();a.toast("邀请已发送");refresh();}));s.show();
    }
    void invitations(LinearLayout p){
        header(p,"教练邀请与授权","管理教练关系和资料访问权限",true,R.drawable.ic_refresh,"刷新",this::refresh);
        banner(p,"由你决定授权范围","你可以随时更新权限或解除绑定。");
        LinearLayout result=add(p,col());
        load(result,c->{Object relation=c.get(ROOT+"/relation");return obj("relation",relation,"invitations",c.get(INVITES));},data->{
            JSONObject relation=data.optJSONObject("relation");
            if(relation!=null){
                LinearLayout box=card(result);add(box,text("当前已绑定教练",18,INK,true));gap(box,8);
                add(box,text("训练计划和记录已开放；额外资料可单独授权。",13,MUTED,false));gap(box,12);
                for(String key:new String[]{"dietAccess","bodyMetricsAccess"}){
                    boolean granted=relation.optBoolean(key);
                    entry(box,R.drawable.ic_lock,granted?GREEN:MUTED,granted?MINT:BG,key.equals("dietAccess")?"饮食记录":"身体指标","",granted?"已授权":"未授权",()->{
                        JSONObject next=obj("dietAccess",relation.optBoolean("dietAccess"),"bodyMetricsAccess",relation.optBoolean("bodyMetricsAccess"));set(next,key,!granted);
                        change("PUT",ROOT+"/relations/"+str(relation,"id")+"/permissions",next,v->refresh());
                    });
                }
                add(box,button("解除绑定",RED,BG,()->confirm("解除绑定","解除后教练将立即失去访问权限。","解除",()->change("DELETE",ROOT+"/relations/"+str(relation,"id"),null,v->refresh()))));gap(result,12);
            }
            section(result,allowed()?"发出的邀请":"收到的邀请","",null);
            List<JSONObject> invitations=list(data.optJSONArray("invitations"));
            if(invitations.isEmpty())empty(card(result),"暂无邀请","新的邀请会显示在这里");
            for(JSONObject item:invitations){
                String status=str(item,"status");boolean pending="PENDING".equals(status);
                if(pending)try{pending=LocalDateTime.parse(str(item,"expiresAt")).isAfter(LocalDateTime.now());}catch(Exception ignored){}
                String label=switch(status){case "PENDING"->pending?"待处理":"已过期";case "ACCEPTED"->"已接受";case "REJECTED"->"已拒绝";case "EXPIRED"->"已过期";default->status;};
                LinearLayout box=card(result);
                entry(box,R.drawable.ic_user,GREEN,MINT,allowed()?"学员 #"+str(item,"studentId"):str(item,"coachName"),"截止 "+stamp(item,"expiresAt"),label,null);
                if(!allowed()&&pending&&relation==null){LinearLayout actions=add(box,row());
                    flex(actions,button("拒绝",MUTED,BG,()->decide(item,false)));gap(actions,10);flex(actions,primary("接受邀请",()->decide(item,true)));}
                gap(result,10);
            }
        });
    }
    private void decide(JSONObject item,boolean accept){
        change("POST",INVITES+"/"+str(item,"id")+(accept?"/accept":"/reject"),null,v->{a.toast(accept?"已接受邀请":"已拒绝邀请");refresh();});
    }
    void detail(LinearLayout p){
        if(!allowed()||student==null)return;
        String path=STUDENTS+"/"+str(student,"id"); LocalDate selected=week;
        header(p,name(student)+"的训练","计划与实际完成情况",true,R.drawable.ic_refresh,"刷新",this::refresh);
        LinearLayout bar=card(p),r=add(bar,row());pad(bar,10,8);
        add(r,action(R.drawable.ic_chevron_left,"上一周",()->{week=week.minusWeeks(1);refresh();}),44,44,0);
        flex(r,center(md(selected)+" - "+md(selected.plusDays(6)),15,INK,true));
        add(r,action(R.drawable.ic_chevron_right,"下一周",()->{week=week.plusWeeks(1);refresh();}),44,44,0);gap(p,12);
        LinearLayout result=add(p,col());
        load(result,c->obj("tasks",c.get(path+"/weeks/"+selected),"programs",c.get(path+"/programs"),"records",c.get(path+"/records?from="+selected+"&to="+selected.plusDays(6))),data->{
            List<JSONObject> tasks=list(data.optJSONArray("tasks")),programs=list(data.optJSONArray("programs"));
            LinearLayout stats=card(result),metrics=add(stats,row());
            metric(metrics,"已安排",""+tasks.size(),R.drawable.ic_plan,BLUE);metric(metrics,"已完成",""+completed(tasks),R.drawable.ic_check,GREEN);
            metric(metrics,"缺课",""+tasks.stream().filter(t->"MISSED".equals(str(t,"status"))).count(),R.drawable.ic_clock,ORANGE);
            gap(result,12);LocalDate current=LocalDate.now().with(DayOfWeek.MONDAY);
            if(!selected.isBefore(current)){
                add(result,primary("新建训练计划",()->program(path,selected,null,tasks)));
                section(result,"训练计划管理","",null);
                for(JSONObject plan:programs){boolean self="SELF".equals(str(plan,"source"));
                    if((self&&selected.equals(current))||(!self&&tasks.stream().anyMatch(t->str(t,"programId").equals(str(plan,"id")))))
                        entry(card(result),R.drawable.ic_plan,GREEN,MINT,str(plan,"name"),self?"学员自建":"教练制定","编辑",()->program(path,selected,plan,tasks));
                }
            }
            section(result,"计划与实际","",null);
            if(tasks.isEmpty())empty(card(result),"本周暂无任务","可为学员安排训练计划");
            for(JSONObject task:tasks){
                boolean done=done(task);String status=done?"已完成":"MISSED".equals(str(task,"status"))?"缺课":"待完成";
                LinearLayout box=card(result);entry(box,done?R.drawable.ic_check:R.drawable.ic_workout,done?GREEN:BLUE,done?MINT:LIGHT,taskTitle(task),str(task,"programName"),status,null);
                pair(box,"计划时长",str(task,"targetDuration").isEmpty()?"未设置":str(task,"targetDuration")+" 分钟");
                if(done)pair(box,"实际时长",str(task,"actualDuration")+" 分钟");
                if(!str(task,"note").isEmpty())add(box,text(str(task,"note"),13,MUTED,false));
                if(!done&&!task.isNull("coachRelationId")&&task.isNull("programId"))add(box,link("移除任务",()->confirm("移除训练任务",taskTitle(task),"移除",()->change("DELETE",path+"/tasks/"+str(task,"id"),null,v->refresh()))));
                gap(result,10);
            }
            section(result,"实际训练记录","",null);
            List<JSONObject> records=list(data.optJSONArray("records"));
            if(records.isEmpty())empty(card(result),"暂无训练记录","学员完成训练后自动同步");
            for(JSONObject record:records){entry(card(result),R.drawable.ic_workout,BLUE,LIGHT,str(record,"title"),str(record,"trainingDate"),str(record,"durationMinutes")+" 分钟",null);gap(result,8);}
        });
    }
    private void program(String path,LocalDate selected,JSONObject plan,List<JSONObject> weekly){
        boolean self=plan!=null&&"SELF".equals(str(plan,"source"));
        Sheet sheet=new Sheet(plan==null?"发布训练计划":"编辑训练计划");LinearLayout p=sheet.box;
        EditText name=field(p,"计划名称","例如 每周四练",str(plan,"name"),TEXT);
        String[] goal={str(plan,"goal").isEmpty()?"MAINTAIN":str(plan,"goal")};label(p,"训练目标");choices(p,new String[]{"维持","增肌","减脂"},new String[]{"MAINTAIN","BULK","CUT"},goal);
        EditText desc=field(p,"计划说明","选填",str(plan,"description"),TEXT);
        label(p,self?"长期训练项目（已完成项目保留）":md(selected)+"当周训练项目");
        List<JSONObject> editable=new ArrayList<>();
        if(plan!=null){List<JSONObject> source=self?list(plan.optJSONArray("items")):on(weekly,"programId",str(plan,"id"));
            for(JSONObject item:source){boolean locked=self?weekly.stream().anyMatch(t->str(t,"programItemId").equals(str(item,"id"))&&done(t)):done(item);
                if(!locked)editable.add(parse(item.toString()));}}
        if(editable.isEmpty()&&plan==null)editable.add(item(Sport.CHEST));
        LinearLayout entries=add(p,col());Runnable redraw=new Runnable(){public void run(){
            entries.removeAllViews();for(JSONObject task:editable){
                LinearLayout box=card(entries);surface(box,BG,15);pad(box,12,12);
                entry(box,R.drawable.ic_workout,BLUE,LIGHT,taskTitle(task),str(task,"note"),"修改",()->editTask(task,selected,self,this));
                add(box,link("移除",()->{editable.remove(task);run();}));gap(entries,8);
            }
        }};redraw.run();
        add(p,button("添加训练项目",BLUE,LIGHT,()->{if(editable.size()>=30){a.toast("最多添加 30 项");return;}JSONObject task=item(Sport.CHEST);editable.add(task);redraw.run();editTask(task,selected,self,redraw);}));
        sheet.submit("保存训练计划",()->{
            if(editable.isEmpty()&&plan==null){a.toast("请添加训练项目");return;}
            JSONArray tasks=new JSONArray();for(JSONObject t:editable)tasks.put(obj("id",t.opt("id"),"category",t.opt("category"),"type",t.opt("type"),"goal",self?t.opt("goal"):null,"scheduledDate",self?null:t.opt("scheduledDate"),"targetDuration",self?null:t.opt("targetDuration"),"targetDistance",self?null:t.opt("targetDistance"),"note",t.opt("note")));
            JSONObject payload=obj("name",required(name,50),"goal",goal[0],"description",value(desc),"weekStart",selected.toString(),"version",plan==null?null:plan.opt("version"),"tasks",tasks);
            change(plan==null?"POST":"PUT",path+"/programs"+(plan==null?"":"/"+str(plan,"id")),payload,v->{sheet.close();a.toast("训练计划已保存");refresh();});
        });sheet.show();
    }
    private void editTask(JSONObject task,LocalDate selected,boolean self,Runnable updated){
        Sheet s=new Sheet("训练项目");String[] type={str(task,"type")}, category={str(task,"category")};
        label(s.box,"训练项目");LinearLayout pick=chips(s.box);
        Runnable reselect=new Runnable(){public void run(){pick.removeAllViews();
            for(Sport sport:Sport.values())chip(pick,sport.label,sport.name().equals(type[0]),()->{type[0]=sport.name();category[0]=sport.category();run();});
            for(String key:new String[]{"STRENGTH","CARDIO"})chip(pick,"CARDIO".equals(key)?"任意有氧":"任意力量",type[0].isEmpty()&&key.equals(category[0]),()->{type[0]="";category[0]=key;run();});
        }};reselect.run();
        String[] date={str(task,"scheduledDate")},goal={str(task,"goal")};EditText duration=null,distance=null;
        if(self){label(s.box,"阶段目标");choices(s.box,new String[]{"未指定","增肌","减脂"},new String[]{"","BULK","CUT"},goal);}
        else{label(s.box,"安排日期");String[] names=new String[8],keys=new String[8];names[0]="本周内";keys[0]="";for(int i=1;i<8;i++){names[i]="周"+WEEK[i-1];keys[i]=selected.plusDays(i-1).toString();}choices(s.box,names,keys,date);
            duration=field(s.box,"目标时长（分钟）","选填",str(task,"targetDuration"),NUMBER);distance=field(s.box,"目标距离（公里，仅有氧）","选填",str(task,"targetDistance"),DECIMAL);}
        EditText note=field(s.box,"训练要求","选填",str(task,"note"),TEXT);EditText minutes=duration,km=distance;
        s.submit("确定",()->{
            set(task,"category",category[0]);set(task,"type",type[0].isEmpty()?JSONObject.NULL:type[0]);set(task,"note",value(note));
            set(task,"scheduledDate",date[0].isEmpty()?JSONObject.NULL:date[0]);set(task,"goal",goal[0].isEmpty()?JSONObject.NULL:goal[0]);
            if(!self){set(task,"targetDuration",value(minutes).isEmpty()?JSONObject.NULL:(int)number(minutes,1,1440,true));set(task,"targetDistance",!"CARDIO".equals(category[0])||value(km).isEmpty()?JSONObject.NULL:number(km,0,9999.99,true));}
            s.close();updated.run();
        });s.show();
    }
}
