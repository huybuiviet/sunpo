package vn.doxa;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;
import org.tensorflow.lite.task.vision.detector.ObjectDetector;
import org.tensorflow.lite.task.vision.detector.Detection;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.label.Category;

final class VisionAI {
    static String translate(String category){
        return switch(category){
            case "person" -> "Người";
            case "bicycle" -> "Xe đạp";
            case "car" -> "Ô tô";
            case "motorcycle" -> "Xe máy";
            case "airplane" -> "Máy bay";
            case "bus" -> "Xe buýt";
            case "train" -> "Tàu hỏa";
            case "truck" -> "Xe tải";
            case "boat" -> "Thuyền";
            case "traffic light" -> "Đèn giao thông";
            case "fire hydrant" -> "Trụ cứu hỏa";
            case "stop sign" -> "Biển dừng";
            case "parking meter" -> "Đồng hồ đỗ xe";
            case "bench" -> "Ghế dài";
            case "bird" -> "Chim";
            case "cat" -> "Mèo";
            case "dog" -> "Chó";
            case "horse" -> "Ngựa";
            case "sheep" -> "Cừu";
            case "cow" -> "Bò";
            case "elephant" -> "Voi";
            case "bear" -> "Gấu";
            case "zebra" -> "Ngựa vằn";
            case "giraffe" -> "Hươu cao cổ";
            case "backpack" -> "Ba lô";
            case "umbrella" -> "Ô";
            case "handbag" -> "Túi xách";
            case "tie" -> "Cà vạt";
            case "suitcase" -> "Va li";
            case "frisbee" -> "Đĩa bay";
            case "skis" -> "Ván trượt tuyết đôi";
            case "snowboard" -> "Ván trượt tuyết";
            case "sports ball" -> "Bóng";
            case "kite" -> "Diều";
            case "baseball bat" -> "Gậy bóng chày";
            case "baseball glove" -> "Găng bóng chày";
            case "skateboard" -> "Ván trượt";
            case "surfboard" -> "Ván lướt sóng";
            case "tennis racket" -> "Vợt tennis";
            case "bottle" -> "Chai";
            case "wine glass" -> "Ly rượu";
            case "cup" -> "Cốc";
            case "fork" -> "Nĩa";
            case "knife" -> "Dao";
            case "spoon" -> "Thìa";
            case "bowl" -> "Bát";
            case "banana" -> "Chuối";
            case "apple" -> "Táo";
            case "sandwich" -> "Bánh mì kẹp";
            case "orange" -> "Cam";
            case "broccoli" -> "Bông cải";
            case "carrot" -> "Cà rốt";
            case "hot dog" -> "Bánh mì xúc xích";
            case "pizza" -> "Pizza";
            case "donut" -> "Bánh vòng";
            case "cake" -> "Bánh ngọt";
            case "chair" -> "Ghế";
            case "couch" -> "Sô pha";
            case "potted plant" -> "Chậu cây";
            case "bed" -> "Giường";
            case "dining table" -> "Bàn ăn";
            case "toilet" -> "Bồn cầu";
            case "tv" -> "TV";
            case "laptop" -> "Máy tính xách tay";
            case "mouse" -> "Chuột máy tính";
            case "remote" -> "Điều khiển";
            case "keyboard" -> "Bàn phím";
            case "cell phone" -> "Điện thoại";
            case "microwave" -> "Lò vi sóng";
            case "oven" -> "Lò nướng";
            case "toaster" -> "Máy nướng bánh";
            case "sink" -> "Bồn rửa";
            case "refrigerator" -> "Tủ lạnh";
            case "book" -> "Sách";
            case "clock" -> "Đồng hồ";
            case "vase" -> "Bình hoa";
            case "scissors" -> "Kéo";
            case "teddy bear" -> "Gấu bông";
            case "hair drier" -> "Máy sấy tóc";
            case "toothbrush" -> "Bàn chải đánh răng";
            default -> "Vật thể";
        };
    }

    static final class Item {
        final RectF rect;
        String name;
        float confidence;
        boolean human;
        String kind;
        float[] corners;
        boolean clipped;
        Item(RectF bounds,float[] points){
            rect=bounds;
            corners=points;
            kind="frame";
            name="Khung chữ nhật";
        }
        Item(RectF box,Category category) {
            rect=box;
            confidence=category.getScore();
            kind=category.getLabel();
            human=kind.equals("person");
            name=translate(kind);
        }
        double rank(float x,float y){
            double d=Math.hypot((rect.centerX()-x)/x,(rect.centerY()-y)/y);
            return (rect.contains(x,y)?.65:0)+.42*(corners!=null?.8:confidence)
                    +.30*Math.sqrt(rect.width()*rect.height()/(4*x*y))-.88*d-(clipped?1.2:0);
        }
    }

    static List<Item> detect(Context context,Bitmap photo) throws Exception {
        List<Item> items=new ArrayList<>();
        int w=photo.getWidth(),h=photo.getHeight();
        ObjectDetector.ObjectDetectorOptions opts=ObjectDetector.ObjectDetectorOptions.builder()
                .setMaxResults(10).setScoreThreshold(.32f).build();
        try(ObjectDetector engine=ObjectDetector.createFromFileAndOptions(context,"objects.tflite",opts)){
            // Keep the aspect ratio of portrait and landscape shots at the square network input.
            Bitmap input=Bitmap.createBitmap(448,448,Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(input);
            canvas.drawColor(0xff808080);
            float scale=448f/Math.max(w,h), x=(448-w*scale)/2, y=(448-h*scale)/2;
            canvas.drawBitmap(photo,null,new RectF(x,y,448-x,448-y),
                    new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            List<Item> mirror=new ArrayList<>();
            for(int pass=0;pass<2;pass++){
                Bitmap view=input;
                if(pass==1){
                    android.graphics.Matrix flip=new android.graphics.Matrix();
                    flip.setScale(-1,1);
                    view=Bitmap.createBitmap(input,0,0,448,448,flip,false);
                }
                for(Detection d:engine.detect(TensorImage.fromBitmap(view))){
                RectF r=new RectF(d.getBoundingBox());
                if(pass==1)r.set(448-r.right,r.top,448-r.left,r.bottom);
                r.offset(-x,-y);
                r.set(r.left/scale,r.top/scale,r.right/scale,r.bottom/scale);
                if(!r.intersect(0,0,w,h) || r.width()<10 || r.height()<10 || d.getCategories().isEmpty())continue;
                Category c=d.getCategories().get(0);
                if(c.getLabel().equals("???"))continue;
                (pass==0?items:mirror).add(new Item(r,c));
                }
                if(view!=input)view.recycle();
            }
            input.recycle();
            for(Item a:items){
                Item match=null;
                float best=.5f;
                for(Item other:mirror){
                    RectF both=new RectF(a.rect);
                    if(!both.intersect(other.rect))continue;
                    float common=both.width()*both.height();
                    float overlap=common/(a.rect.width()*a.rect.height()+other.rect.width()*other.rect.height()-common);
                    if(overlap>best){best=overlap;match=other;}
                }
                if(match==null || !match.name.equals(a.name)){
                    a.name="Vật thể"; a.human=false;a.confidence=0;
                } else {
                    a.confidence=(a.confidence+match.confidence)*.5f;
                }
            }
        }
        Frames.merge(photo,items);
        items.sort((a,b)->Double.compare(b.rank(w*.5f,h*.5f),a.rank(w*.5f,h*.5f)));
        return items;
    }
}




