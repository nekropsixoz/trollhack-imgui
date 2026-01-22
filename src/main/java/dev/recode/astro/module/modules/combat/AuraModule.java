package dev.recode.astro.module.modules.combat;

import dev.recode.astro.api.utils.Globals;
import dev.recode.astro.module.Category;
import dev.recode.astro.module.Module;
import dev.recode.astro.module.settings.ModeSetting;
import dev.recode.astro.module.settings.MultiButtonSetting;
import dev.recode.astro.module.settings.SliderSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

public class AuraModule extends Module implements Globals {
    
    private final SliderSetting attackRange = new SliderSetting("Attack Range", 3.0f, 3.0f, 6.5f, "%.1f");
    private final ModeSetting rotationMode = new ModeSetting("Rotation", Arrays.asList("Snap", "Smooth", "MineBlaze"), 0);
    private final MultiButtonSetting attack = new MultiButtonSetting("Attack", 
            Arrays.asList("Reset Sprint", "Crits Only", "Hit Through Walls"));
    
    private static LivingEntity target;
    private Vec3 headVector = new Vec3(0f, 0f, 0f);
    private final StopWatch stopWatch = new StopWatch();
    private boolean isRotated = false;
    private boolean readyToRotate = false;
    private float ticks = 0;
    
    // MineBlaze rotation fields
    private final Random random = new Random();
    private Vec3 rotateVector = new Vec3(0, 0, 0);
    private float lastYaw = 0;
    private float lastPitch = 0;
    private boolean isInHitbox = false;
    private boolean isAccelerating = false;
    private long accelerationStartTime = 0;
    private int accelerationDelay = 0;
    private float currentSpeedMultiplier = 1.0f;
    
    public AuraModule() {
        super("Aura", Category.COMBAT);
        setDescription("Automatically attacks entities");
        
        // Set default values for attack settings
        attack.setEnabled("Reset Sprint", true);
        attack.setEnabled("Crits Only", true);
        attack.setEnabled("Hit Through Walls", false);
        
        addSetting(attackRange);
        addSetting(rotationMode);
        addSetting(attack);
        
        ClientTickEvents.START_CLIENT_TICK.register(this::onTick);
    }

    @Override
    public void onEnable() {
        target = null;
        if (MC.player != null)
            headVector = new Vec3(MC.player.getXRot(), MC.player.getYRot(), 0f);
        stopWatch.setLastMS(0);
    }

    @Override
    public void onDisable() {
        target = null;
        if (MC.player != null)
            headVector = new Vec3(MC.player.getXRot(), MC.player.getYRot(), 0f);
        stopWatch.setLastMS(0);
    }

    private void onTick(Minecraft mc) {
        if (!isEnabled() || MC.player == null || MC.level == null) return;

        updateTarget();

        if (target == null) {
            reset();
            return;
        }

        isRotated = false;

        if (stopWatch.hasTimeElapsed()) {
            readyToRotate = true;
            ticks = 2.0f;
            stopWatch.reset();
        }

        if (rotationMode.getMode().equals("Snap") && ticks > 0) {
            rotationSnap();
            ticks--;
        } else if (rotationMode.getMode().equals("MineBlaze")) {
            rotationMineBlaze();
        } else {
            reset();
        }

        updateAttack();
    }

    private void updateTarget() {
        target = MC.level.getEntitiesOfClass(LivingEntity.class, MC.player.getBoundingBox().inflate(attackRange.getFloatValue()), e -> isValid(e))
                          .stream().min(Comparator.comparingDouble(e -> MC.player.distanceTo(e))).orElse(null);
    }

    private boolean isValid(LivingEntity e) {
        if (e == MC.player || !e.isAlive() || e.isInvulnerable() || e.tickCount < 3) return false;
        double d = MC.player.distanceTo(e);
        if (d > attackRange.getFloatValue()) return false;
        if (e instanceof Player || e instanceof Monster) {
            if (e instanceof Player && !attack.isEnabled("Hit Through Walls") && !canSee(e)) return false;
            return true;
        }
        return false;
    }

    private boolean canSee(Entity e) {
        return MC.level.clip(new ClipContext(MC.player.getEyePosition(), e.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, MC.player))
            .getType() == HitResult.Type.MISS;
    }

