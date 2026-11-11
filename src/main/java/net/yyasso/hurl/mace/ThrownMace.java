package net.yyasso.hurl.mace;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.yyasso.hurl.Hurl;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

public class ThrownMace extends AbstractArrow {
    public static final float MACE_HEIGHT = 0.55F;
    public static final float MACE_WIDTH = 0.55F;
    static final byte MAX_PIERCE_ENTITIES = 22;

    private static final EntityDataAccessor<Byte> ID_LOYALTY = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ID_FIRE_ASPECT = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ID_WIND_BURSTS = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> ID_FOIL = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> lastPeak = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> PIERCE_LEVEL = SynchedEntityData.defineId(ThrownMace.class, EntityDataSerializers.BYTE);
    private final Supplier<Byte> defaultWindBurstsSupplier = () -> (byte) 0;

    @Nullable
    private IntOpenHashSet piercingIgnoreEntityIds;

    public boolean dealtDamage = false;
    public int returnTimer;

    public ThrownMace(final EntityType<ThrownMace> entityType, final Level level) {
        super(entityType, level);
    }

    public ThrownMace(Level world, LivingEntity owner, ItemStack maceItem) {
        super(Hurl.MACE_ENTITY_TYPE.get(), owner, world, maceItem, null);
        this.entityData.set(ID_LOYALTY, this.getLoyalty(maceItem));
        this.entityData.set(ID_FIRE_ASPECT, this.getFireAspect(maceItem));
        this.entityData.set(ID_WIND_BURSTS, this.getWindBurstLevel(maceItem));
        this.entityData.set(ID_FOIL, maceItem.hasFoil());
        this.setPeak();
        this.ignite();
        this.setPierceLevel(MAX_PIERCE_ENTITIES);
    }

    public ThrownMace(Level world, double x, double y, double z, ItemStack maceItem) {
        super(Hurl.MACE_ENTITY_TYPE.get(), x, y, z, world, maceItem, null);
        this.entityData.set(ID_LOYALTY, this.getLoyalty(maceItem));
        this.entityData.set(ID_FIRE_ASPECT, this.getFireAspect(maceItem));
        this.entityData.set(ID_WIND_BURSTS, this.getWindBurstLevel(maceItem));
        this.entityData.set(ID_FOIL, maceItem.hasFoil());
        this.setPeak();
        this.ignite();
        this.setPierceLevel(MAX_PIERCE_ENTITIES);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.@NotNull Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(ID_LOYALTY, (byte)0);
        entityData.define(ID_FIRE_ASPECT, (byte)0);
        entityData.define(ID_WIND_BURSTS, (byte)0);
        entityData.define(lastPeak, (float) 0);
        entityData.define(ID_FOIL, false);
        entityData.define(PIERCE_LEVEL, (byte)0);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag view) {
        super.readAdditionalSaveData(view);
        this.entityData.set(lastPeak, view.getFloat("LastPeak"));
        // this.entityData.set(lastPeak, view.read("LastPeak", Codec.FLOAT).orElseGet(() -> (float) this.position().y()));
        this.dealtDamage = view.getBoolean("DealtDamage");
        // this.dealtDamage = view.getBooleanOr("DealtDamage", false);
        this.entityData.set(ID_WIND_BURSTS, view.getByte("WindBursts"));
        //this.entityData.set(ID_WIND_BURSTS, view.read("WindBursts", Codec.BYTE).orElseGet(defaultWindBurstsSupplier));
        this.entityData.set(ID_LOYALTY, this.getLoyalty(this.getPickupItemStackOrigin()));
        this.entityData.set(ID_FIRE_ASPECT, this.getFireAspect(this.getPickupItemStackOrigin()));
        this.setPierceLevel(view.getByte("PierceLevel"));
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag view) {
        super.addAdditionalSaveData(view);
        view.putFloat("LastPeak", this.entityData.get(lastPeak));
        view.putByte("WindBursts", this.getWindBursts());
        view.putBoolean("DealtDamage", this.dealtDamage);
        view.putByte("PierceLevel", this.getPierceLevel());
    }

    public void setPeak() {
        setPeak((float) this.position().y());
    }

    public void setPeak(float val) {
        this.entityData.set(lastPeak, val);
    }

