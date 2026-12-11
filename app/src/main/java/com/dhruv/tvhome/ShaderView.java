package com.dhruv.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.view.TextureView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Hardware-accelerated OpenGL ES 2.0 fragment shader view built on TextureView + EGL14.
 *
 * Unlike GLSurfaceView, TextureView composes cleanly inside standard View hierarchies
 * (supporting translucent depth clocks, frosted overlays, alpha fades, and parallax with
 * zero Z-order punching glitches on Amlogic/MediaTek/Realtek Android TV chipsets).
 *
 * Renders internally at a crisp hardware-scaled buffer (e.g. 960x540 or 1280x720) so
 * complex raymarched shaders run at locked 60fps with minimal CPU usage.
 */
final class ShaderView extends TextureView implements TextureView.SurfaceTextureListener {

    private static final String VERTEX_SHADER =
            "attribute vec2 a_pos;\n"
            + "void main() {\n"
            + "  gl_Position = vec4(a_pos, 0.0, 1.0);\n"
            + "}\n";

    private final int maxRenderW;
    private final int maxRenderH;
    private final int targetFps;

    private volatile String pendingFrag;
    private volatile boolean shaderDirty;
    private volatile boolean paused = true;
    private volatile boolean running;

    private volatile float accentR = 0.45f;
    private volatile float accentG = 0.65f;
    private volatile float accentB = 1.00f;
    private volatile float moodIdx = 0.0f;
    private volatile float timeScale = 1.0f;

    private final Object lock = new Object();
    private SurfaceTexture surfaceTex;
    private int viewW;
    private int viewH;
    private RenderThread thread;

    ShaderView(Context c, int maxRenderW, int maxRenderH, int targetFps) {
        super(c);
        this.maxRenderW = maxRenderW;
        this.maxRenderH = maxRenderH;
        this.targetFps = Math.max(15, Math.min(60, targetFps));
        setOpaque(true);
        setSurfaceTextureListener(this);
    }

    void setFragmentShader(String glsl) {
        synchronized (lock) {
            if (glsl != null && glsl.equals(pendingFrag)) return;
            pendingFrag = glsl;
            shaderDirty = true;
            lock.notifyAll();
        }
    }

    void setAccentColor(int color) {
        accentR = Color.red(color) / 255f;
        accentG = Color.green(color) / 255f;
        accentB = Color.blue(color) / 255f;
    }

    void setMood(int mood) {
        moodIdx = (float) mood;
    }

    void setPaused(boolean p) {
        synchronized (lock) {
            paused = p;
            lock.notifyAll();
        }
    }

    void startRendering() {
        setPaused(false);
    }

