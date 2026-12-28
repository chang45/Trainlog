package cn.trainlog.mobile;

import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Atlas extends Section {
    final List<JSONObject> targets;
    private JSONObject selected;
    private String group="CHEST",query="";
    private boolean heat,loading,failed,review;
    private int days=7,revision;
    private LinearLayout parts,moves,groups,controls,selection;
    private BodyView model;
    private TextView map;
    private final Map<String,Integer> counts=new HashMap<>();
    private final Map<String,JSONObject> picks=new LinkedHashMap<>();
    Atlas(MainActivity a){
        super(a);
        try(InputStream in=a.getAssets().open("targets.json")){ targets=list(new JSONArray(read(in))); }
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    void show(LinearLayout p){
        header(p,"3D 训练","拖动旋转 · 双指缩放 · 轻点肌群",true,R.drawable.ic_refresh,"重置视角",()->{selected=null;model.focus("",0,86);render();});
        LinearLayout panel=card(p);pad(panel,10,10);
        LinearLayout top=add(panel,row());
        add(top,link("正面",()->model.face(0)),AUTO,AUTO,0);
        add(top,link("背面",()->model.face(180)),AUTO,AUTO,0);
        flex(top,new Space(a));
        map=add(top,button(heat?"退出热力图":"肌群热力图",heat?PAPER:BLUE,heat?BLUE:LIGHT,()->{}),AUTO,AUTO,0);
        map.setMinHeight(dp(40));map.setTextSize(13);
        model=add(panel,new BodyView(a,this::select),FULL,Math.max(260,Math.min(350,(int)Math.min(a.getResources().getConfiguration().screenHeightDp*.44,a.getResources().getConfiguration().screenWidthDp*.87))),0);
        tap(map,()->{heat=!heat;map.setText(heat?"退出热力图":"肌群热力图");map.setTextColor(heat?PAPER:BLUE);surface(map,heat?BLUE:LIGHT,15);if(heat)refreshHeat();else render();});
        LinearLayout bottom=add(panel,row());
        add(bottom,link("缩小",()->model.zoom(.8f)),AUTO,AUTO,0);
        flex(bottom,center("21 个肌群分区",12,MUTED,false));
        add(bottom,link("放大",()->model.zoom(1.25f)),AUTO,AUTO,0);
        gap(p,14);controls=add(p,col());groups=chips(p);gap(p,8);parts=chips(p);selection=add(p,col());gap(p,12);EditText search=add(p,input("搜索动作、器械或肌群",query,TEXT));surface(search,PAPER,15);Training.watch(search,()->{query=value(search);renderMoves();});moves=add(p,col());
        if(selected!=null)model.focus(str(selected,"id"),selected.optInt("angle"),selected.optInt("height"));
        render();a.workouts.loadCatalog(moves,items->{if(model.isAttachedToWindow())render();});if(heat)refreshHeat();
    }
    private static String key(String value){return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFKC).replaceAll("\\s+","").toLowerCase(Locale.ROOT);}
    static boolean matches(JSONObject target,String title){
        String name=key(title).replaceFirst("[（(]?\\d+(?:\\.\\d+)?(?:kg|公斤|千克|组|次|分钟|[x×*]\\d+).*$","").replaceFirst("训练$","");
        if(name.isEmpty())return false;
        if(name.equals(key(str(target,"name")))||name.equals(key(str(target,"label"))))return true;
        String aliases=switch(str(target,"id")){
            case "anterior"->"肩前束 肩部前束 前平举 绳索前平举 杠铃前平举 肩推 推肩 哑铃推举 哑铃肩推 杠铃推举 坐姿推肩 坐姿推举 器械推肩";
            case "lateral"->"肩中束 肩部中束 哑铃侧平举 绳索侧平举 坐姿哑铃侧平举 肩推 推肩 哑铃推举 哑铃肩推 杠铃推举 坐姿推肩 坐姿推举 器械推肩";
            case "rear"->"肩后束 肩部后束 后束飞鸟 俯身飞鸟 俯身哑铃飞鸟 反向飞鸟 哑铃反向飞鸟 俯身侧平举 俯身哑铃侧平举 蝴蝶机反向飞鸟 绳索面拉 肩后束飞鸟 绳索反向飞鸟 俯身反向飞鸟";
            case "middle"->"卧推 平板卧推 平板杠铃卧推 平板哑铃卧推";case "upper"->"上斜杠铃卧推";case "lower"->"下斜卧推 下斜杠铃卧推";default->"";};
        for(String movement:(str(target,"moves")+" "+aliases).split(" "))if(name.equals(key(movement)))return true;
        return false;
    }
    static int heatLevel(int count,int days){return count==0?0:count<=Math.max(1,days/7)?1:count<=Math.max(3,days*3/7)?2:3;}
    static Map<String,Integer> trainingDays(List<JSONObject> records,List<JSONObject> targets,List<JSONObject> catalog){
        Map<String,Set<String>> dates=new HashMap<>();Map<String,String> names=new HashMap<>();for(JSONObject move:catalog)if(!str(move,"serverId").isEmpty())names.put(str(move,"serverId"),str(move,"name"));
        for(JSONObject row:records){String type=str(row,"type"),group="ABS".equals(type)?"CORE":type,date=str(row,"trainingDate");if(date.isEmpty())continue;String title=str(row,"title");
            boolean match=false;for(JSONObject target:targets)if(group.equals(str(target,"group"))&&matches(target,title)){dates.computeIfAbsent(str(target,"id"),k->new HashSet<>()).add(date);match=true;}
            if(!match&&!row.isNull("exerciseId")){String fallback=names.getOrDefault(str(row,"exerciseId"),"");for(JSONObject target:targets)if(group.equals(str(target,"group"))&&matches(target,fallback))dates.computeIfAbsent(str(target,"id"),k->new HashSet<>()).add(date);}
        }
        Map<String,Integer> result=new HashMap<>();for(JSONObject target:targets){String id=str(target,"id");result.put(id,dates.getOrDefault(id,Collections.emptySet()).size());}return result;
    }
    private void refreshHeat(){
        int ticket=++revision,period=days;LocalDate end=b.date,start=end.minusDays(period-1);BodyView current=model;loading=true;failed=false;counts.clear();render();
        request(c->{List<JSONObject> rows=new ArrayList<>();for(int page=1;;page++){JSONObject result=(JSONObject)c.get(RECORDS+"?page="+page+"&size=100&from="+start+"&to="+end);rows.addAll(list(result.optJSONArray("items")));if(page>=result.optInt("totalPages"))break;}return rows;},rows->{if(ticket!=revision||model!=current||a.page!=ATLAS||!heat)return;counts.putAll(trainingDays(rows,targets,a.workouts.catalog()));loading=false;render();},e->{if(ticket==revision&&model==current&&a.page==ATLAS&&heat){loading=false;failed=true;render();}});
    }
    private void select(String key){
        for(JSONObject target:targets)if(str(target,"id").equals(key)){
            selected=target;group=str(target,"group");heat=false;review=false;map.setText("肌群热力图");map.setTextColor(BLUE);surface(map,LIGHT,15);
            model.focus(key,target.optInt("angle"),target.optInt("height"));render();return;
        }
    }
    private void render(){
        groups.removeAllViews();parts.removeAllViews();moves.removeAllViews();controls.removeAllViews();selection.removeAllViews();
        Map<String,Integer> colors=new HashMap<>();if(heat&&!loading&&!failed)counts.forEach((k,v)->colors.put(k,heatLevel(v,days)));model.colors(colors,heat);
        if(heat){LinearLayout periods=chips(controls);for(int period:new int[]{7,14,30})chip(periods,"近 "+period+" 天",days==period,()->{days=period;refreshHeat();});gap(controls,12);
            if(loading)blank(controls,"正在读取训练记录…");else if(failed)add(controls,button("热力图加载失败，点击重试",RED,PAPER,this::refreshHeat));else{add(controls,text("颜色代表实际训练天数，不代表训练强度或恢复程度。",13,MUTED,false));int low=Math.max(1,days/7),medium=Math.max(3,days*3/7);LinearLayout legend=add(controls,row());String[] labels={"0天",low==1?"1天":"1–"+low+"天",(low+1)+"–"+medium+"天",(medium+1)+"天以上"};int[] tones={0xffdce3dd,0xfff1cc85,0xff88b79a,0xff307553};for(int i=0;i<4;i++){LinearLayout c=flex(legend,col());c.setGravity(Gravity.CENTER);surface(add(c,new View(a),28,13,0),tones[i],4);add(c,center(labels[i],12,MUTED,false));}gap(controls,12);for(JSONObject target:targets)if(counts.getOrDefault(str(target,"id"),0)>0)pair(controls,str(target,"name"),counts.get(str(target,"id"))+" 天");}
        }
        for(String code:new String[]{"ALL","CHEST","SHOULDER","BACK","ARM","CORE","HIPS","LEG"}){
            String label="ALL".equals(code)?"全部":"CORE".equals(code)?"核心":Sport.valueOf(code).label;
            chip(groups,label,group.equals(code),()->{group=code;selected=null;review=false;model.focus("",0,86);render();});
        }
        for(JSONObject target:"ALL".equals(group)?Collections.<JSONObject>emptyList():on(targets,"group",group))chip(parts,str(target,"label"),target==selected,()->select(str(target,"id")));
        gap(selection,8);LinearLayout actions=add(selection,row());flex(actions,button(review?"返回推荐动作":"已选 "+picks.size()+" 个动作",BLUE,LIGHT,()->{review=!review;render();}));gap(actions,8);TextView start=flex(actions,primary("开始训练",()->{if(picks.isEmpty()){a.toast("请先选择训练动作");return;}if(a.workouts.addSelected(new ArrayList<>(picks.values()))){picks.clear();review=false;}}));start.setEnabled(!picks.isEmpty());start.setAlpha(picks.isEmpty()?.55f:1);
        renderMoves();
    }
    private void renderMoves(){
        if(moves==null)return;moves.removeAllViews();
        section(moves,review?"本次已选":selected==null?"推荐动作":str(selected,"name"),"动作库",()->a.push(LIBRARY));
        List<JSONObject> suggestions=new ArrayList<>();
        if(review)suggestions.addAll(picks.values());else for(JSONObject item:a.workouts.catalog()){
            String actual="ABS".equals(str(item,"type"))?"CORE":str(item,"type");if(("ALL".equals(group)||actual.equals(group))&&(selected==null||matches(selected,str(item,"name"))))suggestions.add(item);
        }
        String needle=key(query);if(!needle.isEmpty())suggestions.removeIf(item->!key(str(item,"name")+" "+str(item,"equipment")+" "+Sport.of(item).label+" "+str(item,"description")).contains(needle));
        add(moves,text(suggestions.size()+" 个动作 · 点击查看，勾选加入训练",12,MUTED,false));gap(moves,8);
        if(suggestions.isEmpty())blank(moves,"暂无匹配动作，试试其他肌群或关键词");else for(JSONObject item:suggestions){String key=str(item,"serverId").isEmpty()?str(item,"name"):str(item,"serverId");LinearLayout card=card(moves);pad(card,12,5);LinearLayout row=add(card,row());LinearLayout info=flex(row,col());entry(info,R.drawable.ic_workout,BLUE,LIGHT,str(item,"name"),str(item,"equipment"),"",()->a.workouts.detail(item));CheckBox box=new CheckBox(a);box.setChecked(picks.containsKey(key));box.setContentDescription("选择 "+str(item,"name"));add(row,box,AUTO,AUTO,0);box.setOnCheckedChangeListener((v,checked)->{if(checked){if(picks.size()+list(b.draft().optJSONArray("records")).size()>=30){a.toast("每次训练最多 30 个动作");render();return;}picks.put(key,item);}else picks.remove(key);render();});gap(moves,8);}
    }
}
