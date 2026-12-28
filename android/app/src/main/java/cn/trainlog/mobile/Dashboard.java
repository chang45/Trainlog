package cn.trainlog.mobile;

import android.app.AlertDialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Dashboard extends Section {
    private String selectedPlanId="";
    private int unreadNotices;private long lastNoticeSync;private boolean noticeLoading;private TextView noticeBadge;
    private final Runnable noticePoll=this::refreshNotices;
    void pauseNotices(){a.main.removeCallbacks(noticePoll);}
    void refreshNotices(){
        pauseNotices();if(a.page!=HOME||!a.foreground||a.api==null||noticeBadge==null)return;
        if(!noticeLoading){noticeLoading=true;long now=android.os.SystemClock.elapsedRealtime();boolean sync=lastNoticeSync==0||now-lastNoticeSync>=60000;
            request(c->{if(sync)c.call("POST","/workouts/notifications/sync",null);return c.get("/workouts/notifications/unread");},value->{noticeLoading=false;if(sync)lastNoticeSync=now;if(value instanceof Number n)unreadNotices=Math.max(0,n.intValue());drawBadge();},e->{noticeLoading=false;});}
        a.main.postDelayed(noticePoll,30000);
    }
    private void drawBadge(){if(noticeBadge==null)return;noticeBadge.setText(unreadNotices>99?"99+":String.valueOf(unreadNotices));noticeBadge.setVisibility(unreadNotices>0?View.VISIBLE:View.GONE);}
    private void homeTap(View v,Runnable action){tap(v,action);v.setOnTouchListener((view,event)->{int type=event.getActionMasked();if(type==MotionEvent.ACTION_DOWN)view.animate().scaleX(.97f).scaleY(.97f).setDuration(100).start();else if(type==MotionEvent.ACTION_UP||type==MotionEvent.ACTION_CANCEL)view.animate().scaleX(1).scaleY(1).setDuration(130).start();return false;});}
    private JSONObject selectedPlan(){for(JSONObject plan:b.plans)if(str(plan,"id").equals(selectedPlanId))return plan;JSONObject active=b.active();return active.length()>0?active:b.plans.isEmpty()?obj():b.plans.get(0);}
    private List<JSONObject> selectedTasks(JSONObject selected){
        boolean coach="COACH".equals(str(selected,"source")),snapshot=coach||b.monday().isBefore(LocalDate.now().with(java.time.DayOfWeek.MONDAY));
        List<JSONObject> rows=new ArrayList<>();String id=str(selected,"id");
        for(JSONObject task:b.weekly)if(str(task,"programId").equals(id)||((selected.optBoolean("active")||coach||selected.length()==0)&&!task.isNull("coachRelationId")))rows.add(task);
        if(snapshot||selected.length()==0)return rows;
        List<JSONObject> merged=new ArrayList<>();Set<String> included=new HashSet<>();
        for(JSONObject template:list(selected.optJSONArray("items"))){JSONObject item=parse(template.toString());for(JSONObject task:rows)if(!str(template,"id").isEmpty()&&str(task,"programId").equals(id)&&str(task,"programItemId").equals(str(template,"id"))){for(String key:new String[]{"recordId","status","actualDuration","actualCalories","trainingDate","scheduledDate"})if(!task.isNull(key))set(item,key,task.opt(key));included.add(str(task,"id"));break;}merged.add(item);}
        for(JSONObject task:rows)if(!included.contains(str(task,"id")))merged.add(task);
        if(selected.optBoolean("active")&&b.weekly.isEmpty())return b.tasks();return merged;
    }
    Dashboard(MainActivity a){ super(a); }
    void home(LinearLayout p){
        LinearLayout h=add(p,row());
        ImageView logo=add(h,new ImageView(a),39,39,0);
        surface(logo,BLUE,13); logo.setImageResource(R.drawable.mark);
        logo.setScaleX(1.05f); logo.setScaleY(1.05f);
        gap(h,10);
        TextView brand=flex(h,one("TrainLog",25,INK,true));
        brand.setLetterSpacing(-.04f);
        FrameLayout notice=add(h,new FrameLayout(a),48,48,0);ImageView bell=action(R.drawable.ic_bell,"消息通知",()->a.community.openTab(2));notice.addView(bell,new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.CENTER));
        noticeBadge=center("",10,PAPER,true);surface(noticeBadge,RED,10);pad(noticeBadge,4,2);noticeBadge.setMinWidth(dp(18));notice.addView(noticeBadge,new FrameLayout.LayoutParams(AUTO,dp(18),Gravity.TOP|Gravity.END));drawBadge();notice.post(this::refreshNotices);
        gap(h,6);add(h,action(R.drawable.ic_user,"个人中心",()->a.open(ME)),44,44,0);
        gap(p,20);
        LinearLayout heading=add(p,row());LinearLayout greeting=flex(heading,col());
        String nickname=Section.name(b.user);
        add(greeting,one(b.date.equals(LocalDate.now())?"今日训练概览":"训练概览",25,INK,true));
        if(!nickname.isEmpty()){gap(greeting,4);add(greeting,one(nickname+"，记录每一次进步",13,MUTED,false));}
        TextView date=add(heading,link(md(b.date),()->pickDate(b.date,a::choose)),AUTO,AUTO,0);
        date.setTextColor(BLUE);surface(date,LIGHT,12);
        gap(p,14);
        LinearLayout weekCard=card(p);pad(weekCard,7,7);
        LinearLayout week=add(weekCard,row());
        LocalDate now=LocalDate.now();
        for(int i=0;i<7;i++){
            LocalDate d=b.monday().plusDays(i);
            boolean selected=d.equals(b.date);
            LinearLayout cell=flex(week,col()); cell.setGravity(Gravity.CENTER);
            if(selected) surface(cell,BLUE,17);
            pad(cell,0,8);
            add(cell,center(WEEK[i],12,selected?0xffe0eaff:MUTED,false));
            gap(cell,4); add(cell,center(""+d.getDayOfMonth(),17,selected?PAPER:d.isAfter(now)?0xffa1adc1:INK,true));
            gap(cell,5);
            View dot=add(cell,new View(a),5,5,0);
            if(!b.records(d).isEmpty()) surface(dot,selected?0xffa6f6d8:GREEN,5);
            else if(d.equals(now)) surface(dot,selected?PAPER:BLUE,5);
            if(!d.isAfter(now)) tap(cell,()->a.choose(d));
            if(i<6) gap(week,4);
        }
        gap(p,14);
        hero(p);
        gap(p,14);
        LinearLayout shortcuts=add(p,row()); surface(shortcuts,PAPER,19); pad(shortcuts,3,12);
        shortcut(shortcuts,R.drawable.ic_chart,"数据统计",BLUE,LIGHT,INSIGHTS);
        shortcut(shortcuts,R.drawable.ic_body,"3D 训练",GREEN,MINT,ATLAS);
        shortcut(shortcuts,R.drawable.ic_workout,"动作库",VIOLET,LILAC,LIBRARY);
        shortcut(shortcuts,R.drawable.ic_target,"成就",ORANGE,WARM,AWARDS);
        section(p,b.date.equals(now)?"今日概览":md(b.date)+"概览","训练记录",()->a.push(HISTORY));
        LinearLayout summary=card(p);
        List<JSONObject> rows=b.records(b.date);
        LinearLayout stats=add(summary,row());
        metric(stats,"训练 min",fmt(sum(rows,"durationMinutes")),R.drawable.ic_clock,BLUE);homeTap(stats.getChildAt(stats.getChildCount()-1),()->a.history.openDate(b.date));
        metric(stats,"消耗 kcal",energy(rows),R.drawable.ic_flame,ORANGE);homeTap(stats.getChildAt(stats.getChildCount()-1),()->a.history.openDate(b.date));
        metric(stats,"摄入 kcal",fmt(sum(b.meals(),"calories")),R.drawable.ic_nutrition,GREEN);homeTap(stats.getChildAt(stats.getChildCount()-1),()->a.push(DIET));
        gap(summary,15); line(summary); gap(summary,12);
        LinearLayout plan=add(summary,row());
        List<JSONObject> tasks=b.tasks();
        int done=completed(tasks);
        flex(plan,one("本周计划",14,INK,true));
        add(plan,text(tasks.isEmpty()?"制定计划":done+" / "+tasks.size()+" 项",13,BLUE,true),AUTO,AUTO,0);
        add(plan,icon(R.drawable.ic_chevron_right,BLUE),17,17,0);
        gap(summary,10); progress(summary,tasks.isEmpty()?0:(double)done/tasks.size(),BLUE);
        homeTap(plan,()->a.push(PLAN));
        section(p,"动作精选","全部动作",()->a.push(LIBRARY));
        LinearLayout moves=add(p,row());
        for(String id:new String[]{"01","10","19"}){
            JSONObject move=on(b.catalog,"video",id).get(0);
            LinearLayout box=flex(moves,col()); surface(box,PAPER,18);
            ImageView picture=add(box,new ImageView(a),FULL,88,0);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            a.workouts.thumb(picture,move);
            TextView name=add(box,center(str(move,"name"),13,INK,true),FULL,40,0);
            name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            pad(name,4,1);
            homeTap(box,()->a.workouts.detail(move));
            if(!id.equals("19")) gap(moves,10);
        }
    }
    String energy(List<JSONObject> rows){
        boolean pending=false,found=false;
        double total=0;
        for(JSONObject r:rows){
            String status=str(r,"calorieStatus");
            if("PENDING".equals(status)||"PROCESSING".equals(status)) pending=true;
            else if(!r.isNull("calories")&&!"FAILED".equals(status)){ found=true; total+=r.optDouble("calories",0); }
        }
        if(found||rows.isEmpty()) return fmt(total)+(pending?"+":"");
        return pending?"估算中":"—";
    }
    void hero(LinearLayout p){
        JSONObject draft=b.draft();
        boolean resume=draft.length()>0;
        List<JSONObject> tasks=b.tasks();
        JSONObject next=null;
        for(JSONObject t:tasks) if(!done(t)){ next=t; break; }
        final JSONObject suggested=next;
        String title=resume?str(draft,"title"):next==null?"自由训练":taskTitle(next);
        String label=resume?"训练草稿":tasks.isEmpty()?"自主安排":next==null?"本周计划已完成":"本周待练";
        String desc=resume?list(draft.optJSONArray("records")).size()+" 个动作  ·  已保存进度":str(b.active(),"name");
        // 由标题与操作区决定卡片高度，背景图只在右侧取景。
        FrameLayout hero=new FrameLayout(a){
            final android.graphics.drawable.Drawable runner=a.getDrawable(R.drawable.sprint);
            final GradientDrawable shade=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff0c246b,0xff10328b,0x981145bb,0x101449ad,0x00143daa});
            final Path clip=new Path();
            @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
                int width=Math.round(Math.max(w*.80f,h*runner.getIntrinsicWidth()/(float)runner.getIntrinsicHeight()));
                int height=width*runner.getIntrinsicHeight()/runner.getIntrinsicWidth();
                int top=Math.round((h-height)*.34f);
                runner.setBounds(w-width,top,w,top+height);
                shade.setBounds(0,0,w,h);
                clip.reset(); clip.addRoundRect(0,0,w,h,dp(24),dp(24),Path.Direction.CW);
            }
            @Override protected void dispatchDraw(Canvas canvas){
                canvas.save(); canvas.clipPath(clip); runner.draw(canvas); shade.draw(canvas); canvas.restore();
                super.dispatchDraw(canvas);
            }
        };
        add(p,hero); surface(hero,NAVY,24);
        LinearLayout content=col(); pad(content,21,21);
        hero.addView(content,new FrameLayout.LayoutParams(FULL,AUTO));
        LinearLayout mark=add(content,row());
        add(mark,icon(R.drawable.ic_target,0xffa6f6d8),16,16,0); gap(mark,6);
        add(mark,text(label,13,0xffeaf1ff,true),AUTO,AUTO,0);
        gap(content,10);
        TextView heading=add(content,one(title,27,PAPER,true),AUTO,AUTO,0);
        heading.setMaxWidth(dp(212)); heading.setShadowLayer(5,0,1,0x55102761);
        gap(content,6);
        TextView hint=add(content,one(desc.isEmpty()?"从一个动作开始":desc,13,0xffe4edff,false),AUTO,AUTO,0);
        hint.setMaxWidth(dp(175));
        gap(content,22);
        LinearLayout cta=add(content,row(),AUTO,AUTO,0); pad(cta,15,11); surface(cta,PAPER,14);
        add(cta,text(resume?"继续训练":"开始训练",14,NAVY,true),AUTO,AUTO,0);
        gap(cta,12); add(cta,icon(R.drawable.ic_arrow_right,NAVY),18,18,0);
        homeTap(hero,()->a.workouts.start(suggested==null?null:Sport.of(suggested)));
    }
    void shortcut(LinearLayout p,int id,String title,int tint,int bg,MainActivity.Page page){
        LinearLayout box=flex(p,col()); box.setGravity(Gravity.CENTER);
        add(box,badge(id,tint,bg),42,42,0);gap(box,6);
        add(box,center(title,13,INK,true)); homeTap(box,()->a.push(page));
    }
    void train(LinearLayout p){
        header(p,"训练",day(b.date),false,R.drawable.ic_calendar,"选择日期",()->pickDate(b.date,a::choose));
        add(p,primary(b.draft().length()>0?"继续上次训练":"开始新训练",()->a.workouts.start(null)));
        gap(p,8);add(p,button("复用历史训练",BLUE,LIGHT,a.workouts::reuseHistory));
        gap(p,16); LinearLayout menus=card(p); pad(menus,15,6);
        entry(menus,R.drawable.ic_plan,BLUE,LIGHT,"训练计划",str(b.active(),"name"),"",()->a.push(PLAN)); line(menus);
        entry(menus,R.drawable.ic_workout,GREEN,MINT,"动作库","同步线上动作与教学视频","",()->a.push(LIBRARY));
        line(menus);
        entry(menus,R.drawable.ic_body,VIOLET,LILAC,"3D 训练","选择肌群，查看训练日热力图","",()->a.push(ATLAS)); line(menus);
        entry(menus,R.drawable.ic_chart,BLUE,LIGHT,"训练分析","日历、个人纪录与动作曲线","",()->a.push(INSIGHTS));
        section(p,"本周训练","查看记录",()->a.push(HISTORY));
        LinearLayout chart=card(p);
        List<JSONObject> rows=b.week();
        double volume=0; for(JSONObject r:rows) volume+=volume(r);
        LinearLayout stats=add(chart,row());
        metric(stats,"时长 min",fmt(sum(rows,"durationMinutes")),R.drawable.ic_clock,BLUE);
        metric(stats,"容量 kg",fmt(volume),R.drawable.ic_workout,GREEN);
        metric(stats,"动作数",""+rows.size(),R.drawable.ic_chart,ORANGE);
        gap(chart,16);
        LinearLayout bars=add(chart,row()); int max=1; int[] mins=new int[7];
        for(int i=0;i<7;i++){ mins[i]=(int)sum(b.records(b.monday().plusDays(i)),"durationMinutes"); max=Math.max(mins[i],max); }
        for(int i=0;i<7;i++){
            LocalDate d=b.monday().plusDays(i);
            LinearLayout c=flex(bars,col()); c.setGravity(Gravity.CENTER);
            int h=6+mins[i]*60/max;
            gap(c,66-h); surface(add(c,new View(a),18,h,0),mins[i]==0?LINE:d.equals(b.date)?BLUE:0xff9bb6ff,8);
            gap(c,7); add(c,center(WEEK[i],12,d.equals(b.date)?BLUE:MUTED,true));
            if(!d.isAfter(LocalDate.now())) tap(c,()->a.choose(d));
        }
        section(p,md(b.date)+"记录","添加",()->a.workouts.quickRecord(null)); recordList(p,b.records(b.date));
    }
    void history(LinearLayout p){
        header(p,"训练记录",md(b.monday())+" 至 "+md(b.monday().plusDays(6)),true,
            R.drawable.ic_calendar,"切换日期",()->pickDate(b.date,a::choose));
        LinearLayout controls=add(p,row());
        flex(controls,link("上一周",()->a.choose(b.date.minusWeeks(1))));
        flex(controls,link("回到今天",()->a.choose(LocalDate.now())));
        if(b.monday().plusDays(7).isAfter(LocalDate.now())) flex(controls,center("下一周",14,MUTED,false));
        else flex(controls,link("下一周",()->a.choose(b.monday().plusDays(7))));
        if(b.week().isEmpty()){ gap(p,18); recordList(p,b.week()); return; }
        for(int i=6;i>=0;i--){
            LocalDate d=b.monday().plusDays(i); List<JSONObject> rows=b.records(d);
            if(!rows.isEmpty()){ section(p,day(d),"",null); recordList(p,rows); }
        }
    }
    void recordList(LinearLayout p,List<JSONObject> rows){
        LinearLayout box=card(p);
        if(rows.isEmpty()){ empty(box,"还没有训练记录","完成训练后，数据会显示在这里"); return; }
        pad(box,16,6);
        for(JSONObject r:rows){
            if(box.getChildCount()>0) line(box);
            boolean cardio=Sport.of(r).cardio();
            String sub=Sport.of(r).label+"  ·  "+(cardio?(r.isNull("distanceKm")?"有氧":str(r,"distanceKm")+" km"):r.optInt("sets")+" 组  ·  "+fmt(volume(r))+" kg 容量");
            entry(box,cardio?R.drawable.ic_route:R.drawable.ic_workout,BLUE,LIGHT,str(r,"title"),sub,
                    r.optInt("durationMinutes")+" 分钟",()->a.workouts.record(r));
        }
    }
    void plans(LinearLayout p){
        header(p,"训练计划",md(b.monday())+" 至 "+md(b.monday().plusDays(6)),false,R.drawable.ic_plus,"新建计划",this::newPlan);
        LinearLayout periods=add(p,row());flex(periods,link("上一周",()->a.choose(b.date.minusWeeks(1))));flex(periods,link("本周",()->a.choose(LocalDate.now())));if(b.monday().plusWeeks(1).isAfter(LocalDate.now()))flex(periods,center("下一周",14,MUTED,false));else flex(periods,link("下一周",()->a.choose(b.monday().plusWeeks(1))));
        JSONObject selected=selectedPlan();String selectedId=str(selected,"id");boolean coachPlan="COACH".equals(str(selected,"source"));
        add(p,button("年度计划进度",BLUE,LIGHT,()->new AnnualPlan(a,selectedId,selected.optBoolean("active")||coachPlan||selected.length()==0).show()));gap(p,12);
        LinearLayout programs=chips(p);
        for(JSONObject plan:b.plans)chip(programs,str(plan,"name")+(plan.optBoolean("active")?" · 当前":""),str(plan,"id").equals(selectedId),()->{selectedPlanId=str(plan,"id");a.render(false);});
        if(selected.length()>0&&!selected.optBoolean("active")&&!coachPlan){gap(p,8);add(p,button("设为当前计划",BLUE,LIGHT,()->confirm("启用计划",str(selected,"name"),"启用",()->a.save(PLANS+"/"+selectedId+"/active","PUT",null,()->a.toast("已设为当前计划")))));}
        gap(p,16); LinearLayout box=card(p);
        if(selected.length()>0){add(box,text(str(selected,"name"),16,INK,true));gap(box,8);}
        List<JSONObject> tasks=selectedTasks(selected);
        int done=completed(tasks);
        add(box,text("已完成 "+done+" / "+tasks.size()+" 项",20,INK,true));
        gap(box,14); progress(box,tasks.isEmpty()?0:(double)done/tasks.size(),BLUE); gap(box,8);
        for(JSONObject t:tasks){
            boolean finished=done(t);
            String note=str(t,"note");
            if(note.isEmpty()) note=t.isNull("coachRelationId")?"个人计划":"教练安排";
            if(!str(t,"scheduledDate").isEmpty())note+=" · "+str(t,"scheduledDate");
            if(finished&&!t.isNull("actualDuration"))note+=" · "+str(t,"actualDuration")+" 分钟";
            boolean missed="MISSED".equals(str(t,"status"));
            entry(box,finished?R.drawable.ic_check:R.drawable.ic_workout,finished?GREEN:BLUE,finished?MINT:LIGHT,
                taskTitle(t),note,finished?"已完成":missed?"未完成":"去训练",finished||missed?null:()->a.workouts.start(Sport.of(t)));
        }
        gap(p,15); add(p,text("同一天的同类训练只计为一项。",13,MUTED,false));
        if(b.plans.stream().anyMatch(o->!"COACH".equals(str(o,"source")))){
            section(p,"管理个人计划","",null);
            LinearLayout list=card(p);
            for(JSONObject plan:b.plans) if(!"COACH".equals(str(plan,"source"))){
                entry(list,R.drawable.ic_plan,BLUE,LIGHT,str(plan,"name"),plan.optBoolean("active")?"使用中":"未启用","编辑",()->new PlanEditor(a).edit(plan));
            }
        }
        if(!selected.optBoolean("active")&&!coachPlan&&selected.length()>0){List<JSONObject> coachTasks=new ArrayList<>();for(JSONObject task:b.weekly)if(!task.isNull("coachRelationId"))coachTasks.add(task);if(!coachTasks.isEmpty()){section(p,"教练安排","",null);LinearLayout coachBox=card(p);for(JSONObject task:coachTasks)entry(coachBox,R.drawable.ic_plan,GREEN,MINT,taskTitle(task),str(task,"programName"),done(task)?"已完成":"待完成",null);}}
        gap(p,18); add(p,primary("新建周计划",this::newPlan));
    }
    void newPlan(){
        Sheet sheet=new Sheet("新建周计划");
        EditText name=field(sheet.box,"计划名称","例如  每周三练","",TEXT);
        EditText description=field(sheet.box,"计划说明","选填","",TEXT);String[] goal={"MAINTAIN"};label(sheet.box,"训练目标");choices(sheet.box,new String[]{"维持","增肌","减脂"},new String[]{"MAINTAIN","BULK","CUT"},goal);
        gap(sheet.box,14); add(sheet.box,text("选择训练项目，可重复添加",14,MUTED,false));
        gap(sheet.box,10);
        LinearLayout picks=chips(sheet.box),items=add(sheet.box,col());
        List<JSONObject> selected=new ArrayList<>();
        for(Sport sport:Sport.values()) chip(picks,sport.label,false,()->{
            if(selected.size()>=20){ a.toast("最多添加 20 项"); return; }
            JSONObject task=item(sport); selected.add(task);
            LinearLayout r=add(items,row()); flex(r,text(sport.title(),15,INK,true));
            add(r,action(R.drawable.ic_close,"移除",()->{selected.remove(task);items.removeView(r);}),44,44,0);
        });
        sheet.submit("保存计划",()->{
            String title=required(name,50);
            if(selected.isEmpty()){ a.toast("请至少选择一项训练"); return; }
            if(value(description).length()>200){description.setError("最多 200 字");return;}
            a.save(PLANS,"POST",obj("name",title,"goal",goal[0],"description",value(description),"items",new JSONArray(selected)),()->{
                sheet.close(); a.render(false); a.toast("计划已保存，可选择并设为当前计划");
            });
        }); sheet.show();
    }
}
