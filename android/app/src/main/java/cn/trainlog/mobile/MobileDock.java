package cn.trainlog.mobile;

import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static cn.trainlog.mobile.Logbook.*;
import static cn.trainlog.mobile.MainActivity.Page.*;

/** 原生移动端导航，与网页版的主入口和更多菜单保持一致。 */
final class MobileDock extends Ui {
    MobileDock(MainActivity a){super(a);}

    void show(LinearLayout parent){
        pad(parent,12,7);
        LinearLayout dock=add(parent,row(),FULL,AUTO,0);
        GradientDrawable background=round(PAPER,24); background.setStroke(dp(1),LINE);
        dock.setBackground(background); dock.setElevation(dp(5)); pad(dock,4,4);
        tab(dock,HOME,"概览",R.drawable.ic_home);
        tab(dock,PLAN,"计划",R.drawable.ic_plan);
        tab(dock,TRAIN,"训练",R.drawable.ic_workout);
        tab(dock,DIET,"饮食",R.drawable.ic_nutrition);
        tab(dock,null,"更多",R.drawable.ic_menu);
    }

    private boolean active(MainActivity.Page page){
        if(page==TRAIN) return a.page==TRAIN||a.page==HISTORY;
        if(page==null) return a.page!=HOME&&a.page!=PLAN&&a.page!=TRAIN&&a.page!=HISTORY&&a.page!=DIET;
        return page==a.page;
    }

    private void tab(LinearLayout dock,MainActivity.Page target,String label,int resource){
        boolean selected=active(target);
        LinearLayout item=flex(dock,col()); item.setGravity(Gravity.CENTER); pad(item,0,3);
        FrameLayout frame=add(item,new FrameLayout(a),40,36,0);
        ImageView symbol=icon(resource,selected?PAPER:MUTED);
        FrameLayout.LayoutParams position=new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER);
        frame.addView(symbol,position); pad(symbol,8,8);
        if(selected){
            GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff608eff,BLUE,0xff1945cb});
            fill.setCornerRadius(dp(18)); symbol.setBackground(fill); symbol.setElevation(dp(2));
        }
        if(target==TRAIN&&b.draft().length()>0){
            View dot=new View(a); surface(dot,GREEN,6);
            FrameLayout.LayoutParams d=new FrameLayout.LayoutParams(dp(9),dp(9),Gravity.TOP|Gravity.RIGHT);
            frame.addView(dot,d);
        }
        gap(item,4); add(item,center(label,12,selected?BLUE:MUTED,selected));
        item.setSelected(selected); item.setContentDescription(label);
        tap(item,()->{
            if(target==null) more();
            else if(a.page==target) a.scroll.smoothScrollTo(0,0);
            else a.open(target);
        });
    }

    void more(){
        Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        LinearLayout panel=col(); surface(panel,PAPER,24); pad(panel,18,18);
        LinearLayout header=add(panel,row());
        String name=Section.name(b.user); if(name.isEmpty())name="训练者";
        TextView avatar=add(header,center(name.substring(0,name.offsetByCodePoints(0,1)),21,PAPER,true),48,48,0);
        surface(avatar,BLUE,16); a.files.avatar(avatar); gap(header,12);
        LinearLayout profile=flex(header,col());
        add(profile,one(name,18,INK,true)); gap(profile,5);
        add(profile,one(a.admin.allowed()?"管理员":a.coach.allowed()?"教练":"训练者",13,MUTED,false));
        tap(profile,()->{dialog.dismiss();a.open(ME);});
        add(header,action(R.drawable.ic_close,"关闭更多",dialog::dismiss),44,44,0);
        gap(panel,18); line(panel); gap(panel,8);
        ScrollView scroll=add(panel,new ScrollView(a),FULL,0,1); scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list=col(); scroll.addView(list);
        group(list,"训练与数据");
        item(list,dialog,LIBRARY,R.drawable.ic_workout,"动作库",BLUE,LIGHT);
        item(list,dialog,ATLAS,R.drawable.ic_body,"3D 训练",BLUE,LIGHT);
        item(list,dialog,HISTORY,R.drawable.ic_history,"训练记录",BLUE,LIGHT);
        item(list,dialog,INSIGHTS,R.drawable.ic_chart,"数据统计与训练日历",GREEN,MINT);
        item(list,dialog,AWARDS,R.drawable.ic_target,"我的成就",ORANGE,WARM);
        group(list,"社交与协作");
        item(list,dialog,INVITATIONS,R.drawable.ic_plan,"教练邀请与授权",GREEN,MINT);
        if(a.coach.allowed())item(list,dialog,COACH,R.drawable.ic_user,"教练工作台",GREEN,MINT);
        entry(list,R.drawable.ic_bell,ORANGE,WARM,"消息通知","","",()->{dialog.dismiss();a.community.openTab(2);});
        entry(list,R.drawable.ic_chat,BLUE,LIGHT,"好友与私信","","",()->{dialog.dismiss();a.community.openTab(0);});
        item(list,dialog,ASSISTANT,R.drawable.ic_spark,"AI 助手",VIOLET,LILAC);
        group(list,"账号与设置");
        item(list,dialog,ME,R.drawable.ic_user,"个人中心",BLUE,LIGHT);
        if(a.admin.allowed())item(list,dialog,ADMIN,R.drawable.ic_lock,"管理后台",ORANGE,WARM);
        entry(list,R.drawable.ic_plus,BLUE,LIGHT,"快速记录","","",()->{dialog.dismiss();a.quick();});
        gap(panel,8); line(panel); gap(panel,12);
        add(panel,button("退出登录",RED,BG,()->{dialog.dismiss();confirm("退出登录","确定退出当前账号？","退出",()->a.logout(true));}));
        dialog.setContentView(panel); Window w=dialog.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent); w.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        w.setDimAmount(.35f); dialog.setOnDismissListener(d->a.sheets.remove(dialog)); a.sheets.add(dialog);
        dialog.show(); w.setLayout(Math.min(dp(356),Math.round(a.getResources().getDisplayMetrics().widthPixels*.88f)),FULL);
        panel.setTranslationX(dp(45)); panel.animate().translationX(0).setDuration(200).start();
    }

    private void group(LinearLayout list,String title){
        gap(list,8); add(list,text(title,12,MUTED,true)); gap(list,5);
    }
    private void item(LinearLayout list,Dialog dialog,MainActivity.Page page,int resource,String label,int tint,int bg){
        LinearLayout item=entry(list,resource,tint,bg,label,"",a.page==page?"当前":"",()->{dialog.dismiss();a.open(page);});
        if(a.page==page){surface(item,LIGHT,14);pad(item,9,6);}
    }
}
