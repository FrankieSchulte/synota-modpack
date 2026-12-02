package com.synota.oracle.compat;

import com.synota.oracle.entity.VerityEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.Identifiers;
import snownee.jade.api.WailaPlugin;

/**
 * Optional Jade plugin replacing Verity's numeric health line with an infinite HP indicator ({@code ∞ / ∞}).
 *
 * <p>Loaded exclusively by Jade via {@link WailaPlugin}; never referenced directly by {@code synota_oracle},
 * so servers and clients without Jade stay completely unaffected.
 */
@WailaPlugin
public final class VerityJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback((tooltip, accessor) -> {
            if (accessor instanceof EntityAccessor entityAccessor
                    && entityAccessor.getEntity() instanceof VerityEntity) {
                tooltip.remove(Identifiers.MC_ENTITY_HEALTH);
                int insertIndex = Math.min(1, tooltip.size());
                tooltip.add(insertIndex, VerityUnlimitedHealthElement.create());
            }
        });
    }
}
