package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Works out who hit the local player.
 *
 * The server never tells the client who dealt the damage, so this is a scoring
 * guess built from signals the client already has: a swing animation, distance,
 * whether the attacker is looking at us, line of sight and the knockback
 * direction. When the guess is not clearly better than the runner up we return
 * null instead of inventing a name.
 */
public final class AttackerResolver {

    /** Below this the candidate is not credible enough to blame anyone. */
    static final float MIN_SCORE = 4.8F;
    /** The best candidate must beat the runner up by this much. */
    static final float MIN_MARGIN = 1.0F;

    private AttackerResolver() {
    }

    public static final class Candidate {
        public final String name;
        public final double distance;
        public final float score;
        public final String weapon;

        public Candidate(String name, double distance, float score, String weapon) {
            this.name = name;
            this.distance = distance;
            this.score = score;
            this.weapon = weapon == null ? "" : weapon;
        }
    }

    /**
     * Pure score used by the resolver and by the smoke test.
     *
     * @param swinging     the candidate is playing a swing animation right now
     * @param swingProgress 0..1 animation progress of that swing
     * @param distance     blocks between the two players
     * @param facingDot    dot(attacker look, direction to us)
     * @param lineOfSight  no block between the two eye positions
     * @param knockbackDot dot(our motion change, direction away from the attacker), or -1
     */
    public static float score(boolean swinging, float swingProgress, double distance, double facingDot,
                              boolean lineOfSight, double knockbackDot) {
        float score = swinging ? 3.0F : -3.0F;
        if (swinging && swingProgress > 0.05F && swingProgress < 0.85F) {
            // A swing that just started is more likely to be the hit we are looking at.
            score += 0.4F;
        }
        if (distance <= 3.35D) {
            score += 1.5F;
        } else if (distance <= 4.3D) {
            score += 0.5F;
        } else {
            score -= 1.0F;
        }
        if (facingDot >= 0.7D) {
            score += 1.2F;
        } else if (facingDot >= 0.35D) {
            score += 0.6F;
        } else {
            score -= 0.6F;
        }
        score += lineOfSight ? 0.6F : -2.5F;
        if (knockbackDot >= 0.5D) {
            score += 0.5F;
        }
        return score;
    }

    /** Highest score wins, but only with a clear margin. */
    public static Candidate pick(List<Candidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        List<Candidate> sorted = new ArrayList<Candidate>(candidates);
        Collections.sort(sorted, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                return a.score == b.score ? 0 : (a.score > b.score ? -1 : 1);
            }
        });
        Candidate best = sorted.get(0);
        if (best.score < MIN_SCORE) {
            return null;
        }
        if (sorted.size() > 1 && best.score - sorted.get(1).score < MIN_MARGIN) {
            return null;
        }
        return best;
    }

    /**
     * Samples nearby players at the moment damage was detected.
     *
     * @param motionDx horizontal motion change of the local player this tick
     * @param motionDz ...
     */
    public static Candidate resolve(Minecraft mc, EntityPlayerSP player, double motionDx, double motionDz) {
        if (mc == null || player == null || mc.world == null) {
            return null;
        }
        World world = mc.world;
        Scoreboard scoreboard = world.getScoreboard();
        Team myTeam = scoreboard.getPlayersTeam(player.getName());
        List<Candidate> candidates = new ArrayList<Candidate>(4);
        List<EntityPlayer> players = world.playerEntities;
        for (int i = 0; i < players.size(); i++) {
            EntityPlayer other = players.get(i);
            if (other == player || other == null || other.isDead) {
                continue;
            }
            Team otherTeam = scoreboard.getPlayersTeam(other.getName());
            if (myTeam != null && otherTeam != null && myTeam.isSameTeam(otherTeam)) {
                // Friendly fire is off in Bedwars, so a teammate swinging next to
                // us can never be the source of this damage.
                continue;
            }
            double dx = player.posX - other.posX;
            double dy = (player.posY + player.getEyeHeight()) - (other.posY + other.getEyeHeight());
            double dz = player.posZ - other.posZ;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > 36.0D) {
                continue;
            }
            boolean swinging = other.isSwingInProgress || other.swingProgress > 0.01F;
            // Melee damage without a swing animation is almost always a projectile
            // or the environment, so do not even build a candidate for it.
            if (!swinging) {
                continue;
            }
            double distance = Math.sqrt(distanceSq);
            double facing = facingDot(other, dx, dy, dz, distance);
            if (facing < 0.2D) {
                continue;
            }
            boolean lineOfSight = hasLineOfSight(world, other, player);
            double knockback = knockbackDot(motionDx, motionDz, dx, dz);
            float score = score(true, other.swingProgress, distance, facing, lineOfSight, knockback);
            candidates.add(new Candidate(other.getName(), distance, score, weaponOf(other)));
        }
        return pick(candidates);
    }

    /** dot(look, directionToTarget); 1 = looking straight at us. */
    static double facingDot(EntityPlayer other, double dx, double dy, double dz, double distance) {
        if (distance < 0.001D) {
            return 1.0D;
        }
        double yaw = Math.toRadians(other.rotationYaw);
        double pitch = Math.toRadians(other.rotationPitch);
        double lookX = -Math.sin(yaw) * Math.cos(pitch);
        double lookY = -Math.sin(pitch);
        double lookZ = Math.cos(yaw) * Math.cos(pitch);
        return (lookX * dx + lookY * dy + lookZ * dz) / distance;
    }

    static boolean hasLineOfSight(World world, EntityPlayer from, EntityPlayer to) {
        try {
            Vec3d start = from.getPositionEyes(1.0F);
            Vec3d end = to.getPositionEyes(1.0F);
            RayTraceResult hit = world.rayTraceBlocks(start, end);
            return hit == null || hit.typeOfHit == RayTraceResult.Type.MISS;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** dot of our horizontal motion change with the direction away from the attacker. */
    static double knockbackDot(double motionDx, double motionDz, double dx, double dz) {
        double motion = Math.sqrt(motionDx * motionDx + motionDz * motionDz);
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (motion < 0.12D || horizontal < 0.01D) {
            return -1.0D;
        }
        return (motionDx * (dx / horizontal) + motionDz * (dz / horizontal)) / motion;
    }

    static String weaponOf(EntityPlayer player) {
        try {
            ItemStack held = player.getHeldItem(EnumHand.MAIN_HAND);
            if (held == null) {
                return "";
            }
            String name = TextFormatting.getTextWithoutFormattingCodes(held.getDisplayName());
            if (name == null) {
                return "";
            }
            name = name.trim();
            return name.length() > 40 ? name.substring(0, 40) : name;
        } catch (Throwable ignored) {
            return "";
        }
    }
}