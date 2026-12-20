package infinityitemeditor;

import infinityitemeditor.collection.Heads;
import infinityitemeditor.compat.LoaderPlatform;
import infinityitemeditor.config.Config;
import infinityitemeditor.tabs.ModTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(InfinityItemEditor.MODID)
public class InfinityItemEditor {
    public static final String MODID = "infinityitemeditor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public InfinityItemEditor(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        LoaderPlatform.init(context);
        Config.load();
        ModTabs.register();
        infinityitemeditor.render.ArmorStandRendering.register();
        ClientEvents.register();
        if (Config.get().headTabsEnabled) Heads.loadAll();
        infinityitemeditor.debug.SmokeTest.registerIfEnabled();
    }
}
