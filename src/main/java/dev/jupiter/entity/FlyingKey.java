package dev.jupiter.entity;

import dev.jupiter.Jupiter;
import dev.jupiter.world.KeySpawning;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

public final class FlyingKey extends PathAwareEntity {
    public static final byte HOVERING = 0;
    public static final byte WINDUP = 1;
    public static final byte CHARGING = 2;
    private static final TrackedData<Byte> FLIGHT_PHASE =
            DataTracker.registerData(FlyingKey.class, TrackedDataHandlerRegistry.BYTE);
    private static final int MEMORY_TICKS = 30 * 20;
    private static final int WINDUP_TICKS = 9;
    private static final int CHARGE_TICKS = 13;
    private static final int FLOCK_REFRESH_TICKS = 16;
    private static final int FLOCK_SEARCH_RADIUS = 40;
    private static final int FLOCK_WAIT_DISTANCE = 10;
    private final Map<UUID, Grudge> grudges = new HashMap<>();
    private int phaseTicks;
    private int recoveryTicks;
    private int flightDelay;
    private UUID chargeTarget;
    private Vec3d chargeDirection = Vec3d.ZERO;
    private UUID flockId;
    private UUID flockLeaderId;
    private FlyingKey flockLeader;
    private boolean waitingForFlock;

    public FlyingKey(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        moveControl = new FlightMoveControl(this, 24, true);
        setNoGravity(true);
        experiencePoints = 5;
    }

