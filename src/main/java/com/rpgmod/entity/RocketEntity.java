package com.rpgmod.entity;

import com.rpgmod.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The rocket: flies straight, speeds up in the first moments, leaves a trail of fire and smoke and
 * explodes when it touches a block or an entity (or after 8 seconds).
 */
public class RocketEntity extends Projectile {
    private static final float START_SPEED = 0.9F;
    private static final float MAX_SPEED = 2.6F;
    private static final float ACCELERATION = 0.22F;
    private static final int MAX_LIFE_TICKS = 160;
    private static final float EXPLOSION_POWER = 3.6F;

    public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public RocketEntity(Level level, Entity owner) {
        this(ModEntities.ROCKET.get(), level);
        this.setOwner(owner);
    }

    /** Sets the flight direction (normalized) and the rotation of the model. */
    public void launch(Vec3 direction) {
        Vec3 dir = direction.normalize();
        this.setDeltaMovement(dir.scale(START_SPEED));
        double horizontal = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        this.setYRot((float) (Math.atan2(dir.x, dir.z) * (180.0D / Math.PI)));
        this.setXRot((float) (Math.atan2(dir.y, horizontal) * (180.0D / Math.PI)));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 motion = this.getDeltaMovement();
        double speed = motion.length();
        if (speed < MAX_SPEED && speed > 1.0E-4D) {
            motion = motion.scale(Math.min(MAX_SPEED, speed + ACCELERATION) / speed);
            this.setDeltaMovement(motion);
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !this.level().isClientSide) {
            this.explodeAt(hit.getLocation());
            return;
        }

        Vec3 pos = this.position();
        this.setPos(pos.x + motion.x, pos.y + motion.y, pos.z + motion.z);
        ProjectileUtil.rotateTowardsMovement(this, 1.0F);

        if (this.level().isClientSide) {
            // Exhaust: fire right behind, smoke along the way (several puffs per tick, the rocket is fast).
            Vec3 back = motion.normalize().scale(-1.0D);
            for (int i = 0; i < 4; i++) {
                double f = i / 4.0D;
                double x = pos.x + back.x * 0.9D - motion.x * f;
                double y = pos.y + back.y * 0.9D - motion.y * f;
                double z = pos.z + back.z * 0.9D - motion.z * f;
                this.level().addParticle(ParticleTypes.FLAME, x, y, z, back.x * 0.05D, back.y * 0.05D, back.z * 0.05D);
                this.level().addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0.0D, 0.01D, 0.0D);
            }
        } else if (this.tickCount > MAX_LIFE_TICKS) {
            this.explodeAt(this.position());
        }
    }

    private void explodeAt(Vec3 where) {
        if (this.level().isClientSide) {
            return;
        }
        this.level().explode(this.getOwner(), where.x, where.y, where.z, EXPLOSION_POWER,
                Level.ExplosionInteraction.TNT);
        this.discard();
    }
}
