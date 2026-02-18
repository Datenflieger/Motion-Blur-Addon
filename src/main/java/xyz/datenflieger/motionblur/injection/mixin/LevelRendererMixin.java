package xyz.datenflieger.motionblur.injection.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.datenflieger.motionblur.render.MotionBlurShaderManager;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Unique
    private Matrix4f prevModelView = new Matrix4f();

    @Unique
    private Matrix4f prevProjection = new Matrix4f();

    @Unique
    private Vector3f prevCameraPos = new Vector3f();

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void motionblur$captureCurrentFrame(
            GraphicsResourceAllocator allocator,
            DeltaTracker tickCounter,
            boolean renderBlockOutline,
            Camera camera,
            Matrix4f positionMatrix,
            Matrix4f projectionMatrix,
            Matrix4f projectionMatrix2,
            GpuBufferSlice fogBuffer,
            Vector4f fogColor,
            boolean renderSky,
            CallbackInfo ci
    ) {
        Vec3 camPos = camera.position();
        MotionBlurShaderManager.setFrameMotionBlur(
                positionMatrix,
                prevModelView,
                projectionMatrix,
                prevProjection,
                new Vector3f((float) (camPos.x % 30000.0), (float) (camPos.y % 30000.0), (float) (camPos.z % 30000.0)),
                prevCameraPos
        );
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void motionblur$renderBlurPass(
            GraphicsResourceAllocator allocator,
            DeltaTracker tickCounter,
            boolean renderBlockOutline,
            Camera camera,
            Matrix4f positionMatrix,
            Matrix4f projectionMatrix,
            Matrix4f projectionMatrix2,
            GpuBufferSlice fogBuffer,
            Vector4f fogColor,
            boolean renderSky,
            CallbackInfo ci
    ) {
        prevModelView = new Matrix4f(positionMatrix);
        prevProjection = new Matrix4f(projectionMatrix);

        Vec3 camPos = camera.position();
        prevCameraPos = new Vector3f((float) (camPos.x % 30000.0), (float) (camPos.y % 30000.0), (float) (camPos.z % 30000.0));

        MotionBlurShaderManager.renderMotionBlur(allocator);
    }
}
