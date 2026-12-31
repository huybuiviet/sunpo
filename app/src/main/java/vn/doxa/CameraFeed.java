package vn.doxa;

import android.opengl.GLES11Ext;
import static android.opengl.GLES20.*;
import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;
import java.nio.*;

final class CameraFeed {
    private final FloatBuffer vertices = buffer().put(new float[]{-1,-1, 1,-1, -1,1, 1,1});
    private final FloatBuffer uv = buffer();
    private int program, texture, position, texCoord;

    private static FloatBuffer buffer() {
        return ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    private static int compile(int kind, String source) {
        int shader = glCreateShader(kind);
        glShaderSource(shader, source);
        glCompileShader(shader);
        int[] status = new int[1];
        glGetShaderiv(shader, GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }

    int init() {
        int[] ids = new int[1];
        glGenTextures(1, ids, 0);
        texture = ids[0];
        int target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        glBindTexture(target, texture);
        glTexParameteri(target, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(target, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        program = glCreateProgram();
        int vs = compile(GL_VERTEX_SHADER,
            "attribute vec2 p,t; varying vec2 v; void main(){gl_Position=vec4(p,0.,1.);v=t;}");
        int fs = compile(GL_FRAGMENT_SHADER,
            "#extension GL_OES_EGL_image_external : require\nprecision mediump float;"+
            "varying vec2 v; uniform samplerExternalOES cam; void main(){gl_FragColor=texture2D(cam,v);}");
        glAttachShader(program, vs);
        glAttachShader(program, fs);
        glLinkProgram(program);
        glDeleteShader(vs);
        glDeleteShader(fs);
        glGetProgramiv(program, GL_LINK_STATUS, ids, 0);
        if (ids[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
        position = glGetAttribLocation(program,"p");
        texCoord = glGetAttribLocation(program,"t");
        return texture;
    }

    void draw(Frame frame) {
        vertices.rewind();
        uv.rewind();
        frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                vertices, Coordinates2d.TEXTURE_NORMALIZED, uv);
        vertices.rewind();
        uv.rewind();
        glUseProgram(program);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture);
        glEnableVertexAttribArray(position);
        glEnableVertexAttribArray(texCoord);
        glVertexAttribPointer(position, 2, GL_FLOAT, false, 0, vertices);
        glVertexAttribPointer(texCoord, 2, GL_FLOAT, false, 0, uv);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }
}
