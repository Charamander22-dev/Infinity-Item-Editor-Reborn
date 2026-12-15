package infinityitemeditor;

import infinityitemeditor.collection.Heads;
import infinityitemeditor.config.Config;
import infinityitemeditor.tabs.ModTabs;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InfinityItemEditor implements ClientModInitializer {
    public static final String MODID = "infinityitemeditor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    @Override
    public void onInitializeClient() {
        Config.load();
        ModTabs.register();
        infinityitemeditor.render.ArmorStandRendering.register();
        ClientEvents.register();
        if (Config.get().headTabsEnabled) Heads.loadAll();
        infinityitemeditor.debug.SmokeTest.registerIfEnabled();
    }
}
