package vn.doxa;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

final class PhotoDialog extends Dialog {
    private final Bitmap photo;
    private final PhotoScale depth;
    private final Activity host;
    private final TextView result,tip;
    private final Picture picture;
    private final RectF box=new RectF();
    private final Button objects,people;
    private final int accent=0xffffd34e;
    private final PointF a=new PointF(),b=new PointF();
    private float known;
    private boolean person;
    private int generation,step;
    private Outline outline;
    private java.util.List<VisionAI.Item> detections=java.util.Collections.emptyList();
    private int selected=-1;
    private final TextView label;
    private final LinearLayout choices;
    private final HorizontalScrollView scroller;
    private boolean peopleMode,planar;
    private float[] q,values;
    private float side(int i,int j){return PointF.length(q[i]-q[j],q[i+1]-q[j+1]);}

    PhotoDialog(Activity activity,Bitmap photo,PhotoScale depth,boolean person){
        super(activity,android.R.style.Theme_Material_NoActionBar);
        this.host=activity;
        this.photo=photo;
        this.depth=depth;
        LinearLayout body=new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(0xff101114);
        body.setPadding(dp(6),dp(40),dp(6),dp(38));
        LinearLayout tabs=new LinearLayout(host);
        objects=button(tabs,"AI tự động",v->scan(false));
        people=button(tabs,"Người",v->scan(true));
        button(tabs,"Đóng",v->dismiss());
        body.addView(tabs);
        result=text(20,accent);
        tip=text(13,Color.WHITE);
        picture=new Picture();
        body.addView(picture,new LinearLayout.LayoutParams(-1,0,1));
        label=text(14,Color.WHITE);
        body.addView(label);
        choices=new LinearLayout(host);
        scroller=new HorizontalScrollView(host);
        scroller.addView(choices);
        body.addView(scroller,-1,dp(44));
        body.addView(result);
        body.addView(tip);
        LinearLayout tools=new LinearLayout(host);
        button(tools,"Sửa khung",v->{
            generation++;
            step=1; tip.setText("Chạm hai góc đối diện của khung bao vật.");
            picture.invalidate();
        });
        button(tools,"Đặt mốc",v->{
            generation++;step=3;
            tip.setText("Chạm hai đầu đoạn biết chiều dài, cùng mặt phẳng với vật.");
            picture.invalidate();
        });
        body.addView(tools);
        setContentView(body);
        setOnDismissListener(d->generation++);
        setOnShowListener(d->scan(person));
    }

