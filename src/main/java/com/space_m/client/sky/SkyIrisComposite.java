package com.space_m.client.sky;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import com.hbm_m.client.render.shader.ShaderBindResync;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;

/**
 * Isolated offscreen FBO for Space-Modernized sky rendering when an external Iris/Oculus shaderpack is active.
 * Captures all SkyShader + SkyTess draws during renderSky() and composites them onto mainRenderTarget
 * at IrisRenderingPipeline.finalizeLevelRendering TAIL, occluded by depthtex0.
 */
public final class SkyIrisComposite {
    private SkyIrisComposite() {}

    private static boolean capturing = false;
    private static boolean hasCapturedFrame = false;

    private static int skyFbo = 0;
    private static int skyColorTex = 0;
    private static int skyDepthTex = 0;
    private static int fboWidth = 0;
    private static int fboHeight = 0;

    private static int compositeFbo = 0;
    private static int quadVao = 0;
    private static int quadVbo = 0;

    private static int prevDrawFbo = 0;
    private static int prevReadFbo = 0;
    private static final int[] prevViewport = new int[4];

    public static boolean isCapturing() {
        return capturing;
    }

    private static void ensureSkyFbo(int w, int h) {
        if (skyFbo != 0 && fboWidth == w && fboHeight == h) return;
        destroySkyFbo();
        fboWidth = w;
        fboHeight = h;

        int savedTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        skyColorTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, skyColorTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, w, h, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

        skyDepthTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, skyDepthTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, w, h, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex);

        skyFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, skyFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, skyColorTex, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, skyDepthTex, 0);
        GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
    }

    private static void destroySkyFbo() {
        if (skyFbo != 0) { GL30.glDeleteFramebuffers(skyFbo); skyFbo = 0; }
        if (skyColorTex != 0) { GL11.glDeleteTextures(skyColorTex); skyColorTex = 0; }
        if (skyDepthTex != 0) { GL11.glDeleteTextures(skyDepthTex); skyDepthTex = 0; }
    }

    public static void beginCapture() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) return;

        prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        ensureSkyFbo(main.width, main.height);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, skyFbo);
        GL11.glViewport(0, 0, main.width, main.height);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(true);
        GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GL11.glClearDepth(1.0D);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

        capturing = true;
        hasCapturedFrame = true;
        if (!loggedCapture) {
            loggedCapture = true;
            com.space_m.main.SpaceRegistry.LOGGER.info("[SkyIrisComposite] beginCapture fbo={} w={} h={} status={}",
                    skyFbo, main.width, main.height, GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER));
        }
    }
    private static boolean loggedCapture = false;
    private static boolean loggedComposite = false;

    public static void endCapture() {
        if (!capturing) return;
        capturing = false;

        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
        GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);

        ShaderBindResync.forceIrisDepthColorEnabledQuiet();
        ShaderBindResync.resetBlendModeToOpaque();
        ShaderBindResync.invalidateStaticProgramCache();
    }

    private static void ensureQuad() {
        if (quadVao != 0) return;
        int savedVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int savedVbo = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        quadVao = GL30.glGenVertexArrays();
        quadVbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(quadVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, quadVbo);
        float[] verts = {
            -1.0F, -1.0F, 0.0F,
             1.0F, -1.0F, 0.0F,
            -1.0F,  1.0F, 0.0F,
             1.0F,  1.0F, 0.0F
        };
        ByteBuffer buf = MemoryUtil.memAlloc(verts.length * 4);
        buf.asFloatBuffer().put(verts).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_STATIC_DRAW);
        MemoryUtil.memFree(buf);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 12, 0L);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, savedVbo);
        GL30.glBindVertexArray(savedVao);
    }

    private static boolean dhReflectChecked = false;
    private static Field dhCompatField = null;
    private static Method dhGetDepthTexMethod = null;
    private static Method dhHasRenderingMethod = null;

    private static int resolveDhDepthTex(Object pipeline) {
        if (pipeline != null) {
            if (!dhReflectChecked) {
                dhReflectChecked = true;
                try {
                    Field f = null;
                    for (Class<?> c = pipeline.getClass(); c != null && f == null; c = c.getSuperclass()) {
                        try {
                            f = c.getDeclaredField("dhCompat");
                        } catch (NoSuchFieldException ignored) {}
                    }
                    if (f != null) {
                        f.setAccessible(true);
                        dhCompatField = f;
                        Object compat = f.get(pipeline);
                        if (compat != null) {
                            dhGetDepthTexMethod = compat.getClass().getMethod("getDepthTex");
                            try {
                                dhHasRenderingMethod = compat.getClass().getMethod("hasRenderingEnabled");
                            } catch (NoSuchMethodException ignored) {}
                        }
                    }
                } catch (Throwable t) {
                    dhCompatField = null;
                    dhGetDepthTexMethod = null;
                    dhHasRenderingMethod = null;
                }
            }
            if (dhCompatField != null) {
                try {
                    Object compat = dhCompatField.get(pipeline);
                    if (compat != null) {
                        if (dhGetDepthTexMethod == null) {
                            dhGetDepthTexMethod = compat.getClass().getMethod("getDepthTex");
                            try {
                                dhHasRenderingMethod = compat.getClass().getMethod("hasRenderingEnabled");
                            } catch (NoSuchMethodException ignored) {}
                        }
                        boolean enabled = dhHasRenderingMethod == null
                                || Boolean.TRUE.equals(dhHasRenderingMethod.invoke(compat));
                        if (!enabled) {
                            return 0;
                        }
                        Object res = dhGetDepthTexMethod.invoke(compat);
                        if (res instanceof Integer texId && texId > 0 && GL11.glIsTexture(texId)) {
                            return texId;
                        }
                        return 0;
                    }
                } catch (Throwable ignored) {}
            }
        }
        if (!com.hbm_m.client.compat.dh.DhClientState.isActive()) {
            return 0;
        }
        int hbmDhTex = com.hbm_m.client.compat.dh.DhOcclusionGpu.getDhActiveDepthTextureId();
        return (hbmDhTex > 0 && GL11.glIsTexture(hbmDhTex)) ? hbmDhTex : 0;
    }

    public static void compositeIfReady() {
        compositeIfReady(null);
    }

    public static void compositeIfReady(Object irisPipeline) {
        if (!hasCapturedFrame || skyColorTex == 0) return;
        hasCapturedFrame = false;

        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) return;
        if (!SkyShaders.SKY_COMPOSITE.isLoaded()) return;

        int savedDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int savedReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int savedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int savedVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int[] savedViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, savedViewport);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean savedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int[] savedColorMask = new int[4];
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, savedColorMask);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int savedBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int savedBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int savedBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int savedBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        int savedActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        int savedTex2 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int savedTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int savedTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        if (compositeFbo == 0) compositeFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, compositeFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, main.getColorTextureId(), 0);
        GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glViewport(0, 0, main.width, main.height);

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glColorMask(true, true, true, true);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);

        int dhDepthTex = resolveDhDepthTex(irisPipeline);

        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, dhDepthTex > 0 ? dhDepthTex : main.getDepthTextureId());
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, main.getDepthTextureId());
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, skyColorTex);

        if (SkyShaders.SKY_COMPOSITE.use()) {
            SkyShaders.SKY_COMPOSITE.setUniform1i("uSkyTex", 0);
            SkyShaders.SKY_COMPOSITE.setUniform1i("uDepthTex", 1);
            SkyShaders.SKY_COMPOSITE.setUniform1i("uDhDepthTex", 2);
            SkyShaders.SKY_COMPOSITE.setUniform1i("uHasDhDepth", dhDepthTex > 0 ? 1 : 0);
            SkyShaders.SKY_COMPOSITE.setUniform2f("uScreenSize", (float) main.width, (float) main.height);
            ensureQuad();
            GL30.glBindVertexArray(quadVao);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
            GL30.glBindVertexArray(savedVao);
            if (!loggedComposite) {
                loggedComposite = true;
                com.space_m.main.SpaceRegistry.LOGGER.info("[SkyIrisComposite] compositeIfReady fbo={} colorTex={} depthTex={} status={}",
                        compositeFbo, main.getColorTextureId(), main.getDepthTextureId(), GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER));
            }
        }

        if (SkyGL.activeShader == SkyShaders.SKY_COMPOSITE) {
            SkyGL.activeShader = null;
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex2);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex1);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex0);
        GL13.glActiveTexture(savedActiveTex);
        GL20.glUseProgram(savedProgram);
        GL14.glBlendFuncSeparate(savedBlendSrcRgb, savedBlendDstRgb, savedBlendSrcAlpha, savedBlendDstAlpha);
        GL11.glColorMask(savedColorMask[0] != 0, savedColorMask[1] != 0, savedColorMask[2] != 0, savedColorMask[3] != 0);
        GL11.glDepthMask(savedDepthMask);
        if (depthTest) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
        if (blend) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
        if (cull) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
        if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
        if (stencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glViewport(savedViewport[0], savedViewport[1], savedViewport[2], savedViewport[3]);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, savedDrawFbo);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, savedReadFbo);
        ShaderBindResync.invalidateStaticProgramCache();
    }
}
