package cn.trainlog.mobile;

import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import okhttp3.*;
import static cn.trainlog.mobile.Logbook.*;

final class Messages extends Section {
    private final Community hub;
    private final boolean ai;
    private final String friend;
    private final Api client;
    private final TreeMap<Long,JSONObject> history=new TreeMap<>();
    private final Runnable refresh=()->sync(false);
    private final Runnable reconnect=this::connect;
    private LinearLayout stream;
    private EditText input;
    private TextView status,send;
    private boolean closed,loading,posting,more,dirty,online;
    private WebSocket socket;
    private Call streamCall;
    private long streamRetryAt;
    private static final OkHttpClient sse=Attachments.http.newBuilder().followRedirects(false).followSslRedirects(false).readTimeout(35,TimeUnit.SECONDS).build();
    private View.OnLayoutChangeListener resize;
    private long marked;
    private String draftKey;
    private static final OkHttpClient chat=Attachments.http.newBuilder().pingInterval(22,TimeUnit.SECONDS).build();
    Messages(MainActivity a,Community hub,boolean ai){
        super(a);this.hub=hub;this.ai=ai;friend=str(hub.peer,"id");client=a.api;
        draftKey=ai?"ai"+hub.threadId:"peer"+friend;
    }
    void show(LinearLayout p){
        stream=p;
        LinearLayout top=add(a.toolbar,row());pad(top,16,10);top.setBackgroundColor(PAPER);
        add(top,action(R.drawable.ic_chevron_left,"返回",a::back),44,44,0);
        gap(top,6);LinearLayout title=flex(top,col());
        add(title,one(ai?"AI 健身助手":name(hub.peer),18,INK,true));
        gap(title,3);status=add(title,one("正在同步消息…",12,MUTED,false));
        add(top,link(ai?"会话":"管理",()->hub.menu(ai)),AUTO,AUTO,0);
        LinearLayout bar=add(a.composer,row());bar.setBackgroundColor(PAPER);pad(bar,14,10);
        input=flex(bar,input(ai?"问问训练或饮食…":"输入消息…",hub.drafts.getOrDefault(draftKey,""),TEXT));
        input.setSingleLine(false);input.setMaxLines(4);input.setHorizontallyScrolling(false);
        gap(bar,9);send=add(bar,primary("发送",this::send),AUTO,AUTO,0);
        tap(status,()->sync(false));
        resize=(v,l,t,r,b,ol,ot,or,ob)->{
            if(!closed&&b!=ob&&input.hasFocus())bottom();
        };
        a.scroll.addOnLayoutChangeListener(resize);
        resume();
    }
    void resume(){
        if(closed||!a.foreground)return;
        connect();sync(false);
    }
    void pause(){
        a.main.removeCallbacks(refresh);a.main.removeCallbacks(reconnect);cancelStream();
        if(socket!=null){WebSocket old=socket;socket=null;online=false;old.cancel();}
    }
    void close(){
        if(!closed){
            closed=true;pause();a.scroll.removeOnLayoutChangeListener(resize);
            hub.drafts.put(draftKey,input.getText().toString());
        }
    }
    private void schedule(long delay){
        a.main.removeCallbacks(refresh);
        if(!closed&&a.foreground)a.main.postDelayed(refresh,delay);
    }
    // WebSocket 即时通知，按游标从服务端补齐消息。断开期间继续短轮询。
    private void connect(){
        if(ai||closed||!a.foreground||socket!=null)return;
        String url="wss://"+client.server.substring(8)+"/ws/chat?token="+Uri.encode(client.token);
        socket=chat.newWebSocket(new Request.Builder().url(url).build(),new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response){
                a.main.post(()->{if(ws==socket){online=true;sync(false);}});
            }
            @Override public void onMessage(WebSocket ws,String text){
                a.main.post(()->{if(ws==socket)sync(false);});
            }
            @Override public void onClosing(WebSocket ws,int code,String reason){ws.close(1000,null);lost(ws);}
            @Override public void onFailure(WebSocket ws,Throwable error,Response response){lost(ws);}
            private void lost(WebSocket ws){
                a.main.post(()->{
                    if(ws!=socket||closed)return;
                    online=false;socket=null;
                    if(a.foreground){a.main.postDelayed(reconnect,6000);schedule(1000);}
                });
            }
        });
    }
    private String pending(){
        for(JSONObject row:history.descendingMap().values())if("PENDING".equals(str(row,"status")))return str(row,"id");
        return "";
    }
    private void cancelStream(){if(streamCall!=null){Call old=streamCall;streamCall=null;old.cancel();}}
    // SSE 发送完整持久化快照；断流时退回历史轮询，不影响服务端继续生成。
    private boolean subscribe(String id){
        if(id.isEmpty()||closed||!a.foreground||android.os.SystemClock.elapsedRealtime()<streamRetryAt)return false;
        cancelStream();Call call=sse.newCall(new Request.Builder().url(client.server+"/api/assistant/stream/"+Uri.encode(id)).header("Accept","text/event-stream").header(client.header,client.token).build());streamCall=call;
        call.enqueue(new Callback(){
            public void onFailure(Call source,IOException error){ended(source);}
            public void onResponse(Call source,Response response){try(response){if(!response.isSuccessful()||response.body()==null||!String.valueOf(response.header("Content-Type")).contains("text/event-stream"))return;okio.BufferedSource reader=response.body().source();StringBuilder data=new StringBuilder();String line;while((line=reader.readUtf8Line())!=null&&!source.isCanceled()){if(line.startsWith("data:")){String part=line.substring(5);if(part.startsWith(" "))part=part.substring(1);if(data.length()>0)data.append('\n');data.append(part);if(data.length()>1000000)break;}else if(line.isEmpty()&&data.length()>0){JSONObject message=new JSONObject(data.toString());data.setLength(0);a.main.post(()->snapshot(source,id,message));}}}catch(Exception ignored){}finally{ended(source);}}
            private void ended(Call source){a.main.post(()->{if(streamCall!=source)return;streamCall=null;streamRetryAt=android.os.SystemClock.elapsedRealtime()+8000;schedule(200);});}
        });return true;
    }
    private void snapshot(Call source,String id,JSONObject message){
        if(streamCall!=source||closed||!a.foreground||a.api!=client||!id.equals(str(message,"id")))return;long key=message.optLong("id");JSONObject old=history.get(key);if(old==null)return;
        if(!str(old,"content").equals(str(message,"content"))||!str(old,"status").equals(str(message,"status"))){boolean follow=a.scroll.getScrollY()+a.scroll.getHeight()>=stream.getHeight()-dp(100);history.put(key,message);draw();if(follow)bottom();}
        if(!"PENDING".equals(str(message,"status"))){cancelStream();send.setText("发送");status.setText("根据你的训练和饮食记录回答");schedule(200);}else status.setText("正在实时生成回复…");
    }
    private void sync(boolean older){
        if(closed||!a.foreground)return;
        if(loading){dirty=true;return;}
        loading=true;a.main.removeCallbacks(refresh);if(ai)cancelStream();
        boolean initial=history.isEmpty();
        String url;
        if(ai)url="/assistant/history?limit=100"+(hub.threadId.isEmpty()?"":"&conversationId="+hub.threadId);
        else url="/chat/history?friendId="+friend+"&size=40"+(initial?"":older?"&beforeId="+history.firstKey():"&afterId="+history.lastKey());
        request(c->list((JSONArray)c.get(url)),items->{
            if(closed)return;
            loading=false;
            boolean follow=initial||a.scroll.getScrollY()+a.scroll.getHeight()>=stream.getHeight()-dp(90);
            int oldHeight=stream.getHeight(),y=a.scroll.getScrollY();
            if(!ai&&(initial||older))more=items.size()==40;
            if(ai)history.clear();
            for(JSONObject msg:items){
                history.put(msg.optLong("id"),msg);
                if(ai&&!msg.isNull("conversationId")){
                    hub.threadId=str(msg,"conversationId");draftKey="ai"+hub.threadId;
                }
            }
            if(initial||ai||!items.isEmpty()||older)draw();
            if(older)stream.post(()->{if(!closed)a.scroll.scrollTo(0,y+stream.getHeight()-oldHeight);});
            else if(follow&&(!items.isEmpty()||initial))bottom();
            if(!ai&&!history.isEmpty()&&marked<history.lastKey()&&a.foreground){
                long through=history.lastKey();
                request(c->c.call("POST","/chat/read?friendId="+friend+"&throughId="+through,null),
                    ignored->marked=Math.max(marked,through),e->{});
            }
            boolean pending=!pending().isEmpty();
            status.setText(ai?pending?"正在生成回复…":"根据你的训练和饮食记录回答":online?"实时消息":"定时同步中");
            send.setText(ai&&pending?"停止":"发送");
            if(dirty||(!ai&&!older&&items.size()==40)){dirty=false;schedule(100);}
            else if(!ai)schedule(online?15000:3500);
            else if(pending&&!subscribe(pending()))schedule(1400);
        },e->{
            if(closed)return;
            loading=false;status.setText(a.message(e)+" · 点此重试"); schedule(6500);
        });
    }
    private void bottom(){
        stream.post(()->{if(!closed)a.scroll.scrollTo(0,stream.getHeight());});
    }
    private void draw(){
        stream.removeAllViews();
        if(history.isEmpty()){
            gap(stream,48);
            if(ai){
                LinearLayout card=card(stream);
                add(card,badge(R.drawable.ic_spark,VIOLET,LILAC),46,46,0);gap(card,14);
                add(card,text("今天想聊什么？",21,INK,true));gap(card,12);
                for(String q:new String[]{"总结我最近一周的训练","今天还差多少蛋白质？","下次训练可以怎么安排？"}){
                    gap(card,8);add(card,button(q,VIOLET,LILAC,()->{input.setText(q);input.setSelection(q.length());}));
                }
            }else blank(stream,"发条消息，聊聊今天的训练吧");
            return;
        }
        if(more)add(stream,link("加载更早的消息",()->sync(true)));
        String previous="";
        for(JSONObject msg:history.values()){
            boolean mine=ai?"USER".equals(str(msg,"role")):str(msg,"fromUserId").equals(str(b.user,"id"))||msg.optBoolean("mine");
            String time=stamp(msg,"createdAt");
            if(!previous.equals(time)){add(stream,center(time,12,MUTED,false));gap(stream,10);previous=time;}
            String value=str(msg,"content");
            String state=str(msg,"status");
            if(value.isEmpty())value=switch(state){case "PENDING"->"正在思考…";case "STOPPED"->"已停止生成";default->"暂无回复";};
            LinearLayout row=add(stream,row());row.setGravity(mine?Gravity.END:Gravity.START);
            TextView bubble=add(row,text(value,16,mine?PAPER:INK,false),AUTO,AUTO,0);
            bubble.setMaxWidth(dp(Math.max(200,Math.min(546,a.getResources().getConfiguration().screenWidthDp-94))));
            pad(bubble,15,12);surface(bubble,mine?BLUE:PAPER,17);bubble.setTextIsSelectable(true);
            if(ai&&!mine&&msg==history.lastEntry().getValue()&&!"PENDING".equals(state)){
                if("FAILED".equals(state)||"STOPPED".equals(state))add(stream,text("FAILED".equals(state)?"生成未完成":"已停止",12,MUTED,false));
                add(stream,link("重新生成",()->post("/assistant/message/"+str(msg,"id")+"/retry",null,false)),AUTO,AUTO,0);
            }
            gap(stream,12);
        }
    }
    private void send(){
        if(posting||closed)return;
        String pending=pending();
        if(ai&&!pending.isEmpty()){post("/assistant/message/"+pending+"/stop",null,false);return;}
        String value=value(input);
        if(value.isEmpty()||value.length()>2000){input.setError("请输入 1 至 2000 字");return;}
        JSONObject payload;
        if(ai){
            payload=obj("message",value);
            if(!hub.threadId.isEmpty())set(payload,"conversationId",hub.threadId);
        }else{
            payload=hub.retries.get(friend);
            if(!value.equals(str(payload,"content")))payload=obj("clientMessageId",UUID.randomUUID().toString(),
                "toUserId",hub.peer.opt("id"),"content",value,"type","TEXT");
            hub.retries.put(friend,payload);
        }
        post(ai?"/assistant/chat":"/chat/send",payload,true);
    }
    private void post(String url,JSONObject data,boolean clear){
        if(posting||closed)return;
        posting=true;send.setEnabled(false);input.setEnabled(false);if(ai)cancelStream();
        request(c->(JSONObject)c.call("POST",url,data),result->{
            if(!ai)hub.retries.remove(friend);
            if(clear)hub.drafts.remove(draftKey);
            if(closed)return;
            posting=false;send.setEnabled(true);input.setEnabled(true);
            if(clear)input.setText("");
            if(ai&&result!=null){
                JSONObject user=result.optJSONObject("userMessage");
                if(user!=null&&!user.isNull("conversationId")){
                    hub.threadId=str(user,"conversationId");draftKey="ai"+hub.threadId;
                }
            }
            sync(false);bottom();
        },e->{
            if(closed)return;
            posting=false;send.setEnabled(true);input.setEnabled(true);a.toast(a.message(e));sync(false);
        });
    }
}
