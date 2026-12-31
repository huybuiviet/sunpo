package vn.doxa;

import android.graphics.Bitmap;
import android.graphics.RectF;
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.util.*;

final class Frames {
    static float area(RectF r){return r.width()*r.height();}
    static float common(RectF a,RectF b){
        RectF r=new RectF(a);
        return r.intersect(b)?area(r):0;
    }
    static boolean clipped(RectF r,int w,int h){
        return r.left<=w*.014 || r.top<=h*.014 || r.right>=w*.986 || r.bottom>=h*.986;
    }
    static void merge(Bitmap photo,List<VisionAI.Item> items){
        int w=photo.getWidth(),h=photo.getHeight();
        List<VisionAI.Item> frames=new ArrayList<>();
        try { detect(photo,frames); }
        catch(RuntimeException | LinkageError ex){ android.util.Log.w("DoXa","Edges",ex); }
        frames.sort((a,b)->Float.compare(area(b.rect),area(a.rect)));
        List<VisionAI.Item> kept=new ArrayList<>();
        for(VisionAI.Item frame:frames){
            boolean duplicate=false;
            for(VisionAI.Item old:kept)
                if(common(old.rect,frame.rect)>.84f*area(frame.rect)){duplicate=true;break;}
            if(duplicate)continue;
            kept.add(frame);
            boolean matched=false;
            for(VisionAI.Item obj:items){
                float overlap=common(frame.rect,obj.rect);
                if(overlap>.69f*Math.max(area(frame.rect),area(obj.rect))){
                    if(!obj.human && obj.corners==null){
                        obj.corners=frame.corners;obj.rect.set(frame.rect);
                        if(obj.kind.equals("tv") && obj.rect.height()>obj.rect.width()*1.08f){
                            obj.name="Khung chữ nhật";obj.confidence=0;
                        }
                    }
                    matched=true;break;
                }
                if(overlap>.87*area(frame.rect) && !obj.kind.equals("frame")){matched=true;break;}
            }
            if(!matched)items.add(frame);
            if(kept.size()>=5)break;
        }
        if(!kept.isEmpty())refine(photo,items);
        List<VisionAI.Item> surfaces=new ArrayList<>(items);
        items.removeIf(obj->{
            obj.clipped=clipped(obj.rect,w,h);
            if(!obj.kind.equals("person"))return false;
            for(VisionAI.Item surface:surfaces){
                if(surface==obj)continue;
                if(surface.kind.equals("tv") || surface.kind.equals("laptop") || surface.kind.equals("frame")){
                    if(area(obj.rect)<.65*area(surface.rect) &&
                       common(surface.rect,obj.rect)>.94*area(obj.rect))return true;
                }
            }
            return false;
        });
    }

