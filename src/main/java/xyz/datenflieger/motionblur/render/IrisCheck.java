package xyz.datenflieger.motionblur.render;

import net.fabricmc.loader.api.FabricLoader;

public class IrisCheck {

    public static boolean checkIrisShaders() {
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object irisApi = irisApiClass.getMethod("getInstance").invoke(null);
            Object inUse = irisApiClass.getMethod("isShaderPackInUse").invoke(irisApi);
            return inUse instanceof Boolean inUseBool && inUseBool;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean checkIrisShouldDisable() {
        return !(FabricLoader.getInstance().isModLoaded("iris") && checkIrisShaders());
    }
}
