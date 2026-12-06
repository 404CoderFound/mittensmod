package dev.mittens.entity;

import dev.mittens.story.HorrorDirector;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

public final class MittensEntity extends PathAwareEntity {
    public enum Behaviour { STARE, TRAIL, VANISH }
    private UUID observer;
    private int lifetime;
    private Behaviour behaviour = Behaviour.STARE;
    private int lookedAwayTicks;
    private boolean fed;

    public MittensEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder attributes() {
        return createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 8)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new LookAtEntityGoal(this, PlayerEntity.class, 20.0f, 1.0f));
    }

    public void stageFor(ServerPlayerEntity player, int ticks, Behaviour behaviour) {
        this.observer = player.getUuid();
        this.lifetime = ticks;
        this.behaviour = behaviour;
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient() || observer == null || isRemoved()) {
            return;
        }
        PlayerEntity player = getWorld().getPlayerByUuid(observer);
        if (player == null || --lifetime <= 0 || squaredDistanceTo(player) > 56 * 56) {
            discard();
            return;
        }
        Vec3d direction = getEyePos().subtract(player.getEyePos()).normalize();
        boolean watching = direction.dotProduct(player.getRotationVec(1)) > 0.72;
        lookedAwayTicks = watching ? 0 : lookedAwayTicks + 1;
        double distance = squaredDistanceTo(player);
        if (behaviour == Behaviour.VANISH && age > 130 && lookedAwayTicks > 38 && distance > 16) {
            discard();
            return;
        }
        if (behaviour == Behaviour.TRAIL && age % 20 == 0) {
            if (watching || distance < 8 * 8 || distance > 18 * 18) {
                getNavigation().stop();
            } else {
                getNavigation().startMovingTo(player, 0.8);
            }
        }
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            if (observer != null && !player.getUuid().equals(observer)) {
                return ActionResult.PASS;
            }
            if (player.getStackInHand(hand).isOf(Items.COD) || player.getStackInHand(hand).isOf(Items.SALMON)) {
                if (!fed && HorrorDirector.offerFish(serverPlayer)) {
                    fed = true;
                    if (!player.isCreative()) {
                        player.getStackInHand(hand).decrement(1);
                    }
                }
            } else {
                HorrorDirector.openChess(serverPlayer, 1, true);
            }
        }
        return ActionResult.success(getWorld().isClient());
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (!getWorld().isClient() && observer != null && source.getAttacker() instanceof PlayerEntity) {
            discard();
            return true;
        }
        return super.damage(source, amount);
    }
}
