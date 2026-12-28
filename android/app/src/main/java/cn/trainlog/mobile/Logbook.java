package cn.trainlog.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.*;

final class Logbook {
    enum Sport {
        CHEST("胸部"), SHOULDER("肩部"), BACK("背部"), LEG("腿部"), ABS("核心"), HIPS("臀部"), ARM("手臂"),
        INCLINE("爬坡"), CYCLING("骑行"), RUNNING("跑步"), WALKING("步行"), JUMP_ROPE("跳绳"),
        ROWING("划船机"), ELLIPTICAL("椭圆机"), SWIMMING("游泳"), AEROBICS("有氧操"), HIIT("间歇训练");
        final String label;
        Sport(String label){ this.label=label; }
        boolean cardio(){ return ordinal()>=INCLINE.ordinal(); }
        String category(){ return cardio()?"CARDIO":"STRENGTH"; }
        String title(){ return label+(cardio()?"":"训练"); }
        static Sport of(JSONObject o){
            try { return valueOf(str(o,"type")); }
            catch(IllegalArgumentException e){ return "CARDIO".equals(str(o,"category"))?RUNNING:CHEST; }
        }
    }
    enum Meal {
        BREAKFAST("早餐",R.drawable.ic_sun), LUNCH("午餐",R.drawable.ic_bowl), DINNER("晚餐",R.drawable.ic_moon);
        final String title;
        final int icon;
        Meal(String title,int icon){ this.title=title; this.icon=icon; }
    }
    static final String RECORDS="/training/records", FOOD="/diet/records", PLANS="/training/programs",
        SESSION="/workouts/sessions", PROFILE="/auth/profile", PASSWORD="/auth/password";
    static final String[] WEEK={"一","二","三","四","五","六","日"};
    final SharedPreferences local;
    final List<JSONObject> catalog;
    List<JSONObject> training=new ArrayList<>(), food=new ArrayList<>(), plans=new ArrayList<>(),
            weekly=new ArrayList<>(), awards=new ArrayList<>();
    JSONObject user = obj();
    LocalDate date=LocalDate.now();
    String draftKey;

    Logbook(Context context){
        local=context.getSharedPreferences("logbook",Context.MODE_PRIVATE);
        try(InputStream in=context.getAssets().open("exercises.json")){
            catalog=list(new JSONArray(read(in)));
        } catch(Exception e){ throw new IllegalStateException(e); }
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] bytes=new byte[8192];
        int count;
        while((count=in.read(bytes))!=-1) out.write(bytes,0,count);
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
    static JSONObject obj(Object... kv){
        JSONObject out=new JSONObject();
        for(int i=0;i<kv.length;i+=2) set(out,(String)kv[i],kv[i+1]);
        return out;
    }
    static void set(JSONObject out,String k,Object value){
        try{ out.put(k,value); } catch(JSONException e){ throw new IllegalArgumentException(k,e); }
    }
    static JSONObject parse(String json){
        try{ return new JSONObject(json); } catch(JSONException e){ return obj(); }
    }
    static String str(JSONObject o,String k){ return o==null||o.isNull(k)?"":o.optString(k,"").trim(); }
    static List<JSONObject> list(JSONArray data){
        List<JSONObject> result=new ArrayList<>();
        if(data!=null) for(int i=0;i<data.length();i++) if(data.optJSONObject(i)!=null) result.add(data.optJSONObject(i));
        return result;
    }
    static String fmt(double n){
        return java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }
    static String md(LocalDate d){ return d.getMonthValue()+"月"+d.getDayOfMonth()+"日"; }
    static String day(LocalDate d){ return md(d)+"  周"+WEEK[d.getDayOfWeek().getValue()-1]; }
    static double sum(List<JSONObject> rows,String key){
        double total=0;
        for(JSONObject o:rows) total+=o.optDouble(key,0);
        return total;
    }
    static List<JSONObject> on(List<JSONObject> data,String key,String text){
        List<JSONObject> result=new ArrayList<>();
        for(JSONObject row:data) if(text.equals(str(row,key))) result.add(row);
        return result;
    }
    static double volume(JSONObject row){
        List<JSONObject> details=list(row.optJSONArray("setDetails"));
        if(details.isEmpty()) return row.optDouble("weightKg",0)*row.optInt("sets")*row.optInt("reps");
        double v=0;
        for(JSONObject set:details) v+=set.optDouble("weightKg",0)*set.optInt("reps");
        return v;
    }
    LocalDate monday(){ return date.with(DayOfWeek.MONDAY); }
    List<JSONObject> meals(){ return on(food,"eatenDate",date.toString()); }
    List<JSONObject> records(LocalDate when){ return on(training,"trainingDate",when.toString()); }
    List<JSONObject> week(){
        List<JSONObject> rows=new ArrayList<>();
        for(int n=0;n<7;n++) rows.addAll(records(monday().plusDays(n)));
        return rows;
    }
    JSONObject active(){
        for(JSONObject plan:plans) if(plan.optBoolean("active")) return plan;
        return obj();
    }
    static JSONObject item(Sport sport){ return obj("type",sport.name(),"category",sport.category()); }
    void clearAccount(){
        draftKey=null; user=obj(); date=LocalDate.now();
        training=new ArrayList<>(); food=new ArrayList<>(); plans=new ArrayList<>();
        weekly=new ArrayList<>(); awards=new ArrayList<>();
    }
    void login(String url,JSONObject profile){
        LocalDate selected=date;
        clearAccount(); date=selected;
        draftKey=url+"/"+str(profile,"id");
        user=profile;
    }
    JSONObject draft(){ return draftKey==null?obj():parse(local.getString(draftKey,"{}")); }
    void draft(JSONObject draft){
        if(draftKey!=null) local.edit().putString(draftKey,draft==null?null:draft.toString()).apply();
    }

    // 以服务器周任务为准。未生成周任务时，每个日期、训练类型组合只能完成一个计划项。
    List<JSONObject> tasks(){
        List<JSONObject> result=new ArrayList<>();
        JSONObject current=active();
        for(JSONObject task:weekly){
            if(!task.isNull("coachRelationId") || str(current,"id").equals(str(task,"programId"))) result.add(task);
        }
        if(!result.isEmpty() || "COACH".equals(str(current,"source"))) return result;
        List<JSONObject> rows=week();
        Set<String> used=new HashSet<>();
        for(JSONObject o:list(current.optJSONArray("items"))) result.add(parse(o.toString()));
        for(boolean exact:new boolean[]{true,false}){
            for(JSONObject t:result){
                if(exact==str(t,"type").isEmpty()) continue;
                String key=exact?"type":"category";
                for(JSONObject r:rows){
                    if(str(t,key).equals(str(r,key)) && used.add(str(r,"trainingDate")+":"+str(r,"type"))){
                        set(t,"recordId",r.opt("id"));
                        break;
                    }
                }
            }
        }
        return result;
    }
    static boolean done(JSONObject task){ return !task.isNull("recordId")||"DONE".equals(str(task,"status")); }
    static String taskTitle(JSONObject task){
        if(str(task,"type").isEmpty()) return Sport.of(task).cardio()?"有氧训练":"力量训练";
        return Sport.of(task).title();
    }
    static int completed(List<JSONObject> tasks){
        int total=0;
        for(JSONObject task:tasks) if(done(task)) total++;
        return total;
    }
}