    public float getFallDistance() {
        return (this.entityData.get(lastPeak) - (float) this.position().y());
    }

    public boolean doMaceSmash() {
        return this.getFallDistance() > 8 && this.getDeltaMovement().y < -0.3;
    }

    public void hasImpulse() {
        this.entityData.set(ID_FOIL, this.getWeaponItem().hasFoil());
        this.hasImpulse = true;
        //this.syncPacketPositionCodec(this.position().x(), this.position().y(), this.position().z());
    }

    @Override
    public void tick() {
        if (this.hasImpulse) {
            this.hasImpulse = false;
        }
        if (this.inGround || this.isNoPhysics()) {
            this.setPeak();
        } else {
            if (this.getDeltaMovement().y > 0 || (this.getDeltaMovement().y > -0.5 && this.isInWater())) { // Maybe this should be isInLiquid ????
                this.setPeak();
            }
        }

        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }

        Entity currentOwner = this.getOwner();
        int loyaltyVal = this.entityData.get(ID_LOYALTY);
        if (loyaltyVal > 0 && ( (this.dealtDamage && this.getWindBursts() == 0) || this.isNoPhysics()) && currentOwner != null ) {
            if (!this.isAcceptibleReturnOwner()) {
                if (!this.level().isClientSide && this.pickup == Pickup.ALLOWED) {
                    this.spawnAtLocation(this.getPickupItem(), 0.1F);
                }

                this.discard();
            } else {
                this.setNoPhysics(true);
                Vec3 vec3d = currentOwner.getEyePosition().subtract(this.position());
                this.setPosRaw(this.getX(), this.getY() + vec3d.y * 0.015 * loyaltyVal, this.getZ());
                if (this.level().isClientSide) {
                    this.yOld = this.getY();
                }

                double d = 0.05 * loyaltyVal;
                this.setDeltaMovement(this.getDeltaMovement().scale(0.95).add(vec3d.normalize().scale(d)));
                if (this.returnTimer == 0) {
                    this.playSound(SoundEvents.TRIDENT_RETURN, 10.0F, 0.9F);
                }

                ++this.returnTimer;
            }
        }

        if (this.getDeltaMovement().y() < 0.0 && this.getDeltaMovement().y() > -0.7 && getWindBursts() > 0) {
            tryWindBurstSkip();
        }

