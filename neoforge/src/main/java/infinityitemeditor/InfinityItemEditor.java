package infinityitemeditor;

import infinityitemeditor.collection.Heads;
import infinityitemeditor.compat.LoaderPlatform;
import infinityitemeditor.config.Config;
import infinityitemeditor.tabs.ModTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(value = InfinityItemEditor.MODID, dist = Dist.CLIENT)
public class InfinityItemEditor {
    public static final String MODID = "infinityitemeditor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public InfinityItemEditor(IEventBus modBus) {
        LoaderPlatform.init(modBus);
        Config.load();
        ModTabs.register();
        infinityitemeditor.render.ArmorStandRendering.register();
        ClientEvents.register();
        if (Config.get().headTabsEnabled) Heads.loadAll();
        infinityitemeditor.debug.SmokeTest.registerIfEnabled();
    }
}
