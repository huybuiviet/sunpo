package vn.doxa;
import android.graphics.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class VisionTest {
    @Test public void embeddedDetector() throws Exception {
        android.app.Instrumentation run=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        VisionAI.detect(run.getTargetContext(),shape());
    }
    @Test public void multipleAnimals() throws Exception {
        android.app.Instrumentation run=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.content.res.AssetManager assets=run.getContext().getAssets();
        org.junit.Assume.assumeTrue(java.util.Arrays.asList(assets.list("")).contains("cats_and_dogs.jpg"));
        try(java.io.InputStream stream=assets.open("cats_and_dogs.jpg")){
            Bitmap frame=BitmapFactory.decodeStream(stream);
            java.util.List<VisionAI.Item> found=VisionAI.detect(run.getTargetContext(),frame);
            java.util.Set<String> names=new java.util.HashSet<>();
            for(VisionAI.Item item:found){
                names.add(item.name);
                android.util.Log.i("VisionTest",item.name+" "+item.confidence+" "+item.rect);
                assertTrue(item.rect.left>=0 && item.rect.right<=frame.getWidth());
                assertTrue(item.rect.top>=0 && item.rect.bottom<=frame.getHeight());
            }
            assertTrue(names.toString(),names.contains("Mèo") && names.contains("Chó"));
        }
    }
    @Test public void translatedLabels(){
        assertEquals("TV",VisionAI.translate("tv"));
        assertEquals("Máy tính xách tay",VisionAI.translate("laptop"));
        assertEquals("Bàn phím",VisionAI.translate("keyboard"));
        assertEquals("Chuột máy tính",VisionAI.translate("mouse"));
        assertEquals("Bàn chải đánh răng",VisionAI.translate("toothbrush"));
    }
    private java.util.List<VisionAI.Item> scene(String file,int x,int width,int height)throws Exception{
        android.app.Instrumentation run=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.content.res.AssetManager assets=run.getContext().getAssets();
        org.junit.Assume.assumeTrue(java.util.Arrays.asList(assets.list("")).contains(file));
        try(java.io.InputStream stream=assets.open(file)){
            Bitmap photo=Bitmap.createBitmap(BitmapFactory.decodeStream(stream),x,281,width,height);
            java.util.List<VisionAI.Item> found=VisionAI.detect(run.getTargetContext(),photo);
            for(VisionAI.Item item:found)
                android.util.Log.i("SceneCheck",file+" "+item.kind+" "+item.name+" "+item.rect+" "+item.clipped+" "+java.util.Arrays.toString(item.corners));
            return found;
        }
    }
    @Test public void desk()throws Exception{
        java.util.List<VisionAI.Item> items=scene("desk.png",216,648,1396);
        assertEquals("Máy tính xách tay",items.get(0).name);
        for(VisionAI.Item item:items) assertFalse(item.human);
    }
    @Test public void wall()throws Exception{
        java.util.List<VisionAI.Item> items=scene("wall.png",187,706,1528);
        VisionAI.Item first=items.get(0);
        assertNotNull(first.corners);
        assertTrue(first.rect.contains(340,700));
        assertTrue(first.rect.width()>350 && first.rect.height()>460);
        assertFalse(first.clipped);
        for(VisionAI.Item item:items)if(item.rect.top>1200)assertTrue(item.clipped);
    }
    private Bitmap shape(){
        Bitmap image=Bitmap.createBitmap(320,480,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        canvas.drawColor(Color.WHITE);
        Paint p=new Paint();
        p.setColor(Color.BLUE);
        canvas.drawOval(new RectF(60,80,260,400),p);
        return image;
    }
    @Test public void ellipse() throws Exception {
        Outline o=new Outline(shape(),false);
        assertEquals(200,o.box.width,5);
        assertEquals(320,o.box.height,5);
    }
    @Test public void noPerson() throws Exception {
        try {new Outline(shape(),true);fail("False detection");}
        catch (IllegalArgumentException expected) {assertTrue(expected.getStackTrace()[0].getClassName().endsWith("Outline"));}
    }
}