    // Replace approximate corners by intersections of long segments near each side.
    private static void refine(Bitmap photo,List<VisionAI.Item> items){
        Mat rgba=new Mat(),gray=new Mat(),edges=new Mat(),lines=new Mat();
        try{
            Utils.bitmapToMat(photo,rgba);
            Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY);
            Imgproc.GaussianBlur(gray,gray,new Size(3,3),.85);
            Imgproc.Canny(gray,edges,24,65);
            Imgproc.HoughLinesP(edges,lines,1,Math.PI/720,45,55,12);
            for(VisionAI.Item item:items){
                if(item.corners==null)continue;
                float[] q=item.corners;
                double[][] sides=new double[4][];
                for(int i=0;i<4;i++){
                    int j=2*i,k=(j+2)%8;
                    double x=q[j],y=q[j+1],dx=q[k]-x,dy=q[k+1]-y,len=Math.hypot(dx,dy);
                    dx/=len;dy/=len;
                    sides[i]=new double[]{-dy,dx,dy*x-dx*y};
                    double best=.32;
                    for(int n=0;n<lines.rows();n++){
                        double[] l=lines.get(n,0);
                        double vx=l[2]-l[0],vy=l[3]-l[1],mag=Math.hypot(vx,vy);
                        if(mag<len*.34 || Math.abs(dx*vy-dy*vx)>.17*mag)continue;
                        double a=vy/mag,b=-vx/mag,c=-a*l[0]-b*l[1];
                        double d1=Math.abs(a*x+b*y+c),d2=Math.abs(a*q[k]+b*q[k+1]+c);
                        if(Math.max(d1,d2)>.14*len || Math.min(d1,d2)>.055*len)continue;
                        double t1=(l[0]-x)*dx+(l[1]-y)*dy,t2=(l[2]-x)*dx+(l[3]-y)*dy;
                        double overlap=Math.min(len,Math.max(t1,t2))-Math.max(0,Math.min(t1,t2));
                        double score=(overlap-1.7*(d1+d2))/len;
                        if(score>best){best=score;sides[i]=new double[]{a,b,c};}
                    }
                }
                float[] adjusted=new float[8];
                boolean valid=true;
                for(int i=0;i<4;i++){
                    double[] a=sides[(i+3)%4],b=sides[i];
                    double det=a[0]*b[1]-a[1]*b[0];
                    if(Math.abs(det)<.55){valid=false;break;}
                    float x=adjusted[i*2]=(float)((a[1]*b[2]-a[2]*b[1])/det);
                    float y=adjusted[i*2+1]=(float)((a[2]*b[0]-a[0]*b[2])/det);
                    if(x<0||y<0||x>=photo.getWidth()||y>=photo.getHeight() ||
                       Math.hypot(x-q[2*i],y-q[2*i+1])>.15*Math.max(item.rect.width(),item.rect.height()))valid=false;
                }
                if(valid){
                    item.corners=adjusted;
                    item.rect.set(adjusted[0],adjusted[1],adjusted[0],adjusted[1]);
                    for(int i=2;i<8;i+=2)item.rect.union(adjusted[i],adjusted[i+1]);
                }
            }
        } finally {for(Mat m:new Mat[]{rgba,gray,edges,lines})m.release();}
    }

    static void detect(Bitmap photo,List<VisionAI.Item> out){
        if(!OpenCVLoader.initLocal())return;
        Mat rgba=new Mat(),gray=new Mat(),edge=new Mat(),hierarchy=new Mat();
        Mat kernel=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,new Size(5,5));
        List<MatOfPoint> contours=new ArrayList<>();
        int w=photo.getWidth(),h=photo.getHeight();
        try {
            Utils.bitmapToMat(photo,rgba);
            Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY);
            Imgproc.GaussianBlur(gray,gray,new Size(5,5),1.2);
            for(int pass=0;pass<5;pass++){
                if(pass==0)Imgproc.Canny(gray,edge,32,88);
                else if(pass==1)Imgproc.threshold(gray,edge,0,255,Imgproc.THRESH_BINARY_INV|Imgproc.THRESH_OTSU);
                else if(pass>=3){
                    Imgproc.threshold(gray,edge,pass==3?53:75,255,Imgproc.THRESH_BINARY_INV);
                    Mat opening=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,new Size(17,17));
                    Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_OPEN,opening);
                    opening.release();
                }
                else Imgproc.adaptiveThreshold(gray,edge,255,Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,Imgproc.THRESH_BINARY_INV,51,6);
                Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel);
                Imgproc.findContours(edge,contours,hierarchy,Imgproc.RETR_LIST,Imgproc.CHAIN_APPROX_SIMPLE);
                for(MatOfPoint c:contours){
                    if(Imgproc.contourArea(c)<.055*w*h)continue;
                    Point[] points=c.toArray();
                    if(pass>=3){
                        MatOfInt hull=new MatOfInt();
                        Imgproc.convexHull(c,hull);
                        int[] ids=hull.toArray();hull.release();
                        Point[] boundary=new Point[ids.length];
                        for(int k=0;k<ids.length;k++)boundary[k]=points[ids[k]];
                        points=boundary;
                    }
                    MatOfPoint2f curve=new MatOfPoint2f(points),poly=new MatOfPoint2f();
                    try{
                        Imgproc.approxPolyDP(curve,poly,Imgproc.arcLength(curve,true)*.023,true);
                        if(poly.total()!=4)continue;
                        Point[] pts=poly.toArray();
                        int first=0;
                        for(int i=1;i<4;i++)if(pts[i].x+pts[i].y<pts[first].x+pts[first].y)first=i;
                        int dir=pts[(first+1)%4].x>pts[(first+3)%4].x?1:-1;
                        float[] q=new float[8];
                        RectF r=new RectF(w,h,0,0);
                        boolean valid=true;
                        for(int i=0;i<4;i++){
                            Point p=pts[(first+i*dir+4)%4];
                            Point a=pts[(first+i*dir+3)%4],b=pts[(first+i*dir+5)%4];
                            double ax=a.x-p.x,ay=a.y-p.y,bx=b.x-p.x,by=b.y-p.y;
                            if(Math.abs(ax*bx+ay*by)>.43*Math.hypot(ax,ay)*Math.hypot(bx,by))valid=false;
                            float x=q[i*2]=(float)p.x,y=q[i*2+1]=(float)p.y;
                            r.left=Math.min(r.left,x);r.right=Math.max(r.right,x);
                            r.top=Math.min(r.top,y);r.bottom=Math.max(r.bottom,y);
                        }
                        if(valid && !clipped(r,w,h) && r.width()>w*.14 && r.height()>h*.095 &&
                           Imgproc.contourArea(c)>.7*area(r))out.add(new VisionAI.Item(r,q));
                    } finally {curve.release();poly.release();}
                }
                for(Mat c:contours)c.release();
                contours.clear();
            }
        } finally {
            for(Mat c:contours)c.release();
            for(Mat m:new Mat[]{rgba,gray,edge,hierarchy,kernel})m.release();
        }
    }
}
