package net.jayman820.fascinating_creatures.entity.custom;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

public class WungusEntity extends TamableAnimal implements PlayerRideableJumping {

    public WungusEntity(EntityType<? extends TamableAnimal> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }




    // VARIABLE AND DATA CODE




    // Local variables used within the object
    public final AnimationState runningAnimationState = new AnimationState();
    public final AnimationState idleAnimationState = new AnimationState();
    public final AnimationState sittingAnimation = new AnimationState();
    public final AnimationState standingAnimation = new AnimationState();
    private boolean isBeingChased = false;
    private int idleAnimationTimeout = 1;
    private boolean orderedToSit = false;
    private WungusAvoidEntityGoal avoidEntityGoal;
    private FollowParentGoal followParentGoal;
    private boolean allowStandSliding;
    private float playerJumpPendingScale;
    private boolean isJumping = false;

    // Persistent data fields
    private static final EntityDataAccessor<Boolean> SITTING =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TRUSTING =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ID_TYPE_VARIANT =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> TOTAL_STEROID_USES =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> HEALTH_STEROID_USES =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> SPEED_STEROID_USES =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> JUMP_STEROID_USES =
            SynchedEntityData.defineId(WungusEntity.class, EntityDataSerializers.INT);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SITTING, false);
        this.entityData.define(TRUSTING, false);
        this.entityData.define(DATA_ID_TYPE_VARIANT, 0);
        this.entityData.define(TOTAL_STEROID_USES, 0);
        this.entityData.define(HEALTH_STEROID_USES, 0);
        this.entityData.define(SPEED_STEROID_USES, 0);
        this.entityData.define(JUMP_STEROID_USES, 0);
    }

    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("Sitting", this.isOrderedToSit());
        compound.putBoolean("Trusting", this.isTrusting());
        compound.putInt("Variant", this.getTypeVariant());
        compound.putInt("TotalSteroids", this.getTotalSteroidUses());
        compound.putInt("HealthSteroids", this.getHealthSteroidUses());
        compound.putInt("SpeedSteroids", this.getSpeedSteroidUses());
        compound.putInt("JumpSteroids", this.getJumpSteroidUses());
    }

    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.setOrderedToSit(compound.getBoolean("Sitting"));
        this.setTrusting(compound.getBoolean("Trusting"));
        this.setTypeVariant(compound.getInt("Variant"));
        this.setTotalSteroidUses(compound.getInt("TotalSteroids"));
        this.setHealthSteroidUses(compound.getInt("HealthSteroids"));
        this.setSpeedSteroidUses(compound.getInt("SpeedSteroids"));
        this.setJumpSteroidUses(compound.getInt("JumpSteroids"));
    }

    // Wungus base attributes that are provided when spawning
    // TODO: Randomize attributes within a certain range
    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.JUMP_STRENGTH, 1.0F)
                .add(Attributes.FOLLOW_RANGE, 240)
                .add(Attributes.ARMOR_TOUGHNESS, .05f);
    }




    // ANIMATION RELATED CODE




    // Only update animations on server tick
    @Override
    public void tick() {
        super.tick();
        if(this.level().isClientSide()) {
            setupAnimationStates();
        }
    }

    // If the Wungus is being chased, start the running animation (CURRENTLY NOT WORKING: WHY!?!?)
    // If the Wungus is sitting, do the sitting animation. It will stay in the sitting pose
    // Theoretically, if the chase animation timer has timed out and the Wungus is no longer being chased, it should enter an idle animation
    // If it has not timed out, the timer will decrease every tick
    private void setupAnimationStates() {
        if(this.isBeingChased) {
            this.runningAnimationState.start(this.tickCount);
        }
        if(this.entityData.get(SITTING)) {
            this.sittingAnimation.startIfStopped(this.tickCount);
        } else {
            this.sittingAnimation.stop();
        }

        if(this.idleAnimationTimeout <= 0 && !this.isBeingChased) {
            this.idleAnimationTimeout = this.random.nextInt(40) + 80;
            this.idleAnimationState.start(this.tickCount);
        } else {
            --this.idleAnimationTimeout;
        }
    }

    // Does something idk lol
    @Override
    protected void updateWalkAnimation(float pPartialTick) {
        float f;
        if (this.getPose() == Pose.STANDING) {
            f = Math.min(pPartialTick * 6F, 1f);
        } else {
            f = 0f;
        }

        this.walkAnimation.update(f, 0.2f);
    }




    // WUNGUS AI RELATED CODE




    // Register wungus goals in priority order
    // Most important is to not sink into the ground (shocker :O)
    // Next is WungusPanicGoal
    // This is a custom goal that will cause the wungus to freak out after being hit and begin to run and teleport away
    // Next is WungusAvoidEntityGoal
    // This is a custom goal that will make the wungus run from any nearby player and teleport away
    // Next is FollowParentGoal so children/tamed wungi follow their parents
    // Both of these are stored in local variables for use later
    // Final 3 goals are to avoid water while walking aimlessly, look at the player when nearby, and look around randomly
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new WungusPanicGoal(this, 1.4D));
        this.avoidEntityGoal = new WungusAvoidEntityGoal<>(this, Player.class, 16.0F, 0.8D, 1.33D);
        this.goalSelector.addGoal(2, this.avoidEntityGoal);
        this.followParentGoal = new FollowParentGoal(this,1.2D);
        this.goalSelector.addGoal(6, this.followParentGoal);
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.1D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    // Custom wungus goal
    // When the wungus is hit, this will trigger
    static class WungusPanicGoal extends PanicGoal {
        private final WungusEntity wungus;
        public WungusPanicGoal(PathfinderMob pMob, double pSpeedModifier) {
            super(pMob, pSpeedModifier);
            this.wungus = (WungusEntity) pMob;
        }

        // Sets the wungus to being chased so the animation is updated
        public void start() {
            this.wungus.isBeingChased = true;
            super.start();
        }

        // When the wungus stops panicking, it will teleport away
        public void stop() {
            this.wungus.isBeingChased = false;
            this.wungus.teleport();
            super.stop();
        }
    }

    // Custom wungus goal
    // When the wungus senses a nearby player, this will trigger
    static class WungusAvoidEntityGoal<T extends LivingEntity> extends AvoidEntityGoal<T> {
        private final WungusEntity wungus;

        public WungusAvoidEntityGoal(WungusEntity pWungus, Class<T> pEntityClassToAvoid, float pMaxDist, double pWalkSpeedModifier, double pSprintSpeedModifier) {
            super(pWungus, pEntityClassToAvoid, pMaxDist, pWalkSpeedModifier, pSprintSpeedModifier, EntitySelector.NO_CREATIVE_OR_SPECTATOR::test);
            this.wungus = pWungus;
        }

        // Wungus will not trigger this goal if it is tamed
        public boolean canUse() {
            return !this.wungus.isTrusting() && super.canUse();
        }

        // Wungus will not continue to use this if it is tamed mid run
        public boolean canContinueToUse() {
            return !this.wungus.isTrusting() && super.canContinueToUse();
        }

        // Wungus is set to being chased for animation states
        public void start() {
            this.wungus.isBeingChased = true;
            wungus.setupAnimationStates();
            super.start();
        }

        // Wungus will teleport away after it is not being chased anymore
        public void stop() {
            this.wungus.isBeingChased = false;
            this.wungus.teleport();
            wungus.setupAnimationStates();
            super.stop();
        }
    }

    // Basic teleport method
    // Will create a random set of coordinates to teleport relative to the wungus' current location
    // Will be within 64 blocks on the X and Z axes and 32 on the Y axis
    protected boolean teleport() {
        if (!this.level().isClientSide() && this.isAlive()) {
            double d0 = this.getX() + (this.random.nextDouble() - 0.5D) * 64.0D;
            double d1 = this.getY() + (double)(this.random.nextInt(64) - 32);
            double d2 = this.getZ() + (this.random.nextDouble() - 0.5D) * 64.0D;
            return this.teleport(d0, d1, d2);
        } else {
            return false;
        }
    }

    // More specific teleport method using coordinates
    // Copied from enderman
    private boolean teleport(double pX, double pY, double pZ) {
        BlockPos.MutableBlockPos blockpos$mutableblockpos = new BlockPos.MutableBlockPos(pX, pY, pZ);

        while (blockpos$mutableblockpos.getY() > this.level().getMinBuildHeight() && !this.level().getBlockState(blockpos$mutableblockpos).blocksMotion()) {
            blockpos$mutableblockpos.move(Direction.DOWN);
        }

        BlockState blockstate = this.level().getBlockState(blockpos$mutableblockpos);
        boolean flag = blockstate.blocksMotion();
        boolean flag1 = blockstate.getFluidState().is(FluidTags.WATER);
        if (flag && !flag1) {
            net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity event = net.neoforged.neoforge.event.EventHooks.onEnderTeleport(this, pX, pY, pZ);
            if (event.isCanceled()) return false;
            Vec3 vec3 = this.position();
            boolean flag2 = this.randomTeleport(event.getTargetX(), event.getTargetY(), event.getTargetZ(), true);
            if (flag2) {
                this.level().gameEvent(GameEvent.TELEPORT, vec3, GameEvent.Context.of(this));
                if (!this.isSilent()) {
                    this.level().playSound(null, this.xo, this.yo, this.zo, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource(), 1.0F, 1.0F);
                    this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
                }
            }

            return flag2;
        } else {
            return false;
        }
    }

    /*
    public void aiStep() {
        if (this.level().isClientSide && this.getName().toString().toLowerCase().contains("sakura")) {
            for(int i = 0; i < 1; ++i) {
                int rand_int = (int) Math.floor((Math.random() * 3));
                SimpleParticleType sparkleParticle;
                if (rand_int == 0) {
                    sparkleParticle = ModParticles.BLUE_SPARKLE_PARTICLES.get();
                } else if (rand_int == 1) {
                    sparkleParticle = ModParticles.DARK_SPARKLE_PARTICLES.get();
                } else {
                    sparkleParticle = ModParticles.LIGHT_SPARKLE_PARTICLES.get();
                }
                this.level().addParticle(sparkleParticle, this.getRandomX(0.5D), this.getRandomY(), this.getRandomZ(0.5D), (this.random.nextDouble() - 0.5D) * 0.2D, -this.random.nextDouble() * 0.2D, (this.random.nextDouble() - 0.5D) * 0.2D);
            }
        }
        super.aiStep();
    }
    */




    // WUNGUS UTILITY CODE




    // Any seed item is a breeding item for this fucker
    @Override
    public boolean isFood(ItemStack pStack) {
        return pStack.is(Tags.Items.SEEDS);
    }

    // Returns if the wungus is tamed
    public boolean isTrusting() {
        return this.entityData.get(TRUSTING);
    }

    // Updates if the wungus is trusting
    public void setTrusting(boolean pTrusting) {
        this.entityData.set(TRUSTING, pTrusting);
    }

    // Sets the wungus to be tamed and updates its goals
    // Adds a new goal SitWhenOrderedToGoal, pretty self-explanatory
    // Adds a new breeding goal (can't be bred unless tamed)
    // Adds a new goal to follow its owner
    // Removes goal to follow parent
    // Removes goal to avoid players
    // Updates its max health and current health
    public void setTame(boolean pTamed) {
        super.setTame(pTamed, false);
        if (pTamed) {
            this.orderedToSit = false;
            this.setTrusting(true);
            this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
            this.goalSelector.addGoal(3, new BreedGoal(this, 1.15D));
            this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.0D, 10.0F, 2.0F));
            this.goalSelector.removeGoal(this.followParentGoal);
            this.goalSelector.removeGoal(this.avoidEntityGoal);
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(50.0D);
            this.setHealth(50.0F);
        } else {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(50.0D);
        }
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel pLevel, AgeableMob pOtherParent) {
        return null;
    }

    private int getTotalSteroidUses() {
        return this.entityData.get(TOTAL_STEROID_USES);
    }

    public void setTotalSteroidUses(int uses) {
        this.entityData.set(TOTAL_STEROID_USES, uses);
    }

    private int getHealthSteroidUses() {
        return this.entityData.get(HEALTH_STEROID_USES);
    }

    public void setHealthSteroidUses(int uses) {
        this.entityData.set(HEALTH_STEROID_USES, uses);
    }

    private int getSpeedSteroidUses() {
        return this.entityData.get(SPEED_STEROID_USES);
    }

    public void setSpeedSteroidUses(int uses) {
        this.entityData.set(SPEED_STEROID_USES, uses);
    }

    private int getJumpSteroidUses() {
        return this.entityData.get(JUMP_STEROID_USES);
    }

    public void setJumpSteroidUses(int uses) {
        this.entityData.set(JUMP_STEROID_USES, uses);
    }

    public WungusVariant getVariant() {
        return WungusVariant.byId(this.getTypeVariant() & 255);
    }

    private int getTypeVariant() {
        return this.entityData.get(DATA_ID_TYPE_VARIANT);
    }

    public void setVariant(WungusVariant variant) {
        this.entityData.set(DATA_ID_TYPE_VARIANT, variant.getId() & 255);
    }

    private void setTypeVariant(int variant) {
        this.entityData.set(DATA_ID_TYPE_VARIANT, variant);
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        if (this.getName().toString().toLowerCase().contains("papi")) { return ModSounds.MANGUNGUS_AMBIENT.get(); }
        return ModSounds.WUNGUS_AMBIENT.get();
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource pDamageSource) {
        return ModSounds.WUNGUS_HURT.get();
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.WUNGUS_DEATH.get();
    }

    // Finalizes what variant of the wungus is spawning
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor pLevel, DifficultyInstance pDifficulty, MobSpawnType pReason, @Nullable SpawnGroupData pSpawnData, @Nullable CompoundTag pDataTag) {
        if(pLevel.getBiome(this.getOnPos()).is(ModBiomeModifiers.SPAWN_WUNGUS_TAG)) {
            WungusVariant variant = WungusVariant.byId(0);
            this.setVariant(variant);
        } else if (pLevel.getBiome(this.getOnPos()).is(ModBiomeModifiers.SPAWN_WHITE_WUNGUS_TAG)) {
            WungusVariant variant = WungusVariant.byId(1);
            this.setVariant(variant);
        } else if (pLevel.getBiome(this.getOnPos()).is(ModBiomeModifiers.SPAWN_GREEN_WUNGUS_TAG)) {
            WungusVariant variant = WungusVariant.byId(2);
            this.setVariant(variant);
        } else if (pLevel.getBiome(this.getOnPos()).is(ModBiomeModifiers.SPAWN_BLUE_WUNGUS_TAG)) {
            WungusVariant variant = WungusVariant.byId(3);
            this.setVariant(variant);
        } else {
            WungusVariant variant = Util.getRandom(WungusVariant.values(), this.random);
            this.setVariant(variant);
        }
        return super.finalizeSpawn(pLevel, pDifficulty, pReason, pSpawnData, pDataTag);
    }




    // WUNGUS RIDING RELATED FUNCTIONS




    // When the player jumps, check the pending jump scale
    // Update the jump power based on this
    @Override
    public void onPlayerJump(int pJumpPower) {
        if (pJumpPower < 0) {
            pJumpPower = 0;
        } else {
            this.allowStandSliding = true;
        }

        if (pJumpPower >= 90) {
            this.playerJumpPendingScale = 1.0F;
        } else {
            this.playerJumpPendingScale = 0.4F + 0.4F * (float)pJumpPower / 90.0F;
        }
    }

    // Can the wungus jump?
    @Override
    public boolean canJump() {
        return this.isTrusting();
    }

    // Check if it is jumping
    private boolean isJumping() {
        return this.isJumping;
    }

    // Update the isJumping boolean
    private void setIsJumping(boolean pJumping) {
        this.isJumping = pJumping;
    }

    // Called at the start of the jump (no idea what this does)
    @Override
    public void handleStartJump(int pJumpPower) {
        this.allowStandSliding = true;
    }

    // Does nothing lol useless ass method
    @Override
    public void handleStopJump() {

    }

    // If the wungus is falling less than 11 blocks, it takes no fall damage
    @Override
    protected int calculateFallDamage(float pFallDistance, float pDamageMultiplier) {
        if (pFallDistance <= 10) {
            return 0;
        }
        return super.calculateFallDamage(pFallDistance, pDamageMultiplier);
    }

    // Set the player to riding the wungus
    // As long as it is not sitting, it will be ridden by the player
    private void setRiding(Player pPlayer) {
        this.setInSittingPose(false);

        pPlayer.setYRot(this.getYRot());
        pPlayer.setXRot(this.getXRot());
        pPlayer.startRiding(this);
    }

    // Return what entity is riding the wungus
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return ((LivingEntity) this.getFirstPassenger());
    }

    // Wungus rider travel method
    // Copied from somewhere idk what it does tbh
    @Override
    public void travel(Vec3 pTravelVector) {
        if(this.isVehicle() && getControllingPassenger() instanceof Player) {
            LivingEntity livingentity = this.getControllingPassenger();
            this.setYRot(livingentity.getYRot());
            this.yRotO = this.getYRot();
            this.setXRot(livingentity.getXRot() * 0.5F);
            this.setRot(this.getYRot(), this.getXRot());
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.yBodyRot;
            float f = livingentity.xxa * 0.5F;
            float f1 = livingentity.zza;

            // Inside this if statement, we are on the client!
            if (this.isControlledByLocalInstance()) {
                if (this.onGround()) {
                    this.setIsJumping(false);
                    if (this.playerJumpPendingScale > 0.0F && !this.isJumping()) {
                        this.executeRidersJump(this.playerJumpPendingScale, pTravelVector);
                    }

                    this.playerJumpPendingScale = 0.0F;
                }

                float newSpeed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
                // increasing speed by 100% if the spring key is held down (number for testing purposes)
                if(Minecraft.getInstance().options.keySprint.isDown()) {
                    newSpeed *= 2f;
                }

                this.setSpeed(newSpeed);
                super.travel(new Vec3(f, pTravelVector.y, f1));
            }
        } else {
            super.travel(pTravelVector);
        }
    }

    // Execute the jump
    // Idk where I copied this from tbh
    protected void executeRidersJump(float pPlayerJumpPendingScale, Vec3 pTravelVector) {
        double d0 = this.getAttributeValue(Attributes.JUMP_STRENGTH) * (double)pPlayerJumpPendingScale * (double)this.getBlockJumpFactor();
        double d1 = d0 + (double)this.getJumpBoostPower();
        Vec3 vec3 = this.getDeltaMovement();
        this.setDeltaMovement(vec3.x, d1, vec3.z);
        this.setIsJumping(true);
        this.hasImpulse = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
        if (pTravelVector.z > 0.0D) {
            float f = Mth.sin(this.getYRot() * ((float)Math.PI / 180F));
            float f1 = Mth.cos(this.getYRot() * ((float)Math.PI / 180F));
            this.setDeltaMovement(this.getDeltaMovement().add((double)(-0.4F * f * pPlayerJumpPendingScale), 0.0D, (double)(0.4F * f1 * pPlayerJumpPendingScale)));
        }

    }

    // Gets the dismount location for the player after they get off the wungus
    // Also copied
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity pLivingEntity) {
        Direction direction = this.getMotionDirection();
        if (direction.getAxis() != Direction.Axis.Y) {
            int[][] offsets = DismountHelper.offsetsForDirection(direction);
            BlockPos blockpos = this.blockPosition();
            BlockPos.MutableBlockPos blockpos$mutableblockpos = new BlockPos.MutableBlockPos();

            for (Pose pose : pLivingEntity.getDismountPoses()) {
                AABB aabb = pLivingEntity.getLocalBoundsForPose(pose);

                for (int[] offset : offsets) {
                    blockpos$mutableblockpos.set(blockpos.getX() + offset[0], blockpos.getY(), blockpos.getZ() + offset[1]);
                    double d0 = this.level().getBlockFloorHeight(blockpos$mutableblockpos);
                    if (DismountHelper.isBlockFloorValid(d0)) {
                        Vec3 vec3 = Vec3.upFromBottomCenterOf(blockpos$mutableblockpos, d0);
                        if (DismountHelper.canDismountTo(this.level(), pLivingEntity, aabb.move(vec3))) {
                            pLivingEntity.setPose(pose);
                            return vec3;
                        }
                    }
                }
            }
        }

        return super.getDismountLocationForPassenger(pLivingEntity);
    }
}