        super.tick();
        if (this.isInWater()) { this.setDeltaMovement(this.getDeltaMovement().multiply(1, 1.15F, 1)); }
    }

    public boolean isAcceptibleReturnOwner() {
        Entity currentOwner = this.getOwner();
        if (currentOwner != null && currentOwner.isAlive()) {
            return !(currentOwner instanceof ServerPlayer) || !currentOwner.isSpectator();
        } else {
            return false;
        }
    }

    public boolean isFoil() {
        return this.entityData.get(ID_FOIL);
    }

    @Override
    protected EntityHitResult findHitEntity(@NotNull Vec3 currentPosition, @NotNull Vec3 nextPosition) {
        return ProjectileUtil.getEntityHitResult(this.level(), this, currentPosition, nextPosition, this.getBoundingBox().expandTowards(this.getDeltaMovement()).inflate(1.0F), this::canHitEntity);
    }

    @Override
    protected boolean canHitEntity(@NotNull Entity target) {
        return
                super.canHitEntity(target)
                        && (this.piercingIgnoreEntityIds == null || !this.piercingIgnoreEntityIds.contains(target.getId()))
                        && !this.isNoPhysics()
                        && !(target == this.getOwner() && this.tickCount < 20);
    }

    private void resetPiercedEntities() {
        if (this.piercingIgnoreEntityIds != null) {
            this.piercingIgnoreEntityIds.clear();
        }
    }

    private void resetPiercedEntitiesException(int exceptionHash) {
        if (this.piercingIgnoreEntityIds != null) {
            this.piercingIgnoreEntityIds.retainAll(IntSets.singleton(exceptionHash));
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        Entity hitEntity = entityHitResult.getEntity();
        Vec3 entityCenter = hitEntity.getBoundingBox().getCenter();
        Entity thrower = this.getOwner();

        float f = 5.0F;
        DamageSource damageSource;
        if (this.doMaceSmash()) {
            damageSource = this.damageSources().source(Hurl.FALLING_MACE_DAMAGE, this, thrower == null ? this : thrower);
        } else {
            damageSource = this.damageSources().thrown(this, thrower);
        }

        if (this.getFallDistance() > 5.0 && this.getDeltaMovement().y() < -0.2) {
            double fDis = this.getFallDistance();

            double g;
            if (fDis <= 15.0) {
                g = f + 2.0 * (fDis - 5);
            } else {
                g = 25.0 + fDis - 15;
            }

            if (this.level() instanceof ServerLevel serverWorld) {
                f = (float)(g + EnchantmentHelper.modifyFallBasedDamage(serverWorld, this.getWeaponItem(), hitEntity, damageSource, 0.0F) * fDis * 0.4);
                f = EnchantmentHelper.modifyDamage(serverWorld, this.getWeaponItem(), hitEntity, damageSource, f);
            }
        }

        if (thrower instanceof LivingEntity livingEntity1) {
            livingEntity1.setLastHurtMob(hitEntity);
        }

        if (this.getPierceLevel() > 0) {
            if (this.piercingIgnoreEntityIds == null) {
                this.piercingIgnoreEntityIds = new IntOpenHashSet(MAX_PIERCE_ENTITIES);
            }

            this.piercingIgnoreEntityIds.add(hitEntity.getId());
        }

        this.dealtDamage = true;
        if (hitEntity.hurt(damageSource, f)) {
            if (hitEntity.getType() == EntityType.ENDERMAN) {
                return;
            }

            if (this.level() instanceof ServerLevel serverWorld) {
                EnchantmentHelper.doPostAttackEffectsWithItemSource(serverWorld, hitEntity, damageSource, this.getWeaponItem());
                if (serverWorld.isThundering() && serverWorld.canSeeSky(this.blockPosition()) && this.doMaceSmash()) {
                    HurlMaceItem.trySpawnChannelingLightningBolt(this.getWeaponItem(), this.blockPosition(), this);
                }
            }

            if (this.entityData.get(ID_FIRE_ASPECT) > 0) {
                this.onFireAspectEntityHit(entityHitResult);
            }

            if (hitEntity instanceof LivingEntity livingEntity) {
                this.doKnockback(livingEntity, damageSource);
                this.doPostHurtEffects(livingEntity);
            }

            byte currentWindBursts = getWindBursts();
            if (currentWindBursts > 1) {
                this.onWindBurstEntityHit(entityHitResult);
                this.resetPiercedEntitiesException(hitEntity.getId());
            }
            if (currentWindBursts >= 1) { this.createWindBurst(); }

            double size = hitEntity.getBoundingBox().getSize();
            if (currentWindBursts <= 1 && size > 2.0F && !this.doMaceSmash()) { // Hurl.SOLID_ENTITY_TYPES.contains(hitEntity.getType())
                double x = Math.min((size - 2.0F) * 0.16 + 0.4, 0.8);
                this.bounceMace(this.position().subtract(entityCenter).normalize(), x, 0.5F);

                //this.setDeltaMovement(this.getDeltaMovement().multiply(-x, -0.2, -x));
                hasImpulse();
                this.resetPiercedEntitiesException(hitEntity.getId());
            }

            if (!this.hasImpulse) {
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.99, 1.0, 0.99));
                hasImpulse();
            }

        } else {
            this.setDeltaMovement(this.getDeltaMovement().multiply(-0.01, -0.1, -0.01));
            hasImpulse();
        }

        this.playSound(SoundEvents.MACE_SMASH_AIR, 0.84F, 1.0F);
    }

    @Override
    protected void onHitBlock(@NotNull BlockHitResult blockHitResult) {
        Level world = this.level();

        if (this.isInLiquid()) { this.entityData.set(ID_WIND_BURSTS, (byte) 0); }
        if (getWindBursts() > 1 || (getWindBursts() == 1 && blockHitResult.getDirection() != Direction.UP)) {
            this.onWindBurstBlockHit(blockHitResult);
            this.createWindBurst();
            return;
        }

        if (blockHitResult.getDirection() != Direction.UP) {
            this.onNonTopBlockHit(blockHitResult);
            this.playSound(SoundEvents.MACE_SMASH_AIR, 1.0F, 0.85F + (this.random.nextFloat() * 0.3F));
        } else {
            if (doMaceSmash()) {
                this.checkSupportingBlock(this.onGround(), this.getKnownMovement());
                if (world instanceof ServerLevel serverLevel) {
                    serverLevel.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, blockHitResult.getBlockPos(), 750);
                    HurlMaceItem.knockbackNearbyEntitiesThrown(serverLevel, this);

                }

                if (!this.dealtDamage) {
                    HurlMaceItem.trySpawnChannelingLightningBolt(this.getWeaponItem(), this.blockPosition(), this);
                }
                this.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.95F, 0.90F + (this.random.nextFloat() * 0.1F));
            } else {
                this.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.55F, 0.90F + (this.random.nextFloat() * 0.2F));
            }

            if (this.entityData.get(ID_FIRE_ASPECT) > 0 && !this.isInLiquid()) {
                this.onFireAspectBlockHit(blockHitResult);
                this.setPeak();
            }
            // Smash through glasslike blocks functionality
            // if (this.doMaceSmash() && Hurl.MACE_BREAKABLE_BLOCKS.contains( world.getBlockState(blockHitResult.getBlockPos()).getBlock() ) ) {
            //     world.destroyBlock(blockHitResult.getBlockPos(), true);
            //     this.setDeltaMovement(this.getDeltaMovement().multiply(1, 0.9, 1));
            // }

            super.onHitBlock(blockHitResult);
            this.setPierceLevel(MAX_PIERCE_ENTITIES);
            this.resetPiercedEntities();
            this.setSoundEvent(SoundEvents.EMPTY);
            if (getWindBursts() == 1) { this.createWindBurst(); }
            if (world.getBlockState(blockHitResult.getBlockPos()).getBlock() instanceof AirBlock) { this.inGround = false; }
        }
    }

    @Override
    public byte getPierceLevel() {
        return this.entityData.get(PIERCE_LEVEL);
    }

    private void setPierceLevel(byte pierceLevel) {
        this.entityData.set(PIERCE_LEVEL, pierceLevel);
    }

    protected void onNonTopBlockHit(BlockHitResult blockHitResult) {
        BlockState blockState = this.level().getBlockState(blockHitResult.getBlockPos());
        blockState.onProjectileHit(this.level(), blockState, blockHitResult, this);

        ItemStack itemStack = this.getWeaponItem();
        if (this.level() instanceof ServerLevel serverWorld && itemStack != null) {
            this.hitBlockEnchantmentEffects(serverWorld, blockHitResult, itemStack);
        }

        Direction hitSide = blockHitResult.getDirection();
        Vec3 v = this.getDeltaMovement();
        Vec3 offset = new Vec3(Math.signum(v.x), Math.signum(v.y), Math.signum(v.z));
        this.setPos(this.position().subtract(offset.scale(0.05F)));

        this.bounceMace(Vec3.atLowerCornerOf(hitSide.getNormal()), 0.6, 0.6);
    }

    protected void onWindBurstBlockHit(BlockHitResult blockHitResult) {
        BlockState blockState = this.level().getBlockState(blockHitResult.getBlockPos());
        blockState.onProjectileHit(this.level(), blockState, blockHitResult, this);

        ItemStack itemStack = this.getWeaponItem();
        if (this.level() instanceof ServerLevel serverWorld && itemStack != null) {
            this.hitBlockEnchantmentEffects(serverWorld, blockHitResult, itemStack);
        }

        Direction hitSide = blockHitResult.getDirection();
        Vec3 v = this.getDeltaMovement();
        Vec3 offset = new Vec3(Math.signum(v.x), Math.signum(v.y), Math.signum(v.z));
        this.setPos(this.position().subtract(offset.scale(0.2F)));

        this.bounceMace(Vec3.atLowerCornerOf(hitSide.getNormal()), 0.85F, this.getWindBurstBounceScaling());

        this.playSound(this.getHitGroundSoundEvent(), 1.0F, 1.2F / (this.random.nextFloat() * 0.2F + 0.9F));
        this.shakeTime = 3 * getWindBursts();
    }

    protected void tryWindBurstSkip() {
        Level world = this.level();
        Vec3 footPos = this.position();
        Vec3 headPos = this.position().add(0, MACE_HEIGHT, 0);

        if (world.getFluidState(BlockPos.containing(footPos)).getType() != Fluids.EMPTY
                && world.getFluidState(BlockPos.containing(headPos)).getType() == Fluids.EMPTY) {
            this.bounceMace(Vec3.atLowerCornerOf(Direction.UP.getNormal()), 1.01, 0.99);
            this.createSmallWindBurst();
        }
    }

    protected void onWindBurstEntityHit(EntityHitResult entityHitResult) {
        Entity entity = entityHitResult.getEntity();
        Vec3 entityCenter = entity.getBoundingBox().getCenter();

        this.bounceMace(this.position().subtract(entityCenter).normalize(), 0.85, this.getWindBurstBounceScaling());

        this.shakeTime = 3 * getWindBursts();
    }

    protected void hitBlockEnchantmentEffects(@NotNull ServerLevel level, @NotNull BlockHitResult blockHitResult, @NotNull ItemStack stack) {
        Vec3 vec3 = blockHitResult.getBlockPos().clampLocationWithin(blockHitResult.getLocation());
        EnchantmentHelper.onHitBlock(
                level,
                stack,
                this.getOwner() instanceof LivingEntity livingEntity ? livingEntity : null,
                this,
                null,
                vec3,
                level.getBlockState(blockHitResult.getBlockPos()),
                (p_348680_) -> this.kill()
        );
    }

    public @NotNull ItemStack getWeaponItem() {
        return this.getPickupItemStackOrigin();
    }

    @Override
    protected boolean tryPickup(@NotNull Player player) {
        return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
    }

    @Override
    protected @NotNull ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.MACE);
    }

    @Override
    protected @NotNull SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.EMPTY;
    }

    @Override
    public void playerTouch(@NotNull Player player) {
        if (this.ownedBy(player) || this.getOwner() == null) {
            super.playerTouch(player);
        }
    }

    public void bounceMace(Vec3 surfaceNormal, double velocityScaling) {
        bounceMace(surfaceNormal, velocityScaling, velocityScaling);
    }

    public void bounceMace(Vec3 surfaceNormal, double velocityScalingHorizontal, double velocityScalingVertical) {
        Vec3 v = this.getDeltaMovement();

        // R = V - 2 * (V ⋅ N) * N
        Vec3 r = v.subtract(surfaceNormal.scale(2 * v.dot(surfaceNormal)));


        this.setDeltaMovement(r.multiply(velocityScalingHorizontal, velocityScalingVertical, velocityScalingHorizontal));
        hasImpulse();
    }

    // Loyalty data
    private byte getLoyalty(ItemStack stack) {
        return this.level() instanceof ServerLevel serverWorld
                ? (byte) Mth.clamp(EnchantmentHelper.getTridentReturnToOwnerAcceleration(serverWorld, stack, this), 0, 127)
                : 0;
    }

    // Wind Burst Data
    private byte getWindBurstLevel(ItemStack stack) {
        return this.level() instanceof ServerLevel world
                ? (byte) stack.getEnchantmentLevel(world.registryAccess().holderOrThrow(Enchantments.WIND_BURST))
                : 0;
    }

    public byte getWindBursts() {
        return this.entityData.get(ID_WIND_BURSTS);
    }

    public float getWindBurstRadius() {
        return (getWindBursts() > 0 ? (getWindBursts() * 0.45F) + 0.8F : 0) + (this.doMaceSmash() ? 0.8F : 0);
    }

    public float getWindBurstKnockback() {
        return (getWindBursts() > 0 ? (getWindBursts() * 0.35F) + 0.6F : 0)  + (this.doMaceSmash() ? 0.2F : 0);
    }

    public float getWindBurstBounceScaling() {
        return (getWindBursts() > 0 ? 0.85F + (getWindBursts() * 0.02F) : 0) + (this.doMaceSmash() ? 0.06F : 0);
    }

    public void createWindBurst() {
        this.level().explode(
                this,
                this.damageSources().windCharge(this, (LivingEntity) this.getOwner()),
                new SimpleExplosionDamageCalculator(
                        true,
                        false,
                        Optional.of(this.getWindBurstKnockback()),
                        BuiltInRegistries.BLOCK.getTag(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(Function.identity())
                ),
                this.position().x(),
                this.position().y(),
                this.position().z(),
                this.getWindBurstRadius(),
                false,
                Level.ExplosionInteraction.TRIGGER,
                ParticleTypes.GUST_EMITTER_SMALL,
                ParticleTypes.GUST_EMITTER_LARGE,
                SoundEvents.WIND_CHARGE_BURST
        );

        byte decrementedWindBursts = (byte) (getWindBursts() - 1);
        this.entityData.set(ID_WIND_BURSTS, decrementedWindBursts);
    }

    public void createSmallWindBurst() {
        this.level().explode(
                this,
                this.damageSources().windCharge(this, (LivingEntity) this.getOwner()),
                new SimpleExplosionDamageCalculator(
                        true,
                        false,
                        Optional.of(this.getWindBurstKnockback()),
                        BuiltInRegistries.BLOCK.getTag(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(Function.identity())
                ),
                this.position().x(),
                this.position().y(),
                this.position().z(),
                this.getWindBurstRadius(),
                false,
                Level.ExplosionInteraction.TRIGGER,
                ParticleTypes.GUST_EMITTER_SMALL,
                ParticleTypes.GUST_EMITTER_SMALL,
                SoundEvents.WIND_CHARGE_BURST
        );
        byte decrementedWindBursts = (byte) (getWindBursts() - 1);
        this.entityData.set(ID_WIND_BURSTS, decrementedWindBursts);
    }

    // Fire Aspect Data
    private byte getFireAspect(ItemStack stack) {
        return this.level() instanceof ServerLevel world
                ? (byte) stack.getEnchantmentLevel(world.registryAccess().holderOrThrow(Enchantments.FIRE_ASPECT))
                : 0;
    }

    protected void onFireAspectBlockHit(BlockHitResult blockHitResult) {
        if (this.level() instanceof ServerLevel) {
            if (!this.doMaceSmash()) {
                this.createFireBurst(-2, 0.25F, false);
            } else {
                this.createFireBurst(-2, this.getFireBurstRadius(), true);
            }
        }
    }

    protected void onFireAspectEntityHit(EntityHitResult entityHitResult) {
        Entity entity = entityHitResult.getEntity();
        entity.setRemainingFireTicks(this.getFireAspectTicks());
    }

    public float getFireBurstRadius() {
        return (float) ((this.entityData.get(ID_FIRE_ASPECT) * 0.9) + (this.doMaceSmash() ? (this.getFallDistance() - 8.0F) * 0.02F : 0));
    }

    public void ignite() {
        if (this.getFireAspect(this.getWeaponItem()) > 0) {this.igniteForSeconds(100);}
    }

    public int getFireAspectTicks() {
        return (this.entityData.get(ID_FIRE_ASPECT) * 80);
    }

    public void createFireBurst(float knockback, float radius, boolean explode) {
        this.level().explode(
                this,
                null,
                new SimpleExplosionDamageCalculator(
                        true,
                        false,
                        Optional.of(knockback),
                        BuiltInRegistries.BLOCK.getTag(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(Function.identity())
                ),
                this.position().x(),
                this.position().y(),
                this.position().z(),
                radius,
                true,
                Level.ExplosionInteraction.NONE,
                ParticleTypes.ASH,
                ParticleTypes.ASH,
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EMPTY)
        );
        if (explode) {
            this.level().explode(
                    this,
                    this.damageSources().explosion(this, this.getOwner()),
                    new SimpleExplosionDamageCalculator(
                            true,
                            false,
                            Optional.empty(),
                            BuiltInRegistries.BLOCK.getTag(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(Function.identity())
                    ),
                    this.position().x(),
                    this.position().y(),
                    this.position().z(),
                    0.15F,
                    false,
                    Level.ExplosionInteraction.TNT,
                    ParticleTypes.EXPLOSION_EMITTER,
                    ParticleTypes.EXPLOSION_EMITTER,
                    SoundEvents.GENERIC_EXPLODE
            );
        }
    }

    public void tickDespawn() {
        int loyalty = this.entityData.get(ID_LOYALTY);
        if (this.pickup != Pickup.ALLOWED || loyalty <= 0) {
            super.tickDespawn();
        }
    }

    @Override
    public boolean shouldRender(double cameraX, double cameraY, double cameraZ) {
        return true;
    }
}
