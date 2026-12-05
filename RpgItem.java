package com.rpgmod.item;

import com.rpgmod.client.RpgClientState;
import com.rpgmod.entity.RocketEntity;
import com.rpgmod.network.AimTracker;
import com.rpgmod.registry.ModItems;
import com.rpgmod.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * RPG-7 grenade launcher.
 * - Left mouse button (hold): aim down the sights (see AimEvents).
 * - Right mouse button: fire one rocket. Three rockets fit into the launcher.
 * - R: reload. The rockets are loaded one by one (1.2 seconds each) from the inventory.
 * - The rocket explodes when it hits something. Standing right behind the launcher is dangerous.
 */
public class RpgItem extends Item {
    public static final int MAGAZINE_SIZE = 3;
    public static final int TICKS_PER_ROCKET = 24;
    /** Time between two shots. */
    private static final int COOLDOWN_TICKS = 30;

    private static final String TAG_AMMO = "Ammo";
    private static final String TAG_RELOAD = "Reload";
    private static final String TAG_RELOAD_TOTAL = "ReloadTotal";

    public RpgItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------
    // NBT state
    // ------------------------------------------------------------------

    /** A launcher that has never been touched comes fully loaded. */
    public static int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_AMMO)) {
            return MAGAZINE_SIZE;
        }
        return tag.getInt(TAG_AMMO);
    }

    private static void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt(TAG_AMMO, Mth.clamp(ammo, 0, MAGAZINE_SIZE));
    }

    public static int getReloadTicks(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG_RELOAD);
    }

    public static int getReloadTotal(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : Math.max(1, tag.getInt(TAG_RELOAD_TOTAL));
    }

    public static boolean isReloading(ItemStack stack) {
        return getReloadTicks(stack) > 0;
    }

    private static void setReloadTicks(ItemStack stack, int ticks) {
        stack.getOrCreateTag().putInt(TAG_RELOAD, ticks);
    }

    // ------------------------------------------------------------------
    // Firing
    // ------------------------------------------------------------------

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isReloading(stack)) {
            return InteractionResultHolder.fail(stack);
        }
        if (getAmmo(stack) <= 0) {
            if (!level.isClientSide) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.RPG_EMPTY.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            return InteractionResultHolder.fail(stack);
        }

        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        if (level.isClientSide) {
            // Kick on the shooter's client (the client owns the camera).
            RpgClientState.onShot(player);
        } else {
            setAmmo(stack, getAmmo(stack) - 1);
            fireRocket((ServerLevel) level, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void fireRocket(ServerLevel level, Player player) {
        double spread = AimTracker.isAiming(player) ? 0.002D : 0.015D;
        if (player.getDeltaMovement().horizontalDistanceSqr() > 0.004D) {
            spread *= 2.0D;
        }
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(
                look.x + level.random.nextGaussian() * spread,
                look.y + level.random.nextGaussian() * spread,
                look.z + level.random.nextGaussian() * spread).normalize();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        Vec3 start = player.getEyePosition().add(look.scale(1.0D)).add(right.scale(0.2D)).add(0.0D, -0.2D, 0.0D);

        RocketEntity rocket = new RocketEntity(level, player);
        rocket.setPos(start.x, start.y, start.z);
        rocket.launch(dir);
        level.addFreshEntity(rocket);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.RPG_LAUNCH.get(), SoundSource.PLAYERS, 3.0F, 0.95F + level.random.nextFloat() * 0.1F);

        // Back-blast: fire and smoke behind the launcher, hurts everything standing there.
        Vec3 back = look.scale(-1.0D);
        Vec3 blastCenter = player.getEyePosition().add(back.scale(1.6D));
        level.sendParticles(ParticleTypes.LARGE_SMOKE, blastCenter.x, blastCenter.y - 0.2D, blastCenter.z,
                18, 0.3D, 0.2D, 0.3D, 0.04D);
        level.sendParticles(ParticleTypes.FLAME, blastCenter.x, blastCenter.y - 0.2D, blastCenter.z,
                10, 0.2D, 0.15D, 0.2D, 0.06D);
        level.sendParticles(ParticleTypes.CLOUD, start.x, start.y, start.z, 8, 0.15D, 0.15D, 0.15D, 0.05D);
        AABB blast = new AABB(blastCenter, blastCenter).inflate(1.4D);
        for (Entity e : level.getEntities(player, blast)) {
            if (e instanceof LivingEntity living) {
                living.hurt(level.damageSources().playerAttack(player), 8.0F);
                living.setSecondsOnFire(3);
            }
        }
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    // ------------------------------------------------------------------
    // Reloading (called by the R key packet)
    // ------------------------------------------------------------------

    public void startReload(ServerPlayer player, ItemStack stack) {
        if (isReloading(stack) || getAmmo(stack) >= MAGAZINE_SIZE) {
            return;
        }
        int missing = MAGAZINE_SIZE - getAmmo(stack);
        int available = player.getAbilities().instabuild ? missing : countRockets(player);
        int count = Math.min(missing, available);
        if (count <= 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.RPG_EMPTY.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
            return;
        }
        setReloadTicks(stack, count * TICKS_PER_ROCKET);
        stack.getOrCreateTag().putInt(TAG_RELOAD_TOTAL, count * TICKS_PER_ROCKET);
        playReloadSound(player);
    }

    private static void playReloadSound(Player player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.RPG_RELOAD.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !isReloading(stack) || !(entity instanceof ServerPlayer player)) {
            return;
        }
        // Switching to another slot cancels the reload.
        if (!selected) {
            setReloadTicks(stack, 0);
            return;
        }
        int left = getReloadTicks(stack) - 1;
        setReloadTicks(stack, left);
        if (left % TICKS_PER_ROCKET == 0) {
            // One more rocket slides into the tube.
            if (player.getAbilities().instabuild || takeRocket(player)) {
                setAmmo(stack, getAmmo(stack) + 1);
            } else {
                setReloadTicks(stack, 0);
                return;
            }
            if (left > 0) {
                playReloadSound(player);
            }
        }
    }

    public static int countRockets(Player player) {
        int total = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.ROCKET.get())) {
                total += s.getCount();
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(ModItems.ROCKET.get())) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static boolean takeRocket(Player player) {
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.ROCKET.get())) {
                s.shrink(1);
                return true;
            }
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(ModItems.ROCKET.get())) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Ammo bar and animation behaviour
    // ------------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (isReloading(stack)) {
            return Math.round(13.0F * (1.0F - getReloadTicks(stack) / (float) getReloadTotal(stack)));
        }
        return Math.round(13.0F * getAmmo(stack) / (float) MAGAZINE_SIZE);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (isReloading(stack)) {
            return 0xFFD040;
        }
        return getAmmo(stack) <= 0 ? 0xE04030 : 0xE8A33A;
    }

    /** Ammo changes with every shot; this must not replay the "item swapped" animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
