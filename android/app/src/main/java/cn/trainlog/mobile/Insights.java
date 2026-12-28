package cn.trainlog.mobile;

import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.time.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Insights extends Section {
    private static final String BASE="/workouts/";
    private int tab,span=30,metric;
    private YearMonth month=YearMonth.now();
    JSONObject move;
    Insights(MainActivity a){super(a);}
    void show(LinearLayout p){
        header(p,"训练分析","数据来自你的训练记录",true,R.drawable.ic_refresh,"刷新",()->a.render(true));
        String[] labels={"概览","个人纪录","训练日历"};
        LinearLayout tabs=add(p,row());
        for(int i=0;i<labels.length;i++){
            int n=i;if(i>0)gap(tabs,6);
            flex(tabs,button(labels[i],tab==i?PAPER:MUTED,tab==i?BLUE:PAPER,()->{tab=n;a.render(false);}));
        }
        gap(p,16);
        if(tab==2){calendar(p);return;}
        if(tab==1){records(p);return;}
        range(p,()->a.render(false)); gap(p,14);
        LinearLayout data=add(p,col());
        fetch(data,"/training/stats?days="+span,s->{
            LinearLayout card=card(data),r=add(card,row());
            metric(r,"训练次数",str(s,"sessions"),R.drawable.ic_workout,BLUE);
            metric(r,"时长 min",str(s,"totalMinutes"),R.drawable.ic_clock,GREEN);
            metric(r,"消耗 kcal",str(s,"totalCalories"),R.drawable.ic_flame,ORANGE);
            gap(card,12);line(card);gap(card,6);
            pair(card,"连续打卡",s.optInt("streakDays")+" 天");pair(card,"累计距离",fmt(s.optDouble("totalDistanceKm",0))+" km");
            section(data,"每日训练时长","导出 CSV",()->a.files.export(span));
            graph(card(data),list(s.optJSONArray("daily")),"date","minutes","分钟");
            section(data,"训练分布","动作曲线",()->{tab=1;a.render(false);});
            LinearLayout types=card(data);
            List<JSONObject> groups=list(s.optJSONArray("byType"));
            if(groups.isEmpty()) blank(types,"这段时间还没有训练记录");
            for(JSONObject g:groups){
                pair(types,Sport.of(g).label,g.optInt("sessions")+" 次   "+g.optInt("minutes")+" 分钟");
                progress(types,g.optDouble("minutes",0)/Math.max(1,s.optInt("totalMinutes")),BLUE);gap(types,8);
            }
        });
        gap(p,14); add(p,button("生成本周训练总结",VIOLET,LILAC,this::summary));
    }
    void summary(){
        Sheet s=new Sheet("本周训练总结");LinearLayout box=add(s.box,col()); s.show();
        load(box,c->(String)c.get(BASE+"weekly-summary"),t->add(box,text(t,15,INK,false)));
    }
    private void range(LinearLayout p,Runnable update){
        LinearLayout r=chips(p);
        for(int days:new int[]{7,30,90,365})chip(r,"近 "+days+" 天",span==days,()->{span=days;update.run();});
    }
    void records(LinearLayout p){
        EditText search=add(p,input("搜索练过的动作","",TEXT)); surface(search,PAPER,15);gap(p,12);
        LinearLayout box=add(p,col());rows(box,BASE+"personal-records",items->{
            Runnable draw=()->{
                box.removeAllViews();
                for(JSONObject item:items){
                    if(!str(item,"title").contains(value(search))) continue;
                    LinearLayout card=card(box);pad(card,14,6);
                    entry(card,R.drawable.ic_target,ORANGE,WARM,str(item,"title"),
                        item.optInt("recordCount")+" 次记录  ·  "+str(item,"lastDate"),fmt(item.optDouble("maxWeight",0))+" kg",()->openMove(item));
                    gap(box,10);
                }
                if(box.getChildCount()==0) blank(box,"没有匹配的训练动作");
            };
            Training.watch(search,draw);draw.run();
        });
    }
    void openMove(JSONObject item){move=item;metric=0;a.push(TREND);}
    void trend(LinearLayout p){
        header(p,str(move,"title"),"动作进步曲线",true,0,null,null);
        range(p,()->a.render(false));gap(p,15);
        String key=move.isNull("exerciseId")?"title="+Uri.encode(str(move,"title")):"exerciseId="+str(move,"exerciseId");
        LocalDate now=LocalDate.now();
        LinearLayout box=add(p,col());
        rows(box,BASE+"exercise-trend?"+key+"&from="+now.minusDays(span-1)+"&to="+now,items->{
            if(items.isEmpty()){blank(box,"这段时间还没有该动作的记录");return;}
            items.sort(Comparator.comparing(o->str(o,"trainingDate")));
            String[] fields={"maxWeight","volume","reps","sets"},labels={"重量","容量","次数","组数"},units={"kg","kg","次","组"};
            LinearLayout card=card(box),tabs=chips(card),chart=add(card,col());
            Runnable render=new Runnable(){
                public void run(){
                    tabs.removeAllViews();chart.removeAllViews();
                    for(int i=0;i<4;i++){ int n=i;chip(tabs,labels[i],metric==i,()->{metric=n;run();}); }
                    gap(chart,18);
                    graph(chart,items,"trainingDate",fields[metric],units[metric]);
                }
            };render.run();
            section(box,"历史表现","",null);LinearLayout history=card(box);
            for(int i=items.size()-1;i>=0;i--){
                JSONObject row=items.get(i);
                entry(history,0,BLUE,LIGHT,str(row,"trainingDate"),row.optInt("sets")+" 组   "+row.optInt("reps")+" 次    容量 "+fmt(row.optDouble("volume",0))+" kg",
                    fmt(row.optDouble("maxWeight",0))+" kg",null);
            }
        });
    }
    // 用原生 Canvas 绘制，点选曲线可读出该日精确值。
    void graph(LinearLayout p,List<JSONObject> items,String date,String key,String unit){
        if(items.isEmpty()){ blank(p,"暂无数据");return; }
        double[] values=items.stream().mapToDouble(o->o.optDouble(key,0)).toArray();
        double peak=Arrays.stream(values).max().orElse(0),ceiling=Math.max(1,Math.ceil(peak/3)*3);
        TextView tip=add(p,text("",15,INK,true));gap(p,8);
        class Plot extends View{
            int index=values.length-1;
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path=new Path();
            Plot(){super(a);setClickable(true);select(index);}
            void select(int i){
                index=Math.min(values.length-1,Math.max(0,i));
                tip.setText(str(items.get(index),date)+"    "+fmt(values[index])+" "+unit);
                setContentDescription(tip.getText()); invalidate();
            }
            float x(int i){return values.length==1?(getWidth()+dp(35))/2f:dp(43)+(getWidth()-dp(52))*i/(values.length-1f);}
            float y(int i){return dp(9)+(getHeight()-dp(19))*(1-(float)(values[i]/ceiling));}
            @Override public boolean onTouchEvent(MotionEvent event){
                int action=event.getActionMasked();if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(action!=MotionEvent.ACTION_UP);select(Math.round((event.getX()-dp(43))*(values.length-1)/Math.max(1,getWidth()-dp(52))));if(action==MotionEvent.ACTION_UP)performClick();}else if(action==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);return true;
            }
            @Override public boolean performClick(){super.performClick();return true;}
            @Override protected void onDraw(Canvas c){
                brush.setColor(LINE);brush.setStrokeWidth(dp(1));brush.setStyle(Paint.Style.STROKE);
                for(int i=0;i<4;i++){float y=dp(9)+i*(getHeight()-dp(19))/3f;brush.setStyle(Paint.Style.STROKE);brush.setColor(LINE);c.drawLine(dp(40),y,getWidth(),y,brush);brush.setStyle(Paint.Style.FILL);brush.setColor(MUTED);brush.setTextSize(dp(10));c.drawText(fmt(ceiling*(3-i)/3),0,y+dp(3),brush);}
                path.reset();path.moveTo(x(0),y(0));
                for(int i=1;i<values.length;i++) path.lineTo(x(i),y(i));
                Path trace=new Path(path);
                path.lineTo(x(values.length-1),getHeight()-dp(10));path.lineTo(x(0),getHeight()-dp(10));path.close();
                brush.setShader(new LinearGradient(0,0,0,getHeight(),0x55285bf1,0x04285bf1,Shader.TileMode.CLAMP));brush.setStyle(Paint.Style.FILL);c.drawPath(path,brush);brush.setShader(null);brush.setStyle(Paint.Style.STROKE);brush.setStrokeJoin(Paint.Join.ROUND);brush.setStrokeWidth(dp(2));brush.setColor(BLUE);c.drawPath(trace,brush);brush.setColor(0x88285bf1);brush.setStrokeWidth(dp(1));c.drawLine(x(index),dp(9),x(index),getHeight()-dp(10),brush);brush.setStyle(Paint.Style.FILL);
                brush.setColor(BLUE);
                if(values.length<32)for(int i=0;i<values.length;i++)c.drawCircle(x(i),y(i),dp(3),brush);
                c.drawCircle(x(index),y(index),dp(6),brush);brush.setColor(PAPER);c.drawCircle(x(index),y(index),dp(3),brush);
            }
        }
        add(p,new Plot(),FULL,164,0);
        add(p,text("滑动曲线查看每日数据",12,MUTED,false));gap(p,6);
        LinearLayout footer=add(p,row());
        flex(footer,text(shortDate(str(items.get(0),date)),12,MUTED,false));
        add(footer,text("最高 "+fmt(peak)+" "+unit,12,BLUE,true),AUTO,AUTO,0);
        TextView end=flex(footer,text(shortDate(str(items.get(items.size()-1),date)),12,MUTED,false));end.setGravity(Gravity.END);
    }
    private static String shortDate(String value){return value.length()>=10?value.substring(5,10):value;}
    void calendar(LinearLayout p){
        LinearLayout card=card(p);pad(card,10,14);
        LinearLayout header=add(card,row());
        add(header,link("上月",()->{month=month.minusMonths(1);a.render(false);}),AUTO,AUTO,0);
        flex(header,center(month.getYear()+" 年 "+month.getMonthValue()+" 月",16,INK,true));
        TextView next=add(header,link("下月",()->{month=month.plusMonths(1);a.render(false);}),AUTO,AUTO,0);
        if(!month.isBefore(YearMonth.now()))next.setVisibility(View.INVISIBLE);
        LinearLayout grid=add(card,col());YearMonth current=month;
        rows(grid,BASE+"calendar?from="+month.atDay(1)+"&to="+month.atEndOfMonth(),items->{
            LinearLayout row=add(grid,row());
            for(String title:WEEK)flex(row,center(title,13,MUTED,true));
            int offset=current.atDay(1).getDayOfWeek().getValue()-1;
            for(int i=0;i<((offset+current.lengthOfMonth()+6)/7)*7;i++){
                if(i%7==0){gap(grid,6);row=add(grid,row());}
                int d=i-offset+1;
                LinearLayout cell=add(row,col(),0,53,1);cell.setGravity(Gravity.CENTER);
                if(d<1 || d>current.lengthOfMonth())continue;
                LocalDate date=current.atDay(d);
                int mins=(int)sum(on(items,"trainingDate",date.toString()),"minutes");
                if(mins>0) surface(cell,mins>=60?BLUE:LIGHT,12);
                add(cell,center(""+d,14,mins>=60?PAPER:date.isAfter(LocalDate.now())?MUTED:INK,true));
                if(mins>0)add(cell,center(mins+"分",10,mins>=60?PAPER:BLUE,false));
                if(!date.isAfter(LocalDate.now()))tap(cell,()->{a.history.openDate(date);});
            }
        });
        gap(p,15);add(p,center("点选日期查看当周训练明细",13,MUTED,false));
    }
}
