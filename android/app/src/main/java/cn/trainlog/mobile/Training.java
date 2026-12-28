package cn.trainlog.mobile;

import android.app.*;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Training extends Section {
    private String filter="全部",query="",difficulty="",equipment="";
    private List<JSONObject> onlineCatalog;
    void quickRecord(JSONObject old){new RecordForm(a).show(old);}
    List<JSONObject> catalog(){return onlineCatalog==null?b.catalog:onlineCatalog;}
    static JSONObject normalizeMove(JSONObject server,List<JSONObject> local){
        JSONObject m=parse(server.toString());set(m,"serverId",server.opt("id"));set(m,"level",str(server,"difficulty"));
        String group=str(server,"muscleGroup"),name=str(server,"name").toLowerCase(Locale.ROOT);
        if("CARDIO".equals(str(server,"category"))){String[] pattern={"间歇|hiit","跳绳|jump.?rope","椭圆|elliptical","划船|rowing","泳|swim","骑|单车|bike|cycl","爬坡|登阶|楼梯|incline","步行|快走|慢走|walking","开合|登山跑|波比|有氧操|aerobic"};Sport[] kinds={Sport.HIIT,Sport.JUMP_ROPE,Sport.ELLIPTICAL,Sport.ROWING,Sport.SWIMMING,Sport.CYCLING,Sport.INCLINE,Sport.WALKING,Sport.AEROBICS};group="RUNNING";for(int i=0;i<pattern.length;i++)if(java.util.regex.Pattern.compile(pattern[i]).matcher(name).find()){group=kinds[i].name();break;}}
        set(m,"type","CORE".equals(group)?"ABS":group);
        for(JSONObject bundled:local)if(str(server,"name").equals(str(bundled,"name"))){set(m,"video",str(bundled,"video"));set(m,"note",str(bundled,"note"));break;}
        return m;
    }
    void loadCatalog(LinearLayout box,java.util.function.Consumer<List<JSONObject>> show){
        show.accept(catalog());
        request(c->{Object data=c.get("/exercises");if(!(data instanceof JSONArray array))throw new java.io.IOException();List<JSONObject> items=new ArrayList<>();for(JSONObject server:list(array))items.add(normalizeMove(server,b.catalog));return items;},items->{onlineCatalog=items;if(box.isAttachedToWindow())show.accept(items);},e->{if(box.isAttachedToWindow())a.toast("动作库同步失败，暂时显示本地动作");});
    }
    private String videoUrl(JSONObject m){for(String key:new String[]{"anglesPlaybackUrl","playbackUrl","videoUrl"}){String url=str(m,key);if(url.startsWith("https://"))return url;}return "";}
    private boolean grid;
    private final Map<String,RestTimer> timers=new LinkedHashMap<>();
    private static final class RestTimer {String label;long until;RestTimer(String label,long until){this.label=label;this.until=until;}}
    Training(MainActivity a){ super(a);grid=b.local.getBoolean("libraryGrid",true); }
    int asset(JSONObject move,String kind){
        int index=Integer.parseInt(str(move,"video"))-1;
        return "raw".equals(kind)?Media.VIDEOS[index]:Media.COVERS[index];
    }
    private final android.util.LruCache<String,android.graphics.Bitmap> covers=new android.util.LruCache<>(18);
    void thumb(ImageView img,JSONObject m){
        String key=str(m,"video");
        if(key.isEmpty()){img.setImageResource(R.drawable.ic_workout);remotePoster(img,m);return;}
        android.graphics.Bitmap bitmap=covers.get(key);
        if(bitmap==null){
            android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
            options.inSampleSize=4;
            bitmap=android.graphics.BitmapFactory.decodeResource(a.getResources(),asset(m,"drawable"),options);
            if(bitmap!=null) covers.put(key,bitmap);
        }
        img.setImageBitmap(bitmap);remotePoster(img,m);
    }
    private void remotePoster(ImageView img,JSONObject m){
        String url=str(m,"posterUrl");if(url.isEmpty())url=str(m,"coverUrl");if(!url.startsWith("https://"))return;final String source=url;img.setTag(source);android.graphics.Bitmap cached=covers.get(source);if(cached!=null){img.setImageBitmap(cached);return;}Api owner=a.api;
        okhttp3.Request request;try{request=new okhttp3.Request.Builder().url(source).build();}catch(IllegalArgumentException invalid){return;}
        Attachments.http.newCall(request).enqueue(new okhttp3.Callback(){
            public void onFailure(okhttp3.Call c,java.io.IOException e){}
            public void onResponse(okhttp3.Call c,okhttp3.Response result){try(result){if(!result.isSuccessful()||result.body()==null)return;okio.BufferedSource data=result.body().source();if(data.request(5242881))return;byte[] bytes=data.readByteArray();android.graphics.BitmapFactory.Options opt=new android.graphics.BitmapFactory.Options();opt.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);opt.inJustDecodeBounds=false;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>360)opt.inSampleSize*=2;android.graphics.Bitmap decoded=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);if(decoded!=null)a.main.post(()->{if(a.api==owner){covers.put(source,decoded);if(img.isAttachedToWindow()&&source.equals(img.getTag()))img.setImageBitmap(decoded);}});}catch(java.io.IOException|IllegalArgumentException ignored){}}
        });
    }
    String level(JSONObject move){
        return switch(str(move,"level")){case "BEGINNER"->"入门";case "INTERMEDIATE"->"进阶";default->"高级";};
    }
    void library(LinearLayout p){
        header(p,"动作库","训练动作、肌群及教学演示",true,R.drawable.ic_refresh,"刷新",()->a.render(false));
        EditText search=add(p,input("搜索动作、器械或肌群",query,TEXT));
        surface(search,PAPER,15); gap(p,14);
        LinearLayout categories=chips(p);
        gap(p,8);LinearLayout advanced=add(p,row());
        gap(p,12);LinearLayout layouts=add(p,row());
        flex(layouts,button("网格",grid?PAPER:BLUE,grid?BLUE:LIGHT,()->{grid=true;b.local.edit().putBoolean("libraryGrid",true).apply();a.render(true);}));gap(layouts,8);
        flex(layouts,button("列表",grid?BLUE:PAPER,grid?LIGHT:BLUE,()->{grid=false;b.local.edit().putBoolean("libraryGrid",false).apply();a.render(true);}));
        gap(p,14); LinearLayout results=add(p,col());
        Runnable reload=()->{
            results.removeAllViews();
            List<JSONObject> matches=new ArrayList<>();
            for(JSONObject move:catalog()){
                Sport sport=Sport.of(move);
                String group=sport.cardio()?"有氧":sport.label;
                if(!filter.equals("全部")&&!filter.equals(group)) continue;
                if(!difficulty.isEmpty()&&!difficulty.equals(str(move,"level")))continue;
                if(!equipment.isEmpty()&&!Arrays.stream(str(move,"equipment").split("[、或，,/]")).map(String::trim).anyMatch(equipment::equals))continue;
                String haystack=str(move,"name")+str(move,"equipment")+group+sport.label+str(move,"description");
                if(haystack.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) matches.add(move);
            }
            matches.sort(Comparator.comparing(m->str(m,"video").isEmpty()));
            if(matches.isEmpty()) empty(results,"没有匹配的动作","换个关键词或肌群试试");
            else {add(results,text(matches.size()+" 个训练动作",13,MUTED,false));gap(results,10);showPage(results,matches,0);}
        };
        filters(categories,reload);
        watch(search,()->{query=value(search); reload.run();});
        reload.run();
        java.util.function.Consumer<List<JSONObject>> update=items->{advanced.removeAllViews();flex(advanced,button(difficulty.isEmpty()?"全部难度":level(obj("level",difficulty)),BLUE,LIGHT,()->new AlertDialog.Builder(a).setTitle("难度").setItems(new String[]{"全部","入门","进阶","高级"},(d,i)->{difficulty=new String[]{"","BEGINNER","INTERMEDIATE","ADVANCED"}[i];a.render(true);}).show()));gap(advanced,8);flex(advanced,button(equipment.isEmpty()?"全部器械":equipment,BLUE,LIGHT,()->{Set<String> values=new TreeSet<>();for(JSONObject m:catalog())for(String e:str(m,"equipment").split("[、或，,/]"))if(!e.trim().isEmpty())values.add(e.trim());List<String> options=new ArrayList<>();options.add("全部");options.addAll(values);new AlertDialog.Builder(a).setTitle("器械").setItems(options.toArray(new String[0]),(d,i)->{equipment=i==0?"":options.get(i);a.render(true);}).show();}));reload.run();};
        loadCatalog(results,update);
    }
    void filters(LinearLayout parent,Runnable reload){
        parent.removeAllViews();
        for(String label:new String[]{"全部","胸部","背部","腿部","臀部","肩部","手臂","核心","有氧"}){
            chip(parent,label,label.equals(filter),()->{ filter=label; filters(parent,reload); reload.run(); });
        }
    }
    void showPage(LinearLayout results,List<JSONObject> matches,int offset){
        int next=Math.min(offset+12,matches.size());
        if(grid){LinearLayout line=null;for(int i=offset;i<next;i++){JSONObject m=matches.get(i);if((i-offset)%2==0){line=add(results,row());line.setGravity(Gravity.TOP);gap(results,10);}else gap(line,10);LinearLayout tile=flex(line,col());surface(tile,PAPER,16);pad(tile,9,9);ImageView image=add(tile,new ImageView(a),FULL,106,0);image.setScaleType(ImageView.ScaleType.CENTER_CROP);surface(image,LIGHT,12);image.setClipToOutline(true);thumb(image,m);gap(tile,8);add(tile,one(str(m,"name"),15,INK,true));gap(tile,4);add(tile,one(Sport.of(m).label+" · "+level(m),12,BLUE,false));add(tile,one(str(m,"equipment"),12,MUTED,false));tap(tile,()->detail(m));if(i==next-1&&(i-offset)%2==0)flex(line,new Space(a));}}else{
        LinearLayout box=card(results); pad(box,12,4);
        for(JSONObject m:matches.subList(offset,next)){
            if(box.getChildCount()>0) line(box);
            LinearLayout r=add(box,row()); pad(r,0,10);
            if(str(m,"video").isEmpty()&&str(m,"posterUrl").isEmpty()&&str(m,"coverUrl").isEmpty()) add(r,badge(R.drawable.ic_workout,BLUE,LIGHT),54,54,0);
            else{
                ImageView img=add(r,new ImageView(a),68,60,0);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP); surface(img,PAPER,11);
                thumb(img,m);
            }
            gap(r,11);
            LinearLayout labels=flex(r,col());
            add(labels,one(str(m,"name"),16,INK,true)); gap(labels,5);
            add(labels,one(Sport.of(m).label+"  ·  "+level(m)+"  ·  "+str(m,"equipment"),12,MUTED,false));
            add(r,icon(R.drawable.ic_chevron_right,MUTED),20,20,0);
            tap(r,()->detail(m));
        }
        }
        if(next<matches.size()){
            TextView more=add(results,link("查看更多  "+next+" / "+matches.size(),()->{}));
            tap(more,()->{results.removeView(more); gap(results,10); showPage(results,matches,next);});
        }
    }
    void detail(JSONObject m){
        if(m.has("serverId")&&m.optLong("mediaExpiresAt",Long.MAX_VALUE)<System.currentTimeMillis()+60000){
            request(c->normalizeMove((JSONObject)c.get("/exercises/"+str(m,"serverId")),b.catalog),fresh->{if(a.page==LIBRARY||a.page==ATLAS||a.page==HOME||a.page==WORKOUT)displayDetail(fresh);},e->displayDetail(m));return;
        }
        displayDetail(m);
    }
    private void displayDetail(JSONObject m){
        Sheet sheet=new Sheet(str(m,"name")); LinearLayout p=sheet.box;
        add(p,text(Sport.of(m).label+"   /   "+level(m)+"   /   "+str(m,"equipment"),14,BLUE,true));
        Map<String,String> sources=new LinkedHashMap<>();
        String angles=str(m,"anglesPlaybackUrl"),single=str(m,"playbackUrl");if(single.isEmpty())single=str(m,"videoUrl");
        if(angles.startsWith("https://"))sources.put("多角度",angles);
        if(single.startsWith("https://")&&!sources.containsValue(single))sources.put("标准演示",single);
        if(!str(m,"video").isEmpty())sources.put("本地演示","android.resource://"+a.getPackageName()+"/"+asset(m,"raw"));
        if(!sources.isEmpty()){
            gap(p,14);LinearLayout choices=chips(p);gap(p,8);
            FrameLayout frame=add(p,new FrameLayout(a),FULL,205,0);surface(frame,LIGHT,14);frame.setClipToOutline(true);
            final VideoView[] active={null};String[] current={sources.keySet().iterator().next()};
            Runnable stop=()->{if(active[0]!=null){active[0].stopPlayback();active[0]=null;}};
            Runnable poster=()->{stop.run();frame.removeAllViews();ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb(image,m);frame.addView(image,new FrameLayout.LayoutParams(FULL,FULL));TextView play=button("播放演示",PAPER,BLUE,()->{});frame.addView(play,new FrameLayout.LayoutParams(AUTO,AUTO,Gravity.BOTTOM|Gravity.END));
                tap(play,()->{frame.removeAllViews();VideoView video=new VideoView(a);active[0]=video;frame.addView(video,new FrameLayout.LayoutParams(FULL,FULL,Gravity.CENTER));video.setOnErrorListener((mp,what,extra)->{if(active[0]!=video)return true;a.toast("视频暂时无法播放，可切换其他演示或重试");frame.post(()->{if(active[0]==video){stop.run();frame.removeAllViews();addRetry(frame,m,play);}});return true;});video.setOnPreparedListener(player->{if(active[0]==video){player.setLooping(true);player.setVolume(0,0);video.start();}});video.setVideoURI(Uri.parse(sources.get(current[0])));video.setOnClickListener(v->{if(video.isPlaying())video.pause();else video.start();});});
            };
            Runnable[] tabs={null};tabs[0]=()->{choices.removeAllViews();for(String name:sources.keySet())chip(choices,name,name.equals(current[0]),()->{current[0]=name;tabs[0].run();poster.run();});};tabs[0].run();poster.run();sheet.onClose=stop;
        }
        gap(p,16); add(p,text(str(m,"description"),15,INK,true));
        for(String tip:str(m,"tips").split("；")){ gap(p,7); add(p,text("•  "+tip,14,MUTED,false)); }
        if(!str(m,"note").isEmpty()){ gap(p,10); add(p,text(str(m,"note"),13,ORANGE,false)); }
        sheet.submit("加入训练",()->{sheet.close(); composeMove(m);});
        sheet.show();
    }
    private void addRetry(FrameLayout frame,JSONObject m,TextView play){ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb(image,m);frame.addView(image,new FrameLayout.LayoutParams(FULL,FULL));play.setText("重新播放");frame.addView(play,new FrameLayout.LayoutParams(AUTO,AUTO,Gravity.BOTTOM|Gravity.END));}
    boolean addSelected(List<JSONObject> moves){
        JSONObject draft=b.draft();List<JSONObject> records=list(draft.optJSONArray("records"));if(records.size()+moves.size()>30){a.toast("每次训练最多 30 个动作");return false;}
        if(draft.length()==0)draft=obj("clientId",UUID.randomUUID().toString(),"title","肌群训练","trainingDate",b.date.toString(),"records",new JSONArray());
        for(JSONObject move:moves){JSONObject row=item(Sport.of(move));set(row,"title",str(move,"name"));if(move.has("serverId"))set(row,"exerciseId",move.opt("serverId"));set(row,"needsInput",true);records.add(row);}
        set(draft,"records",new JSONArray(records));b.draft(draft);a.push(WORKOUT);return true;
    }
    private void composeMove(JSONObject move){compose(Sport.of(move),str(move,"name"),null,move.opt("serverId"));}
    void start(Sport suggested){
        if(b.draft().length()>0){ a.push(WORKOUT); return; }
        if(suggested==null) chooseType();
        else compose(suggested,"",null);
    }
    void chooseType(){
        Sheet s=new Sheet("选择训练项目");
        for(boolean cardio:new boolean[]{false,true}){
            gap(s.box,10); add(s.box,text(cardio?"有氧训练":"力量训练",14,MUTED,true));
            LinearLayout r=null; int index=0;
            for(Sport sport:Sport.values()) if(sport.cardio()==cardio){
                if(index++%3==0){ gap(s.box,9); r=add(s.box,row()); r.setWeightSum(3); }
                else gap(r,8);
                flex(r,button(sport.label,cardio?GREEN:BLUE,cardio?MINT:LIGHT,()->{
                    s.close(); compose(sport,"",null);
                }));
            }
        }
        gap(s.box,12); add(s.box,link("从动作库选择",()->{s.close(); a.push(LIBRARY);}));
        s.show();
    }
    void compose(Sport sport,String name,JSONObject existing){compose(sport,name,existing,existing==null?null:existing.opt("exerciseId"));}
    void compose(Sport sport,String name,JSONObject existing,Object exerciseId){
        Sheet s=new Sheet(sport.title()); LinearLayout p=s.box;
        EditText title=field(p,"动作名称","填写动作名称",name.isEmpty()?sport.title():name,TEXT);
        EditText duration=field(p,"时长（分钟）","1 至 1440",existing==null?"":str(existing,"durationMinutes"),NUMBER);
        EditText energy=field(p,"消耗（千卡，留空自动估算）","选填",str(existing,"calories"),NUMBER);
        EditText intensity=field(p,"主观强度 RPE（1–10）","选填",str(existing,"intensity"),NUMBER);
        EditText notes=field(p,"备注","选填",str(existing,"notes"),TEXT);
        EditText distance=sport.cardio()?field(p,"距离（公里）","选填",str(existing,"distanceKm"),DECIMAL):null;
        List<EditText[]> sets=new ArrayList<>();
        if(!sport.cardio()){
            gap(p,17);
            LinearLayout heading=add(p,row());
            flex(heading,text("逐组记录",16,INK,true));
            add(heading,link("休息 60 秒",this::rest),AUTO,AUTO,0);
            LinearLayout labels=add(p,row());flex(labels,center("重量 kg",13,MUTED,false));flex(labels,center("次数",13,MUTED,false));flex(labels,center("休息秒",13,MUTED,false));
            LinearLayout fields=add(p,col());
            if(existing!=null){
                for(JSONObject set:list(existing.optJSONArray("setDetails")))
                    setLine(fields,sets,str(set,"weightKg"),str(set,"reps"),str(set,"restSeconds"));
            }
            if(sets.isEmpty()&&existing!=null&&existing.optInt("sets")>0){for(int i=0;i<Math.min(99,existing.optInt("sets"));i++)setLine(fields,sets,str(existing,"weightKg"),str(existing,"reps"),"60");}
            if(sets.isEmpty()) setLine(fields,sets,"","10","60");
            add(p,link("＋  添加一组",()->{
                if(sets.size()>=99){ a.toast("最多记录 99 组"); return; }
                EditText[] last=sets.get(sets.size()-1);
                setLine(fields,sets,value(last[0]),value(last[1]),value(last[2]));
            }));
        }
        s.submit(existing==null?"加入本次训练":"更新动作",()->{
            JSONObject row=item(sport);
            if(exerciseId!=null) set(row,"exerciseId",exerciseId);
            set(row,"title",required(title,80));
            set(row,"durationMinutes",(int)number(duration,1,1440,true));
            if(!value(energy).isEmpty()) set(row,"calories",(int)number(energy,0,99999,false));
            if(!value(intensity).isEmpty())set(row,"intensity",(int)number(intensity,1,10,false));
            if(value(notes).length()>500){notes.setError("最多 500 字");return;}set(row,"notes",value(notes));
            if(distance!=null){
                if(!value(distance).isEmpty()) set(row,"distanceKm",number(distance,0,9999,false));
            }else{
                JSONArray details=new JSONArray(); double peak=0;
                for(EditText[] pair:sets){
                    double weight=number(pair[0],0,999,false); peak=Math.max(peak,weight);
                    int reps=(int)number(pair[1],1,200,true);
                    details.put(obj("reps",reps,"weightKg",weight,"restSeconds",(int)number(pair[2],0,3600,false)));
                }
                set(row,"setDetails",details); set(row,"sets",sets.size());
                set(row,"reps",details.optJSONObject(0).optInt("reps")); set(row,"weightKg",peak);
            }
            JSONObject draft=b.draft();
            if(draft.length()==0) draft=obj("clientId",UUID.randomUUID().toString(),"title",sport.title(),
                "trainingDate",b.date.toString(),"records",new JSONArray());
            List<JSONObject> rows=list(draft.optJSONArray("records"));
            if(existing==null){
                if(rows.size()>=30){ a.toast("每次训练最多添加 30 个动作"); return; }
                rows.add(row);
            }else rows.set(existing.optInt("index"),row);
            set(draft,"records",new JSONArray(rows)); b.draft(draft);
            s.close();
            if(a.page==LIBRARY) a.back();
            if(a.page==WORKOUT) a.render(true); else a.push(WORKOUT);
        });
        s.show();
    }
    void setLine(LinearLayout fields,List<EditText[]> sets,String weight,String reps,String rest){
        LinearLayout tile=add(fields,col());surface(tile,PAPER,14);pad(tile,10,8);
        LinearLayout heading=add(tile,row());
        TextView label=flex(heading,text("第 "+(sets.size()+1)+" 组",14,BLUE,true));
        String key=UUID.randomUUID().toString();
        LinearLayout r=row();
        EditText w=flex(r,input("自重",weight,DECIMAL));gap(r,6);
        EditText n=flex(r,input("次数",reps,NUMBER));gap(r,6);
        EditText seconds=flex(r,input("休息秒",rest.isEmpty()?"60":rest,NUMBER));
        EditText[] pair={w,n,seconds};sets.add(pair);
        add(heading,link("计时",()->validate(()->{int duration=(int)number(seconds,0,3600,false);if(duration==0){a.toast("该组未设置休息时间");return;}startRest(key,"第 "+(sets.indexOf(pair)+1)+" 组",duration);})),AUTO,AUTO,0);
        add(heading,action(R.drawable.ic_minus,"移除此组",()->{
            if(sets.size()==1){a.toast("至少保留一组");return;}
            sets.remove(pair);timers.remove(key);fields.removeView(tile);
            for(int i=0;i<sets.size();i++)((TextView)((LinearLayout)((LinearLayout)fields.getChildAt(i)).getChildAt(0)).getChildAt(0)).setText("第 "+(i+1)+" 组");
        }),44,44,0);
        add(tile,r);gap(tile,4);
    }
    private static long now(){return android.os.SystemClock.elapsedRealtime();}
    private long remaining(RestTimer timer){return Math.max(0,(timer.until-now()+999)/1000);}
    private void startRest(String key,String label,int duration){
        RestTimer timer=timers.get(key);
        if(timer==null||remaining(timer)==0){timer=new RestTimer(label,now()+duration*1000L);timers.put(key,timer);}
        showRest(key,timer);
    }
    void rest(){
        timers.entrySet().removeIf(entry->remaining(entry.getValue())==0);
        if(timers.isEmpty()){startRest("general","组间休息",60);return;}
        Sheet sheet=new Sheet("休息计时");
        for(Map.Entry<String,RestTimer> entry:timers.entrySet()){
            String key=entry.getKey();RestTimer timer=entry.getValue();
            TextView item=add(sheet.box,button(timer.label+" · "+remaining(timer)+" 秒",BLUE,LIGHT,()->{sheet.close();showRest(key,timer);}));
            Runnable update=new Runnable(){public void run(){if(!item.isAttachedToWindow())return;item.setText(timer.label+" · "+remaining(timer)+" 秒");if(remaining(timer)>0)a.main.postDelayed(this,500);}};
            item.post(update);gap(sheet.box,8);
        }
        add(sheet.box,link("新增 60 秒计时",()->{sheet.close();startRest(UUID.randomUUID().toString(),"自由休息",60);}));sheet.show();
    }
    private void showRest(String key,RestTimer timer){
        Sheet s=new Sheet(timer.label+" · 休息");
        TextView seconds=add(s.box,center("",48,BLUE,true));
        add(s.box,center("关闭窗口后，倒计时继续",13,MUTED,false));
        Runnable update=new Runnable(){
            public void run(){long left=remaining(timer);seconds.setText(left>0?a.getString(R.string.remaining_seconds,left):a.getString(R.string.rest_done));if(left>0)a.main.postDelayed(this,250);}
        };
        gap(s.box,16);add(s.box,link("增加 15 秒",()->{timer.until=Math.max(timer.until,now())+15000;a.main.removeCallbacks(update);update.run();}));
        s.submit("结束休息",()->{timer.until=0;timers.remove(key);s.close();});
        s.onClose=()->a.main.removeCallbacks(update);s.show();update.run();
    }
    void clearTimers(){timers.clear();}
    private void timerPanel(LinearLayout p){
        TextView pill=add(p,button("组间休息计时",BLUE,LIGHT,this::rest));gap(p,10);
        Runnable tick=new Runnable(){public void run(){if(!pill.isAttachedToWindow())return;long count=timers.values().stream().filter(t->remaining(t)>0).count();long next=timers.values().stream().filter(t->remaining(t)>0).mapToLong(Training.this::remaining).min().orElse(0);pill.setText(count>0?count+" 个计时进行中 · 最近 "+next+" 秒":"组间休息计时");a.main.postDelayed(this,500);}};
        pill.post(tick);
    }
    void editor(LinearLayout p){
        JSONObject draft=b.draft();
        List<JSONObject> rows=list(draft.optJSONArray("records"));
        header(p,"本次训练",str(draft,"trainingDate")+"   ·   草稿已保存",true,R.drawable.ic_clock,"休息计时",this::rest);
        timerPanel(p);
        LinearLayout box=card(p);
        EditText name=add(box,input("训练名称",str(draft,"title"),TEXT));
        watch(name,()->{set(draft,"title",value(name));b.draft(draft);});
        gap(box,12);
        add(box,text(rows.size()+" 个动作    /    "+fmt(sum(rows,"durationMinutes"))+" 分钟",14,BLUE,true));
        for(int i=0;i<rows.size();i++){
            int index=i; JSONObject o=rows.get(i);
            section(p,(i+1)+"  "+str(o,"title"),"修改",()->{
                JSONObject copy=parse(o.toString()); set(copy,"index",index);
                compose(Sport.of(o),str(o,"title"),copy);
            });
            LinearLayout card=card(p);
            add(card,text(o.optBoolean("needsInput")?"待填写训练数据 · 点击修改":summary(o),14,o.optBoolean("needsInput")?ORANGE:INK,true));
            List<JSONObject> storedSets=list(o.optJSONArray("setDetails"));if(storedSets.isEmpty())details(card,o);else for(int group=0;group<storedSets.size();group++){JSONObject set=storedSets.get(group);int n=group+1,duration=set.optInt("restSeconds",60);gap(card,5);LinearLayout setRow=add(card,row());flex(setRow,text("第 "+n+" 组 · "+(set.optDouble("weightKg",0)>0?str(set,"weightKg")+" kg":"自重")+" × "+str(set,"reps")+" 次",14,MUTED,false));if(duration>0)add(setRow,link(duration+" 秒",()->startRest(str(draft,"clientId")+"-"+o.toString().hashCode()+"-"+n,str(o,"title")+" · 第 "+n+" 组",duration)),AUTO,AUTO,0);}
            LinearLayout reorder=rows.size()>1?add(card,row()):null; if(index>0)flex(reorder,button("上移",BLUE,LIGHT,()->{Collections.swap(rows,index,index-1);set(draft,"records",new JSONArray(rows));b.draft(draft);a.render(true);}));if(index<rows.size()-1){gap(reorder,8);flex(reorder,button("下移",BLUE,LIGHT,()->{Collections.swap(rows,index,index+1);set(draft,"records",new JSONArray(rows));b.draft(draft);a.render(true);}));}
            add(card,link("移除动作",()->confirm("移除动作",str(o,"title"),"移除",()->{
                rows.remove(index); set(draft,"records",new JSONArray(rows));
                b.draft(rows.isEmpty()?null:draft);
                if(rows.isEmpty()) a.back(); else a.render(true);
            }))).setTextColor(RED);
        }
        gap(p,16); add(p,button("＋  继续添加动作",BLUE,LIGHT,this::chooseType));
        gap(p,8);add(p,button("从动作库选择",BLUE,LIGHT,()->a.push(LIBRARY)));
        gap(p,8);add(p,button("复用历史训练",BLUE,LIGHT,this::reuseHistory));
        gap(p,10); add(p,primary("完成并保存",()->validate(()->{
            if(rows.stream().anyMatch(row->row.optBoolean("needsInput"))){a.toast("请先填写所有已选动作的训练数据");return;}
            set(draft,"title",required(name,80)); b.draft(draft);
            a.save(SESSION,"POST",draft,()->{
                b.draft(null); clearTimers();
                b.date=LocalDate.parse(str(draft,"trainingDate")); a.open(TRAIN);
                a.toast("训练已保存");
            });
        })));
        add(p,link("放弃本次训练",()->confirm("放弃训练","将删除这份未提交的草稿。","放弃",()->{b.draft(null);clearTimers();a.open(TRAIN);}))).setTextColor(MUTED);
    }
    String summary(JSONObject o){
        String text=o.optInt("durationMinutes")+" 分钟";
        if(!o.isNull("distanceKm")) text+="    "+str(o,"distanceKm")+" km";
        if(RecordHistory.pending(o))text+="    热量估算中";else if("FAILED".equals(str(o,"calorieStatus")))text+="    热量估算失败";else if(!o.isNull("calories")) text+="    "+str(o,"calories")+" 千卡";
        if(!o.isNull("sets")) text+="    "+o.optInt("sets")+" 组    "+fmt(volume(o))+" kg 容量";
        return text;
    }
    void details(LinearLayout p,JSONObject o){
        int n=1;
        for(JSONObject set:list(o.optJSONArray("setDetails"))){
            gap(p,9);
            String load=set.optDouble("weightKg",0)>0?str(set,"weightKg")+" kg":"自重";
            add(p,text("第 "+n+++" 组      "+load+"    ×    "+str(set,"reps")+" 次",14,MUTED,false));
        }
        if(n==1&&!o.isNull("reps")){ gap(p,10); add(p,text("每组 "+str(o,"reps")+" 次",14,MUTED,false)); }
    }
    void record(JSONObject o){
        Sheet s=new Sheet(str(o,"title"));
        add(s.box,text(str(o,"trainingDate")+"  ·  "+Sport.of(o).title(),14,BLUE,true)); gap(s.box,14);
        add(s.box,text(summary(o),14,INK,true)); details(s.box,o);
        if(!str(o,"notes").isEmpty()){ gap(s.box,10); add(s.box,text(str(o,"notes"),14,MUTED,false)); }
        s.submit("再练一次",()->{s.close(); reuse(o);});
        add(s.box,link("修改记录",()->{s.close();quickRecord(o);}));
        add(s.box,link("删除记录",()->confirm("删除训练记录","删除后不能恢复。","删除",()->
            a.save(RECORDS+"/"+str(o,"id"),"DELETE",null,()->{s.close();if(a.page==HISTORY)a.history.refresh();else a.render(true);})))).setTextColor(RED);
        s.show();
    }
    void reuseHistory(){
        Sheet sheet=new Sheet("复用历史训练");LinearLayout p=sheet.box;
        add(p,text("选择完整训练，或按日期复制历史动作。",14,MUTED,false));
        gap(p,10);LinearLayout preview=add(p,col());
        add(p,link("按日期选择记录",()->pickDate(b.date,d->load(preview,c->{List<JSONObject> rows=new ArrayList<>();for(int n=1;;n++){JSONObject data=(JSONObject)c.get(RECORDS+"?page="+n+"&size=100&from="+d+"&to="+d);rows.addAll(list(data.optJSONArray("items")));if(n>=data.optInt("totalPages"))break;}return rows;},items->previewReuse(sheet,preview,d.toString(),items)))));
        gap(p,10);section(p,"最近完整训练","",null);LinearLayout sessions=add(p,col());sheet.show();
        rows(sessions,SESSION,items->{if(items.isEmpty())blank(sessions,"暂无完整训练，可选择日期查询记录");for(JSONObject entry:items){gap(sessions,6);entry(sessions,R.drawable.ic_workout,BLUE,LIGHT,str(entry,"title"),str(entry,"trainingDate")+" · "+entry.optInt("recordCount")+" 个动作","查看",()->fetch(preview,SESSION+"/"+str(entry,"id"),detail->previewReuse(sheet,preview,str(detail,"title"),list(detail.optJSONArray("records")))));}});
    }
    private void previewReuse(Sheet sheet,LinearLayout p,String title,List<JSONObject> items){
        p.removeAllViews();if(items.isEmpty()){blank(p,"没有可复用的训练动作");return;}
        LinearLayout box=card(p);add(box,text(title,16,INK,true));for(JSONObject row:items)pair(box,str(row,"title"),summary(row));
        add(box,primary("复制 "+items.size()+" 个动作",()->{if(items.size()>30){a.toast("历史训练超过 30 个动作，请逐个复用");return;}Runnable copy=()->{JSONObject draft=obj("clientId",UUID.randomUUID().toString(),"title",title,"trainingDate",LocalDate.now().toString(),"records",new JSONArray());JSONArray records=new JSONArray();for(JSONObject row:items)records.put(reusable(row));set(draft,"records",records);b.draft(draft);sheet.close();if(a.page==WORKOUT)a.render(false);else a.push(WORKOUT);a.toast("已复制历史训练，请核对本次数据");};if(b.draft().length()>0)confirm("替换当前草稿","历史训练会替换当前未提交动作。","复制",copy);else copy.run();}));
    }
    static JSONObject reusable(JSONObject original){
        JSONObject copy=parse(original.toString());for(String key:new String[]{"id","sessionId","taskId","calorieStatus","calorieSource","trainingDate","calories"})copy.remove(key);return copy;
    }
    private void reuse(JSONObject original){
        JSONObject draft=b.draft(),copy=reusable(original);
        if(draft.length()==0)draft=obj("clientId",UUID.randomUUID().toString(),"title",str(copy,"title"),"trainingDate",b.date.toString(),"records",new JSONArray());
        List<JSONObject> rows=list(draft.optJSONArray("records"));if(rows.size()>=30){a.toast("每次训练最多添加 30 个动作");return;}rows.add(copy);set(draft,"records",new JSONArray(rows));b.draft(draft);a.push(WORKOUT);
    }
    static void watch(EditText t,Runnable update){
        t.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){update.run();}
        });
    }
}
