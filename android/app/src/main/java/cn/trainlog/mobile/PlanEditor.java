package cn.trainlog.mobile;

import android.widget.*;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;

final class PlanEditor extends Section {
    PlanEditor(MainActivity a){super(a);}
    private final String[] goals={"MAINTAIN","BULK","CUT"};
    void edit(JSONObject plan){
        if("COACH".equals(str(plan,"source"))) return;
        Sheet s=new Sheet("管理计划"); LinearLayout p=s.box;
        String path=PLANS+"/"+str(plan,"id");
        EditText name=field(p,"计划名称","例如  每周三练",str(plan,"name"),TEXT);
        EditText desc=field(p,"说明","选填",str(plan,"description"),TEXT);
        label(p,"训练目标");String[] goal={str(plan,"goal")};
        choices(p,new String[]{"维持","增肌","减脂"},goals,goal);
        Runnable saved=()->{s.close();a.toast("计划已更新");};
        s.submit("保存基本信息",()->{
            if(value(desc).length()>200){desc.setError("最多 200 字");return;}
            a.save(path,"PUT",obj("name",required(name,50),"description",value(desc),"version",plan.opt("version"),"goal",goal[0]),saved);
        });
        section(p,"训练项目","添加项目",()->itemSheet(path,null,saved));
        for(JSONObject item:list(plan.optJSONArray("items")))
            entry(p,R.drawable.ic_workout,BLUE,LIGHT,taskTitle(item),str(item,"note"),"编辑",()->itemSheet(path,item,saved));
        gap(p,12); add(p,button("删除计划",RED,BG,()->confirm("删除计划",str(plan,"name"),"删除",()->a.save(path,"DELETE",null,saved))));
        s.show();
    }
    private void itemSheet(String path,JSONObject old,Runnable saved){
        Sheet s=new Sheet(old==null?"添加项目":"编辑项目");LinearLayout p=s.box;
        String[] sport={old==null?"CHEST":str(old,"type")};
        label(p,"项目类型");
        choices(p,Arrays.stream(Sport.values()).map(v->v.label).toArray(String[]::new),
            Arrays.stream(Sport.values()).map(Enum::name).toArray(String[]::new),sport);
        String[] goal={str(old,"goal")}; label(p,"项目目标");
        choices(p,new String[]{"默认","增肌","减脂"},new String[]{"","BULK","CUT"},goal);
        EditText note=field(p,"备注","选填",str(old,"note"),TEXT);
        EditText sort=field(p,"顺序","选填",str(old,"sort"),NUMBER);
        String url=path+"/items"+(old==null?"":"/"+str(old,"id"));
        Runnable done=()->{s.close();saved.run();};
        s.submit("保存项目",()->{
            if(value(note).length()>60){note.setError("最多 60 字");return;}
            if(sport[0].isEmpty()){a.toast("请先选择项目类型");return;}
            JSONObject body=item(Sport.valueOf(sport[0]));
            set(body,"goal",goal[0]);set(body,"note",value(note));
            if(!value(sort).isEmpty()) set(body,"sort",(int)number(sort,0,9999,true));
            a.save(url,old==null?"POST":"PUT",body,done);
        });
        if(old!=null) add(p,button("移除项目",RED,PAPER,()->confirm("移除项目",taskTitle(old),"移除",()->a.save(url,"DELETE",null,done))));
        s.show();
    }
}