    void stopRendering() {
        setPaused(true);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        synchronized (lock) {
            surfaceTex = surface;
            viewW = width;
            viewH = height;
            running = true;
            if (thread == null) {
                thread = new RenderThread();
                thread.start();
            }
            lock.notifyAll();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
        synchronized (lock) {
            viewW = width;
            viewH = height;
            lock.notifyAll();
        }
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        RenderThread toJoin;
        synchronized (lock) {
            running = false;
            surfaceTex = null;
            toJoin = thread;
            thread = null;
            lock.notifyAll();
        }
        if (toJoin != null) {
            try {
                toJoin.join(600);
            } catch (InterruptedException ignored) {
            }
        }
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) {
    }

    private final class RenderThread extends Thread {

        private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
        private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
        private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
        private int program = 0;
        private int locPos = -1;
        private int locRes = -1;
        private int locTime = -1;
        private int locAccent = -1;
        private int locMood = -1;
        private int locSec = -1;

        private FloatBuffer quadBuf;

        RenderThread() {
            super("ShaderView-GL");
        }

        @Override
        public void run() {
            SurfaceTexture st;
            int w, h;
            synchronized (lock) {
                st = surfaceTex;
                w = viewW;
                h = viewH;
            }
            if (st == null) return;

            int rw = Math.min(Math.max(320, w), maxRenderW);
            int rh = Math.min(Math.max(180, h), maxRenderH);
            if (w > 0 && h > 0) {
                float aspect = w / (float) h;
                rh = Math.max(180, Math.round(rw / aspect));
                if (rh > maxRenderH) {
                    rh = maxRenderH;
                    rw = Math.max(320, Math.round(rh * aspect));
                }
            }
            try {
                st.setDefaultBufferSize(rw, rh);
            } catch (Throwable ignored) {
            }

            if (!initEgl(st)) {
                releaseEgl();
                return;
            }

            float[] quad = {-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};
            quadBuf = ByteBuffer.allocateDirect(quad.length * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            quadBuf.put(quad).position(0);

            long startNs = System.nanoTime();
            long frameBudgetNs = 1_000_000_000L / targetFps;
            float smoothR = accentR, smoothG = accentG, smoothB = accentB;

            while (true) {
                String newFrag = null;
                synchronized (lock) {
                    while (running && (paused || pendingFrag == null)) {
                        try {
                            lock.wait();
                        } catch (InterruptedException ignored) {
                            break;
                        }
                    }
                    if (!running) break;
                    if (shaderDirty) {
                        newFrag = pendingFrag;
                        shaderDirty = false;
                    }
                }

                if (newFrag != null) {
                    rebuildProgram(newFrag);
                }

                if (program != 0) {
                    long frameStart = System.nanoTime();
                    float elapsed = (frameStart - startNs) / 1_000_000_000f * timeScale;
                    float secFrac = (System.currentTimeMillis() % 60000L) / 60000f;

                    // Smoothly ease accent color on GPU uniform
                    smoothR += (accentR - smoothR) * 0.08f;
                    smoothG += (accentG - smoothG) * 0.08f;
                    smoothB += (accentB - smoothB) * 0.08f;

                    GLES20.glViewport(0, 0, rw, rh);
                    GLES20.glUseProgram(program);
                    if (locRes >= 0) GLES20.glUniform2f(locRes, (float) rw, (float) rh);
                    if (locTime >= 0) GLES20.glUniform1f(locTime, elapsed);
                    if (locAccent >= 0) GLES20.glUniform3f(locAccent, smoothR, smoothG, smoothB);
                    if (locMood >= 0) GLES20.glUniform1f(locMood, moodIdx);
                    if (locSec >= 0) GLES20.glUniform1f(locSec, secFrac);

                    if (locPos >= 0) {
                        GLES20.glEnableVertexAttribArray(locPos);
                        GLES20.glVertexAttribPointer(locPos, 2, GLES20.GL_FLOAT, false, 0, quadBuf);
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                        GLES20.glDisableVertexAttribArray(locPos);
                    }
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface);

                    long spent = System.nanoTime() - frameStart;
                    long sleepMs = (frameBudgetNs - spent) / 1_000_000L;
                    if (sleepMs > 1L) {
                        try {
                            Thread.sleep(sleepMs);
                        } catch (InterruptedException ignored) {
                        }
                    }
                } else {
                    try {
                        Thread.sleep(60L);
                    } catch (InterruptedException ignored) {
                    }
                }
            }

            if (program != 0) {
                GLES20.glDeleteProgram(program);
                program = 0;
            }
            releaseEgl();
        }

        private boolean initEgl(SurfaceTexture st) {
            try {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false;
                int[] ver = new int[2];
                if (!EGL14.eglInitialize(eglDisplay, ver, 0, ver, 1)) return false;

                int[] cfgAttr = {
                        EGL14.EGL_RED_SIZE, 8,
                        EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8,
                        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                        EGL14.EGL_NONE
                };
                EGLConfig[] configs = new EGLConfig[1];
                int[] num = new int[1];
                if (!EGL14.eglChooseConfig(eglDisplay, cfgAttr, 0, configs, 0, 1, num, 0) || num[0] <= 0) {
                    return false;
                }

                int[] ctxAttr = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE};
                eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
                if (eglContext == EGL14.EGL_NO_CONTEXT) return false;

                int[] surfAttr = {EGL14.EGL_NONE};
                eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], st, surfAttr, 0);
                if (eglSurface == EGL14.EGL_NO_SURFACE) return false;

                if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false;
                EGL14.eglSwapInterval(eglDisplay, 1);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        private void rebuildProgram(String fragSrc) {
            if (program != 0) {
                GLES20.glDeleteProgram(program);
                program = 0;
            }
            int vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
            int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc);
            if (vs == 0 || fs == 0) {
                if (vs != 0) GLES20.glDeleteShader(vs);
                if (fs != 0) GLES20.glDeleteShader(fs);
                return;
            }
            int prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, vs);
            GLES20.glAttachShader(prog, fs);
            GLES20.glLinkProgram(prog);
            GLES20.glDeleteShader(vs);
            GLES20.glDeleteShader(fs);

            int[] linked = new int[1];
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linked, 0);
            if (linked[0] == 0) {
                GLES20.glDeleteProgram(prog);
                return;
            }
            program = prog;
            locPos = GLES20.glGetAttribLocation(prog, "a_pos");
            locRes = GLES20.glGetUniformLocation(prog, "u_res");
            locTime = GLES20.glGetUniformLocation(prog, "u_time");
            locAccent = GLES20.glGetUniformLocation(prog, "u_accent");
            locMood = GLES20.glGetUniformLocation(prog, "u_mood");
            locSec = GLES20.glGetUniformLocation(prog, "u_sec");
        }

        private int compileShader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            if (s == 0) return 0;
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) {
                GLES20.glDeleteShader(s);
                return 0;
            }
            return s;
        }

        private void releaseEgl() {
            try {
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface);
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext);
                    EGL14.eglTerminate(eglDisplay);
                }
            } catch (Throwable ignored) {
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY;
            eglContext = EGL14.EGL_NO_CONTEXT;
            eglSurface = EGL14.EGL_NO_SURFACE;
        }
    }
}
