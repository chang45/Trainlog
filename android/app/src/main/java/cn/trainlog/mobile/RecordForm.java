package cn.trainlog.mobile;

import android.app.AlertDialog;
import android.widget.*;
import org.json.*;
import java.time.LocalDate;
import java.util.*;
import static cn.trainlog.mobile.Logbook.*;

/** 独立的快速记录表单，不创建或覆盖进行中的训练草稿。 */
final class RecordForm extends Section {
    RecordForm(MainActivity a){super(a);}
    void show(JSONObject old){
        Sheet sheet=new Sheet(old==null?"快速记录":"修改训练记录");LinearLayout p=sheet.box;
        Sport[] sport={old==null?Sport.CHEST:Sport.of(old)};
        Object[] exerciseId={old==null?JSONObject.NULL:old.opt("exerciseId")};
        LocalDate[] date={old==null?b.date:LocalDate.parse(str(old,"trainingDate"))};
        TextView type=add(p,button(sport[0].title(),BLUE,LIGHT,()->{}));
        EditText title=field(p,"动作名称","训练项目",old==null?sport[0].title():str(old,"title"),TEXT);
        TextView dateLabel=add(p,link(date[0].toString(),()->{}));tap(dateLabel,()->pickDate(date[0],d->{date[0]=d;dateLabel.setText(d.toString());}));
        EditText duration=field(p,"训练时长（分钟）","1 至 1440",old==null?"45":str(old,"durationMinutes"),NUMBER);
        LinearLayout metrics=add(p,col());
        LinearLayout strength=add(metrics,col());
        EditText sets=field(strength,"组数","1 至 99",old==null||old.isNull("sets")?"4":str(old,"sets"),NUMBER);
        EditText reps=field(strength,"次数","1 至 200",old==null||old.isNull("reps")?"8":str(old,"reps"),NUMBER);
        EditText weight=field(strength,"负重（kg）","选填 / 自重",str(old,"weightKg"),DECIMAL);
        CheckBox detailed=new CheckBox(a);detailed.setText("逐组记录重量和次数");add(strength,detailed);
        LinearLayout setList=add(strength,col());List<EditText[]> perSet=new ArrayList<>();
        List<JSONObject> originals=old==null?Collections.emptyList():list(old.optJSONArray("setDetails"));
        for(JSONObject item:originals)setLine(setList,perSet,str(item,"weightKg"),str(item,"reps"),str(item,"restSeconds"));
        TextView addSet=add(strength,link("＋ 添加一组",()->{if(perSet.size()<99){EditText[] prev=perSet.isEmpty()?null:perSet.get(perSet.size()-1);setLine(setList,perSet,prev==null?value(weight):value(prev[0]),prev==null?value(reps):value(prev[1]),prev==null?"60":value(prev[2]));}}));
        Runnable details=()->{boolean active=detailed.isChecked();setList.setVisibility(active?android.view.View.VISIBLE:android.view.View.GONE);addSet.setVisibility(active?android.view.View.VISIBLE:android.view.View.GONE);for(EditText field:new EditText[]{sets,reps,weight})field.setEnabled(!active);if(active&&perSet.isEmpty()){int n=4;try{n=Math.max(1,Math.min(99,Integer.parseInt(value(sets))));}catch(NumberFormatException ignored){}for(int i=0;i<n;i++)setLine(setList,perSet,value(weight),value(reps),"60");}};
        detailed.setChecked(!originals.isEmpty());detailed.setOnCheckedChangeListener((v,checked)->details.run());details.run();
        LinearLayout cardio=add(metrics,col());EditText distance=field(cardio,"距离（km）","选填",str(old,"distanceKm"),DECIMAL);
        String source=str(old,"calorieSource");EditText calories=field(p,"消耗（千卡）","留空自动估算",source.equals("AI")||source.equals("FORMULA")?"":str(old,"calories"),NUMBER);
        EditText intensity=field(p,"主观强度 RPE（1–10）","选填",old==null?"6":str(old,"intensity"),NUMBER);
        EditText notes=field(p,"备注","选填",str(old,"notes"),TEXT);
        Runnable mode=()->{type.setText(sport[0].title());strength.setVisibility(sport[0].cardio()?android.view.View.GONE:android.view.View.VISIBLE);cardio.setVisibility(sport[0].cardio()?android.view.View.VISIBLE:android.view.View.GONE);};mode.run();
        tap(type,()->{String[] labels=Arrays.stream(Sport.values()).map(Sport::title).toArray(String[]::new);new AlertDialog.Builder(a).setTitle("训练项目").setItems(labels,(d,n)->{if(value(title).equals(sport[0].title()))title.setText(labels[n]);sport[0]=Sport.values()[n];exerciseId[0]=JSONObject.NULL;mode.run();}).show();});
        add(p,link("从动作库选择",()->{
            Sheet picker=new Sheet("选择动作");EditText search=add(picker.box,input("搜索动作名称","",TEXT));LinearLayout results=add(picker.box,col());
            final List<JSONObject> available=new ArrayList<>();
            Runnable draw=()->{results.removeAllViews();String q=value(search).toLowerCase(Locale.ROOT);int count=0;for(JSONObject m:available){if(!str(m,"name").toLowerCase(Locale.ROOT).contains(q))continue;if(count++>=40)break;entry(results,R.drawable.ic_workout,BLUE,LIGHT,str(m,"name"),str(m,"equipment"),"",()->{sport[0]=Sport.of(m);exerciseId[0]=m.has("serverId")?m.opt("serverId"):JSONObject.NULL;title.setText(str(m,"name"));mode.run();picker.close();});}};Training.watch(search,draw);java.util.function.Consumer<List<JSONObject>> show=items->{available.clear();available.addAll(items);draw.run();};
            picker.show();a.workouts.loadCatalog(results,show);
        }));
        sheet.submit("保存记录",()->{
            JSONObject body=item(sport[0]);set(body,"exerciseId",exerciseId[0]==null?JSONObject.NULL:exerciseId[0]);set(body,"title",required(title,80));set(body,"trainingDate",date[0].toString());set(body,"durationMinutes",(int)number(duration,1,1440,true));
            set(body,"calories",value(calories).isEmpty()?JSONObject.NULL:(int)number(calories,0,99999,false));set(body,"intensity",value(intensity).isEmpty()?JSONObject.NULL:(int)number(intensity,1,10,false));
            if(value(notes).length()>500){notes.setError("最多 500 字");return;}set(body,"notes",value(notes));
            JSONArray detailsArray=new JSONArray();
            if(sport[0].cardio()){set(body,"distanceKm",value(distance).isEmpty()?JSONObject.NULL:number(distance,0,9999,false));}
            else if(detailed.isChecked()){
                for(EditText[] row:perSet)detailsArray.put(obj("weightKg",value(row[0]).isEmpty()?JSONObject.NULL:number(row[0],0,999,false),"reps",(int)number(row[1],1,200,true),"restSeconds",(int)number(row[2],0,3600,false)));
                set(body,"sets",detailsArray.length());set(body,"reps",detailsArray.optJSONObject(0).optInt("reps"));set(body,"weightKg",detailsArray.optJSONObject(0).opt("weightKg"));
            }else{set(body,"sets",(int)number(sets,1,99,true));set(body,"reps",(int)number(reps,1,200,true));set(body,"weightKg",value(weight).isEmpty()?JSONObject.NULL:number(weight,0,999,false));}
            set(body,"setDetails",detailsArray);
            a.save(old==null?RECORDS:RECORDS+"/"+str(old,"id"),old==null?"POST":"PUT",body,()->{sheet.close();a.toast("训练记录已保存");if(a.page==MainActivity.Page.HISTORY)a.history.refresh();});
        });sheet.show();
    }
    private void setLine(LinearLayout box,List<EditText[]> all,String weight,String reps,String rest){
        LinearLayout row=add(box,row());gap(row,4);EditText w=flex(row,input("kg",weight,DECIMAL));gap(row,4);EditText r=flex(row,input("次数",reps,NUMBER));gap(row,4);EditText seconds=flex(row,input("休息秒",rest,NUMBER));EditText[] fields={w,r,seconds};all.add(fields);
        add(row,action(R.drawable.ic_minus,"移除组",()->{if(all.size()>1){all.remove(fields);box.removeView(row);}}),40,44,0);gap(box,4);
    }
}