    private void rotationSnap() {
        if (target == null) return;
        isRotated = true;
        Vec3 vec = target.getEyePosition().subtract(MC.player.getEyePosition());
        float yaw = (float)(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90f);
        float pitch = (float)(-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));
        headVector = new Vec3(Mth.clamp(pitch, -89.5f, 89.5f), Mth.wrapDegrees(yaw), 0f);
        MC.player.setXRot((float)headVector.x);
        MC.player.setYRot((float)headVector.y);
    }
    
    private void rotationMineBlaze() {
        if (target == null) return;
        updateMineBlazeRotation();
    }
    
    private void updateMineBlazeRotation() {
        if (target == null) return;

        Vec3 vec = target.getEyePosition().add(0, target.getEyeHeight() * 0.9, 0)
                .subtract(MC.player.getEyePosition(1.0F));

        float yawToTarget = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90);
        float pitchToTarget = (float) (-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));

        boolean wasInHitbox = isInHitbox;
        isInHitbox = isCursorOnHitbox(yawToTarget, pitchToTarget);

        if (isInHitbox != wasInHitbox) {
            if (isInHitbox) {
                currentSpeedMultiplier = 0.2f;
                isAccelerating = false;
            } else {
                isAccelerating = true;
                accelerationStartTime = System.currentTimeMillis();
                accelerationDelay = 100 + random.nextInt(21);
            }
        }

        if (isAccelerating && System.currentTimeMillis() - accelerationStartTime >= accelerationDelay) {
            float accelerationProgress = Math.min((System.currentTimeMillis() - accelerationStartTime - accelerationDelay) / 200f, 1f);
            currentSpeedMultiplier = 0.2f + accelerationProgress * 1.0f;
            if (accelerationProgress >= 1f) {
                isAccelerating = false;
                currentSpeedMultiplier = 1.0f;
            }
        }

        float yaw;
        float pitch;

        float baseYawSpeed = 80.0f * 1.5f * currentSpeedMultiplier;
        float basePitchSpeed = 35.0f * 1.5f * currentSpeedMultiplier;

        float yawDelta = wrapDegrees(yawToTarget - (float)rotateVector.y);
        float pitchDelta = wrapDegrees(pitchToTarget - (float)rotateVector.x);

        if (target != this.target && attack.isEnabled("Hit Through Walls")) {
            float attackSpeedMultiplier = 1.0f * currentSpeedMultiplier;
            yaw = (float)rotateVector.y + yawDelta * attackSpeedMultiplier;
            pitch = Mth.clamp((float)rotateVector.x + pitchDelta * attackSpeedMultiplier, -89.0F, 89.0F);
        } else {
            float dynamicYawSpeed = calculateDynamicSpeed(Math.abs(yawDelta), baseYawSpeed);
            float dynamicPitchSpeed = calculateDynamicSpeed(Math.abs(pitchDelta), basePitchSpeed);

            float yawSpeed = Math.min(Math.max(Math.abs(yawDelta), 1.0f), dynamicYawSpeed);
            float pitchSpeed = Math.min(Math.max(Math.abs(pitchDelta), 1.0f), dynamicPitchSpeed);

            float accelerationFactor = calculateAccelerationFactor(Math.abs(yawDelta));
            yawSpeed *= accelerationFactor;
            pitchSpeed *= accelerationFactor;

            yaw = (float)rotateVector.y + (yawDelta > 0 ? yawSpeed : -yawSpeed);
            pitch = Mth.clamp((float)rotateVector.x + (pitchDelta > 0 ? pitchSpeed : -pitchSpeed), -89.0F, 89.0F);
        }

        float time = MC.player.tickCount * 0.8f;

        float circleAmplitude = 1.8f + (float) Math.sin(time * 0.4f) * 2.2f;
        yaw += (float) Math.sin(time * 1.3f) * circleAmplitude * 0.9f;
        pitch += (float) Math.cos(time * 1.1f) * circleAmplitude * 0.7f;

        float chaosFactor = isInHitbox ? 0.1f : 0.3f;
        if (MC.player.tickCount % 2 == 0) {
            yaw += (random.nextFloat() - 0.5f) * chaosFactor;
            pitch += (random.nextFloat() - 0.5f) * chaosFactor * 0.6f;
        }

        float smoothSway = (float) Math.sin(time * 2.1f) * 0.008f;
        float smoothBob = (float) Math.cos(time * 1.8f) * 0.015f;
        yaw += smoothSway;
        pitch += smoothBob;

        float gcd = 1.0f; // Simplified GCD calculation
        float gcdRandomizer = 1.85f + random.nextFloat() * 0.45f;
        yaw -= (yaw - (float)rotateVector.y) % (gcd * gcdRandomizer);
        pitch -= (pitch - (float)rotateVector.x) % (gcd * gcdRandomizer);

        float maxYawChange = 32.0f + (float) Math.sin(time * 0.7f) * 6.0f;
        float maxPitchChange = 25.0f + (float) Math.cos(time * 0.8f) * 5.0f;

        yaw = (float)rotateVector.y + Mth.clamp(yaw - (float)rotateVector.y, -maxYawChange, maxYawChange);
        pitch = Mth.clamp((float)rotateVector.x + Mth.clamp(pitch - (float)rotateVector.x, -maxPitchChange, maxPitchChange), -89.0F, 89.0F);

        rotateVector = new Vec3(pitch, yaw, 0);
        lastYaw = yaw;
        lastPitch = pitch;

        MC.player.setYRot(yaw);
        MC.player.setXRot(pitch);
    }
    
    private boolean isCursorOnHitbox(float yaw, float pitch) {
        // Simplified hitbox checking - checks if rotation is close to target
        if (target == null) return false;
        
        Vec3 vec = target.getEyePosition().subtract(MC.player.getEyePosition());
        float targetYaw = (float)(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90f);
        float targetPitch = (float)(-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));
        
        float yawDiff = Math.abs(Mth.wrapDegrees(yaw - targetYaw));
        float pitchDiff = Math.abs(pitch - targetPitch);
        
        return yawDiff < 5.0f && pitchDiff < 5.0f;
    }
    
    private float calculateDynamicSpeed(float angleDelta, float maxSpeed) {
        if (angleDelta > 45f) {
            return maxSpeed * 0.6f;
        } else if (angleDelta > 20f) {
            return maxSpeed * 0.8f;
        } else if (angleDelta > 5f) {
            return maxSpeed * 1.2f;
        } else {
            return maxSpeed * 0.9f;
        }
    }
    
    private float calculateAccelerationFactor(float angleDelta) {
        float progress = Math.min(angleDelta / 90f, 1.0f);
        
        if (progress > 0.7f) {
            return 0.3f + (progress - 0.7f) / 0.3f * 0.7f;
        } else if (progress > 0.3f) {
            return 1.0f;
        } else {
            return 0.3f + progress / 0.3f * 0.7f;
        }
    }
    
    private float wrapDegrees(float degrees) {
        return Mth.wrapDegrees(degrees);
    }

    private void updateAttack() {
        if (target == null) return;
        if (MC.player.getAttackStrengthScale(0f) < 0.95f) return;
        double dist = MC.player.distanceTo(target);
        if (dist > attackRange.getFloatValue()) return;
        if (attack.isEnabled("Crits Only") && !isFalling()) return;

        if (attack.isEnabled("Reset Sprint"))
            MC.player.setSprinting(false);

        MC.gameMode.attack(MC.player, target);
        MC.player.swing(MC.player.getUsedItemHand());
        stopWatch.setLastMS(500);
    }

    private boolean isFalling() {
        return MC.player.getDeltaMovement().y < 0;
    }

    private void reset() {
        if (MC.player != null)
            headVector = new Vec3(MC.player.getXRot(), MC.player.getYRot(), 0f);
    }
    
    // Simple stopwatch class
    private static class StopWatch {
        private long lastMS = 0;
        
        public void setLastMS(long time) {
            this.lastMS = time;
        }
        
        public boolean hasTimeElapsed() {
            return System.currentTimeMillis() - lastMS >= 500;
        }
        
        public void reset() {
            lastMS = System.currentTimeMillis();
        }
    }
}