    public static DefaultAttributeContainer.Builder attributes() {
        return createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, Jupiter.CONFIG.keyHealth())
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, Jupiter.CONFIG.keyDamage())
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, Jupiter.CONFIG.detectionRange())
                .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.31)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(FLIGHT_PHASE, HOVERING);
    }

    public byte flightPhase() {
        return dataTracker.get(FLIGHT_PHASE);
    }

    public UUID getFlockId() {
        return flockId;
    }

    public boolean isFlockLeader() {
        return flockId != null && getUuid().equals(flockLeaderId);
    }

    public void joinFlock(FlyingKey leader) {
        flockId = leader.flockId == null ? leader.getUuid() : leader.flockId;
        flockLeaderId = leader.getUuid();
        flockLeader = leader;
        waitingForFlock = false;
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        return new BirdNavigation(this, world) {
            @Override
            public boolean isValidPosition(BlockPos pos) {
                return world.getBlockState(pos).isAir();
            }
        };
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean hit = super.damage(source, amount);
        if (hit && source.getAttacker() instanceof ServerPlayerEntity player && getWorld() instanceof ServerWorld world) {
            remember(player, world.getTime());
            alertNearby(world, getPos(), player);
        }
        return hit;
    }

    public static void alertNearby(World world, Vec3d center, ServerPlayerEntity player) {
        if (world.getDifficulty() == Difficulty.PEACEFUL || !isThreat(player)) {
            return;
        }
        double radius = Jupiter.CONFIG.provocationRange();
        for (FlyingKey key : world.getEntitiesByClass(FlyingKey.class, new Box(center, center).expand(radius),
                entity -> entity.isAlive() && entity.squaredDistanceTo(center) <= radius * radius)) {
            key.remember(player, world.getTime());
        }
    }

    private void remember(PlayerEntity player, long tick) {
        if (isAlive() && isThreat(player) && getWorld().getDifficulty() != Difficulty.PEACEFUL) {
            if (!grudges.containsKey(player.getUuid())) {
                playSound(Jupiter.KEY_ALERT, 0.7F, 0.95F + random.nextFloat() * 0.25F);
            }
            grudges.put(player.getUuid(), new Grudge(tick, player.getPos()));
        }
    }

    @Override
    protected void mobTick() {
        ServerWorld world = (ServerWorld) getWorld();
        if (world.getTime() % FLOCK_REFRESH_TICKS == Math.floorMod(getId(), FLOCK_REFRESH_TICKS)) {
            refreshFlock(world);
        }
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            grudges.clear();
        }
        PlayerEntity target = updateTarget(world);
        setTarget(target);
        recoveryTicks = Math.max(0, recoveryTicks - 1);

        boolean buoyant = hasStatusEffect(Jupiter.BUOYANCY);
        setNoGravity(!buoyant);
        if (buoyant) {
            finishCharge();
            getNavigation().stop();
            setUpwardSpeed(0);
            setForwardSpeed(0);
            return;
        }
        boolean following = flockLeader != null && flockLeader != this && flockLeader.isAlive();
        if (following && (squaredDistanceTo(flockLeader) > 144
                || target != null && flockLeader.squaredDistanceTo(target) > 256)) {
            finishCharge();
            followFlock();
            return;
        }
        if (flightPhase() != HOVERING) {
            if (target != null && target.getUuid().equals(chargeTarget)) {
                tickCharge(world, target);
            } else {
                finishCharge();
            }
            return;
        }
        if (target != null) {
            pursue(target);
        } else if (following) {
            followFlock();
        } else if (waitingForFlock) {
            getNavigation().stop();
        } else {
            wander(world);
        }
    }

    private void refreshFlock(ServerWorld world) {
        if (flockId == null) {
            var unassigned = world.getEntitiesByClass(FlyingKey.class, getBoundingBox().expand(8),
                    key -> key.isAlive() && key != this && key.flockId == null);
            if (unassigned.isEmpty()) return;
            // Keys saved before flocking was introduced can form a local flock too.
            joinFlock(this);
            unassigned.stream().sorted(Comparator.comparingDouble(this::squaredDistanceTo))
                    .limit(KeySpawning.MAX_FLOCK_SIZE - 1).forEach(key -> key.joinFlock(this));
            return;
        }

        if (world.getEntity(flockLeaderId) instanceof FlyingKey leader && leader.isAlive()
                && flockId.equals(leader.flockId) && leader != this) {
            flockLeader = leader;
            waitingForFlock = false;
            return;
        }

        var members = world.getEntitiesByClass(FlyingKey.class, getBoundingBox().expand(FLOCK_SEARCH_RADIUS),
                key -> key.isAlive() && flockId.equals(key.flockId));
        if (!isFlockLeader()) {
            // Pick the same replacement across the flock after the original leader dies or unloads.
            var nextLeader = members.stream().min(Comparator.comparing(FlyingKey::getUuid)).orElse(this);
            for (FlyingKey member : members) {
                member.joinFlock(nextLeader);
            }
        }
        waitingForFlock = isFlockLeader() && members.stream()
                .anyMatch(key -> squaredDistanceTo(key) > FLOCK_WAIT_DISTANCE * FLOCK_WAIT_DISTANCE);
    }

    private void followFlock() {
        if (--flightDelay > 0) return;
        flightDelay = 12;

        int offset = getUuid().hashCode();
        double angle = (offset & 255) * Math.PI / 128;
        double radius = 1.8 + (offset >>> 8 & 3) * 0.48;
        double height = (offset >>> 10 & 3) * 0.55 - 0.8;
        Vec3d anchor = flockLeader.getPos();
        Vec3d destination = anchor.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        double distance = squaredDistanceTo(destination);
        if (distance < 2.25) {
            getNavigation().stop();
            return;
        }
        double speed = distance > 36 ? 1.18 : 0.92;
        if (!moveNear(destination, speed)) {
            moveNear(anchor, speed);
        }
    }

    private PlayerEntity updateTarget(ServerWorld world) {
        double range = getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE);
        double nearestDistance = Double.POSITIVE_INFINITY;
        PlayerEntity nearest = null;
        PlayerEntity currentCharge = null;
        var entries = grudges.entrySet().iterator();
        long now = world.getTime();
        while (entries.hasNext()) {
            var entry = entries.next();
            PlayerEntity player = world.getPlayerByUuid(entry.getKey());
            if (player != null && !isThreat(player)) {
                entries.remove();
                continue;
            }
            Grudge grudge = entry.getValue();
            double distance = player == null ? Double.POSITIVE_INFINITY : squaredDistanceTo(player);
            if (distance <= range * range && canSee(player)) {
                entry.setValue(new Grudge(now, player.getPos()));
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = player;
                }
                if (entry.getKey().equals(chargeTarget)) {
                    currentCharge = player;
                }
            } else if (now - grudge.lastSeen() >= MEMORY_TICKS) {
                entries.remove();
            }
        }
        return currentCharge != null ? currentCharge : nearest;
    }

    private void pursue(PlayerEntity target) {
        getLookControl().lookAt(target, 35, 40);
        double distance = squaredDistanceTo(target);
        if (distance <= 36 && recoveryTicks == 0) {
            getNavigation().stop();
            chargeTarget = target.getUuid();
            phaseTicks = WINDUP_TICKS;
            dataTracker.set(FLIGHT_PHASE, WINDUP);
        } else if (--flightDelay <= 0) {
            moveNear(target.getEyePos(), 1.18);
            flightDelay = 8;
        }
    }

    private void tickCharge(ServerWorld world, PlayerEntity target) {
        getLookControl().lookAt(target, 55, 55);
        if (flightPhase() == WINDUP) {
            setVelocity(getVelocity().multiply(0.55));
            if (--phaseTicks <= 0) {
                chargeDirection = target.getPos().add(0, target.getHeight() * 0.55, 0)
                        .subtract(getPos().add(0, getHeight() * 0.5, 0)).normalize();
                dataTracker.set(FLIGHT_PHASE, CHARGING);
                phaseTicks = CHARGE_TICKS;
            }
            return;
        }
        if (getBoundingBox().expand(0.36).intersects(target.getBoundingBox()) && canSee(target)) {
            tryAttack(target);
            finishCharge();
            setVelocity(chargeDirection.multiply(0.18));
        } else if (--phaseTicks <= 0 || !world.isSpaceEmpty(this, getBoundingBox().offset(chargeDirection.multiply(0.66)))) {
            finishCharge();
        } else {
            setVelocity(chargeDirection.multiply(0.66));
        }
    }

    private void finishCharge() {
        if (flightPhase() != HOVERING) {
            dataTracker.set(FLIGHT_PHASE, HOVERING);
            chargeTarget = null;
            recoveryTicks = 22;
        }
    }

    private void wander(ServerWorld world) {
        if (flightDelay > 0) {
            flightDelay--;
            return;
        }
        Grudge lastContact = null;
        for (Grudge grudge : grudges.values()) {
            if (lastContact == null || grudge.lastSeen() > lastContact.lastSeen()) {
                lastContact = grudge;
            }
        }
        if (lastContact != null && squaredDistanceTo(lastContact.location()) > 4
                && squaredDistanceTo(lastContact.location()) < 144
                && moveNear(lastContact.location().add(0, 1.5, 0), 0.95)) {
            flightDelay = 20;
            return;
        }
        if (!getNavigation().isIdle()) {
            return;
        }

        Vec3d center = getPos();
        for (int attempt = 0; attempt < 8; attempt++) {
            Vec3d candidate = center.add(random.nextBetween(-7, 7), random.nextBetween(-3, 3), random.nextBetween(-7, 7));
            BlockPos pos = BlockPos.ofFloored(candidate);
            if (isGoodHoverPosition(world, pos) && moveNear(candidate, 0.72)) {
                break;
            }
        }
        flightDelay = 24 + random.nextInt(48);
    }

    private boolean moveNear(Vec3d destination, double speed) {
        return getNavigation().startMovingTo(destination.x, destination.y, destination.z, 1, speed);
    }

    private static boolean isGoodHoverPosition(ServerWorld world, BlockPos pos) {
        return !world.isOutOfHeightLimit(pos.up()) && world.isChunkLoaded(ChunkPos.toLong(pos))
                && world.getBlockState(pos).isAir()
                && world.getBlockState(pos.up()).isAir()
                && pos.getY() <= world.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 15;
    }

    private static boolean isThreat(PlayerEntity player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return Jupiter.KEY_HURT; }
    @Override protected SoundEvent getDeathSound() { return Jupiter.KEY_BREAK; }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (flockId != null) {
            nbt.putUuid("Flock", flockId);
            nbt.putUuid("FlockLeader", flockLeaderId);
        }
        NbtList list = new NbtList();
        for (var entry : grudges.entrySet()) {
            Grudge grudge = entry.getValue();
            NbtCompound memory = new NbtCompound();
            memory.putUuid("Player", entry.getKey());
            memory.putLong("LastSeen", grudge.lastSeen());
            memory.putDouble("X", grudge.location().x);
            memory.putDouble("Y", grudge.location().y);
            memory.putDouble("Z", grudge.location().z);
            list.add(memory);
        }
        nbt.put("Grudges", list);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        flockId = nbt.containsUuid("Flock") ? nbt.getUuid("Flock") : null;
        flockLeaderId = nbt.containsUuid("FlockLeader") ? nbt.getUuid("FlockLeader") : flockId;
        flockLeader = null;
        waitingForFlock = false;
        grudges.clear();
        NbtList list = nbt.getList("Grudges", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound memory = list.getCompound(i);
            if (memory.containsUuid("Player")) {
                grudges.put(memory.getUuid("Player"), new Grudge(memory.getLong("LastSeen"),
                        new Vec3d(memory.getDouble("X"), memory.getDouble("Y"), memory.getDouble("Z"))));
            }
        }
    }

    private record Grudge(long lastSeen, Vec3d location) {}
}
