package xyz.datenflieger.motionblur;


import xyz.datenflieger.motionblur.feature.modules.ExampleModule;
import com.dwarslooper.cactus.client.addon.v2.ICactusAddon;
import com.dwarslooper.cactus.client.addon.v2.RegistryBus;
import com.dwarslooper.cactus.client.feature.module.Module;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MotionblurMain implements ICactusAddon {

	public static final Logger LOGGER = LoggerFactory.getLogger("Cactus Motion Blur");

	@Override
	public void onInitialize(RegistryBus registryBus) {
		// This is called when the addon is initialized. It provides a RegistryBus
		// which will be used to register new features and content

		LOGGER.info("Hello, Cactus!");
		registryBus.register(Module.class, ctx -> new ExampleModule());

		LOGGER.info("Motionblur Addon successfully loaded!");
	}

	@Override
	public void onLoadComplete() {
		// This is called when Cactus is fully done initializing
		// This does not mean the game has completely loaded yet
	}

	@Override
	public void onShutdown() {
		// This is called when the client is shutting down
	}
}