package de.gammaproduction.freevideowall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.SystemClock;
import android.view.Surface;
import java.nio.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
import static android.opengl.GLES20.*;

/**
 * Keep decoded frames in app-owned textures. The decoder may clear its own surface
 * on release. Neither that clear nor a playlist rescan can touch the displayed frame.
 */
final class Screen extends GLSurfaceView implements GLSurfaceView.Renderer {
    private static final String VERTEX =
        "attribute vec2 pos; varying vec2 uv; uniform mat4 transform;" +
        "void main(){ gl_Position=vec4(pos,0.,1.); uv=(transform*vec4(pos*.5+.5,0.,1.)).xy; }";
    private static final String PHOTO =
        "precision mediump float; varying vec2 uv; uniform sampler2D source;" +
        "void main(){gl_FragColor=texture2D(source,uv);}";
    private static final String VIDEO =
        "#extension GL_OES_EGL_image_external : require\n" +
        "precision mediump float; varying vec2 uv; uniform samplerExternalOES source;" +
        "void main(){gl_FragColor=texture2D(source,uv);}";
    private static final String MIX =
        "precision mediump float; varying vec2 uv; uniform sampler2D oldFrame,newFrame; uniform float amount;" +
        "void main(){gl_FragColor=mix(texture2D(oldFrame,uv),texture2D(newFrame,uv),amount);}";

    private static final class Input {
        final long fade;
        final Runnable presented;
        final Consumer<Surface> open;
        final AtomicBoolean available = new AtomicBoolean();
        volatile int width, height;
        Bitmap photo;
        boolean drawn;

        Input(long fade, Runnable presented, Consumer<Surface> open, Bitmap photo) {
            this.fade = fade;
            this.presented = presented;
            this.open = open;
            this.photo = photo;
        }
    }

    // Only the UI thread changes requested. All GL state belongs to the renderer thread.
    private volatile Input requested;
    private Input input;
    private SurfaceTexture decoder;
    private int external, photoProgram, videoProgram, mixProgram, width, height, outputW, outputH;
    private final int[] textures = new int[3], fbo = new int[1];
    private final float[] identity = new float[16], transform = new float[16];
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private Dissolve dissolve;

    Screen(Context context) {
        super(context);
        quad.put(new float[]{-1,-1, 1,-1, -1,1, 1,1}).rewind();
        Matrix.setIdentityM(identity, 0);
        setEGLContextClientVersion(2);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
    }

    void video(long fade, Runnable presented, Consumer<Surface> open) {
        requested = new Input(fade, presented, open, null);
        requestRender();
    }

    void size(int w, int h) {
        Input item = requested;
        if (item == null || w <= 0 || h <= 0) return;
        item.width = w;
        item.height = h;
        requestRender();
    }

    void photo(long fade, Runnable presented, Bitmap bitmap) {
        requested = new Input(fade, presented, null, bitmap);
        requestRender();
    }

    void hold() {
        requested = null;
        requestRender();
    }

