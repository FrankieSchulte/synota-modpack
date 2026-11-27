package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Mario64Mod.MOD_ID);

    public static final RegistryObject<SoundEvent> PIPE_WARP = register("pipe_warp");
    public static final RegistryObject<SoundEvent> PAINTING_SPLASH = register("painting_splash");
    public static final RegistryObject<SoundEvent> JUMP_1 = register("jump_1");
    public static final RegistryObject<SoundEvent> JUMP_2 = register("jump_2");
    public static final RegistryObject<SoundEvent> JUMP_3 = register("jump_3");
    public static final RegistryObject<SoundEvent> LONG_JUMP = register("long_jump");
    public static final RegistryObject<SoundEvent> GROUND_POUND_SPIN = register("ground_pound_spin");
    public static final RegistryObject<SoundEvent> GROUND_POUND_THUD = register("ground_pound_thud");
    public static final RegistryObject<SoundEvent> WALL_KICK = register("wall_kick");
    public static final RegistryObject<SoundEvent> COIN_YELLOW = register("coin_yellow");
    public static final RegistryObject<SoundEvent> COIN_RED = register("coin_red");
    public static final RegistryObject<SoundEvent> STAR_FANFARE = register("star_fanfare");
    public static final RegistryObject<SoundEvent> STAR_SPAWN = register("star_spawn");
    public static final RegistryObject<SoundEvent> CANNON_FIRE = register("cannon_fire");
    public static final RegistryObject<SoundEvent> GOOMBA_STOMP = register("goomba_stomp");
    public static final RegistryObject<SoundEvent> CHOMP_BARK = register("chomp_bark");
    public static final RegistryObject<SoundEvent> LAKITU_RESCUE = register("lakitu_rescue");
    public static final RegistryObject<SoundEvent> STAR_DOOR_CHIME = register("star_door_chime");

    private ModSounds() {}

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
