package cn.trainlog.mobile;

import android.widget.*;
import org.json.*;
import java.time.*;
import java.util.*;
import static cn.trainlog.mobile.Logbook.*;

/** 从后端年度任务快照统计，避免把当前计划套用到过去的周。 */
final class AnnualPlan extends Section {
    private int year=LocalDate.now().getYear();
    private final String planId;private final boolean mergeCoach;
    AnnualPlan(MainActivity a,String planId,boolean mergeCoach){super(a);this.planId=planId;this.mergeCoach=mergeCoach;}
    void show(){Sheet sheet=new Sheet("年度计划进度");LinearLayout header=add(sheet.box,row());
        TextView title=flex(header,center("",18,INK,true));LinearLayout result=add(sheet.box,col());
        Runnable refresh=()->{int chosen=year;title.setText(chosen+" 年");rows(result,"/training/years/"+chosen+"/tasks",items->draw(result,items));};
        add(header,link("上一年",()->{if(year>2000){year--;refresh.run();}}),AUTO,AUTO,0);
        add(header,link("下一年",()->{if(year<LocalDate.now().getYear()){year++;refresh.run();}}),AUTO,AUTO,0);
        sheet.show();refresh.run();
    }
    void draw(LinearLayout p,List<JSONObject> items){
        List<JSONObject> counted=new ArrayList<>();LocalDate latest=LocalDate.now().with(DayOfWeek.MONDAY);
        for(JSONObject item:items)if((planId.isEmpty()||str(item,"programId").equals(planId)||(mergeCoach&&!item.isNull("coachRelationId")))&&!str(item,"weekStart").isEmpty()&&!LocalDate.parse(str(item,"weekStart")).isAfter(latest))counted.add(item);
        int done=completed(counted);Map<String,List<JSONObject>> byWeek=new TreeMap<>(Comparator.reverseOrder());
        for(JSONObject item:counted)byWeek.computeIfAbsent(str(item,"weekStart"),k->new ArrayList<>()).add(item);
        long full=byWeek.values().stream().filter(tasks->completed(tasks)==tasks.size()).count();
        LinearLayout summary=card(p);LinearLayout r=add(summary,row());metric(r,"已完成",done+"",R.drawable.ic_target,GREEN);metric(r,"任务总数",counted.size()+"",R.drawable.ic_plan,BLUE);metric(r,"达标周",full+"",R.drawable.ic_calendar,ORANGE);
        gap(summary,12);progress(summary,counted.isEmpty()?0:(double)done/counted.size(),GREEN);gap(summary,8);add(summary,text("年度完成率 "+(counted.isEmpty()?0:Math.round(100.0*done/counted.size()))+"%",14,INK,true));
        if(byWeek.isEmpty())blank(p,"当年暂无训练任务");
        for(var entry:byWeek.entrySet()){
            List<JSONObject> tasks=entry.getValue();int n=completed(tasks);gap(p,8);LinearLayout c=card(p);pair(c,entry.getKey()+" 起",n+" / "+tasks.size()+" 项");progress(c,(double)n/tasks.size(),n==tasks.size()?GREEN:BLUE);
        }
    }
}
