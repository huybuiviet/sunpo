package vn.doxa;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.google.ar.core.*;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import java.util.Locale;

public final class MainActivity extends Activity implements GLSurfaceView.Renderer {
    private final CameraFeed feed = new CameraFeed();
    private final Range range = new Range();
    private final Locale vi = Locale.forLanguageTag("vi-VN");
    private GLSurfaceView preview;
    private TextView reading, hint, mode;
    private Button hold, units, retry;
    private volatile Session session;
    private volatile boolean active, reset;
    private boolean installing, asked, frozen, cm;
    private float meters = Float.NaN;
    private int width, height, texture;
    private long nextSample;
    private int rotation = -1;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable pill(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(24));
        return d;
    }

    private TextView label(String title, int size, int color) {
        TextView v = new TextView(this);
        v.setText(title);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    private Button button(String title, int background, int foreground) {
        Button b = new Button(this);
        b.setText(title);
        b.setAllCaps(false);
        b.setTextColor(foreground);
        b.setBackground(pill(background));
        b.setPadding(dp(16),0,dp(16),0);
        return b;
    }

    private void place(FrameLayout root, View child, int gravity, int w, int h, int margin) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w,h,gravity);
        p.setMargins(dp(16),dp(margin),dp(16),dp(margin));
        root.addView(child,p);
    }

    private static final int MINT=0xffffd34e, INK=0xff121214, GLASS=0xb0222225;
    private static final int WHITE=Color.WHITE;
    private FrameLayout overlay;
    private Sight sight;
    private Button back, distanceTab, lineTab, shutter;
    private volatile boolean lineMode;
    private volatile int action;
    private Anchor first, last;
    private int stage;
    private float[] startXY, endXY;
    private boolean ready;

    private final class Sight extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Sight() { super(MainActivity.this); }
        void dot(Canvas c,float[] xy) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(WHITE);
            c.drawCircle(xy[0],xy[1],dp(6),p);
            p.setColor(INK);
            c.drawCircle(xy[0],xy[1],dp(2),p);
        }
        @Override protected void onDraw(Canvas c) {
            float x=getWidth()/2f,y=getHeight()/2f;
            p.setShadowLayer(dp(3),0,dp(1),0xa0000000);
            if (lineMode && startXY!=null) {
                if(endXY!=null){
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(3));
                    p.setColor(WHITE);
                    c.drawLine(startXY[0],startXY[1],endXY[0],endXY[1],p);
                    dot(c,endXY);
                }
                dot(c,startXY);
            }
            if(lineMode && stage==2) return;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(ready ? WHITE : 0xb0ffffff);
            p.setStrokeCap(Paint.Cap.ROUND);
            float r=dp(24);
            for(int i=0;i<4;i++) c.drawArc(x-r,y-r,x+r,y+r,6+90*i,78,false,p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(ready ? MINT : WHITE);
            c.drawCircle(x,y,dp(4),p);
        }
    }

    private Button control(String text,String desc,int size,int bg,int fg) {
        Button b=button(text,bg,fg);
        b.setPadding(0,0,0,0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setTextSize(size);
        b.setContentDescription(desc);
        b.setStateListAnimator(null);
        b.setIncludeFontPadding(false);
        return b;
    }

    private void tabs(boolean line) {
        if(lineMode==line) return;
        lineMode=line;
        frozen=false;
        action=2;
        clearLine();
        distanceTab.setBackground(pill(line ? 0 : 0xff59595e));
        lineTab.setBackground(pill(line ? 0xff59595e : 0));
        reset=true;
        show(Float.NaN,"Đang tìm bề mặt…");
    }

    private void clearLine() {
        stage=0;
        startXY=endXY=null;
        sight.invalidate();
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(INK);
        preview=new GLSurfaceView(this);
        preview.setEGLContextClientVersion(3);
        preview.setPreserveEGLContextOnPause(true);
        preview.setRenderer(this);
        root.addView(preview);
        overlay=new FrameLayout(this);
        root.addView(overlay);
        sight=new Sight();
        overlay.addView(sight);
        View shade=new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x00000000,0x99000000,0xed000000}));
        place(root,shade,Gravity.BOTTOM,-1,dp(265),0);
        ((FrameLayout.LayoutParams)shade.getLayoutParams()).setMargins(0,0,0,0);

        mode=label("ⓘ",23,WHITE);
        mode.setBackground(pill(GLASS));
        mode.setContentDescription("Thông tin camera và ARCore");
        place(root,mode,Gravity.TOP|Gravity.LEFT,dp(48),dp(48),48);
        units=control("m","Đổi đơn vị",18,GLASS,MINT);
        place(root,units,Gravity.TOP|Gravity.RIGHT,dp(58),dp(48),48);
        Button analysis=control("Đo ảnh AI","Phân tích ảnh",16,GLASS,WHITE);
        place(root,analysis,Gravity.TOP|Gravity.CENTER_HORIZONTAL,dp(106),dp(48),48);
        analysis.setOnClickListener(v->choosePhoto());
        hint=label("Đang mở camera…",15,WHITE);
        hint.setPadding(dp(16),dp(9),dp(16),dp(9));
        hint.setBackground(pill(GLASS));
        place(root,hint,Gravity.TOP|Gravity.CENTER_HORIZONTAL,-2,-2,112);
        reading=label("—",23,INK);
        reading.setBackground(pill(0xfaffffff));
        reading.setPadding(dp(15),dp(5),dp(15),dp(5));
        reading.setElevation(dp(4));
        place(overlay,reading,Gravity.CENTER,-2,-2,0);
        reading.setTranslationY(-dp(66));

        LinearLayout tabs=new LinearLayout(this);
        tabs.setBackground(pill(0xda262628));
        tabs.setPadding(dp(4),dp(4),dp(4),dp(4));
        distanceTab=control("Khoảng cách","Đo từ camera",15,0xff59595e,WHITE);
        lineTab=control("Hai điểm","Đo giữa hai điểm",15,0,WHITE);
        tabs.addView(distanceTab,new LinearLayout.LayoutParams(0,-1,1));
        tabs.addView(lineTab,new LinearLayout.LayoutParams(0,-1,1));
        place(root,tabs,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,dp(276),dp(48),46);
        back=control("↶","Hoàn tác",30,GLASS,WHITE);
        shutter=control("","Chụp ảnh kèm số đo",16,WHITE,INK);
        GradientDrawable ring=pill(WHITE);
        ring.setStroke(dp(3),0xff222224);
        shutter.setBackground(ring);
        FrameLayout rim=new FrameLayout(this);
        rim.setBackground(pill(WHITE));
        rim.setPadding(dp(2),dp(2),dp(2),dp(2));
        rim.addView(shutter);
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.addView(back,dp(50),dp(50));
        row.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        hold=control("+","Giữ số đo",44,WHITE,INK);
        GradientDrawable circle=pill(WHITE);
        circle.setCornerRadius(dp(40));
        hold.setBackground(circle);
        row.addView(hold,dp(76),dp(76));
        row.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        row.addView(rim,dp(50),dp(50));
        place(root,row,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,dp(280),dp(84),116);
        retry=control("Thử lại","Thử lại",16,MINT,INK);
        retry.setVisibility(View.GONE);
        place(root,retry,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM,dp(150),dp(52),130);
        setContentView(root);
        mode.setOnClickListener(v -> notice());
        if (!getPreferences(MODE_PRIVATE).getBoolean("seen",false)) notice();
        distanceTab.setOnClickListener(v -> tabs(false));
        lineTab.setOnClickListener(v -> tabs(true));
        units.setOnClickListener(v -> {
            cm=!cm;
            units.setText(cm?"cm":"m");
            format();
            if(frozen) reading.setText("✓  "+reading.getText());
        });
        shutter.setOnClickListener(v -> capture());
        back.setOnClickListener(v -> {
            if(lineMode) action=-1;
            else if(frozen) hold.performClick();
        });
        hold.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            if(lineMode) { action=stage==2 ? 2 : 1; return; }
            frozen=!frozen;
            if(frozen) {
                reading.setText("✓  "+reading.getText());
                hold.setText("×");
                hold.setContentDescription("Đo tiếp");
                hint.setText("Đã giữ số đo · Nhấn × để đo tiếp");
                back.setEnabled(true);
                back.setAlpha(1f);
            } else {
                reset=true;
                show(Float.NaN,"Đang tìm bề mặt…");
            }
        });
        show(Float.NaN,"Đang mở camera…");
        retry.setOnClickListener(v -> {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName())));
            else recreate();
        });
    }
    private void format() {
        reading.setText(Float.isFinite(meters) ?
            (cm ? String.format(vi,"%.0f cm",meters*100) : String.format(vi,"%.2f m",meters)) : "—");
    }

    private void show(float value,String message) {
        if(frozen) return;
        meters=value;
        format();
        boolean ok=Float.isFinite(value);
        reading.setVisibility(ok ? View.VISIBLE : View.INVISIBLE);
        ready=ok || (lineMode && message.equals("Bắt đầu"));
        boolean enabled=ready || stage==2;
        hold.setEnabled(enabled);
        hold.setAlpha(enabled?1f:.45f);
        hold.setText(stage==2?"×":"+");
        hold.setContentDescription(stage==2?"Đo lại":lineMode?"Đặt điểm":"Giữ số đo");
        back.setEnabled(stage>0);
        back.setAlpha(stage>0?1f:.4f);
        shutter.setEnabled(ok && Build.VERSION.SDK_INT>=29);
        shutter.setAlpha(shutter.isEnabled()?1f:.35f);
        hint.setText(!ready?message:lineMode?
            (stage==0?"Nhấn + để đặt điểm đầu":stage==1?"Nhấn + để đặt điểm cuối":"Nhấn × để đo lại"):
            (message.equals("MẶT PHẲNG")?"Mặt phẳng · Nhấn + để giữ":"Nhấn + để giữ số đo"));
        sight.invalidate();
    }

    private volatile int shot;
    private volatile long shotUntil;
    private long retryDepth;
    private boolean galleryPerson;

    private void choosePhoto(){
        new android.app.AlertDialog.Builder(this).setTitle("Phân tích ảnh")
          .setItems(new String[]{"AI · Chụp và đo","Chụp người toàn thân","AI · Chọn ảnh có sẵn","Chọn ảnh người"},(dialog,i)->{
              if(i<2){
                  if(!active){Toast.makeText(this,"Hãy mở camera trước",Toast.LENGTH_SHORT).show();return;}
                  shotUntil=SystemClock.elapsedRealtime()+1500;
                  shot=i+1;
              } else {
                  galleryPerson=i==3;
                  startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                      .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),72);
              }
          }).show();
    }

    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=72 || result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        new Thread(()->{
            try {
                Bitmap bitmap;
                if(Build.VERSION.SDK_INT>=28){
                    bitmap=android.graphics.ImageDecoder.decodeBitmap(
                        android.graphics.ImageDecoder.createSource(getContentResolver(),uri),
                        (decoder,info,source)->{
                            int longest=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                            decoder.setTargetSampleSize(Math.max(1,(longest+1599)/1600));
                            decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                        });
                } else {
                    android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
                    opts.inSampleSize=4;
                    try(java.io.InputStream stream=getContentResolver().openInputStream(uri)){
                        bitmap=android.graphics.BitmapFactory.decodeStream(stream,null,opts);
                    }
                }
                if(bitmap==null)throw new java.io.IOException();
                runOnUiThread(()->{if(!isFinishing() && !isDestroyed())new PhotoDialog(this,bitmap,null,galleryPerson).show();});
            } catch(Exception ex){runOnUiThread(()->Toast.makeText(this,"Không đọc được ảnh",Toast.LENGTH_SHORT).show());}
        }).start();
    }

    private void capture() {
        if (!Float.isFinite(meters) || Build.VERSION.SDK_INT<29) return;
        Bitmap frame=Bitmap.createBitmap(preview.getWidth(),preview.getHeight(),Bitmap.Config.ARGB_8888);
        Bitmap marks=Bitmap.createBitmap(frame.getWidth(),frame.getHeight(),Bitmap.Config.ARGB_8888);
        overlay.draw(new Canvas(marks));
        PixelCopy.request(preview,frame,result -> {
            if(result!=PixelCopy.SUCCESS) {
                Toast.makeText(this,"Không lấy được ảnh",Toast.LENGTH_SHORT).show();
                return;
            }
            new Canvas(frame).drawBitmap(marks,0,0,null);
            marks.recycle();
            new Thread(() -> {
                android.content.ContentResolver resolver=getContentResolver();
                android.content.ContentValues info=new android.content.ContentValues();
                info.put("_display_name","DoXa_"+System.currentTimeMillis()+".jpg");
                info.put("mime_type","image/jpeg");
                info.put("relative_path","Pictures/DoXa");
                info.put("is_pending",1);
                Uri uri=null;
                try {
                    uri=resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,info);
                    if(uri==null) throw new java.io.IOException();
                    try(java.io.OutputStream out=resolver.openOutputStream(uri)) {
                        if(out==null || !frame.compress(Bitmap.CompressFormat.JPEG,95,out))
                            throw new java.io.IOException();
                    }
                    info.clear();
                    info.put("is_pending",0);
                    resolver.update(uri,info,null,null);
                    runOnUiThread(() -> Toast.makeText(this,"Đã lưu ảnh vào DoXa",Toast.LENGTH_SHORT).show());
                } catch(Exception ex) {
                    if(uri!=null) resolver.delete(uri,null,null);
                    runOnUiThread(() -> Toast.makeText(this,"Không lưu được ảnh",Toast.LENGTH_SHORT).show());
                } finally { frame.recycle(); }
            }).start();
        },new Handler(Looper.getMainLooper()));
    }

    private float[] project(Camera camera,float[] xyz) {
        float[] projection=new float[16], view=new float[16], world=new float[16], clip=new float[4];
        camera.getProjectionMatrix(projection,0,.01f,100f);
        camera.getViewMatrix(view,0);
        android.opengl.Matrix.multiplyMM(world,0,projection,0,view,0);
        android.opengl.Matrix.multiplyMV(clip,0,world,0,new float[]{xyz[0],xyz[1],xyz[2],1},0);
        if(clip[3]<.01f) return null;
        return new float[]{(1+clip[0]/clip[3])*width/2,(1-clip[1]/clip[3])*height/2};
    }

    private void releasePoints() {
        if(first!=null) first.detach();
        if(last!=null) last.detach();
        first=last=null;
    }

    private void line(Camera camera,HitResult hit) {
        int cmd=action;
        action=0;
        if(cmd==2) releasePoints();
        if(cmd==-1) {
            if(last!=null) {last.detach();last=null;}
            else releasePoints();
        }
        if(cmd==1 && hit!=null) {
            try {
                if(first==null) first=hit.createAnchor();
                else if(last==null) last=hit.createAnchor();
            } catch(RuntimeException ex) { lost("Chưa đặt được điểm. Hãy thử lại."); return; }
        }
        if((first!=null && first.getTrackingState()==TrackingState.STOPPED) ||
           (last!=null && last.getTrackingState()==TrackingState.STOPPED)) releasePoints();
        int n=first==null?0:last==null?1:2;
        boolean tracked=(first==null || first.getTrackingState()==TrackingState.TRACKING)
                && (last==null || last.getTrackingState()==TrackingState.TRACKING);
        float[] a=n>0 && tracked?first.getPose().getTranslation():null;
        float[] b=n==2 && tracked?last.getPose().getTranslation():
                n==1 && hit!=null?hit.getHitPose().getTranslation():null;
        float[] p=a==null?null:project(camera,a);
        float[] q=b==null?null:project(camera,b);
        float value=a==null || b==null?Float.NaN:Range.distance(a,b);
        runOnUiThread(() -> {
            if(!active || !lineMode) return;
            startXY=p; endXY=q; stage=n;
            show(value,n==0 && hit!=null?"Bắt đầu":"Lia chậm để tìm bề mặt");
        });
    }

    private void error(String message) {
        active = false;
        frozen = false;
        clearLine();
        show(Float.NaN,message);
        retry.setVisibility(View.VISIBLE);
        units.setVisibility(View.GONE);
        hold.setVisibility(View.GONE);
    }

    private void notice() {
        boolean first = !getPreferences(MODE_PRIVATE).getBoolean("seen", false);
        TextView body = new TextView(this);
        body.setPadding(dp(24),dp(12),dp(24),dp(12));
        body.setTextSize(16);
        body.setText(android.text.Html.fromHtml(
            "寸法 dùng camera sau để ước tính khoảng cách. Ứng dụng sử dụng "+
            "<a href='https://play.google.com/store/apps/details?id=com.google.ar.core'>Dịch vụ Google Play cho AR</a> "+
            "(ARCore) do Google cung cấp. Google thu thập và xử lý dữ liệu theo "+
            "<a href='https://policies.google.com/privacy?hl=vi'>Chính sách quyền riêng tư của Google</a>."+
            "<br><br>Chạm vào nút thông tin phía trên màn hình để xem lại thông tin này.",
            android.text.Html.FROM_HTML_MODE_LEGACY));
        body.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        new android.app.AlertDialog.Builder(this).setTitle("Camera và quyền riêng tư")
            .setView(body).setCancelable(!first)
            .setPositiveButton(first ? "Tiếp tục" : "Đóng",(dialog,which) -> {
                if (first) {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("seen",true).apply();
                    prepare();
                }
            }).show();
    }

    @Override protected void onResume() {
        super.onResume();
        if (getPreferences(MODE_PRIVATE).getBoolean("seen",false)) prepare();
    }

    private void prepare() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            if (!asked) {
                asked = true;
                requestPermissions(new String[]{Manifest.permission.CAMERA},1);
            } else {
                error("Hãy cấp quyền camera trong cài đặt ứng dụng.");
                retry.setText("Mở cài đặt");
            }
            return;
        }
        startAR();
    }

    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results) {
        super.onRequestPermissionsResult(code,names,results);
        if (code==1 && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) {
            if (!active) startAR();
        } else {
            error("Cần quyền camera để đo khoảng cách.");
            retry.setText("Mở cài đặt");
        }
    }

    private void startAR() {
        if (active) return;
        try {
            if (session == null) {
                if (ArCoreApk.getInstance().requestInstall(this,!installing)
                        == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    installing=true;
                    return;
                }
                Session s = new Session(this);
                session=s;
                Config config = s.getConfig();
                if (s.isDepthModeSupported(Config.DepthMode.AUTOMATIC))
                    config.setDepthMode(Config.DepthMode.AUTOMATIC);
                config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
                config.setFocusMode(Config.FocusMode.AUTO);
                s.configure(config);
            }
            session.resume();
            retry.setVisibility(View.GONE);
            hold.setVisibility(View.VISIBLE);
            units.setVisibility(View.VISIBLE);
            show(Float.NaN,"Di chuyển máy chậm sang hai bên");
            reset = true;
            active = true;
            preview.onResume();
        } catch (Exception e) {
            android.util.Log.e("DoXa","ARCore",e);
            error("Không mở được AR. Kiểm tra Dịch vụ Google Play cho AR và camera.");
        }
    }

    @Override protected void onPause() {
        active = false;
        shot=0;
        preview.onPause();
        if (session!=null) session.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (session!=null) session.close();
        super.onDestroy();
    }

    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config) {
        try { texture = feed.init(); }
        catch (RuntimeException ex) {
            android.util.Log.e("DoXa","OpenGL",ex);
            runOnUiThread(() -> error("Không thể hiển thị hình ảnh camera."));
        }
        reset = true;
    }

    @Override public void onSurfaceChanged(GL10 gl,int w,int h) {
        width=w;
        height=h;
        android.opengl.GLES20.glViewport(0,0,w,h);
        reset=true;
    }

    @Override public void onDrawFrame(GL10 gl) {
        Session s = session;
        if (!active || s==null || texture==0 || width==0 || height==0) return;
        try {
            int r = preview.getDisplay().getRotation();
            if (reset || r!=rotation) {
                reset=false;
                rotation=r;
                range.clear();
                s.setCameraTextureName(texture);
                s.setDisplayGeometry(r,width,height);
            }
            Frame frame = s.update();
            if (frame.getTimestamp()==0) return;
            feed.draw(frame);
            int requested=shot;
            if(requested>0 && SystemClock.elapsedRealtime()>=retryDepth) {
                try {
                    long time=SystemClock.elapsedRealtime();
                    Snapshot snap=new Snapshot(frame,width,height,time<shotUntil);
                    if(snap.bitmap==null){
                        if(retryDepth==0)runOnUiThread(()->Toast.makeText(this,"Đang lấy độ sâu · Lia máy chậm",Toast.LENGTH_SHORT).show());
                        retryDepth=time+120;
                        return;
                    }
                    shot=0;retryDepth=0;
                    runOnUiThread(()->{
                        if(active && !isFinishing() && !isDestroyed())
                            new PhotoDialog(this,snap.bitmap,snap.scale,requested==2).show();
                    });
                } catch(RuntimeException ex){
                    shot=0;retryDepth=0;
                    runOnUiThread(()->Toast.makeText(this,"Chưa chụp được ảnh",Toast.LENGTH_SHORT).show());
                }
            }
            long now = SystemClock.elapsedRealtime();
            if (now < nextSample) return;
            nextSample=now+80;
            Camera camera=frame.getCamera();
            if (camera.getTrackingState()!=TrackingState.TRACKING) {
                if(action==1) action=0;
                lost("Di chuyển máy chậm ở nơi đủ sáng");
                return;
            }
            if (!lineMode && (first!=null || last!=null)) releasePoints();
            HitResult plane=null;
            for (HitResult hit : frame.hitTest(width/2f,height/2f)) {
                Trackable t=hit.getTrackable();
                if (t.getTrackingState()!=TrackingState.TRACKING) continue;
                if (t instanceof DepthPoint) {
                    if(lineMode) line(camera,hit); else measure(camera,hit,"ĐỘ SÂU");
                    return;
                }
                if (plane==null && t instanceof Plane p && p.isPoseInPolygon(hit.getHitPose()))
                    plane=hit;
            }
            if (lineMode) line(camera,plane);
            else if (plane!=null) measure(camera,plane,"MẶT PHẲNG");
            else lost("Chưa thấy bề mặt. Hãy lia máy chậm sang bên.");
        } catch (CameraNotAvailableException | RuntimeException ex) {
            android.util.Log.e("DoXa","Frame",ex);
            active=false;
            runOnUiThread(() -> error("Camera bị gián đoạn. Hãy đóng ứng dụng dùng camera rồi thử lại."));
        }
    }

    private void lost(String message) {
        range.clear();
        runOnUiThread(() -> { if (active) { startXY=endXY=null; show(Float.NaN,message); } });
    }

    private void measure(Camera camera,HitResult hit,String type) {
        float distance=Range.distance(camera.getPose().getTranslation(),hit.getHitPose().getTranslation());
        float value=range.add(distance,type);
        runOnUiThread(() -> { if (active && !lineMode) show(value,type); });
    }
}






