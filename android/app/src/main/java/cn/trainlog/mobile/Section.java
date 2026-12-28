package cn.trainlog.mobile;

import android.view.*;
import android.widget.*;
import java.util.function.*;
import org.json.*;
import java.util.List;
import static cn.trainlog.mobile.Logbook.*;

class Section extends Ui {
    Section(MainActivity a){super(a);}
    interface Query<T>{ T call(Api client) throws Exception; }
    // 切换账号时丢弃旧请求。页面内只接收该容器最后发出的请求。
    <T> void request(Query<T> task,Consumer<T> next,Consumer<Exception> error){
        Api client=a.api;
        if(client==null) return;
        a.execute(()->task.call(client),v->{if(client==a.api) next.accept(v);},
            e->{if(client==a.api&&!a.expired(e)) error.accept(e);});
    }
    <T> void load(LinearLayout box,Query<T> query,Consumer<T> draw){
        Object ticket=new Object(); box.setTag(ticket); box.removeAllViews();
        gap(box,20); add(box,new ProgressBar(a),FULL,30,0);
        request(query,data->{
            if(!box.isAttachedToWindow()||box.getTag()!=ticket) return;
            box.removeAllViews(); draw.accept(data);
        },err->{
            if(!box.isAttachedToWindow()||box.getTag()!=ticket) return;
            box.removeAllViews();gap(box,12);
            add(box,button(a.message(err)+"  ·  重试",RED,PAPER,()->load(box,query,draw)));
        });
    }
    void fetch(LinearLayout box,String url,Consumer<JSONObject> show){
        load(box,c->(JSONObject)c.get(url),show);
    }
    void rows(LinearLayout box,String url,Consumer<List<JSONObject>> show){
        load(box,c->list((JSONArray)c.get(url)),show);
    }
    private boolean writing;
    void change(String method,String url,JSONObject body,Consumer<Object> after){
        if(writing||a.api==null) return;
        writing=true;
        request(c->c.call(method,url,body),result->{writing=false;after.accept(result);},
            e->{writing=false;a.toast(a.message(e));});
    }
    void choices(LinearLayout p,String[] names,String[] keys,String[] value){
        LinearLayout r=chips(p);
        Runnable refresh=new Runnable(){
            public void run(){
                r.removeAllViews();
                for(int i=0;i<names.length;i++){
                    String key=keys[i];
                    chip(r,names[i],key.equals(value[0]),()->{value[0]=key;run();});
                }
            }
        }; refresh.run();
    }
    static String name(JSONObject o){
        return str(o,"nickname").isEmpty()?str(o,"username"):str(o,"nickname");
    }
    static String stamp(JSONObject o,String key){
        String time=str(o,key).replace('T',' ');
        return time.length()>=16?time.substring(5,16):time;
    }
    void blank(LinearLayout box,String msg){
        TextView value=add(box,center(msg,14,MUTED,false));pad(value,8,20);
    }
    void label(LinearLayout p,String s){gap(p,14);add(p,text(s,13,MUTED,true));gap(p,8);}
    void pair(LinearLayout p,String k,String v){
        LinearLayout r=add(p,row());pad(r,0,8);
        flex(r,text(k,14,MUTED,false));add(r,text(v,15,INK,true),AUTO,AUTO,0);
    }
}