    private int dp(int v){return Math.round(v*host.getResources().getDisplayMetrics().density);}
    private TextView text(int size,int color){
        TextView t=new TextView(host);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(color);t.setTextSize(size);
        t.setPadding(0,dp(3),0,dp(3));
        return t;
    }
    private Button button(LinearLayout bar,String title,View.OnClickListener listener){
        Button b=new Button(host); b.setText(title); b.setAllCaps(false);
        android.graphics.drawable.GradientDrawable pill=new android.graphics.drawable.GradientDrawable();
        pill.setColor(0xc52a2b30);pill.setCornerRadius(dp(24));
        b.setStateListAnimator(null);b.setBackground(pill);b.setTextSize(14);
        b.setPadding(dp(12),0,dp(12),0);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);
        lp.setMargins(dp(3),dp(2),dp(3),dp(2));bar.addView(b,lp);
        return b;
    }

    private void scan(boolean human){
        peopleMode=person=human;
        detections=java.util.Collections.emptyList();
        selected=-1;
        label.setText("");
        choices.removeAllViews();
        scroller.setVisibility(View.GONE);
        objects.setTextColor(human?Color.WHITE:accent);
        people.setTextColor(human?accent:Color.WHITE);
        int token=++generation;
        outline=null;box.setEmpty();step=0;q=values=null;planar=false;
        picture.invalidate();
        result.setText("Đang phân tích…");
        tip.setText(human?"Cần thấy trọn một người đứng thẳng, từ đầu tới chân.":"Vật nên ở giữa ảnh và tách biệt khỏi nền.");
        new Thread(()->{
            try {
                if(!human){
                    try {
                        java.util.List<VisionAI.Item> found=VisionAI.detect(host.getApplicationContext(),photo);
                        if(!found.isEmpty()){
                            host.runOnUiThread(()->{
                                if(token!=generation || !isShowing())return;
                                detections=found;
                                for(int i=0;i<found.size();i++){
                                    int index=i;
                                    Button chip=button(choices,(i+1)+" · "+found.get(i).name,v->select(index));
                                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(40));
                                    lp.setMargins(dp(3),dp(2),dp(3),dp(2));chip.setLayoutParams(lp);
                                }
                                scroller.setVisibility(found.size()>1?View.VISIBLE:View.GONE);
                                scroller.scrollTo(0,0);
                                select(0);
                            });
                            return;
                        }
                    } catch(Exception | LinkageError failure){
                        android.util.Log.w("DoXa","Detector",failure);
                    }
                }
                Outline o=new Outline(photo,human);
                host.runOnUiThread(()->{
                    if(token!=generation || !isShowing()) return;
                    outline=o;
                    label.setText(human?"Khung người":"Theo đường viền · Chưa rõ loại vật");
                    float x=(float)photo.getWidth()/o.w,y=(float)photo.getHeight()/o.h;
                    box.set(o.box.x*x,o.box.y*y,(o.box.x+o.box.width)*x,(o.box.y+o.box.height)*y);
                    update();
                });
            } catch(Exception | LinkageError ex){
                android.util.Log.w("DoXa","Segmentation",ex);
                host.runOnUiThread(()->{if(token==generation)update();});
            }
        }).start();
    }

    private void select(int index){
        selected=index;
        outline=null;
        VisionAI.Item obj=detections.get(index);
        person=obj.human;
        box.set(obj.rect);
        q=obj.corners==null?null:obj.corners.clone();planar=q!=null && !obj.kind.equals("laptop");
        label.setText(obj.name+(obj.confidence==0?"":" · AI "+Math.round(obj.confidence*100)+"%")+
                (detections.size()>1?" · Chạm để đổi vật":""));
        for(int i=0;i<choices.getChildCount();i++)
            ((Button)choices.getChildAt(i)).setTextColor(i==index?accent:Color.WHITE);
        scroller.post(()->{
            View chip=choices.getChildAt(index);
            if(chip!=null)scroller.smoothScrollTo(chip.getLeft()-(scroller.getWidth()-chip.getWidth())/2,0);
        });
        update();
    }

    private void update(){
        step=0;
        picture.invalidate();
        values=null;
        if(box.isEmpty()){
            result.setText("Chưa có khung đo");
            tip.setText("Chọn Sửa khung rồi chạm hai góc bao quanh đối tượng.");
            return;
        }
        if(q==null)q=new float[]{box.left,box.top,box.right,box.top,box.right,box.bottom,box.left,box.bottom};
        if(Frames.clipped(box,photo.getWidth(),photo.getHeight())){
            result.setText(person?"Cần thấy đủ đầu và chân":"Vật quá sát mép ảnh");
            tip.setText("Lùi máy để thấy trọn vật hoặc kéo góc về đúng viền.");
            return;
        }
        float[] size=null;
        if(known>0) size=new float[]{(side(0,2)+side(6,4))*known/2,(side(0,6)+side(2,4))*known/2};
        else if(planar && depth!=null)size=depth.edges(q,photo.getWidth(),photo.getHeight());
        else if(depth!=null){
            byte[] mask=null;
            int w=photo.getWidth(),h=photo.getHeight();
            if(outline!=null){
                mask=new byte[w*h];
                for(int j=(int)box.top;j<Math.min(h,(int)box.bottom);j++)
                    for(int i=(int)box.left;i<Math.min(w,(int)box.right);i++)
                        mask[j*w+i]=outline.mask[(j*outline.h/h)*outline.w+i*outline.w/w];
            }
            size=depth.size(mask,w,h,(int)box.left,(int)box.top,Math.min(w,(int)box.right),Math.min(h,(int)box.bottom));
        }
        if(size==null){
            result.setText(depth==null?"Cần mốc để tính cm":"Độ sâu chưa ổn định");
            tip.setText(depth==null?"Đặt mốc cùng mặt phẳng với vật hoặc chụp lại bằng AR.":"Lia máy chậm rồi chụp lại hoặc chọn Đặt mốc.");
            return;
        }
        values=size;
        Locale vi=Locale.forLanguageTag("vi-VN");
        result.setText(person?String.format(vi,"Cao ≈ %.1f cm",size[1]):
            String.format(vi,"≈ %.1f × %.1f cm",size[0],size[1]));
        tip.setText((known>0?"Theo mốc":"Theo độ sâu AR")+" · "+
            (person?"Kiểm tra từ đầu đến chân.":planar?"Kéo góc để chỉnh cạnh.":"Khung bao · Kéo góc để chỉnh."));
    }

    private void reference(float pixels){
        EditText field=new EditText(host);
        field.setHint("Chiều dài thực (cm)");
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new AlertDialog.Builder(host).setTitle("Độ dài đoạn chuẩn").setView(field)
          .setPositiveButton("Tính",(d,k)->{
              try{
                  float length=Float.parseFloat(field.getText().toString().replace(',','.'));
                  if(PhotoScale.calibrated(1,1,pixels,length)==null) throw new NumberFormatException();
                  known=length/pixels;
              } catch(NumberFormatException ex){ Toast.makeText(host,"Đặt lại mốc với số dương",Toast.LENGTH_SHORT).show(); }
              update();
          }).setNegativeButton("Hủy",(d,k)->update()).setOnCancelListener(d->update()).show();
    }

    private final class Picture extends View {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float zoom,x,y;
        int drag=-1;
        Picture(){super(host);}
        void badge(Canvas c,float x,float y,float cm){
            String text=String.format(Locale.forLanguageTag("vi-VN"),"%.1f cm",cm);
            pen.setTextSize(dp(13));pen.setTypeface(Typeface.DEFAULT_BOLD);
            pen.setStyle(Paint.Style.FILL);
            float hw=pen.measureText(text)/2+dp(9),hh=dp(14);
            x=Math.max(hw,Math.min(getWidth()-hw,x));y=Math.max(hh,Math.min(getHeight()-hh,y));
            pen.setColor(0xf0191b21);
            c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,hh,hh,pen);
            pen.setColor(Color.WHITE);
            c.drawText(text,x-hw+dp(9),y+dp(4),pen);
            pen.setTypeface(Typeface.DEFAULT);
        }
        @Override protected void onDraw(Canvas c){
            zoom=Math.min((float)getWidth()/photo.getWidth(),(float)getHeight()/photo.getHeight());
            x=(getWidth()-photo.getWidth()*zoom)/2;y=(getHeight()-photo.getHeight()*zoom)/2;
            pen.setColor(Color.WHITE);
            c.drawBitmap(photo,null,new RectF(x,y,x+photo.getWidth()*zoom,y+photo.getHeight()*zoom),pen);
            if(q!=null && step==0){
                Path path=new Path();
                path.moveTo(x+q[0]*zoom,y+q[1]*zoom);
                for(int i=2;i<8;i+=2)path.lineTo(x+q[i]*zoom,y+q[i+1]*zoom);
                path.close();
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(4));pen.setColor(0x70000000);
                c.drawPath(path,pen);
                pen.setStrokeWidth(dp(2));pen.setColor(accent);c.drawPath(path,pen);
                pen.setStyle(Paint.Style.FILL);
                for(int i=0;i<8;i+=2){
                    float u=x+q[i]*zoom,v=y+q[i+1]*zoom;
                    pen.setColor(0xca141414);c.drawCircle(u,v,dp(7),pen);
                    pen.setColor(accent);c.drawCircle(u,v,dp(5),pen);
                }
                if(values!=null && drag<0){
                    if(!person)badge(c,x+(q[0]+q[2])*zoom/2,y+(q[1]+q[3])*zoom/2,values[0]);
                    badge(c,x+(q[2]+q[4])*zoom/2,y+(q[3]+q[5])*zoom/2,values[1]);
                }
            }
            pen.setColor(accent);pen.setStrokeWidth(dp(2));
            if(step==2 || step==4 || step==5)c.drawCircle(x+a.x*zoom,y+a.y*zoom,dp(5),pen);
            if(step==5)c.drawLine(x+a.x*zoom,y+a.y*zoom,x+b.x*zoom,y+b.y*zoom,pen);
        }

        @Override public boolean onTouchEvent(MotionEvent event){
            if(zoom<=0)return false;
            int action=event.getActionMasked();
            float u=(event.getX()-x)/zoom,v=(event.getY()-y)/zoom;
            if(action==MotionEvent.ACTION_DOWN && step==0 && q!=null){
                float best=dp(24)/zoom;
                for(int i=0;i<8;i+=2){
                    float d=PointF.length(u-q[i],v-q[i+1]);
                    if(d<best){drag=i;best=d;}
                }
            }
            if(drag>=0){
                if(action==MotionEvent.ACTION_MOVE){
                    float[] test=q.clone();
                    test[drag]=Math.max(0,Math.min(photo.getWidth()-1,u));
                    test[drag+1]=Math.max(0,Math.min(photo.getHeight()-1,v));
                    boolean valid=true;
                    for(int i=0;i<8;i+=2){
                        int j=(i+2)%8,k=(i+4)%8;
                        if((test[j]-test[i])*(test[k+1]-test[j+1])-(test[j+1]-test[i+1])*(test[k]-test[j])<100)valid=false;
                    }
                    if(valid){
                        q=test;outline=null;planar=!person;values=null;
                        result.setText("Đang chỉnh góc…");
                        label.setText("Khung chỉnh tay");
                        invalidate();
                    }
                }
                if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                    drag=-1;
                    box.set(q[0],q[1],q[0],q[1]);
                    for(int i=2;i<8;i+=2)box.union(q[i],q[i+1]);
                    update();
                }
                return true;
            }
            if(action!=MotionEvent.ACTION_UP)return true;
            if(u<0 || u>=photo.getWidth() || v<0 || v>=photo.getHeight())return true;
            if(step==0){
                int index=-1;float smallest=Float.MAX_VALUE;
                for(int i=0;i<detections.size();i++){
                    RectF r=detections.get(i).rect;
                    if(r.contains(u,v) && Frames.area(r)<smallest){smallest=Frames.area(r);index=i;}
                }
                if(index>=0)select(index);
            } else if(step==1 || step==3){
                a.set(u,v);step++;tip.setText(step==2?"Chạm góc đối diện.":"Chạm đầu còn lại của đoạn chuẩn.");
            } else if(step==2 && Math.abs(u-a.x)>5 && Math.abs(v-a.y)>5){
                box.set(Math.min(u,a.x),Math.min(v,a.y),Math.max(u,a.x),Math.max(v,a.y));
                outline=null;q=null;planar=false;person=peopleMode;
                label.setText("Khung chỉnh tay");update();
            } else if(step==4){
                float length=PointF.length(u-a.x,v-a.y);
                if(length>=8){b.set(u,v);step=5;reference(length);}
            }
            invalidate();return true;
        }
    }
}
