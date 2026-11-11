package net.yyasso.hurl.mace;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.yyasso.hurl.Config;
import net.yyasso.hurl.Hurl;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class HurlMaceItem extends MaceItem implements ProjectileItem {
    public static final float DEFAULT_ATTACK_DAMAGE = 5.0F;
    public static final float DEFAULT_ATTACK_SPEED = -3.4F;
    public static final float SMASH_ATTACK_FALL_THRESHOLD = 1.5F;
    public static final float SMASH_ATTACK_HEAVY_THRESHOLD = 5.0F;
    public static final float SMASH_ATTACK_KNOCKBACK_RANGE = 3.5F;
    public static final float SMASH_ATTACK_KNOCKBACK_POWER = 0.7F;

    public static final int THROW_DURABILITY_DAMAGE = 3;
    public static final int MIN_DRAW_DURATION = 10;
    public static final float DEFAULT_THROW_SPEED = 0.95F;

    public HurlMaceItem(Item.Properties properties) {
        super(properties);
    }

    public static @NotNull ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DEFAULT_ATTACK_DAMAGE, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, DEFAULT_ATTACK_SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public static Tool createToolProperties() {
        return new Tool(List.of(), 1.0F, 2);
    }

    public boolean canAttackBlock(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, Player player) {
        return !player.isCreative();
    }

    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack, @NotNull LivingEntity entity) {
        return 72000;
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level world, @NotNull LivingEntity user, int remainingUseTicks) {
        if (user instanceof Player player) {
            int i = this.getUseDuration(stack, user) - remainingUseTicks;
            if (i >= MIN_DRAW_DURATION) {
                int densityLevel = stack.getEnchantmentLevel(world.registryAccess().holderOrThrow(Enchantments.DENSITY));

                if (!isTooDamagedToUse(stack) || player.hasInfiniteMaterials()) {
                    Holder<SoundEvent> holder = EnchantmentHelper.pickHighestLevel(stack, EnchantmentEffectComponents.TRIDENT_SOUND)
                            .orElse(SoundEvents.TRIDENT_THROW);
                    if (world instanceof ServerLevel serverWorld) {
                        stack.hurtAndBreak(THROW_DURABILITY_DAMAGE, player, LivingEntity.getSlotForHand(user.getUsedItemHand()));

                        double density_penalty = (densityLevel * 0.1F) - (Math.signum(densityLevel) * 0.15F);
                        float throwSpeed = (float) (DEFAULT_THROW_SPEED - (density_penalty * Config.DENSITY_PENALTY_STRENGTH.get()));
                        if ((world.isThundering() && world.canSeeSky(user.blockPosition()) && hasChanneling(serverWorld, stack))) { throwSpeed += 0.85F; }

                        ThrownMace thrownMace = new ThrownMace(world, player, stack);

                        thrownMace.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, throwSpeed, 1.0F);
                        if (player.hasInfiniteMaterials()) {
                            thrownMace.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                        }

                        world.addFreshEntity(thrownMace);

                        world.playSound(null, thrownMace, holder.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
                        if (!player.hasInfiniteMaterials()) {
                            player.getInventory().removeItem(stack);
                        }
                    }

                    player.awardStat(Stats.ITEM_USED.get(this));
                }
            }
        }
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, Player player, @NotNull InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        if ((isTooDamagedToUse(itemstack) && !player.hasInfiniteMaterials()) || player.getOffhandItem().is(Items.WIND_CHARGE)) {
            return InteractionResultHolder.fail(itemstack);
        } else {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(itemstack);
        }
    }

    private static boolean isTooDamagedToUse(ItemStack stack) {
        return (stack.getDamageValue() >= stack.getMaxDamage() - THROW_DURABILITY_DAMAGE);
    }

    public static boolean hasChanneling(ServerLevel world, ItemStack stack) {
        return stack.getEnchantmentLevel(world.registryAccess().holderOrThrow(Enchantments.CHANNELING)) != 0;
    }

    public static void trySpawnChannelingLightningBolt (ItemStack stack, LivingEntity target, Entity attacker) {
        trySpawnChannelingLightningBolt(stack, target.blockPosition(), attacker);
    }

    public static void trySpawnChannelingLightningBolt (ItemStack stack, BlockPos pos, Entity attackSource) {
        LivingEntity attacker;
        if (attackSource instanceof ServerPlayer serverPlayerEntity) {
            attacker = serverPlayerEntity;
        } else {
            attacker = (LivingEntity) ((AbstractArrow) attackSource).getOwner();
        }

        if (attacker != null) {
            if (attacker.level() instanceof ServerLevel level) {
                if (level.isThundering() && level.canSeeSky(pos) && hasChanneling(level, stack)) {
                    LightningBolt lightningBolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);

                    if (lightningBolt != null) {
                        lightningBolt.setPos(pos.getX(), pos.getY(), pos.getZ());
                        if (attacker instanceof ServerPlayer serverPlayerEntity) {
                            lightningBolt.setCause(serverPlayerEntity);
                            level.addFreshEntity(lightningBolt);
                            level.playLocalSound(pos.getX(), pos.getY(), pos.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.WEATHER, 10.0F,
                                    1.0f,
                                    false);
                        }

                        if (attacker.getTeam() != null) {
                            attacker.level().getScoreboard().addPlayerToTeam(lightningBolt.getScoreboardName(), attacker.getTeam());
                        }

                        //lightningBolt.snapTo(pos.getX(), pos.getY(), pos.getZ(), lightningBolt.getYRot(), lightningBolt.getXRot());
                    }
                }
            }
        }
    }

    private Vec3 getCurrentExplosionImpactPos(ServerPlayer player) {
        return player.isIgnoringFallDamageFromCurrentImpulse()
                && player.currentImpulseImpactPos != null
                && player.currentImpulseImpactPos.y <= player.position().y
                ? player.currentImpulseImpactPos
                : player.position();
    }

    public boolean hurtEnemy(@NotNull ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        if (attacker instanceof ServerPlayer serverplayer) {
            if (canSmashAttack(serverplayer)) {
                ServerLevel serverlevel = (ServerLevel)attacker.level();
                if (serverplayer.isIgnoringFallDamageFromCurrentImpulse() && serverplayer.currentImpulseImpactPos != null) {
                    if (serverplayer.currentImpulseImpactPos.y > serverplayer.position().y) {
                        serverplayer.currentImpulseImpactPos = serverplayer.position();
                    }
                } else {
                    serverplayer.currentImpulseImpactPos = serverplayer.position();
                }

                serverplayer.setIgnoreFallDamageFromCurrentImpulse(true);
                serverplayer.setDeltaMovement(serverplayer.getDeltaMovement().with(Direction.Axis.Y, 0.01F));
                serverplayer.connection.send(new ClientboundSetEntityMotionPacket(serverplayer));

                trySpawnChannelingLightningBolt(stack, target, attacker);

                if (target.onGround()) {
                    serverplayer.setSpawnExtraParticlesOnFall(true);

                    SoundEvent soundevent = serverplayer.fallDistance > SMASH_ATTACK_HEAVY_THRESHOLD ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND;
                    serverlevel.playSound(null, serverplayer.getX(), serverplayer.getY(), serverplayer.getZ(), soundevent, serverplayer.getSoundSource(), 1.0F, 1.0F);
                } else {
                    serverlevel.playSound(null, serverplayer.getX(), serverplayer.getY(), serverplayer.getZ(), SoundEvents.MACE_SMASH_AIR, serverplayer.getSoundSource(), 1.0F, 1.0F);
                }

                knockbackNearbyEntities(serverlevel, serverplayer, target);
            }
        }

        return true;
    }

    public void postHurtEnemy(ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        if (canSmashAttack(attacker)) {
            attacker.resetFallDistance();
        }
    }

    public boolean isValidRepairItem(@NotNull ItemStack stack, ItemStack repairCandidate) {
        return repairCandidate.is(Items.BREEZE_ROD);
    }

    @Override
    public float getAttackDamageBonus(@NonNull Entity target, float baseAttackDamage, DamageSource damageSource) {
        if (damageSource.getDirectEntity() instanceof LivingEntity livingEntity) {
            if (!canSmashAttack(livingEntity)) {
                return 0.0F;
            } else {
                double d = 3.0;
                double e = 8.0;
                double f = livingEntity.fallDistance;
                double g;
                if (f <= 3.0) {
                    g = 4.0 * f;
                } else if (f <= 8.0) {
                    g = 12.0 + 2.0 * (f - 3.0);
                } else {
                    g = 22.0 + f - 8.0;
                }

                return livingEntity.level() instanceof ServerLevel serverWorld
                        ? (float)(g + EnchantmentHelper.modifyFallBasedDamage(serverWorld, livingEntity.getWeaponItem(), target, damageSource, 0.0F) * f)
                        : (float)g;
            }
        } else {
            return 0.0F;
        }
    }

    private static void knockbackNearbyEntities(Level world, Entity attacker, Entity attacked) {
        world.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, attacked.getOnPos(), 750);
        world.getEntitiesOfClass(LivingEntity.class, attacked.getBoundingBox().inflate(SMASH_ATTACK_KNOCKBACK_RANGE), getKnockbackPredicate(attacker, attacked)).forEach(entity -> {
            Vec3 vec3d = entity.position().subtract(attacked.position());
            double d = getKnockback(attacker, entity, vec3d);
            Vec3 vec3d2 = vec3d.normalize().scale(d);
            if (d > 0.0) {
                entity.push(vec3d2.x, SMASH_ATTACK_KNOCKBACK_POWER, vec3d2.z);
                if (entity instanceof ServerPlayer serverPlayerEntity) {
                    serverPlayerEntity.connection.send(new ClientboundSetEntityMotionPacket(serverPlayerEntity));
                }
            }
        });
    }

    public static void knockbackNearbyEntitiesThrown(Level world, AbstractArrow attacker) {
        //world.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, attacker.getOnPos(), 750);
        world.getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(SMASH_ATTACK_KNOCKBACK_RANGE), getKnockbackPredicateThrown(attacker)).forEach(entity -> {
            Vec3 distance = entity.position().subtract(attacker.position());
            double d = getKnockbackThrown((ThrownMace) attacker, entity, distance);
            Vec3 vec3d2 = distance.normalize().scale(d);
            if (d > 0.0) {
                entity.push(vec3d2.x, SMASH_ATTACK_KNOCKBACK_POWER, vec3d2.z);
                if (entity instanceof ServerPlayer serverPlayerEntity) {
                    serverPlayerEntity.connection.send(new ClientboundSetEntityMotionPacket(serverPlayerEntity));
                }
            }
        });
    }

    private static Predicate<LivingEntity> getKnockbackPredicateThrown(AbstractArrow attacker) {
        return entity -> {
            boolean bl = !entity.isSpectator();
            boolean bl2 = !attacker.isAlliedTo(entity);
            boolean bl3 = attacker.getOwner() != entity;
            boolean bl4 = !(entity instanceof ArmorStand armorStandEntity && armorStandEntity.isMarker());
            return bl && bl2 && bl3 && bl4;
        };
    }

    private static Predicate<LivingEntity> getKnockbackPredicate(Entity attacker, Entity attacked) {
        return entity -> {
            boolean bl = !entity.isSpectator();
            boolean bl2 = entity != attacker && entity != attacked;
            boolean bl3 = !attacker.isAlliedTo(entity);
            boolean bl4 = !(
                    entity instanceof TamableAnimal tameableEntity
                            && attacked instanceof LivingEntity livingEntity
                            && tameableEntity.isTame()
                            && tameableEntity.isOwnedBy(livingEntity)
            );
            boolean bl5 = !(entity instanceof ArmorStand armorStandEntity && armorStandEntity.isMarker());
            boolean bl6 = attacked.distanceToSqr(entity) <= Math.pow(SMASH_ATTACK_KNOCKBACK_RANGE, 2.0);
            return bl && bl2 && bl3 && bl4 && bl5 && bl6;
        };
    }

    private static double getKnockback(Entity attacker, LivingEntity attacked, Vec3 distance) {
        return (SMASH_ATTACK_KNOCKBACK_RANGE - distance.length()) * SMASH_ATTACK_KNOCKBACK_POWER * (attacker.fallDistance > 5.0F ? 2 : 1) * (1.0 - attacked.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    private static double getKnockbackThrown(ThrownMace thrownMace, LivingEntity attacked, Vec3 distance) {
        return (SMASH_ATTACK_KNOCKBACK_RANGE - distance.length()) * SMASH_ATTACK_KNOCKBACK_POWER * (thrownMace.getFallDistance() > 5.0F ? 2 : 1) * (1.0 - attacked.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    public static boolean canSmashAttack(LivingEntity attacker) {
        return attacker.fallDistance > 1.5F && !attacker.isFallFlying();
    }

    public @NotNull Projectile asProjectile(@NotNull Level level, Position pos, ItemStack stack, @NotNull Direction direction) {
        ThrownTrident throwntrident = new ThrownTrident(level, pos.x(), pos.y(), pos.z(), stack.copyWithCount(1));
        throwntrident.pickup = AbstractArrow.Pickup.ALLOWED;
        return throwntrident;
    }
}
