package xyz.datenflieger.motionblur.feature.modules;

import com.dwarslooper.cactus.client.feature.module.Module;
import com.dwarslooper.cactus.client.feature.module.ModuleManager;
import com.dwarslooper.cactus.client.systems.config.settings.impl.BooleanSetting;
import com.dwarslooper.cactus.client.systems.config.settings.impl.EnumSetting;
import com.dwarslooper.cactus.client.systems.config.settings.impl.IntegerSetting;
import com.dwarslooper.cactus.client.systems.config.settings.impl.Setting;
import xyz.datenflieger.motionblur.render.MotionBlurShaderManager;

public class MotionBlurModule extends Module {

    public static final float STRENGTH_SCALE = 100.0F;

    public enum BlurAlgorithm {
        Backwards,
        Centered
    }

    private static MotionBlurModule instance;

    public final Setting<Boolean> refreshRateScaling = mainGroup.add(new BooleanSetting("refreshRateScaling", true));
    public final Setting<Boolean> depthBlur = mainGroup.add(new BooleanSetting("depthBlur", true));
    public final Setting<Integer> motionBlurStrength = mainGroup.add(new IntegerSetting("motionBlurStrength", 100).setMin(-100000).setMax(100000));
    public final Setting<BlurAlgorithm> blurAlgorithm = mainGroup.add(new EnumSetting<>("blurAlgorithm", BlurAlgorithm.Centered));

    public MotionBlurModule() {
        super("motion_blur", ModuleManager.CATEGORY_RENDERING, new Options().set(Flag.HUD_LISTED, false));
        instance = this;
    }

    @Override
    public void onDisable() {
        MotionBlurShaderManager.onModuleDisabled();
    }

    public static MotionBlurModule get() {
        return instance;
    }

    public float getScaledMotionBlurStrength() {
        return motionBlurStrength.get() / STRENGTH_SCALE;
    }
}
