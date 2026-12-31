package vn.doxa;
import org.junit.Test;
import static org.junit.Assert.*;
public class PhotoScaleTest {
    PhotoScale scale(short[] z){
        return new PhotoScale(100,100,new float[]{1,0,1,1,0,0},10,10,z);
    }
    @Test public void rotatedRectangle(){
        short[] z=new short[10000]; java.util.Arrays.fill(z,(short)1000);
        PhotoScale map=new PhotoScale(100,100,new float[]{0,0,1,0,0,1},100,100,z);
        map.cx=map.cy=50;
        float[] q={30,10,70,40,58,56,18,26};
        assertArrayEquals(new float[]{50,20},map.edges(q,100,100),.01f);
    }
    @Test public void missingPlane(){
        PhotoScale map=scale(new short[100]);
        assertNull(map.edges(new float[]{10,10,60,10,60,50,10,50},100,100));
    }
    @Test public void tiltedPlane(){
        short[] z=new short[40000];
        for(int y=0;y<200;y++)for(int x=0;x<200;x++)
            z[200*y+x]=(short)Math.round(1000/(1-.75*(x+.5-100)/200));
        PhotoScale map=new PhotoScale(200,200,new float[]{0,0,1,0,0,1},200,200,z);
        map.cx=map.cy=100;
        float[] q={52.94f,76.47f,134.78f,82.61f,134.78f,117.39f,52.94f,123.53f};
        assertArrayEquals(new float[]{50,20},map.edges(q,200,200),.25f);
    }
    @Test public void orientation(){
        short[] z=new short[100];z[9]=480;
        assertEquals(480,scale(z).sample(.05f,.05f));
    }
    @Test public void frontPlane(){
        short[] z=new short[100];java.util.Arrays.fill(z,(short)1500);
        assertArrayEquals(new float[]{30,60},scale(z).size(null,100,100,10,10,30,50),.01f);
    }
    @Test public void badDepth(){
        short[] z=new short[100];
        assertNull(scale(z).size(null,100,100,0,0,100,100));
        for(int i=0;i<100;i++) z[i]=(short)(i<50?500:1500);
        assertNull(scale(z).size(null,100,100,0,0,100,100));
    }
    @Test public void reference(){
        assertArrayEquals(new float[]{50,25},PhotoScale.calibrated(200,100,40,10),.01f);
        assertNull(PhotoScale.calibrated(200,100,0,10));
    }
}

