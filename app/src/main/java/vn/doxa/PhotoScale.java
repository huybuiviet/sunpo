package vn.doxa;

import java.util.Arrays;

final class PhotoScale {
    final float fx,fy;
    float cx,cy;
    final float[] uv;
    final int w,h;
    final short[] depths;
    PhotoScale(float fx,float fy,float[] uv,int w,int h,short[] depths){
        this.fx=fx;this.fy=fy;this.uv=uv;this.w=w;this.h=h;this.depths=depths;
    }

    int sample(float x,float y){
        int i=(int)Math.floor(w*(uv[0]+x*(uv[2]-uv[0])+y*(uv[4]-uv[0])));
        int j=(int)Math.floor(h*(uv[1]+x*(uv[3]-uv[1])+y*(uv[5]-uv[1])));
        return i<0 || j<0 || i>=w || j>=h ? 0 : depths[j*w+i]&65535;
    }

    // The mask and box share image coordinates. Depth is camera-axis Z in mm.
    float[] size(byte[] mask,int width,int height,int left,int top,int right,int bottom){
        int[] samples=new int[width*height];
        int n=0,total=0;
        for(int j=top;j<bottom;j+=2) for(int i=left;i<right;i+=2){
            if(mask!=null && mask[j*width+i]==0) continue;
            total++;
            int z=sample((i+.5f)/width,(j+.5f)/height);
            if(z>=150 && z<=8000) samples[n++]=z;
        }
        if(n<50 || n<total*.5f) return null;
        Arrays.sort(samples,0,n);
        float z=samples[n/2];
        if(samples[3*n/4]-samples[n/4]>z*.20f) return null;
        return new float[]{(right-left)*z/(10*fx),(bottom-top)*z/(10*fy)};
    }

    // Estimate inverse depth on a plane from interior samples, avoiding mixed edge pixels.
    // A homography maps a planar rectangle to the selected quadrilateral.
    float[] edges(float[] q,int width,int height){
        double[] xs=new double[225],ys=new double[225],zs=new double[225];
        int n=0;
        for(int j=0;j<15;j++)for(int i=0;i<15;i++){
            double u=.12+i*.76/14,v=.12+j*.76/14;
            double x=(1-v)*((1-u)*q[0]+u*q[2])+v*((1-u)*q[6]+u*q[4]);
            double y=(1-v)*((1-u)*q[1]+u*q[3])+v*((1-u)*q[7]+u*q[5]);
            int z=sample((float)x/width,(float)y/height);
            if(z<150 || z>8000)continue;
            xs[n]=(x-cx)/fx;ys[n]=(y-cy)/fy;zs[n]=1000.0/z;n++;
        }
        if(n<125)return null;
        double[] sorted=Arrays.copyOf(zs,n);
        Arrays.sort(sorted);
        double slopeX=0,slopeY=0,base=sorted[n/2];
        for(int pass=0;pass<3;pass++){
            double a=0,b=0,c=0,d=0,e=0,sx=0,sy=0,sz=0;
            int count=0;
            for(int i=0;i<n;i++){
                double x=xs[i],y=ys[i],z=zs[i];
                if(Math.abs(base+slopeX*x+slopeY*y-z)>z*(pass==0?.35:pass==1?.09:.05))continue;
                sx+=x;sy+=y;sz+=z;
                a+=x*x;b+=x*y;c+=y*y;d+=x*z;e+=y*z;count++;
            }
            if(count<Math.max(115,n*.7))return null;
            a-=sx*sx/count;b-=sx*sy/count;c-=sy*sy/count;d-=sx*sz/count;e-=sy*sz/count;
            double det=a*c-b*b;
            if(det<=1e-9)return null;
            slopeX=(d*c-e*b)/det;slopeY=(e*a-d*b)/det;
            base=(sz-slopeX*sx-slopeY*sy)/count;
        }
        float[][] p=new float[4][3];
        for(int i=0;i<4;i++){
            double x=(q[2*i]-cx)/fx,y=(q[2*i+1]-cy)/fy;
            double z=100/(base+slopeX*x+slopeY*y);
            if(!Double.isFinite(z)||z<15 || z>800)return null;
            p[i]=new float[]{(float)(x*z),(float)(y*z),(float)z};
        }
        float t=Range.distance(p[0],p[1]),b=Range.distance(p[3],p[2]);
        float l=Range.distance(p[0],p[3]),r=Range.distance(p[1],p[2]);
        if(Math.abs(t-b)>.18*Math.max(t,b)||Math.abs(l-r)>.18*Math.max(l,r))return null;
        return new float[]{(t+b)/2,(l+r)/2};
    }
    static float[] calibrated(float width,float height,float pixels,float cm){
        if(!(pixels>=8 && cm>0 && Float.isFinite(cm))) return null;
        return new float[]{width*cm/pixels,height*cm/pixels};
    }
}


