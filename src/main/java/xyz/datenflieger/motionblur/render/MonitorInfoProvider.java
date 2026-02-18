package xyz.datenflieger.motionblur.render;

import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

public class MonitorInfoProvider {

    private static long lastMonitorHandle = 0;
    private static int lastRefreshRate = 60;
    private static long lastCheckTime = 0;
    private static final long CHECK_INTERVAL_NS = 1_000_000_000L;

    public static void updateDisplayInfo() {
        long now = System.nanoTime();
        if(now - lastCheckTime < CHECK_INTERVAL_NS) {
            return;
        }
        lastCheckTime = now;

        Minecraft client = Minecraft.getInstance();
        if(client == null || client.getWindow() == null) {
            return;
        }

        long window = client.getWindow().handle();
        long monitor = GLFW.glfwGetWindowMonitor(window);
        if(monitor == 0) {
            monitor = getMonitorFromWindowPosition(window, client.getWindow().getWidth(), client.getWindow().getHeight());
        }

        if(monitor != lastMonitorHandle) {
            lastRefreshRate = detectRefreshRateFromMonitor(monitor);
            lastMonitorHandle = monitor;
        }
    }

    public static int getRefreshRate() {
        return lastRefreshRate;
    }

    private static long getMonitorFromWindowPosition(long window, int windowWidth, int windowHeight) {
        int[] winX = new int[1];
        int[] winY = new int[1];
        GLFW.glfwGetWindowPos(window, winX, winY);

        int centerX = winX[0] + windowWidth / 2;
        int centerY = winY[0] + windowHeight / 2;

        long monitorResult = GLFW.glfwGetPrimaryMonitor();
        PointerBuffer monitors = GLFW.glfwGetMonitors();
        if(monitors != null) {
            for(int i = 0; i < monitors.limit(); i++) {
                long monitor = monitors.get(i);
                int[] monitorX = new int[1];
                int[] monitorY = new int[1];
                GLFW.glfwGetMonitorPos(monitor, monitorX, monitorY);
                GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
                if(mode == null) {
                    continue;
                }

                int monitorWidth = mode.width();
                int monitorHeight = mode.height();
                if(centerX >= monitorX[0] && centerX < monitorX[0] + monitorWidth && centerY >= monitorY[0] && centerY < monitorY[0] + monitorHeight) {
                    monitorResult = monitor;
                    break;
                }
            }
        }

        return monitorResult;
    }

    private static int detectRefreshRateFromMonitor(long monitor) {
        GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
        return mode != null ? mode.refreshRate() : 60;
    }
}
