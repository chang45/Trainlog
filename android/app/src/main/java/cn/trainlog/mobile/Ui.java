package cn.trainlog.mobile;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.function.Consumer;
import static android.view.ViewGroup.LayoutParams.*;
import static cn.trainlog.mobile.Logbook.*;

class Ui {
    static final int VIOLET=0xff6a49ce,LILAC=0xfff1ebff;
    static final int BG=0xfff5f7fb, PAPER=0xffffffff, INK=0xff111e38, MUTED=0xff61718b,
        LINE=0xffe9edf5, BLUE=0xff285bf1, LIGHT=0xffeaf0ff, MINT=0xffddf7ee, GREEN=0xff008164,
        WARM=0xfffff1e6, ORANGE=0xffd76322, RED=0xffbe3944, NAVY=0xff102967;
    static final int FULL=MATCH_PARENT, AUTO=WRAP_CONTENT;
    final MainActivity a;
    final Logbook b;
    Ui(MainActivity activity){ a=activity; b=a.book; }
    int dp(int value){ return value<0?value:Math.round(value*a.getResources().getDisplayMetrics().density); }
    void pad(View v,int x,int y){ v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    LinearLayout col(){
        LinearLayout l=new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    LinearLayout row(){
        LinearLayout l=new LinearLayout(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    <T extends View> T add(LinearLayout parent,T view,int w,int h,float weight){
        parent.addView(view,new LinearLayout.LayoutParams(dp(w),dp(h),weight));
        return view;
    }
    <T extends View> T add(LinearLayout parent,T view){ return add(parent,view,FULL,AUTO,0); }
    <T extends View> T flex(LinearLayout parent,T view){ return add(parent,view,0,AUTO,1); }
    void gap(LinearLayout parent,int size){
        boolean vertical=parent.getOrientation()==LinearLayout.VERTICAL;
        add(parent,new Space(a),vertical?1:size,vertical?size:1,0);
    }
    void line(LinearLayout parent){ add(parent,new View(a),FULL,1,0).setBackgroundColor(LINE); }
    GradientDrawable round(int color,int radius){
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(radius)); bg.setColor(color);
        return bg;
    }
    void surface(View view,int color,int radius){
        view.setBackground(round(color,radius));
        view.setClipToOutline(true);
    }
    <T extends View> T tap(T v,Runnable onClick){
        v.setOnClickListener(view->onClick.run());
        v.setFocusable(true);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x263e72d9),null,round(PAPER,14)));
        return v;
    }
    TextView text(String s,int size,int color,boolean strong){
        TextView t=new TextView(a);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(dp(2),1.03f);
        if(strong) t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        return t;
    }
    TextView one(String s,int size,int color,boolean strong){
        TextView t=text(s,size,color,strong);
        t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    TextView center(String s,int size,int color,boolean strong){
        TextView t=text(s,size,color,strong); t.setGravity(Gravity.CENTER); return t;
    }
    ImageView icon(int resource,int tint){
        ImageView v=new ImageView(a); v.setImageResource(resource); v.setColorFilter(tint);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }
    ImageView badge(int resource,int color,int bg){
        ImageView v=icon(resource,color); pad(v,9,9); surface(v,bg,14); return v;
    }
    ImageView action(int resource,String desc,Runnable click){
        ImageView v=icon(resource,INK); pad(v,11,11); surface(v,PAPER,22);
        v.setContentDescription(desc); return tap(v,click);
    }
    TextView button(String label,int fg,int bg,Runnable click){
        TextView v=center(label,15,fg,true);
        surface(v,bg,15); v.setMinHeight(dp(48)); pad(v,12,10);
        return tap(v,click);
    }
    TextView primary(String s,Runnable click){
        TextView v=button(s,PAPER,BLUE,click);
        GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff4777ff,BLUE,0xff1d47d5});
        fill.setCornerRadius(dp(15));v.setBackground(fill);v.setElevation(dp(2));return v;
    }
    TextView link(String s,Runnable click){
        TextView t=center(s,14,BLUE,true);
        pad(t,6,10); t.setMinHeight(dp(44)); return tap(t,click);
    }
    LinearLayout card(LinearLayout parent){
        LinearLayout box=add(parent,col());
        GradientDrawable border=round(PAPER,21); border.setStroke(dp(1),LINE);
        box.setBackground(border);box.setClipToOutline(true); pad(box,17,17);
        return box;
    }
    void section(LinearLayout parent,String title,String right,Runnable action){
        gap(parent,12);
        LinearLayout row=add(parent,row()); row.setMinimumHeight(dp(46));
        flex(row,text(title,18,INK,true));
        if(action!=null) add(row,link(right,action),AUTO,AUTO,0);
        gap(parent,3);
    }
    void header(LinearLayout p,String title,String sub,boolean back,int icon,String desc,Runnable click){
        LinearLayout bar=add(p,row());
        if(back){ add(bar,action(R.drawable.ic_chevron_left,"返回",a::back),44,44,0); gap(bar,10); }
        LinearLayout labels=flex(bar,col());
        add(labels,one(title,back?23:27,INK,true));
        if(sub!=null&&!sub.isEmpty()){ gap(labels,4); add(labels,one(sub,13,MUTED,false)); }
        if(click!=null){ gap(bar,8); add(bar,action(icon,desc,click),44,44,0); }
        gap(p,20);
    }
    LinearLayout entry(LinearLayout p,int icon,int color,int bg,String name,String sub,String end,Runnable click){
        LinearLayout r=add(p,row());
        r.setMinimumHeight(dp(62)); pad(r,0,9);
        if(icon!=0){ add(r,badge(icon,color,bg),41,41,0); gap(r,11); }
        LinearLayout labels=flex(r,col());
        add(labels,one(name,15,INK,true));
        if(!sub.isEmpty()){ gap(labels,4); add(labels,one(sub,12,MUTED,false)); }
        if(!end.isEmpty()){ gap(r,6); add(r,text(end,13,color,true),AUTO,AUTO,0); }
        if(click!=null){
            gap(r,4); add(r,icon(R.drawable.ic_chevron_right,MUTED),17,17,0);
            tap(r,click);
        }
        return r;
    }
    void progress(LinearLayout p,double ratio,int color){
        LinearLayout track=add(p,row(),FULL,7,0);
        surface(track,LINE,6); track.setWeightSum(1);
        if(ratio>0) surface(add(track,new View(a),0,FULL,(float)Math.min(1,ratio)),color,6);
    }
    void metric(LinearLayout r,String label,String value,int icon,int color){
        LinearLayout contents=flex(r,col());
        LinearLayout top=add(contents,row());
        add(top,icon(icon,color),16,16,0); gap(top,4);
        flex(top,one(label,12,MUTED,false));
        gap(contents,8);
        TextView number=add(contents,one(value,24,INK,true));
        number.setAutoSizeTextTypeUniformWithConfiguration(13,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        number.setHeight(dp(32));
    }
    void empty(LinearLayout p,String title,String sub){
        add(p,center(title,16,INK,true)); gap(p,6); add(p,center(sub,13,MUTED,false));
    }
    LinearLayout chips(LinearLayout p){
        HorizontalScrollView h=add(p,new HorizontalScrollView(a));
        h.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row(); h.addView(r); return r;
    }
    void chip(LinearLayout r,String label,boolean selected,Runnable click){
        if(r.getChildCount()>0) gap(r,8);
        TextView t=add(r,button(label,selected?PAPER:INK,selected?BLUE:LINE,click),AUTO,AUTO,0);
        t.setTextSize(14); t.setMinHeight(dp(40)); pad(t,15,9); surface(t,selected?BLUE:LINE,20);
    }
    EditText input(String hint,String value,int type){
        EditText field=new EditText(a);
        field.setSingleLine(); field.setInputType(type); field.setHint(hint);
        field.setText(value); field.setTextSize(15); field.setTextColor(INK); field.setHintTextColor(MUTED);
        field.setSelectAllOnFocus((type&InputType.TYPE_MASK_CLASS)==InputType.TYPE_CLASS_NUMBER);
        field.setMinHeight(dp(49)); surface(field,BG,13); pad(field,13,10); field.setContentDescription(hint);
        return field;
    }
    EditText field(LinearLayout p,String name,String hint,String value,int type){
        gap(p,13); add(p,text(name,13,MUTED,true)); gap(p,6);
        return add(p,input(hint,value,type));
    }
    static final int TEXT=InputType.TYPE_CLASS_TEXT, PASS=TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,
        NUMBER=InputType.TYPE_CLASS_NUMBER, DECIMAL=NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
    String value(EditText t){ return t.getText().toString().trim(); }
    double number(EditText field,double min,double max,boolean required){
        String s=value(field);
        if(s.isEmpty()&&!required) return 0;
        if(s.matches("[0-9]{1,7}([.][0-9]{1,2})?")){
            double n=Double.parseDouble(s);
            if(n>=min && n<=max) return n;
        }
        String message="请输入 "+fmt(min)+" 至 "+fmt(max)+" 之间的数值";
        field.setError(message); field.requestFocus();
        throw new IllegalArgumentException(message);
    }
    String required(EditText field,int max){
        String s=value(field);
        if(!s.isEmpty()&&s.length()<=max) return s;
        String message="请填写 1 至 "+max+" 个字符";
        field.setError(message); field.requestFocus();
        throw new IllegalArgumentException(message);
    }
    void validate(Runnable action){
        try{ action.run(); }catch(IllegalArgumentException e){ a.toast(e.getMessage()); }
    }
    void pickDate(LocalDate date,Consumer<LocalDate> next){
        DatePickerDialog picker=new DatePickerDialog(a,(v,y,m,d)->next.accept(LocalDate.of(y,m+1,d)),
                date.getYear(),date.getMonthValue()-1,date.getDayOfMonth());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        tracked(picker);
    }
    private void tracked(Dialog dialog){
        a.sheets.add(dialog);
        dialog.setOnDismissListener(d->a.sheets.remove(dialog));
        dialog.show();
    }
    void confirm(String title,String message,String label,Runnable yes){
        tracked(new AlertDialog.Builder(a).setTitle(title).setMessage(message).setNegativeButton("取消",null)
            .setPositiveButton(label,(dialog,which)->yes.run()).create());
    }
    // 底部表单允许滚动，键盘显示后仍可触达保存按钮。
    class Sheet {
        final Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        final LinearLayout box=col();
        Sheet(String title){
            ScrollView scroll=new ScrollView(a); scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(box); pad(box,22,20);
            LinearLayout heading=add(box,row());
            flex(heading,text(title,21,INK,true));
            add(heading,action(R.drawable.ic_close,"关闭",this::close),42,42,0);
            dialog.setContentView(scroll);
            Window w=dialog.getWindow();
            w.setBackgroundDrawable(round(PAPER,24));
            w.setGravity(Gravity.BOTTOM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.setDimAmount(.35f);
        }
        Runnable onClose=()->{};
        void show(){
            a.sheets.add(dialog);
            dialog.setOnDismissListener(d->{a.sheets.remove(dialog); onClose.run();});
            dialog.show();
            dialog.getWindow().setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels,dp(560)),AUTO);
        }
        void close(){ dialog.dismiss(); }
        void submit(String label,Runnable action){ gap(box,20); add(box,primary(label,()->validate(action))); }
    }
}
