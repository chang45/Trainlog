import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.Arrays;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/**
 * Side-view anatomy studies for outdoor cycling and freestyle.
 * JDK 17+. Pass an output directory and 67 or 71. Encode the PNGs at 24 fps.
 * Coordinates in screen units, Z toward camera. Orthographic ray/ellipsoid intersection.
 */
public class AnatomyCardio {
    static final int W=960,H=540, SCALE=2, P=W*SCALE;
    static final int BODY=0, HOT=1, DARK=2, STEEL=3;
    static final BufferedImage im=new BufferedImage(P,H*SCALE,BufferedImage.TYPE_INT_RGB);
    static final int[] rgb=((DataBufferInt)im.getRaster().getDataBuffer()).getData();
    static final float[] zBuf=new float[rgb.length];
    static final double TURN=2*PI;
    record V(double x,double y,double z){
        V add(double dx,double dy,double dz){return new V(x+dx,y+dy,z+dz);}
        V plus(V v){return add(v.x,v.y,v.z);}
        V sub(V v){return add(-v.x,-v.y,-v.z);}
        V mul(double s){return v(x*s,y*s,z*s);}
        V at(V b,double t){return plus(b.sub(this).mul(t));}
        double length(){return sqrt(x*x+y*y+z*z);}
    }
    static V v(double x,double y,double z){return new V(x,y,z);}
    static int color(double r,double g,double b){
        return (int)min(255,r)<<16 | (int)min(255,g)<<8 | (int)min(255,b);
    }
    static void part(V a,V b,double r,int mat){
        V d=b.sub(a), c=a.at(b,.5);
        double len=d.length(),half=len*.5+r*.5, k=1-r*r/(half*half);
        V u=d.mul(1/max(.001,len));
        double A=1-k*u.z*u.z;
        int x0=max(0,(int)((min(a.x,b.x)-r)*SCALE)),x1=min(P,(int)((max(a.x,b.x)+r)*SCALE));
        int y0=max(0,(int)((min(a.y,b.y)-r)*SCALE)),y1=min(SCALE*H,(int)((max(a.y,b.y)+r)*SCALE));
        for(int j=y0;j<y1;j++) for(int i=x0;i<x1;i++){
            double x=(i+.5)/SCALE-c.x,y=(j+.5)/SCALE-c.y, q=x*u.x+y*u.y;
            double m=k*q*u.z, disc=m*m-A*(x*x+y*y-k*q*q-r*r);
            if(disc<0)continue;
            double z=(m+sqrt(disc))/A;
            int p=j*P+i;
            if(z+c.z<=zBuf[p])continue;
            zBuf[p]=(float)(z+c.z);
            double t=q+u.z*z, nx=x-k*t*u.x, ny=y-k*t*u.y, nz=z-k*t*u.z;
            double inv=1/sqrt(nx*nx+ny*ny+nz*nz);
            nx*=inv;ny*=inv;nz*=inv;
            double light=max(0,-.38*nx-.66*ny+.65*nz);
            double sheen=pow(max(0,-.2*nx-.35*ny+.915*nz),18);
            double edge=pow(1-nz,3);
            double fiber=0;
            if(mat<=HOT && r>5){
                double f=(y*u.x-x*u.y)/sqrt(max(.15,1-.88*t*t/(half*half)));
                fiber=(sin(f*2.9)+.55*sin(f*5.1))*8;
            }
            double value=(46+153*light+49*sheen+fiber+46*edge)*(c.z< -9?.72:1);
            rgb[p]=switch(mat){
                case HOT -> color(min(255,64+1.25*value),max(20,.87*value-29),max(12,.58*value-48));
                case DARK -> color(7+value*.15,9+value*.17,13+value*.2);
                case STEEL -> color(.62*value,.7*value,.79*value);
                default -> color(value*.91,value*.96,value*1.04);
            };
        }
    }
    static void ball(V c,double r,int mat){part(c.add(0,-r*.5,0),c.add(0,r*.5,0),r,mat);}
    // Striated bundles around a tapered limb, with tendons extending to the next joint.
    static void limb(V a,V b,double r,int front,int rear,double peak){
        V d=b.sub(a), n=v(-d.y,d.x,0).mul(r/max(1,hypot(d.x,d.y)));
        part(a,b,r*.69,BODY);
        ball(a,r*.56,BODY);ball(b,r*.47,BODY);
        part(a.at(b,.45),a.at(b,1.02),r*.54,BODY);
        for(int side:new int[]{-1,1}){
            V off=n.mul(side*.42);
            part(a.at(b,.03).plus(off.mul(.72)),a.at(b,peak).plus(off),r*.6,side==1?rear:front);
            part(a.at(b,.30).plus(off),a.at(b,.98).plus(off.mul(.32)),r*.31,BODY);
        }
        part(a.at(b,.04).add(0,0,r*.48),a.at(b,peak+.03).add(0,0,r*.32),r*.54,front);
    }
    static void leg(V hip,V knee,V ankle,V toe,boolean ride){
        limb(hip,knee,ride?22:25,ride?HOT:BODY,ride?HOT:BODY,.84);
        limb(knee,ankle,ride?15:17,BODY,ride?HOT:BODY,.60);
        part(ankle.at(toe,-.18),toe,ride?11:10,ride?DARK:BODY);
        if(ride)part(ankle.add(-8,10,0),toe.add(4,9,0),3.4,STEEL);
        else for(int i=-2;i<=2;i++)part(ankle.at(toe,.8).add(0,i*2,0),toe.add(-5+abs(i),i*2.5,0),2,BODY);
    }
    static void arm(V a,V b,V c,V end,boolean swim){
        limb(a,b,swim?17:13,BODY,swim?HOT:BODY,.86);
        limb(b,c,swim?13:10,BODY,BODY,.64);
        ball(a,swim?23:17,swim?HOT:BODY);
        if(swim){
            part(c,c.at(end,.65),9,BODY);
            V d=end.sub(c);
            for(int j=-2;j<=2;j++){
                V off=v(-d.y,d.x,0).mul(j*3.3/d.length());
                part(c.at(end,.42).plus(off),end.plus(off).add(-abs(j)*d.x*.04,-abs(j)*d.y*.04,0),2.3,BODY);
            }
        }else ball(end,10,DARK);
    }
    static void torso(V hip,V shoulder,boolean swim){
        double s=swim?1:0.8;
        V d=shoulder.sub(hip), n=v(-d.y,d.x,0).mul(s/d.length());
        part(hip,shoulder,38*s,BODY);
        part(hip.at(shoulder,.34),shoulder,43*s,BODY);
        part(hip.at(shoulder,.30).plus(n.mul(-9)),shoulder.plus(n.mul(-16)),27*s,swim?HOT:BODY);
        for(int i=0;i<5;i++){
            V rib=hip.at(shoulder,.38+i*.083).add(0,0,30*s);
            part(rib.plus(n.mul(20)),rib.add(16,-4,0).plus(n.mul(-7)),9*s,BODY);
        }
        part(hip.at(shoulder,.16).add(0,0,21*s),hip.at(shoulder,.88).plus(n.mul(-20)).add(0,0,29*s),18*s,swim?HOT:BODY);
        part(hip.at(shoulder,.62).plus(n.mul(24)),shoulder.plus(n.mul(24)),21*s,BODY);
        for(int i=0;i<4;i++){
            V ab=hip.at(shoulder,.17+.11*i).plus(n.mul(24)).add(0,0,12*s);
            part(ab,ab.plus(d.mul(.105)),11*s,BODY);
        }
        part(hip.at(shoulder,-.10),hip.at(shoulder,.20),38*s,DARK);
    }
    static void head(V shoulder,V center,double angle,double s,boolean swim){
        part(shoulder,center,19*s,BODY);
        V along=v(cos(angle)*s,sin(angle)*s,0), down=v(-along.y,along.x,0);
        class Face { V at(double x,double y,double z){return center.plus(along.mul(x)).plus(down.mul(y)).add(0,0,z*s);} }
        Face f=new Face();
        part(f.at(0,-14,0),f.at(2,14,0),26*s,BODY);
        part(f.at(8,6,0),f.at(17,30,0),14*s,BODY);
        part(f.at(22,2,0),f.at(30,12,0),5*s,BODY);
        part(f.at(14,20,10),f.at(28,20,0),1.6*s,DARK);
        part(f.at(-5,1,24),f.at(-4,10,24),4*s,BODY);
        part(f.at(-21,-13,0),f.at(18,-16,0),swim?21*s:25*s,DARK);
        part(f.at(-24,0,11),f.at(18,2,18),2.6*s,DARK);
        part(f.at(16,2,17),f.at(27,3,7),7*s,DARK);
        part(f.at(18,0,22),f.at(25,0,15),1.8*s,STEEL);
        if(!swim){
            for(int j=0;j<3;j++)part(f.at(-29,-13-j*6,20-j*3),f.at(20,-17-j*5,21-j*3),2.7*s,STEEL);
            part(f.at(-10,0,23),f.at(6,28,14),2*s,DARK);
        }
    }
    static V polar(V a,double r,double angle){return a.add(r*cos(angle),r*sin(angle),0);}
    static void swim(double t){
        V hip=v(431,245+4*sin(t*2),0), shoulder=v(619,235+6*sin(2*t),0);
        torso(hip,shoulder,true);
        head(shoulder,shoulder.add(74,-8-12*max(0,sin(t)),4),1.38-.62*max(0,sin(t)),1,true);
        for(int side:new int[]{1,-1}){
            double phase=t+(side<0?PI:0), kick=phase*3;
            V h=hip.add(-5,4*side,side*19);
            V knee=polar(h,145,PI+.19*sin(kick));
            V ankle=polar(knee,143,PI+.29*sin(kick-.95)+.16);
            leg(h,knee,ankle,polar(ankle,54,PI+.24*sin(kick-1.2)+.08),false);
            double stroke=phase-.35*sin(phase);
            V a=shoulder.add(0,side*18*cos(t),side*36);
            double pull=max(0,sin(stroke)), recovery=max(0,-sin(stroke));
            V b=polar(a,107,stroke-.37*pull+.28*recovery).add(0,0,side*(16*pull+39*recovery));
            double fore=sin(stroke)>=0 ? stroke+.62*pull : TURN-stroke-.68*recovery;
            V c=polar(b,97-14*recovery,fore).add(0,0,-side*(30*pull+44*recovery));
            arm(a,b,c,polar(c,39,fore+.14),true);
        }
    }
    static void tube(V p,V q,double r,int color){
        int steps=(int)ceil(q.sub(p).length()*3.5/r);
        for(int i=0;i<steps;i++)ball(p.at(q,i/(double)steps),r,color);
    }
    static V joint(V a,V b,double l1,double l2,int side){
        V d=b.sub(a);
        double len=d.length(), offset=(l1*l1-l2*l2+len*len)/(2*len);
        return a.at(b,offset/len).plus(v(d.y,-d.x,0).mul(side*sqrt(max(0,l1*l1-offset*offset))/len));
    }
    static void cycle(double t,Graphics2D g){
        V hub=v(463,401,0), seat=v(414,260,0), bar=v(644,227,0), neck=v(595,264,0);
        for(int x:new int[]{309,650}){
            g.setColor(new Color(122,136,157,145));
            for(int j=0;j<24;j++){
                double ang=TURN*j/24+3*t;
                g.draw(new Line2D.Double(x,399,x+102*cos(ang),399+102*sin(ang)));
            }
            g.setStroke(new BasicStroke(13));g.setColor(new Color(11,14,19));g.drawOval(x-104,295,208,208);
            g.setStroke(new BasicStroke(2));g.setColor(new Color(130,145,162));g.drawOval(x-99,300,198,198);
            g.setStroke(new BasicStroke(1));ball(v(x,399,0),10,STEEL);
        }
        V rear=v(309,399,0),front=v(650,399,0);
        tube(rear,seat,4,STEEL);tube(rear,hub,4,STEEL);tube(hub,seat,6,STEEL);
        tube(seat,neck,6,STEEL);tube(hub,neck,8,STEEL);tube(front,neck,6,STEEL);
        tube(neck,v(582,226,0),6,STEEL);tube(v(582,226,0),bar,5,STEEL);
        tube(bar.add(0,0,-27),bar.add(0,0,28),7,DARK);
        part(seat.add(-35,0,0),seat.add(34,2,0),9,DARK);
        tube(rear.add(0,-9,13),hub.add(0,-22,14),1.7,STEEL);
        tube(rear.add(0,9,13),hub.add(0,22,14),1.7,STEEL);
        ball(hub,23,DARK);ball(hub.add(0,0,10),16,STEEL);
        V hip=v(418,230+1.6*sin(2*t),0),shoulder=v(550,139+3*sin(2*t),0);
        torso(hip,shoulder,false);
        head(shoulder,shoulder.add(49,-40,0),.32,.84,false);
        for(int side:new int[]{-1,1}){
            V pedal=polar(hub.add(0,0,side*28),51,t+(side<0?PI:0));
            V ankle=pedal.add(-25,-17-5*cos(t)*side,0);
            V h=hip.add(0,0,side*21);
            tube(hub.add(0,0,side*22),pedal,4,STEEL);
            tube(pedal.add(-17,0,0),pedal.add(17,0,0),4,DARK);
            leg(h,joint(h,ankle,112,108,1),ankle,pedal.add(12,-12,0),true);
            V a=shoulder.add(0,0,side*30), wrist=bar.add(-5,-6,side*25);
            arm(a,joint(a,wrist,72,66,-1),wrist,bar.add(0,0,side*25),false);
        }
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectories(Path.of(args[0]));
        boolean swim=args[1].equals("71");
        if(!swim&&!args[1].equals("67"))throw new IllegalArgumentException("Expected 67 or 71");
        int frames=swim?72:48;
        int[] bg=new int[rgb.length];
        for(int i=0;i<bg.length;i++){
            double x=(i%P)/(double)SCALE,y=(i/P)/(double)SCALE;
            double pool=exp(-1.6*pow((x-480)/480,2)-.8*pow((y-275)/300,2));
            double light=14+24*pool+(9+17*pool)/(1+exp(-(y-398)/21));
            if(!swim)light*=1-.8*exp(-pow((y-508)/7,2)-pow((x-480)/250,2));
            bg[i]=color(.87*light,light,1.19*light+2);
        }
        for(int i=0;i<frames;i++){
            System.arraycopy(bg,0,rgb,0,bg.length);
            Arrays.fill(zBuf,-1000);
            double t=TURN*i/frames;
            Graphics2D g=im.createGraphics();g.scale(SCALE,SCALE);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            if(swim){
                swim(t);
                g.setColor(new Color(36,130,174,24));g.fillRect(0,223,W,H);
                for(int j=0;j<6;j++){
                    g.setColor(new Color(132,199,227,60-j*8));
                    Path2D path=new Path2D.Double();path.moveTo(0,223);
                    for(int x=0;x<W;x++)path.lineTo(x,224+j*2+2*sin(x*.04+4*t+j)+sin(.125*x+7*t));
                    g.draw(path);
                }
            }else cycle(t,g);
            g.dispose();
            BufferedImage small=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
            g=small.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(im,0,0,W,H,null);g.dispose();
            ImageIO.write(small,"png",out.resolve(String.format("%s-%03d.png",args[1],i)).toFile());
        }
    }
}
