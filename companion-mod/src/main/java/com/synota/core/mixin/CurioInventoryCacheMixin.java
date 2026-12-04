package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioCacheHolder;
import com.synota.core.perf.SynotaCurioSnapshot;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Attaches a persistent, revision-invalidated O(1) lookup snapshot directly to
 * {@code CurioInventory} (which persists on the {@link LivingEntity} attachment across
 * every freshly allocated {@code CurioInventoryCapability}).
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.capability.CurioInventory", remap = false)
public abstract class CurioInventoryCacheMixin implements SynotaCurioCacheHolder {
    @Shadow
    Map<String, ?> curios;

    @Shadow
    boolean markDeserialized;

    @Unique
    private volatile SynotaCurioSnapshot synota$cachedSnapshot;

    @Unique
    private volatile int synota$revision;

    @Override
    public SynotaCurioSnapshot synota$getOrBuildSnapshot(LivingEntity wearer) {
        long gameTime = (wearer != null && wearer.level() != null) ? wearer.level().getGameTime() : 0L;
        SynotaCurioSnapshot snap = this.synota$cachedSnapshot;
        if (snap != null && snap.isValidForTick(gameTime)) {
            return snap;
        }
        int revBefore = this.synota$revision;
        SynotaCurioSnapshot built = SynotaCurioSnapshot.build(this, wearer, this.curios);
        if (built != null && this.synota$revision == revBefore) {
            this.synota$cachedSnapshot = built;
        }
        return built;
    }

    @Override
    public void synota$invalidateCurioCache() {
        this.synota$revision++;
        this.synota$cachedSnapshot = null;
    }

    @Override
    public boolean synota$isMarkDeserialized() {
        return this.markDeserialized;
    }

    @Override
    public Map<String, ?> synota$getRawCuriosMap() {
        return this.curios;
    }

    @Inject(method = "init(Ltop/theillusivec4/curios/api/type/capability/ICuriosItemHandler;)V", at = @At("TAIL"), require = 0)
    private void synota$onInit(@Coerce Object curiosItemHandler, CallbackInfo ci) {
        this.synota$invalidateCurioCache();
    }

    @Inject(method = "replace(Ljava/util/Map;)V", at = @At("TAIL"), require = 0)
    private void synota$onReplace(Map<?, ?> curios, CallbackInfo ci) {
        this.synota$invalidateCurioCache();
    }

    @Inject(method = "deserializeNBT(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), require = 0)
    private void synota$onDeserialize(HolderLookup.Provider provider, CompoundTag nbt, CallbackInfo ci) {
        this.synota$invalidateCurioCache();
    }
}
