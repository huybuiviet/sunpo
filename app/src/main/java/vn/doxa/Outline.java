package vn.doxa;

import android.graphics.Bitmap;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.*;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;
import com.google.android.gms.tasks.Tasks;
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.nio.ByteBuffer;
import java.util.ArrayList;

final class Outline {
    final int w,h;
    final byte[] mask;
    final Rect box;

    Outline(Bitmap photo,boolean person) throws Exception {
        if(!OpenCVLoader.initLocal()) throw new IllegalStateException();
        float r=Math.min(1,560f/Math.max(photo.getWidth(),photo.getHeight()));
        w=Math.round(photo.getWidth()*r);
        h=Math.round(photo.getHeight()*r);
        if(Math.min(w,h)<32) throw new IllegalArgumentException();
        Bitmap small=Bitmap.createScaledBitmap(photo,w,h,true);
        Mat image=new Mat(),rgb=new Mat(),fg=new Mat(),bg=new Mat(),
            binary=new Mat(h,w,CvType.CV_8UC1),hierarchy=new Mat();
        ArrayList<MatOfPoint> contours=new ArrayList<>();
        mask=new byte[w*h];
        try {
            if(person){
                Segmenter engine=Segmentation.getClient(new SelfieSegmenterOptions.Builder()
                    .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build());
                try {
                    SegmentationMask output=Tasks.await(engine.process(InputImage.fromBitmap(small,0)));
                    ByteBuffer bytes=output.getBuffer();
                    bytes.rewind();
                    for(int i=0;i<mask.length;i++) mask[i]=bytes.getFloat()>.65f?(byte)255:0;
                } finally {engine.close();}
            } else {
                Utils.bitmapToMat(small,image);
                Imgproc.cvtColor(image,rgb,Imgproc.COLOR_RGBA2RGB);
                int dx=Math.max(2,w/24),dy=Math.max(2,h/24);
                Imgproc.grabCut(rgb,binary,new Rect(dx,dy,w-2*dx,h-2*dy),bg,fg,3,Imgproc.GC_INIT_WITH_RECT);
                binary.get(0,0,mask);
                for(int i=0;i<mask.length;i++) mask[i]=(mask[i]&1)==1?(byte)255:0;
            }
            binary.put(0,0,mask);
            Imgproc.findContours(binary,contours,hierarchy,Imgproc.RETR_EXTERNAL,Imgproc.CHAIN_APPROX_SIMPLE);
            int best=-1;
            double score=0;
            for(int i=0;i<contours.size();i++){
                Rect rect=Imgproc.boundingRect(contours.get(i));
                double area=Imgproc.contourArea(contours.get(i));
                if(area<w*h*.008 || area>w*h*.8 || rect.width<8 || rect.height<8) continue;
                double candidate=area*(rect.contains(new Point(w*.5,h*.5))?3:1);
                if(candidate>score){best=i;score=candidate;}
            }
            if(best<0) throw new IllegalArgumentException();
            box=Imgproc.boundingRect(contours.get(best));
            binary.setTo(new Scalar(0));
            Imgproc.drawContours(binary,contours,best,new Scalar(255),Imgproc.FILLED);
            byte[] filled=new byte[mask.length];
            binary.get(0,0,filled);
            for(int i=0;i<mask.length;i++) mask[i]&=filled[i];
        } finally {
            for(Mat c:contours)c.release();
            for(Mat m:new Mat[]{image,rgb,bg,fg,binary,hierarchy}) m.release();
            if(small!=photo) small.recycle();
        }
    }
}
