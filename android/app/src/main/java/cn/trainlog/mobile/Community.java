package cn.trainlog.mobile;

import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Community extends Section {
    private int tab;
    private String noticeFilter="ALL";
    JSONObject peer;
    String threadId="";
    private Messages active;
    final Map<String,String> drafts=new HashMap<>();
    final Map<String,JSONObject> retries=new HashMap<>();
    Community(MainActivity a){super(a);}
    void openTab(int target){tab=target;a.open(INBOX);}
    void thread(LinearLayout p,boolean ai){active=new Messages(a,this,ai);active.show(p);}
    void detach(){if(active!=null){active.close();active=null;}}
    void resume(){if(active!=null)active.resume();}
    void pause(){if(active!=null)active.pause();}
    void inbox(LinearLayout p){
        header(p,"消息中心","好友、申请与系统通知",true,R.drawable.ic_plus,"添加好友",this::search);
        LinearLayout bar=add(p,row());
        String[] labels={"好友","好友申请","通知"};
        for(int i=0;i<labels.length;i++){
            int n=i;
            if(i>0)gap(bar,6);
            flex(bar,button(labels[i],tab==i?PAPER:MUTED,tab==i?BLUE:PAPER,()->{tab=n;a.render(false);}));
        }
        gap(p,12);
        if(tab==0){
            LinearLayout ai=card(p);pad(ai,14,4);
            entry(ai,R.drawable.ic_spark,VIOLET,LILAC,"AI 健身助手","根据最近的记录聊聊训练与饮食","",()->a.push(ASSISTANT));
            gap(p,12);
        }
        LinearLayout box=add(p,col());
        if(tab==2){
            load(box,c->list((JSONArray)c.call("POST","/workouts/notifications/sync",null)),items->notices(box,items));
        }else rows(box,tab==0?"/friends":"/friends/requests",items->{
            if(items.isEmpty()){
                LinearLayout empty=card(box); blank(empty,tab==0?"还没有好友":"暂时没有好友申请");
                if(tab==0)add(empty,primary("搜索并添加好友",this::search));return;
            }
            for(JSONObject user:items){
                LinearLayout card=card(box);pad(card,14,6);
                if(tab==0){
                    int unread=user.optInt("unreadCount");
                    entry(card,R.drawable.ic_chat,BLUE,LIGHT,name(user),"@"+str(user,"username"),
                        unread>0?unread+" 条未读":"聊天",()->{peer=user;a.push(CHAT);});
                }else{
                    entry(card,R.drawable.ic_user,BLUE,LIGHT,name(user),"@"+str(user,"username"),stamp(user,"createdAt"),null);
                    LinearLayout actions=add(card,row());
                    for(String action:new String[]{"reject","accept"}){
                        boolean accept=action.equals("accept");
                        if(accept)gap(actions,10);
                        flex(actions,button(accept?"接受":"拒绝",accept?PAPER:INK,accept?BLUE:BG,()->
                            change("POST","/friends/"+action,obj("friendId",user.opt("userId")),v->{
                                if(a.page==INBOX){if(accept)tab=0;a.render(false);}
                            })));
                    }gap(card,8);
                }
                gap(box,10);
            }
        });
    }
    void search(){
        Sheet s=new Sheet("添加好友");
        LinearLayout r=add(s.box,row());
        EditText q=flex(r,input("输入用户名或昵称","",TEXT));gap(r,8);
        LinearLayout result=add(s.box,col());
        add(r,primary("搜索",()->validate(()->rows(result,"/friends/search?keyword="+Uri.encode(required(q,50)),items->{
            if(items.isEmpty())blank(result,"没有找到用户");
            for(JSONObject user:items){
                String status=str(user,"relation");
                boolean ready=!status.equals("PENDING")&&!status.equals("ACCEPTED");
                entry(result,R.drawable.ic_user,BLUE,LIGHT,name(user),"@"+str(user,"username"),
                    ready?"添加":status.equals("PENDING")?"已申请":"已是好友",
                    !ready?null:()->confirm("发送好友申请",name(user),"发送",()->
                        change("POST","/friends/request",obj("friendId",user.opt("id")),v->{s.close();a.toast("好友申请已发送");})));
            }
        }))),AUTO,AUTO,0);
        s.show();
    }
    private void notices(LinearLayout p,List<JSONObject> items){
        LinearLayout selectors=chips(p);String[] labels={"全部","未读","教练计划","成就","训练提醒","AI 助手"},keys={"ALL","UNREAD","COACH","ACHIEVEMENT","REMINDER","ASSISTANT"};
        for(int i=0;i<keys.length;i++){String key=keys[i];chip(selectors,labels[i],key.equals(noticeFilter),()->{noticeFilter=key;a.render(true);});}
        gap(p,12);if(items.isEmpty()){blank(card(p),"暂时没有新通知");return;}
        if(items.stream().anyMatch(o->o.isNull("readAt")))add(p,link("全部标为已读",()->
            change("POST","/workouts/notifications/read",null,v->{if(a.page==INBOX)a.render(false);})));
        int visible=0;
        for(JSONObject item:items){
            boolean unread=item.isNull("readAt");
            if(!noticeFilter.equals("ALL")&&!(noticeFilter.equals("UNREAD")?unread:noticeFilter.equals(str(item,"kind"))))continue;visible++;
            LinearLayout box=card(p),top=add(box,row());
            add(top,icon(R.drawable.ic_bell,unread?BLUE:MUTED),20,20,0);gap(top,8);
            flex(top,text(str(item,"title"),16,unread?INK:MUTED,true));
            add(top,text(stamp(item,"createdAt"),12,MUTED,false),AUTO,AUTO,0);
            gap(box,9);add(box,text(str(item,"body"),14,MUTED,false));gap(p,12);
            tap(box,()->{if(unread)change("POST","/workouts/notifications/read?id="+str(item,"id"),null,v->openNotice(item));else openNotice(item);});
        }
        if(visible==0)blank(p,"没有符合筛选条件的通知");
    }
    private void openNotice(JSONObject item){
        if(a.page!=INBOX)return;String path=str(item,"linkPath");
        if(path.equals("/plan"))a.push(PLAN);else if(path.equals("/achievements"))a.push(AWARDS);else if(path.matches("/assistant\\?conversation=[0-9]+")){threadId=path.substring(path.indexOf('=')+1);a.push(ASSISTANT);}else a.render(true);
    }
    void menu(boolean ai){
        if(!ai){
            JSONObject user=peer;
            Sheet s=new Sheet(name(user));
            add(s.box,text("@"+str(user,"username"),15,MUTED,false));gap(s.box,14);
            add(s.box,button("删除好友",RED,BG,()->confirm("删除好友","确定删除 "+name(user)+" 吗？","删除",()->
                change("DELETE","/friends/"+str(user,"id"),null,v->{s.close();peer=null;a.open(INBOX);}))));
            s.show();return;
        }
        Sheet sheet=new Sheet("AI 会话");
        add(sheet.box,primary("新建对话",()->change("POST","/assistant/conversations",null,obj->{
            if(!sheet.dialog.isShowing())return;
            threadId=str((JSONObject)obj,"id");sheet.close();a.render(false);
        })));
        LinearLayout box=add(sheet.box,col()); sheet.show();
        rows(box,"/assistant/conversations",items->{
            if(items.isEmpty())blank(box,"发送第一条消息后，会话将显示在这里");
            for(JSONObject thread:items){
                String id=str(thread,"id");
                LinearLayout r=add(box,row()),wrap=flex(r,col());
                entry(wrap,R.drawable.ic_spark,VIOLET,LILAC,str(thread,"title"),thread.isNull("pendingMessageId")?
                    stamp(thread,"updatedAt"):"正在生成",id.equals(threadId)?"当前":"",()->{sheet.close();threadId=id;a.render(false);});
                add(r,action(R.drawable.ic_close,"删除会话",()->confirm("删除会话",str(thread,"title"),"删除",()->
                    change("DELETE","/assistant/conversations/"+id,null,v->{
                        if(threadId.equals(id))threadId="";
                        drafts.remove("ai"+id);sheet.close();if(a.page==ASSISTANT)a.render(false);
                    }))),44,44,0);
            }
        });
    }
}
