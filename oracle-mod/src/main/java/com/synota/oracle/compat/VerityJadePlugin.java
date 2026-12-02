package com.synota.oracle.compat;

import com.synota.oracle.entity.VerityEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;

/**
 * Optional Jade 15 (NeoForge 1.21.1) plugin replacing Verity's numeric health line with an infinite HP indicator ({@code ∞ / ∞}).
 *
 * <p>Loaded exclusively by Jade via {@link WailaPlugin}; never referenced directly by {@code synota_oracle},
 * so servers and clients without Jade stay completely unaffected.
 */
@WailaPlugin
public final class VerityJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback((box, accessor) -> {
            if (accessor instanceof EntityAccessor entityAccessor
                    && entityAccessor.getEntity() instanceof VerityEntity) {
                ITooltip tooltip = box.getTooltip();
                tooltip.remove(JadeIds.MC_ENTITY_HEALTH);
                int insertIndex = Math.min(1, tooltip.size());
                tooltip.add(insertIndex, VerityUnlimitedHealthElement.create());
            }
        });
    }
}
