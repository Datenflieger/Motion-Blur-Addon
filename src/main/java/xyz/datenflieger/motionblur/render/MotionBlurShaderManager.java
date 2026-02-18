package xyz.datenflieger.motionblur.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import xyz.datenflieger.motionblur.feature.modules.MotionBlurModule;
import xyz.datenflieger.motionblur.injection.mixin.PostChainAccessor;
import xyz.datenflieger.motionblur.injection.mixin.PostPassAccessor;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MotionBlurShaderManager {

    private static final Identifier MOTION_BLUR_EFFECT_ID = Identifier.fromNamespaceAndPath("motionblur", "motion_blur");

    private static long lastNano;
    private static float currentBlur = 0.0F;
    private static float currentFPS = 0.0F;
    private static int sampleAmount = 100;

    private static PostChain motionBlurEffect;

    private static final Matrix4f tempPrevModelView = new Matrix4f();
    private static final Matrix4f tempPrevProjection = new Matrix4f();
    private static final Matrix4f tempProjInverse = new Matrix4f();
    private static final Matrix4f tempMvInverse = new Matrix4f();
    private static final Vector4f tempCameraPos4 = new Vector4f();
    private static final Vector4f tempPrevCameraPos4 = new Vector4f();

    public static void renderMotionBlur(GraphicsResourceAllocator allocator) {
        long now = System.nanoTime();
        float deltaTime = (now - lastNano) / 1_000_000_000.0F;
        lastNano = now;

        if(deltaTime > 0 && deltaTime < 1.0F) {
            currentFPS = 1.0F / deltaTime;
        } else {
            currentFPS = 0.0F;
        }

        if(!shouldRenderMotionBlur()) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        PostChain effect = getOrLoadEffect(client);
        if(effect == null) {
            return;
        }

        MotionBlurModule module = MotionBlurModule.get();
        if(module == null) {
            return;
        }

        MonitorInfoProvider.updateDisplayInfo();
        int displayRefreshRate = MonitorInfoProvider.getRefreshRate();

        float baseStrength = module.getScaledMotionBlurStrength();
        float scaledStrength = baseStrength;
        if(module.refreshRateScaling.get()) {
            float fpsOverRefresh = displayRefreshRate > 0 ? currentFPS / displayRefreshRate : 1.0F;
            if(fpsOverRefresh < 1.0F) {
                fpsOverRefresh = 1.0F;
            }

            scaledStrength = baseStrength * fpsOverRefresh;
            if(fpsOverRefresh > 1.0F) {
                sampleAmount = (int) (100 * fpsOverRefresh);
            }
        }

        currentBlur = scaledStrength;

        boolean irisActive = IrisCheck.checkIrisShouldDisable();
        boolean effectiveDepthBlur = module.depthBlur.get() && irisActive;

        try {
            updateMotionBlurUniforms(effect, currentBlur, module.blurAlgorithm.get().ordinal(), effectiveDepthBlur ? 1 : 0, sampleAmount);
            effect.process(client.getMainRenderTarget(), allocator);
        } catch (IllegalStateException ex) {
            String msg = ex.getMessage();
            if(msg == null || msg.contains("Buffer already closed")) {
                closeEffect();
                return;
            }

            throw ex;
        }
    }

    public static void setFrameMotionBlur(Matrix4f modelView, Matrix4f prevModelView, Matrix4f projection, Matrix4f prevProjection, Vector3f cameraPos, Vector3f prevCameraPos) {
        tempPrevModelView.set(prevModelView);
        tempPrevProjection.set(prevProjection);
        tempProjInverse.set(projection).invert();
        tempMvInverse.set(modelView).invert();
        tempCameraPos4.set(cameraPos.x, cameraPos.y, cameraPos.z, 1.0F);
        tempPrevCameraPos4.set(prevCameraPos.x, prevCameraPos.y, prevCameraPos.z, 1.0F);
    }

    public static void onModuleDisabled() {
        closeEffect();
    }

    private static boolean shouldRenderMotionBlur() {
        MotionBlurModule module = MotionBlurModule.get();
        if(module == null || !module.active() || module.motionBlurStrength.get() == 0) {
            return false;
        }

        return true;
    }

    private static PostChain getOrLoadEffect(Minecraft client) {
        if(motionBlurEffect != null) {
            boolean buffersClosed = false;
            if(motionBlurEffect instanceof PostChainAccessor accessor) {
                List<PostPass> passes = accessor.motionblur$getPasses();
                for(PostPass pass : passes) {
                    if(pass instanceof PostPassAccessor passAccessor) {
                        for(GpuBuffer buffer : passAccessor.motionblur$getCustomUniforms().values()) {
                            if(buffer.isClosed()) {
                                buffersClosed = true;
                                break;
                            }
                        }
                    }
                    if(buffersClosed) {
                        break;
                    }
                }
            }

            if(buffersClosed) {
                closeEffect();
            }
        }

        if(motionBlurEffect == null) {
            motionBlurEffect = client.getShaderManager().getPostChain(MOTION_BLUR_EFFECT_ID, Set.of(PostChain.MAIN_TARGET_ID));
        }

        return motionBlurEffect;
    }

    private static void updateMotionBlurUniforms(PostChain effect, float blendFactor, int blurAlgorithm, int useDepth, int motionBlurSamples) {
        if(!(effect instanceof PostChainAccessor accessor)) {
            return;
        }

        for(PostPass pass : accessor.motionblur$getPasses()) {
            if(!(pass instanceof PostPassAccessor passAccessor)) {
                continue;
            }

            Map<String, GpuBuffer> buffers = passAccessor.motionblur$getCustomUniforms();
            GpuBuffer ubo = buffers.get("MotionBlurConfig");
            if(ubo == null) {
                continue;
            }

            try(MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = Std140Builder.onStack(stack, 320)
                        .putMat4f(tempMvInverse)
                        .putMat4f(tempProjInverse)
                        .putMat4f(tempPrevModelView)
                        .putMat4f(tempPrevProjection)
                        .putVec4(tempCameraPos4)
                        .putVec4(tempPrevCameraPos4)
                        .putVec4(blendFactor, 0.0F, 0.0F, 0.0F)
                        .putIVec3(blurAlgorithm, useDepth, motionBlurSamples)
                        .get();

                int requiredUsage = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;
                boolean needsReplacement = ubo.isClosed() || (ubo.usage() & GpuBuffer.USAGE_COPY_DST) == 0;

                if(needsReplacement) {
                    GpuBuffer replacement = RenderSystem.getDevice().createBuffer(() -> "motionblur / MotionBlurConfig", requiredUsage, data);
                    if(!ubo.isClosed()) {
                        ubo.close();
                    }
                    buffers.put("MotionBlurConfig", replacement);
                } else {
                    RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ubo.slice(), data);
                }
            }
        }
    }

    private static void closeEffect() {
        if(motionBlurEffect != null) {
            motionBlurEffect.close();
            motionBlurEffect = null;
        }
    }
}
