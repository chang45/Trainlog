package cn.trainlog.mobile;

import android.net.Uri;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

/** 与网页版记录页共用分页、日期、关键词、类型筛选和保存接口。 */
final class RecordHistory extends Section {
    private String keyword="", type="";
    private LocalDate from,to;
    private int page=1;
    private LinearLayout results;
    private Runnable polling;
    RecordHistory(MainActivity a){super(a);}
    void openDate(LocalDate date){from=to=date;page=1;keyword=type="";a.push(HISTORY);}
    void detach(){if(polling!=null)a.main.removeCallbacks(polling);polling=null;}
    static String query(int page,String keyword,String type,LocalDate from,LocalDate to){
        return RECORDS+"?page="+page+"&size=10"+(keyword.trim().isEmpty()?"":"&keyword="+Uri.encode(keyword.trim()))
            +(type.isEmpty()?"":"&type="+Uri.encode(type))+(from==null?"":"&from="+from)+(to==null?"":"&to="+to);
    }
    void show(LinearLayout p){
        detach();
        header(p,"训练记录","筛选、记录与管理你的每个训练动作",true,R.drawable.ic_refresh,"刷新",()->a.render(true));
        LinearLayout actions=add(p,row());flex(actions,primary(b.draft().length()>0?"继续训练":"开始训练",()->a.workouts.start(null)));gap(actions,8);
        flex(actions,button("快速记录",BLUE,LIGHT,()->a.workouts.quickRecord(null)));
        gap(p,12); LinearLayout filters=card(p);
        EditText search=add(filters,input("搜索训练项目或备注",keyword,TEXT));
        Training.watch(search,()->keyword=value(search));
        gap(filters,8);LinearLayout searchRow=add(filters,row());
        flex(searchRow,button(type.isEmpty()?"全部项目":Sport.valueOf(type).label,BLUE,LIGHT,()->selectType()));gap(searchRow,8);
        flex(searchRow,button("搜索",PAPER,BLUE,()->{keyword=value(search);page=1;refresh();}));
        gap(filters,10); LinearLayout dates=chips(filters); LocalDate today=LocalDate.now();
        for(int d:new int[]{0,1,7,30}){
            LocalDate start=d==0?null:today.minusDays(d-1),end=d==0?null:today;
            chip(dates,d==0?"全部":d==1?"今天":"近 "+d+" 天",Objects.equals(from,start)&&Objects.equals(to,end),()->{keyword=value(search);from=start;to=end;page=1;a.render(false);});
        }
        gap(filters,8);LinearLayout custom=add(filters,row());
        flex(custom,button(from==null?"开始日期":from.toString(),BLUE,BG,()->pickDate(from==null?today:from,d->{keyword=value(search);from=d;page=1;a.render(false);})));gap(custom,6);
        flex(custom,button(to==null?"结束日期":to.toString(),BLUE,BG,()->pickDate(to==null?today:to,d->{keyword=value(search);to=d;page=1;a.render(false);})));
        LinearLayout lower=add(filters,row());flex(lower,link("重置筛选",()->{from=to=null;keyword=type="";page=1;a.render(false);}));
        flex(lower,link("导出 CSV",()->{if(valid())a.files.export(from,to);}));
        gap(p,14);results=add(p,col());refresh();
    }
    private boolean valid(){if(from!=null&&to!=null&&from.isAfter(to)){a.toast("开始日期不能晚于结束日期");return false;}return true;}
    private void selectType(){
        Sheet s=new Sheet("训练项目");LinearLayout choices=chips(s.box);chip(choices,"全部",type.isEmpty(),()->{type="";page=1;s.close();a.render(false);});
        for(Sport sport:Sport.values())chip(choices,sport.label,type.equals(sport.name()),()->{type=sport.name();page=1;s.close();a.render(false);});s.show();
    }
    void refresh(){
        detach();if(results==null||a.page!=HISTORY)return;
        LinearLayout box=results;
        if(!valid()){box.removeAllViews();blank(box,"请调整日期范围后查询");return;}
        fetch(box,query(page,keyword,type,from,to),data->{
            if(data==null){blank(box,"暂无训练记录");return;}
            List<JSONObject> rows=list(data.optJSONArray("items"));int pages=Math.max(1,data.optInt("totalPages"));
            if(page>pages){page=pages;refresh();return;}
            add(box,text("共 "+data.optInt("total")+" 条记录",14,MUTED,true));gap(box,9);
            for(JSONObject r:rows){
                LinearLayout c=card(box);LinearLayout top=add(c,row());flex(top,text(str(r,"title"),18,INK,true));
                add(top,link("编辑",()->a.workouts.quickRecord(r)),AUTO,AUTO,0);
                add(c,text(str(r,"trainingDate")+"  ·  "+Sport.of(r).label,13,MUTED,false));gap(c,12);
                add(c,text(a.workouts.summary(r),15,INK,true));
                if(!str(r,"notes").isEmpty()){gap(c,6);add(c,text(str(r,"notes"),13,MUTED,false));}
                gap(c,8);add(c,link("查看详情 / 再练一次",()->a.workouts.record(r)));gap(box,10);
            }
            if(rows.isEmpty())empty(card(box),"没有匹配的训练记录","可以尝试其他筛选条件，或记录一次训练");
            if(pages>1){LinearLayout nav=add(box,row());TextView prev=flex(nav,link("上一页",()->{page--;refresh();}));prev.setEnabled(page>1);flex(nav,center(page+" / "+pages,14,INK,true));TextView next=flex(nav,link("下一页",()->{page++;refresh();}));next.setEnabled(page<pages);}
            if(rows.stream().anyMatch(r->pending(r))){polling=()->{if(a.page==HISTORY&&box.isAttachedToWindow()&&a.foreground)refresh();};a.main.postDelayed(polling,3500);}
        });
    }
    static boolean pending(JSONObject r){String s=str(r,"calorieStatus");return s.equals("PENDING")||s.equals("PROCESSING");}
}
