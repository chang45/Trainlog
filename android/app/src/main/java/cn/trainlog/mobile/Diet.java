package cn.trainlog.mobile;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.List;
import java.time.LocalTime;
import org.json.JSONObject;
import static cn.trainlog.mobile.Logbook.*;

final class Diet extends Ui {
    final MealCamera camera;
    Diet(MainActivity a){ super(a); camera=new MealCamera(a); }
    void show(LinearLayout p){
        header(p,"饮食",day(b.date),false,R.drawable.ic_calendar,"选择日期",()->pickDate(b.date,a::choose));
        List<JSONObject> all=b.meals();
        int kcal=(int)sum(all,"calories"),goal=b.user.optInt("dailyCalories");
        LinearLayout totals=card(p);
        LinearLayout head=add(totals,row());
        FrameLayout dial=add(head,new FrameLayout(a),112,112,0);
        View ring=new View(a){
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            final RectF arc=new RectF();
            @Override protected void onDraw(Canvas canvas){
                brush.setStyle(Paint.Style.STROKE); brush.setStrokeWidth(dp(10)); brush.setStrokeCap(Paint.Cap.ROUND);
                brush.setColor(MINT);
                arc.set(dp(6),dp(6),getWidth()-dp(6),getHeight()-dp(6));
                canvas.drawOval(arc,brush);
                brush.setColor(GREEN);
                if(goal>0) canvas.drawArc(arc,-90,Math.min(360f,360f*kcal/goal),false,brush);
            }
        };
        dial.addView(ring);
        LinearLayout labels=col(); labels.setGravity(Gravity.CENTER);
        dial.addView(labels,new FrameLayout.LayoutParams(FULL,FULL));
        add(labels,center(""+kcal,24,INK,true)); add(labels,center("千卡",12,MUTED,false));
        gap(head,18); LinearLayout info=flex(head,col());
        add(info,text("当日摄入",18,INK,true)); gap(info,7);
        add(info,text(goal>0?"目标 "+goal+" 千卡":"还没有热量目标",14,MUTED,false));
        gap(info,4);
        if(goal>0) add(info,text((goal>=kcal?"剩余 ":"超出 ")+Math.abs(goal-kcal)+" 千卡",14,goal>=kcal?GREEN:ORANGE,true));
        else add(info,link("完善个人资料",a.account::profile));
        gap(totals,20); line(totals); gap(totals,12);
        String goalType=str(b.active(),"goal");String targetField="BULK".equals(goalType)?"proteinBulk":"CUT".equals(goalType)?"proteinCut":"proteinNormal";
        double protein=b.user.optDouble(targetField,0),intake=sum(all,"protein");
        LinearLayout proteinRow=add(totals,row());flex(proteinRow,text("蛋白质摄入",14,INK,true));add(proteinRow,text(fmt(intake)+" g"+(protein>0?" / "+fmt(protein)+" g":""),14,GREEN,true),AUTO,AUTO,0);
        if(protein>0){gap(totals,8);progress(totals,intake/protein,GREEN);}
        gap(totals,12);LinearLayout energy=add(totals,row());flex(energy,text("训练消耗热量",14,INK,true));add(energy,link(a.dashboard.energy(b.records(b.date))+" kcal",()->a.history.openDate(b.date)),AUTO,AUTO,0);
        line(totals);gap(totals,17);
        LinearLayout macros=add(totals,row());
        String[] keys={"protein","carbs","fat"},names={"蛋白质","碳水","脂肪"};
        for(int i=0;i<3;i++){
            LinearLayout m=flex(macros,col());
            add(m,center(names[i],13,MUTED,false)); gap(m,6);
            add(m,center(fmt(Math.round(sum(all,keys[i])*10)/10d)+" g",17,INK,true));
        }
        camera.controls(p);
        section(p,"三餐记录","添加食物",()->edit(null,null));
        for(Meal meal:Meal.values()){
            LinearLayout box=card(p); pad(box,14,8);
            List<JSONObject> rows=on(all,"mealType",meal.name());
            LinearLayout r=add(box,row());
            add(r,badge(meal.icon,meal==Meal.BREAKFAST?ORANGE:meal==Meal.LUNCH?GREEN:BLUE,
                meal==Meal.BREAKFAST?WARM:meal==Meal.LUNCH?MINT:LIGHT),40,40,0);
            gap(r,10); flex(r,text(meal.title,16,INK,true));
            add(r,text(fmt(sum(rows,"calories"))+" 千卡",13,MUTED,true),AUTO,AUTO,0);
            gap(r,4); add(r,action(R.drawable.ic_plus,"添加"+meal.title,()->edit(meal,null)),46,46,0);
            for(JSONObject food:rows){
                line(box);
                entry(box,0,BLUE,LIGHT,str(food,"foodName"),food.isNull("protein")?"":"蛋白质 "+str(food,"protein")+" g",
                    food.isNull("calories")?"未填热量":str(food,"calories")+" 千卡",()->edit(meal,food));
            }
            gap(p,11);
        }
    }
    Meal[] mealChoices(LinearLayout p,Meal meal){
        int hour=LocalTime.now().getHour();
        Meal[] selected={meal!=null?meal:hour<11?Meal.BREAKFAST:hour<17?Meal.LUNCH:Meal.DINNER};
        gap(p,14); LinearLayout choices=add(p,row());
        Runnable choose=new Runnable(){
            public void run(){
                choices.removeAllViews();
                for(Meal option:Meal.values()){
                    if(choices.getChildCount()>0) gap(choices,8);
                    boolean active=selected[0]==option;
                    flex(choices,button(option.title,active?PAPER:INK,active?BLUE:BG,()->{selected[0]=option;run();}));
                }
            }
        }; choose.run();
        return selected;
    }
    void edit(Meal meal,JSONObject old){
        Sheet sheet=new Sheet(old==null?"添加食物":"修改饮食");
        LinearLayout p=sheet.box;
        add(p,text(day(b.date),14,MUTED,false));
        Meal[] selected=mealChoices(p,meal);
        if(old==null){
            gap(p,8);
            add(p,link("拍照识别",()->{sheet.close();a.open(MainActivity.Page.DIET);camera.start(true,selected[0]);}));
        }
        EditText name=field(p,"食物名称","例如  鸡蛋三明治",str(old,"foodName"),TEXT);
        EditText calories=field(p,"热量（千卡）","0 至 5000",str(old,"calories"),NUMBER);
        String[] keys={"protein","carbs","fat"};
        EditText[] macro=new EditText[3];
        gap(p,14); add(p,text("蛋白质 / 碳水 / 脂肪（克，选填）",13,MUTED,true)); gap(p,6);
        LinearLayout r=add(p,row());
        for(int i=0;i<3;i++){
            if(i>0) gap(r,7);
            macro[i]=flex(r,input(new String[]{"蛋白质","碳水","脂肪"}[i],str(old,keys[i]),DECIMAL));
        }
        Runnable saved=()->{sheet.close();a.open(MainActivity.Page.DIET);a.toast("饮食记录已更新");};
        sheet.submit("保存记录",()->{
            JSONObject body=obj("eatenDate",b.date.toString(),"foodName",required(name,100),"mealType",selected[0].name(),
                    "calories",(int)number(calories,0,5000,true));
            for(int i=0;i<3;i++) if(!value(macro[i]).isEmpty()) set(body,keys[i],number(macro[i],0,500,false));
            a.save(old==null?FOOD:FOOD+"/"+str(old,"id"),old==null?"POST":"PUT",body,saved);
        });
        if(old!=null) add(p,link("删除记录",()->confirm("删除饮食记录",str(old,"foodName"),"删除",()->
            a.save(FOOD+"/"+str(old,"id"),"DELETE",null,saved)))).setTextColor(RED);
        sheet.show();
    }
}