    @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        if (decoder != null) decoder.release();
        decoder = null;
        external = 0;
        input = null;
        dissolve = new Dissolve();
        photoProgram = program(PHOTO);
        videoProgram = program(VIDEO);
        mixProgram = program(MIX);
        glGenFramebuffers(1, fbo, 0);
        glGenTextures(3, textures, 0);
        for (int id : textures) configure(GL_TEXTURE_2D, id);
        glClearColor(0,0,0,1);
        width = height = 0;
    }

    @Override public void onSurfaceChanged(GL10 unused, int w, int h) {
        outputW = w;
        outputH = h;
        if (width != 0) return;
        float scale = Math.min(1f, Math.min(1920f / w, 1080f / h));
        width = Math.max(1, Math.round(w * scale));
        height = Math.max(1, Math.round(h * scale));
        for (int i = 0; i < 2; i++) {
            glBindTexture(GL_TEXTURE_2D, textures[i]);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        }
    }

    private void switchInput(Input item) {
        if (decoder != null) {
            decoder.setOnFrameAvailableListener(null);
            decoder.release();
            decoder = null;
            glDeleteTextures(1, new int[]{external}, 0);
        }
        input = item;
        if (item == null || item.open == null) return;
        // A fresh queue per video prevents late frames from the previous decoder.
        int[] id = new int[1];
        glGenTextures(1, id, 0);
        external = id[0];
        configure(GL_TEXTURE_EXTERNAL_OES, external);
        decoder = new SurfaceTexture(external);
        decoder.setOnFrameAvailableListener(texture -> {
            if (requested == item) {
                item.available.set(true);
                requestRender();
            }
        });
        Surface surface = new Surface(decoder);
        post(() -> {
            if (requested == item) item.open.accept(surface);
            else surface.release();
        });
    }

    @Override public void onDrawFrame(GL10 unused) {
        Input item = requested;
        if (input != item) switchInput(item);
        if (item != null && item == requested) {
            if (item.photo != null) {
                Bitmap bitmap = item.photo;
                glActiveTexture(GL_TEXTURE0);
                glBindTexture(GL_TEXTURE_2D, textures[2]);
                GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0);
                Matrix.setIdentityM(transform, 0);
                Matrix.translateM(transform, 0, 0, 1, 0);
                Matrix.scaleM(transform, 0, 1, -1, 1);
                store(item, photoProgram, bitmap.getWidth(), bitmap.getHeight());
                item.photo = null;
            } else if (decoder != null && item.width > 0 && item.height > 0 &&
                       item.available.getAndSet(false)) {
                glActiveTexture(GL_TEXTURE0);
                decoder.updateTexImage();
                decoder.getTransformMatrix(transform);
                if (requested == item) store(item, videoProgram, item.width, item.height);
            }
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glViewport(0, 0, outputW, outputH);
        if (dissolve.current() < 0) { glClear(GL_COLOR_BUFFER_BIT); return; }
        float amount = dissolve.amount(SystemClock.uptimeMillis());
        use(mixProgram, identity);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, textures[amount < 1 ? dissolve.next() : dissolve.current()]);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, textures[dissolve.current()]);
        glUniform1i(glGetUniformLocation(mixProgram, "oldFrame"), 0);
        glUniform1i(glGetUniformLocation(mixProgram, "newFrame"), 1);
        glUniform1f(glGetUniformLocation(mixProgram, "amount"), amount);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        glActiveTexture(GL_TEXTURE0);
        if (amount < 1) postOnAnimation(this::requestRender);
    }

    private void store(Input item, int program, int w, int h) {
        int slot = item.drawn ? dissolve.current() : dissolve.next();
        glBindFramebuffer(GL_FRAMEBUFFER, fbo[0]);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, textures[slot], 0);
        glClear(GL_COLOR_BUFFER_BIT);
        float fit = Math.min((float)width / w, (float)height / h);
        int x = Math.round(fit * w), y = Math.round(fit * h);
        glViewport((width - x)/2, (height - y)/2, x, y);
        use(program, transform);
        glUniform1i(glGetUniformLocation(program, "source"), 0);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        if (!item.drawn) {
            item.drawn = true;
            dissolve.present(SystemClock.uptimeMillis(), item.fade);
            post(() -> { if (requested == item) item.presented.run(); });
        }
    }

    private void use(int program, float[] matrix) {
        glUseProgram(program);
        glUniformMatrix4fv(glGetUniformLocation(program, "transform"), 1, false, matrix, 0);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, quad);
        glEnableVertexAttribArray(0);
    }

    private static void configure(int target, int texture) {
        glBindTexture(target, texture);
        glTexParameteri(target, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(target, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    }

    private static int program(String fragment) {
        int program = glCreateProgram();
        int vertex = shader(GL_VERTEX_SHADER, VERTEX), pixel = shader(GL_FRAGMENT_SHADER, fragment);
        glAttachShader(program, vertex);
        glAttachShader(program, pixel);
        glBindAttribLocation(program, 0, "pos");
        glLinkProgram(program);
        glDeleteShader(vertex);
        glDeleteShader(pixel);
        int[] ok = new int[1];
        glGetProgramiv(program, GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
        return program;
    }

    private static int shader(int type, String src) {
        int shader = glCreateShader(type);
        glShaderSource(shader, src);
        glCompileShader(shader);
        int[] ok = new int[1];
        glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }
}
