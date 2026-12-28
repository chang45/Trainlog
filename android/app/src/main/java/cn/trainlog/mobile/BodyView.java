package cn.trainlog.mobile;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.json.*;

// 直接读取项目人体模型的量化顶点、法线、环境光和索引。深度缓冲同时保存触点所属肌群。
final class BodyView extends View {
    private static final ExecutorService renderer=Executors.newSingleThreadExecutor();
    private static Mesh[] meshes;
    private static final class Mesh {
        String id,layer;
        int tint;
        float[] xyz,light;
        char[] faces;
    }
    private final Consumer<String> select;
    private final ScaleGestureDetector scale;
    private final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    private final Rect dest=new Rect();
    private float angle,zoom=1,center=86,x,y;
    private boolean moved,busy,dirty,heat,failed,interacting;
    private final Paint stage=new Paint(Paint.ANTI_ALIAS_FLAG);
    private String target="";
    private Map<String,Integer> counts=Collections.emptyMap();
    private Frame frame;
    record Frame(Bitmap pixels,byte[] ids,String[] keys){}
    BodyView(Context context,Consumer<String> select){
        super(context);this.select=select;
        setContentDescription("旋转人体模型并选择训练肌群");setClickable(true);
        scale=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){zoom(d.getScaleFactor());moved=true;return true;}
        });
    }
    boolean hasFrame(){return frame!=null;}
    void focus(String id,int degrees,int height){
        target=id;angle=degrees;center=height;zoom=id.isEmpty()?1:1.55f;update();
    }
    void face(int degrees){angle=degrees;zoom=1;center=86;update();}
    void zoom(float factor){zoom=Math.max(1,Math.min(3,zoom*factor));update();}
    void colors(Map<String,Integer> values,boolean enabled){counts=new HashMap<>(values);heat=enabled;update();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){dest.set(0,0,w,h);update();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();update();}
    @Override protected void onDetachedFromWindow(){super.onDetachedFromWindow();frame=null;}
    private void update(){
        if(getWidth()<1||getHeight()<1||!isAttachedToWindow())return;
        if(busy){dirty=true;return;}
        busy=true;
        int h=Math.min(getHeight(),interacting?400:780),w=Math.max(1,getWidth()*h/getHeight());
        float yaw=angle,z=zoom,cy=center;String key=heat?"":target;Map<String,Integer> snapshot=counts;
        renderer.execute(()->{
            try{
                Frame result=render(getContext(),w,h,yaw,z,cy,key,snapshot);
                post(()->{
                    busy=false;
                    if(isAttachedToWindow()){frame=result;failed=false;invalidate();}
                    if(dirty){dirty=false;update();}
                });
            }catch(Exception ex){post(()->{busy=false;failed=true;invalidate();if(dirty){dirty=false;update();}});}
        });
    }
    @Override protected void onDraw(Canvas canvas){
        stage.setShader(new RadialGradient(getWidth()*.5f,getHeight()*.4f,Math.max(getWidth(),getHeight())*.7f,0xfffdfefe,0xffe5ebf1,Shader.TileMode.CLAMP));canvas.drawRoundRect(0,0,getWidth(),getHeight(),16,16,stage);stage.setShader(null);
        if(zoom<=1.1f){stage.setColor(0x172b3e56);canvas.drawOval(getWidth()*.29f,getHeight()*.955f,getWidth()*.71f,getHeight()*.985f,stage);}
        if(frame!=null)canvas.drawBitmap(frame.pixels(),null,dest,brush);
        else{
            brush.setTextAlign(Paint.Align.CENTER);brush.setTextSize(getResources().getDisplayMetrics().density*14);
            brush.setColor(Ui.MUTED);canvas.drawText(failed?"模型暂不可用，请用下方标签选择":"正在加载人体模型…",getWidth()/2f,getHeight()/2f,brush);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        scale.onTouchEvent(event);
        float px=event.getX(),py=event.getY();
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN -> {x=px;y=py;moved=false;interacting=true;}
            case MotionEvent.ACTION_POINTER_DOWN -> {moved=true;getParent().requestDisallowInterceptTouchEvent(true);}
            case MotionEvent.ACTION_MOVE -> {
                if(!moved&&Math.hypot(px-x,py-y)<ViewConfiguration.get(getContext()).getScaledTouchSlop())return true;
                if(!scale.isInProgress()){
                    getParent().requestDisallowInterceptTouchEvent(true);
                    angle=(angle+(px-x)*260/getWidth())%360;
                    center=Math.max(0,Math.min(172,center+(py-y)*182/(zoom*getHeight())));update();
                }
                x=px;y=py;moved=true;
            }
            case MotionEvent.ACTION_UP -> {interacting=false;getParent().requestDisallowInterceptTouchEvent(false);if(!moved)performClick();else update();}
            case MotionEvent.ACTION_CANCEL -> {interacting=false;getParent().requestDisallowInterceptTouchEvent(false);update();}
        }
        return true;
    }
    @Override public boolean performClick(){
        super.performClick();
        if(frame!=null){
            int w=frame.pixels().getWidth(),h=frame.pixels().getHeight();
            int ix=(int)(x*w/getWidth()),iy=(int)(y*h/getHeight());if(ix<0||ix>=w||iy<0||iy>=h)return true;int index=iy*w+ix;
            if(index>=0&&index<frame.ids().length){
                int id=frame.ids()[index]&255;
                if(id>0&&!frame.keys()[id].isEmpty())select.accept(frame.keys()[id]);
            }
        }
        return true;
    }
    private static int offset(JSONArray views,JSONArray access,int id)throws JSONException{
        JSONObject a=access.getJSONObject(id);
        return views.getJSONObject(a.getInt("bufferView")).optInt("byteOffset")+a.optInt("byteOffset");
    }
    private static Mesh[] read(Context context)throws Exception{
        byte[] bytes;
        try(InputStream in=context.getAssets().open("anatomy.glb");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
            bytes=out.toByteArray();
        }
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if(b.getInt()!=0x46546c67||b.getInt()!=2)throw new IOException();
        int length=b.getInt(12),base=28+length;
        JSONObject glb=new JSONObject(new String(bytes,20,length,StandardCharsets.UTF_8));
        JSONArray nodes=glb.getJSONArray("nodes"),access=glb.getJSONArray("accessors"),views=glb.getJSONArray("bufferViews");
        Mesh[] body=new Mesh[nodes.length()];
        for(int i=0;i<body.length;i++){
            JSONObject node=nodes.getJSONObject(i);
            JSONObject primitive=glb.getJSONArray("meshes").getJSONObject(node.getInt("mesh")).getJSONArray("primitives").getJSONObject(0);
            JSONObject attrs=primitive.getJSONObject("attributes");
            int p=attrs.getInt("POSITION"),normal=attrs.getInt("NORMAL"),color=attrs.getInt("COLOR_0"),index=primitive.getInt("indices");
            Mesh m=body[i]=new Mesh();String[] parts=node.getString("name").split("_");
            m.layer=parts[0];m.id=parts.length>2?parts[2]:"";
            m.tint=switch(m.layer){case "hair"->0x392f30;case "shorts"->0x425981;case "band"->0x18253b;case "hem"->0x788fae;default->0xefba98;};
            int count=access.getJSONObject(p).getInt("count");
            m.xyz=new float[count*3]; m.light=new float[count*4];
            int pos=base+offset(views,access,p),norm=base+offset(views,access,normal),ao=base+offset(views,access,color);
            for(int j=0;j<count;j++){
                for(int k=0;k<3;k++){
                    m.xyz[j*3+k]=b.getShort(pos+8*j+2*k)/300f;
                    m.light[j*4+k]=b.get(norm+4*j+k)/127f;
                }
                m.light[j*4+3]=(b.get(ao+4*j)&255)/255f;
            }
            m.faces=new char[access.getJSONObject(index).getInt("count")];
            b.position(base+offset(views,access,index));b.asCharBuffer().get(m.faces);
        }
        return body;
    }
    static synchronized Frame render(Context ctx,int w,int h,float degrees,float zoom,float center,String selected,Map<String,Integer> counts)throws Exception{
        if(meshes==null)meshes=read(ctx);
        int[] pixels=new int[w*h];byte[] ids=new byte[w*h];
        float[] depth=new float[w*h];Arrays.fill(depth,-Float.MAX_VALUE);
        String[] keys=new String[meshes.length+1];
        float sin=(float)Math.sin(Math.toRadians(degrees)),cos=(float)Math.cos(Math.toRadians(degrees));
        float unit=Math.min(h/182f,w/85f)*zoom,half=86*(1-1/zoom);
        float cy=h*.5f+Math.max(-half,Math.min(half,center-86))*unit;
        float[] v=new float[0];
        for(int id=1;id<=meshes.length;id++){
            Mesh m=meshes[id-1];keys[id]=m.id;
            int count=m.xyz.length/3;
            if(v.length<count*4)v=new float[count*4];
            for(int j=0;j<count;j++){
                int a=3*j,d=4*j;
                float x=m.xyz[a],z=m.xyz[a+2],nx=m.light[d],ny=m.light[d+1],nz=m.light[d+2];
                v[d]=w*.5f+(cos*x+sin*z)*unit;v[d+1]=cy-m.xyz[a+1]*unit;v[d+2]=cos*z-sin*x;
                float light=-.35f*(cos*nx+sin*nz)+.52f*ny+.78f*(cos*nz-sin*nx);
                v[d+3]=(.63f+.50f*Math.max(0,light)+.08f*Math.max(0,-light))*(.52f+.48f*m.light[d+3]);
            }
            int heat=counts.getOrDefault(m.id,0);
            int tint=!selected.isEmpty()&&selected.equals(m.id)?0xff6337:!counts.containsKey(m.id)?m.tint:heat>=3?0x307553:heat==2?0x88b79a:heat==1?0xf1cc85:0xdce3dd;
            int red=tint>>16,green=(tint>>8)&255,blue=tint&255;
            for(int f=0;f<m.faces.length;f+=3){
                int a=m.faces[f]*4,b=m.faces[f+1]*4,c=m.faces[f+2]*4;
                float ax=v[a],ay=v[a+1],bx=v[b],by=v[b+1],cx=v[c],cy2=v[c+1];
                float dx=bx-ax,dy=by-ay,ex=cx-ax,ey=cy2-ay,area=dx*ey-dy*ex;
                if(Math.abs(area)<.0001f)continue;
                int left=Math.max(0,(int)Math.min(ax,Math.min(bx,cx))),right=Math.min(w-1,(int)Math.max(ax,Math.max(bx,cx)));
                int top=Math.max(0,(int)Math.min(ay,Math.min(by,cy2))),bottom=Math.min(h-1,(int)Math.max(ay,Math.max(by,cy2)));
                float inv=1f/area;
                for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
                    float u=((x-ax)*ey-(y-ay)*ex)*inv,t=((y-ay)*dx-(x-ax)*dy)*inv,q=1-u-t;
                    if(u<-.0001f||t<-.0001f||q<-.0001f)continue;
                    int k=y*w+x;
                    float z=q*v[a+2]+u*v[b+2]+t*v[c+2];
                    if(z<=depth[k])continue;
                    depth[k]=z;ids[k]=(byte)id;
                    float light=q*v[a+3]+u*v[b+3]+t*v[c+3];
                    pixels[k]=0xff000000|(Math.min(255,(int)(red*light))<<16)|(Math.min(255,(int)(green*light))<<8)|Math.min(255,(int)(blue*light));
                }
            }
        }
        return new Frame(Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888),ids,keys);
    }
}
