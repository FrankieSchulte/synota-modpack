package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModList;

import java.util.List;

/**
 * Registers IGNORESERVERONLY DisplayTest on known client-only mods whose authors
 * omitted displayTest="IGNORE_ALL_VERSION" in mods.toml, eliminating the cosmetic
 * red "Incompatible FML modded server" X on the Multiplayer server list.
 */
public final class ClientModListDisplayTestFix {
    private static final List<String> CLIENT_ONLY_MOD_IDS = List.of(
            "auroras",
            "searchables",
            "fabric_api_base",
            "undertale_death_screen",
            "atmospherics",
            "visuality",
            "explosiveenhancement",
            "sodiumoptionsapi",
            "sodiumdynamiclights",
            "culllessleaves",
            "badoptimizations"
    );

    private ClientModListDisplayTestFix() {
    }

    public static void apply() {
        int patched = 0;
        for (String modId : CLIENT_ONLY_MOD_IDS) {
            var opt = ModList.get().getModContainerById(modId);
            if (opt.isPresent()) {
                opt.get().registerExtensionPoint(
                        IExtensionPoint.DisplayTest.class,
                        () -> new IExtensionPoint.DisplayTest(
                                () -> IExtensionPoint.DisplayTest.IGNORESERVERONLY,
                                (remote, isServer) -> true
                        )
                );
                patched++;
            }
        }
        if (patched > 0) {
            SynotaCore.LOGGER.info("[Synota] Marked {} client-only mods as IGNORESERVERONLY for clean server-list compatibility.", patched);
        }
    }
}
