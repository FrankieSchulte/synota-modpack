package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforgespi.locating.IModFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Registers Synota Core's built-in Terraria Coin sprites, Silver/Platinum naming, and
 * Terramity-style Frontier Guild custom item models/art at fixed TOP client resource
 * priority so it overrides Lightman's Currency defaults and KubeJS's generated item
 * models cleanly without touching pack/kubejs/**.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class BuiltinPackRegistrar {
    private BuiltinPackRegistrar() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;

        var modFileInfo = ModList.get().getModFileById(SynotaCore.MOD_ID);
        if (modFileInfo == null) return;
        IModFile modFile = modFileInfo.getFile();
        Path resourcePath = modFile.findResource("resourcepacks/synota_terraria_coins");
        if (!Files.exists(resourcePath)) return;

        String packId = "builtin/" + SynotaCore.MOD_ID + "_terraria_coins";
        PackLocationInfo locationInfo = new PackLocationInfo(
                packId,
                Component.translatable("synota_core.pack.terraria_coins"),
                PackSource.BUILT_IN,
                Optional.empty()
        );
        Pack.ResourcesSupplier supplier = new PathPackResources.PathResourcesSupplier(resourcePath);
        PackSelectionConfig selectionConfig = new PackSelectionConfig(true, Pack.Position.TOP, true);

        event.addRepositorySource(consumer -> {
            Pack pack = Pack.readMetaAndCreate(
                    locationInfo,
                    supplier,
                    PackType.CLIENT_RESOURCES,
                    selectionConfig
            );
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }
}
