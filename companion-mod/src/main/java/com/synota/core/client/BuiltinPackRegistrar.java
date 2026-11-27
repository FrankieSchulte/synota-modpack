package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.resource.PathPackResources;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Registers Synota Core's built-in Terraria Coin sprites, Silver/Platinum naming, and
 * Terramity-style Frontier Guild custom item models/art at fixed TOP client resource
 * priority so it overrides Lightman's Currency defaults and KubeJS's generated item
 * models cleanly without touching pack/kubejs/**.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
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
        Pack.ResourcesSupplier supplier = id -> new PathPackResources(id, true, resourcePath);

        event.addRepositorySource(consumer -> {
            Pack.Info info = Pack.readPackInfo(packId, supplier);
            if (info == null) return;
            // fixedPosition=true + Position.TOP with ID sorting before "kubejs" guarantees this
            // built-in pack remains at the very top over both Lightman's Currency and KubeJS assets.
            Pack pack = Pack.create(
                    packId,
                    Component.translatable("synota_core.pack.terraria_coins"),
                    true,
                    supplier,
                    info,
                    PackType.CLIENT_RESOURCES,
                    Pack.Position.TOP,
                    true,
                    PackSource.BUILT_IN
            );
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }
}
