package com.rpgmod.registry;

import com.rpgmod.RpgMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, RpgMod.MODID);

    public static final RegistryObject<SoundEvent> RPG_LAUNCH = register("rpg_launch", 90.0F);
    public static final RegistryObject<SoundEvent> RPG_RELOAD = register("rpg_reload", 24.0F);
    public static final RegistryObject<SoundEvent> RPG_EMPTY = register("rpg_empty", 16.0F);

    private static RegistryObject<SoundEvent> register(String name, float range) {
        return SOUNDS.register(name,
                () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(RpgMod.MODID, name), range));
    }
}
