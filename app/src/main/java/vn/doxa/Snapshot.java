package vn.doxa;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.Image;
import android.opengl.GLES20;
import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;
import com.google.ar.core.TrackingState;
import java.nio.*;

final class Snapshot {
    final Bitmap bitmap;
    final PhotoScale scale;

    Snapshot(Frame f,int w,int h,boolean waitForDepth) {
        float ratio=Math.min(1,1280f/Math.max(w,h));
        scale=readDepth(f,w,h,Math.round(w*ratio),Math.round(h*ratio));
        if(waitForDepth && scale==null){bitmap=null;return;}
        ByteBuffer buffer=ByteBuffer.allocateDirect(w*h*4);
        GLES20.glReadPixels(0,0,w,h,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,buffer);
        Bitmap raw=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        raw.copyPixelsFromBuffer(buffer);
        Matrix matrix=new Matrix();
        matrix.setScale(ratio,-ratio);
        bitmap=Bitmap.createBitmap(raw,0,0,w,h,matrix,true);
        raw.recycle();

    }

    private PhotoScale readDepth(Frame f,int w,int h,int bw,int bh){
        if(f.getCamera().getTrackingState()!=TrackingState.TRACKING) return null;
        try(Image depth=f.acquireDepthImage16Bits()){
            float[] uv=new float[6], proj=new float[16];
            f.transformCoordinates2d(Coordinates2d.VIEW,new float[]{0,0,w,0,0,h},
                    Coordinates2d.TEXTURE_NORMALIZED,uv);
            f.getCamera().getProjectionMatrix(proj,0,.01f,100);
            int dw=depth.getWidth(),dh=depth.getHeight();
            short[] z=new short[dw*dh];
            Image.Plane plane=depth.getPlanes()[0];
            ByteBuffer data=plane.getBuffer().order(ByteOrder.LITTLE_ENDIAN);
            for(int j=0;j<dh;j++) for(int i=0;i<dw;i++)
                z[j*dw+i]=data.getShort(j*plane.getRowStride()+i*plane.getPixelStride());
            int good=0;
            for(short value:z)if(value>0)good++;
            if(good<z.length/10)return null;
            PhotoScale depthMap=new PhotoScale(bw*proj[0]/2,bh*proj[5]/2,uv,dw,dh,z);
            depthMap.cx=bw*(1-proj[8])/2;
            depthMap.cy=bh*(1+proj[9])/2;
            return depthMap;
        } catch(Exception unavailable){return null;}
    }
}




