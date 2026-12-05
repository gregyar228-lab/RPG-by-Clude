package com.rpgmod.registry;

import com.rpgmod.RpgMod;
import com.rpgmod.item.RpgItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RpgMod.MODID);

    public static final RegistryObject<Item> RPG = ITEMS.register("rpg",
            () -> new RpgItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> ROCKET = ITEMS.register("rocket",
            () -> new Item(new Item.Properties().stacksTo(16)));
}
