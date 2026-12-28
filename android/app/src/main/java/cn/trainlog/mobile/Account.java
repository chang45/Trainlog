package cn.trainlog.mobile;

import android.graphics.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

final class Account extends Ui {
    private boolean register;private int awardFilter;
    Account(MainActivity a){ super(a); }
    void me(LinearLayout p){
        header(p,"我的","TrainLog 账号",false,R.drawable.ic_refresh,"同步数据",a::sync);
        LinearLayout card=card(p);
        String name=str(b.user,"nickname");
        if(name.isEmpty()) name=str(b.user,"username");
        if(name.isEmpty()) name="训练者";
        LinearLayout r=add(card,row());
        TextView initials=add(r,center(name.substring(0,name.offsetByCodePoints(0,1)),21,PAPER,true),54,54,0);
        surface(initials,BLUE,20); gap(r,14);
        a.files.avatar(initials);
        LinearLayout desc=flex(r,col());
        add(desc,one(name,19,INK,true)); gap(desc,5);
        add(desc,one(a.api.server,13,MUTED,false));
        add(r,link("换头像",a.files::chooseAvatar),AUTO,AUTO,0);
        gap(p,16);
        LinearLayout menu=card(p); pad(menu,15,5);
        entry(menu,R.drawable.ic_user,BLUE,LIGHT,"个人资料",b.user.isNull("weightKg")?"身高、体重与热量目标":
            str(b.user,"heightCm")+" cm    "+str(b.user,"weightKg")+" kg","",this::profile);
        line(menu);
        entry(menu,R.drawable.ic_history,BLUE,LIGHT,"训练记录","按日期、项目或关键词查询","",()->a.push(HISTORY));
        line(menu);
        entry(menu,R.drawable.ic_target,ORANGE,WARM,"我的成就","查看解锁进度","",()->a.push(AWARDS));
        line(menu);
        entry(menu,R.drawable.ic_plan,GREEN,MINT,"训练计划","选择或创建计划","",()->a.push(PLAN));
        line(menu);
        entry(menu,R.drawable.ic_plan,GREEN,MINT,"教练邀请与授权","查看邀请、管理授权","",()->a.push(INVITATIONS));
        line(menu);
        if(a.coach.allowed()){
            entry(menu,R.drawable.ic_user,GREEN,MINT,"教练工作台","学员进度与训练计划","",()->a.push(COACH));
            line(menu);
        }
        entry(menu,R.drawable.ic_chat,BLUE,LIGHT,"消息与好友","通知、私信和好友申请","",()->a.push(INBOX));
        line(menu);
        entry(menu,R.drawable.ic_spark,VIOLET,LILAC,"AI 健身助手","会话记录与个性化问答","",()->a.push(ASSISTANT));
        line(menu);
        if(a.admin.allowed()){
            entry(menu,R.drawable.ic_lock,ORANGE,WARM,"管理中心","用户、动作和识别任务","",()->a.push(ADMIN));
            line(menu);
        }
        entry(menu,R.drawable.ic_lock,BLUE,LIGHT,"修改密码","","",this::password);
        gap(p,18);
        add(p,button("退出登录",RED,PAPER,()->confirm("退出账号","退出后需要重新登录才能查看训练和饮食记录。","退出",()->a.logout(true))));
        gap(p,21); add(p,center("TrainLog   "+BuildConfig.VERSION_NAME,12,MUTED,false));
    }
    boolean backToLogin(){
        if(!register) return false;
        register=false; a.render(false); return true;
    }
    void login(LinearLayout p){
        gap(p,16);
        LinearLayout brand=add(p,row());
        ImageView logo=add(brand,new ImageView(a),40,40,0);
        surface(logo,BLUE,13); logo.setImageResource(R.drawable.mark);
        gap(brand,10); flex(brand,one("TrainLog",26,INK,true)).setLetterSpacing(-.04f);
        gap(p,18);
        FrameLayout cover=add(p,new FrameLayout(a),FULL,132,0);surface(cover,NAVY,22);
        ImageView art=new ImageView(a);art.setImageResource(R.drawable.sprint);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.addView(art,new FrameLayout.LayoutParams(FULL,FULL));
        View shade=new View(a); shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff102967,0xdb102967,0x15102967}));
        cover.addView(shade,new FrameLayout.LayoutParams(FULL,FULL));
        LinearLayout copy=col();pad(copy,19,16);copy.setGravity(Gravity.CENTER_VERTICAL);
        cover.addView(copy,new FrameLayout.LayoutParams(FULL,FULL));
        add(copy,text("记录每一次进步",23,PAPER,true));gap(copy,8);add(copy,text("训练 · 饮食 · 计划",13,0xffe0eaff,false));
        gap(p,20);
        header(p,register?"创建账号":"欢迎回来",register?"使用新账号登录手机端和网页版":"登录后继续你的训练",false,0,null,null);
        LinearLayout box=card(p);
        String last=b.local.getString("server",a.getString(R.string.server));
        LinearLayout serverBox=add(box,col());
        serverBox.setVisibility(last.isEmpty()?View.VISIBLE:View.GONE);
        EditText server=field(serverBox,"服务地址","https://",last,TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        EditText username=field(box,"用户名","输入用户名","",TEXT);
        EditText nickname=register?field(box,"昵称（选填）","输入昵称","",TEXT):null;
        EditText password=field(box,"密码",register?"8 至 64 位，含字母和数字":"输入密码","",PASS);
        EditText confirm=register?field(box,"确认密码","再次输入密码","",PASS):null;
        gap(box,14); add(box,text("图片验证码",13,MUTED,true)); gap(box,6);
        LinearLayout r=add(box,row());
        EditText code=flex(r,input("验证码","",TEXT)); gap(r,10);
        FrameLayout image=add(r,new FrameLayout(a),119,50,0);
        surface(image,LIGHT,12);
        TextView feedback=add(box,text("",13,RED,false));
        String[] captcha={"",""}; int[] ticket={0};
        Runnable refresh=()->{
            int id=++ticket[0]; captcha[0]=""; code.setText(""); image.removeAllViews();
            image.addView(center("获取验证码",13,BLUE,true));
            Api serverApi;
            try{ serverApi=new Api(value(server),null); }
            catch(IllegalArgumentException e){feedback.setText(R.string.secure_server);return;}
            feedback.setText(""); ((TextView)image.getChildAt(0)).setText("加载中…");
            a.execute(()->(JSONObject)serverApi.get("/captcha"),data->{
                if(ticket[0]!=id || !box.isAttachedToWindow()) return;
                String raw=str(data,"image");
                try{
                    byte[] bytes=Base64.decode(raw.substring(raw.indexOf(',')+1),Base64.DEFAULT);
                    Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                    if(bmp==null) throw new IllegalArgumentException();
                    ImageView v=new ImageView(a); v.setImageBitmap(bmp);
                    image.removeAllViews(); image.addView(v);
                    captcha[0]=str(data,"id"); captcha[1]=serverApi.server;
                }catch(IllegalArgumentException e){ feedback.setText("验证码解析失败，点图片重试"); }
            },err->{
                if(ticket[0]==id){feedback.setText(a.message(err)); ((TextView)image.getChildAt(0)).setText(R.string.retry);}
            });
        };
        tap(image,refresh); image.setContentDescription("刷新验证码");
        Training.watch(server,()->{
            ticket[0]++; captcha[0]=""; code.setText(""); image.removeAllViews(); image.addView(center("获取验证码",13,BLUE,true));
        });
        gap(box,12);
        TextView submit=add(box,primary(register?"创建账号":"登录",()->{}));
        tap(submit,()->validate(()->{
            String url;
            try{ url=Api.normalize(value(server)); }
            catch(IllegalArgumentException e){feedback.setText(R.string.secure_server);return;}
            String user=required(username,32),secret=password.getText().toString();
            if(secret.isEmpty()){password.setError("请输入密码");return;}
            if(register){
                if(!user.matches("[A-Za-z][A-Za-z0-9_]{2,31}")){username.setError("以字母开头，3 至 32 位字母、数字或下划线");return;}
                if(!checkPassword(secret,confirm)) return;
            }
            if(captcha[0].isEmpty()||!url.equals(captcha[1])){refresh.run();return;}
            JSONObject data=obj("username",user,"password",secret,"captchaId",captcha[0],"captchaCode",required(code,12));
            if(nickname!=null) set(data,"nickname",value(nickname));
            String path=register?"/auth/register":"/auth/login";
            submit.setEnabled(false); submit.setAlpha(.55f); feedback.setText("");
            a.execute(()->{
                JSONObject auth=(JSONObject)new Api(url,null).call("POST",path,data);
                if(str(auth,"token").isEmpty()||auth.optJSONObject("user")==null||auth.getJSONObject("user").isNull("id"))
                    throw new IllegalArgumentException();
                return auth;
            },auth->{
                if(!box.isAttachedToWindow()) return;
                b.local.edit().putString("server",url).apply();
                register=false;
                a.signedIn(new Api(url,auth),auth.optJSONObject("user"));
            },err->{
                if(!box.isAttachedToWindow()) return;
                submit.setEnabled(true);submit.setAlpha(1);
                refresh.run(); feedback.setText(a.message(err));
            });
        }));
        add(box,link(register?"已有账号，去登录":"还没有账号？注册",()->{
            if(!submit.isEnabled()) return;
            register=!register; a.render(false);
        }));
        gap(p,10);
        TextView settings=add(p,link("服务地址设置",()->{
            serverBox.setVisibility(serverBox.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
            if(serverBox.getVisibility()==View.VISIBLE) server.requestFocus();
        }));
        settings.setTextColor(MUTED);
        if(!last.isEmpty()) box.post(()->{if(box.isAttachedToWindow()) refresh.run();});
        else image.addView(center("获取验证码",13,BLUE,true));
    }
    boolean checkPassword(String password,EditText confirm){
        if(!password.matches("(?=.*[A-Za-z])(?=.*[0-9]).{8,64}")){confirm.setError("密码需 8 至 64 位，含字母和数字");return false;}
        if(!password.equals(confirm.getText().toString())){ confirm.setError("两次输入不一致");return false; }
        return true;
    }
    void password(){
        Sheet s=new Sheet("修改密码");
        EditText old=field(s.box,"当前密码","输入当前密码","",PASS);
        EditText next=field(s.box,"新密码","8 至 64 位，含字母和数字","",PASS);
        EditText confirm=field(s.box,"确认密码","再次输入新密码","",PASS);
        s.submit("保存并重新登录",()->{
            if(!checkPassword(next.getText().toString(),confirm)) return;
            a.save(PASSWORD,"PUT",obj("currentPassword",old.getText().toString(),"newPassword",next.getText().toString()),()->{
                s.close();a.logout(false);
            });
        });s.show();
    }
    void profile(){
        Sheet s=new Sheet("个人资料"); LinearLayout p=s.box;
        JSONObject user=b.user;
        EditText height=field(p,"身高（厘米）","50 至 250",str(user,"heightCm"),DECIMAL);
        EditText weight=field(p,"体重（公斤）","20 至 300",str(user,"weightKg"),DECIMAL);
        EditText age=field(p,"年龄","10 至 100",str(user,"age"),NUMBER);
        String[] gender={str(user,"gender")};
        gap(p,14); LinearLayout r=add(p,row());
        Runnable select=new Runnable(){
            public void run(){
                r.removeAllViews();
                for(String code:new String[]{"MALE","FEMALE"}){
                    boolean chosen=code.equals(gender[0]);
                    flex(r,button(code.equals("MALE")?"男":"女",chosen?PAPER:BLUE,chosen?BLUE:LIGHT,()->{gender[0]=code;run();}));
                    if(code.equals("MALE")) gap(r,8);
                }
            }
        }; select.run();
        gap(p,14); add(p,text("保存后服务器会更新你的营养目标。",13,MUTED,false));
        s.submit("保存资料",()->{
            JSONObject body=obj("profileVersion",user.opt("profileVersion"),"gender",gender[0]);
            set(body,"heightCm",number(height,50,250,true));
            set(body,"weightKg",number(weight,20,300,true));
            set(body,"age",(int)number(age,10,100,true));
            if(gender[0].isEmpty()){a.toast("请选择性别");return;}
            a.save(PROFILE,"PUT",body,()->{s.close();a.render(true);a.toast("资料已保存");});
        });
        s.show();
    }
    void celebrate(JSONObject badge){
        Sheet sheet=new Sheet("解锁新成就");
        LinearLayout icon=add(sheet.box,row()); icon.setGravity(Gravity.CENTER);
        ImageView medal=add(icon,badge(R.drawable.ic_target,ORANGE,WARM),70,70,0);
        gap(sheet.box,16);
        add(sheet.box,center(str(badge,"title"),22,INK,true));
        gap(sheet.box,8); add(sheet.box,center(str(badge,"description"),14,MUTED,false));
        sheet.submit("查看成就",()->{sheet.close();a.push(AWARDS);});
        sheet.show(); medal.setScaleX(.6f);medal.setScaleY(.6f);
        medal.animate().scaleX(1).scaleY(1).setDuration(350).start();
    }
    static int awardCategory(JSONObject badge){String code=str(badge,"code");return code.contains("STREAK")?1:code.contains("MINUTES")||code.equals("LONG_SESSION")?2:code.equals("TYPE_MASTER")?3:0;}
    static double awardRatio(JSONObject badge){return badge.optBoolean("unlocked")?1:Math.min(1,Math.max(0,(double)badge.optInt("progress")/Math.max(1,badge.optInt("target"))));}
    void awards(LinearLayout p){
        header(p,"训练成就","每一次坚持都值得记录",true,R.drawable.ic_refresh,"同步成就",a::sync);
        List<JSONObject> badges=b.awards;int total=badges.size(),unlocked=(int)badges.stream().filter(o->o.optBoolean("unlocked")).count();
        LinearLayout summary=card(p);LinearLayout overview=add(summary,row());
        LinearLayout number=flex(overview,col());add(number,text("成就完成率",13,MUTED,true));gap(number,6);add(number,text((total==0?0:Math.round(100.0*unlocked/total))+"%",38,INK,true));
        gap(overview,12);add(overview,badge(R.drawable.ic_target,ORANGE,WARM),66,66,0);
        gap(summary,12);progress(summary,total==0?0:(double)unlocked/total,ORANGE);gap(summary,14);LinearLayout stats=add(summary,row());metric(stats,"已解锁",String.valueOf(unlocked),R.drawable.ic_check,GREEN);metric(stats,"待解锁",String.valueOf(total-unlocked),R.drawable.ic_lock,BLUE);metric(stats,"全部",String.valueOf(total),R.drawable.ic_target,ORANGE);
        JSONObject next=badges.stream().filter(o->!o.optBoolean("unlocked")&&o.optInt("target")>0).max(Comparator.comparingDouble(Account::awardRatio)).orElse(null);
        if(next!=null){gap(p,12);LinearLayout card=card(p);pad(card,15,12);add(card,text("下一个目标",13,BLUE,true));gap(card,8);add(card,text(str(next,"title"),18,INK,true));gap(card,5);add(card,text(str(next,"description"),13,MUTED,false));gap(card,10);progress(card,awardRatio(next),BLUE);}
        gap(p,14);LinearLayout filters=add(p,row());String[] labels={"全部 "+total,"已解锁 "+unlocked,"待解锁 "+(total-unlocked)};for(int i=0;i<3;i++){int n=i;if(i>0)gap(filters,6);TextView t=flex(filters,button(labels[i],awardFilter==i?PAPER:BLUE,awardFilter==i?BLUE:LIGHT,()->{awardFilter=n;a.render(true);}));t.setTextSize(13);pad(t,4,10);}
        String[] categories={"训练次数","连续打卡","训练时长","训练类型"},units={"次","天","分钟","种"};int[] icons={R.drawable.ic_workout,R.drawable.ic_flame,R.drawable.ic_clock,R.drawable.ic_target};int visible=0;
        for(int c=0;c<categories.length;c++){final int category=c;List<JSONObject> group=new ArrayList<>();for(JSONObject item:badges)if(awardCategory(item)==category&&(awardFilter==0||(awardFilter==1)==item.optBoolean("unlocked")))group.add(item);if(group.isEmpty())continue;visible+=group.size();section(p,categories[c],"",null);
            for(JSONObject item:group){boolean earned=item.optBoolean("unlocked");LinearLayout box=card(p);pad(box,14,12);entry(box,earned?icons[c]:R.drawable.ic_lock,earned?ORANGE:MUTED,earned?WARM:BG,str(item,"title"),str(item,"description"),earned?"已解锁":"待解锁",null);int target=Math.max(0,item.optInt("target")),progress=Math.min(target,Math.max(0,item.optInt("progress")));gap(box,6);progress(box,awardRatio(item),earned?ORANGE:BLUE);gap(box,6);add(box,text(progress+" / "+target+" "+units[c]+"  ·  "+Math.round(awardRatio(item)*100)+"%",12,MUTED,false));gap(p,8);}
        }
        if(visible==0){gap(p,18);empty(card(p),total==0?"暂无成就":"没有符合条件的成就",total==0?"记录训练，解锁第一个目标":"可以切换筛选查看其他成就");}
        gap(p,12);add(p,primary("记录训练",()->a.workouts.start(null)));
    }
}
