package com.elementalregalia.client;

import com.elementalregalia.config.ModConfig;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.set.wind.RoninPlayerData;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;

/**
 * Spawns lightweight orbiting wind/cyan dust particles around visible players
 * with active Wind Ronin Gust Charges ({@code gustCharges >= 1}).
 */
public final class WindRoninClientParticles {
    private static final DustParticleOptions ORBIT_CYAN_DUST = new DustParticleOptions(0x5EF2FF, 0.78f);
    private static final DustParticleOptions ORBIT_CYAN_FIRST_PERSON = new DustParticleOptions(0x5EF2FF, 0.60f);
    private static final DustParticleOptions ORBIT_MAX_GOLD_SPARK = new DustParticleOptions(0xFFD86B, 0.65f);

    private static final double MAX_RENDER_DISTANCE_SQR = 48.0 * 48.0;

    private WindRoninClientParticles() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(WindRoninClientParticles::onClientTick);
    }

    private static void onClientTick(Minecraft client) {
        ClientLevel level = client.level;
        if (level == null || client.isPaused()) {
            return;
        }

        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }

        AbstractClientPlayer localPlayer = client.player;
        boolean firstPerson = client.options.getCameraType().isFirstPerson();
        long gameTime = level.getGameTime();

        for (AbstractClientPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.isInvisible()) {
                continue;
            }
            if (localPlayer != null && player != localPlayer && player.distanceToSqr(localPlayer) > MAX_RENDER_DISTANCE_SQR) {
                continue;
            }

            RoninPlayerData data = ModAttachments.getRoninData(player);
            int charges = Mth.clamp(data.getGustCharges(), 0, RoninPlayerData.MAX_GUST_CHARGES);
            if (charges < 1) {
                continue;
            }

            boolean isLocalFirstPerson = (player == localPlayer && firstPerson);
            spawnOrbitalWindParticles(level, player, charges, gameTime, density, isLocalFirstPerson);
        }
    }

    private static void spawnOrbitalWindParticles(
            ClientLevel level,
            AbstractClientPlayer player,
            int charges,
            long gameTime,
            float density,
            boolean isLocalFirstPerson
    ) {
        // Keep local first-person particles subtle and low so they never obstruct the camera
        if (isLocalFirstPerson && (gameTime % 2L != 0L)) {
            return;
        }

        if (density < 1.0f && level.random.nextFloat() > density) {
            return;
        }

        double angularSpeed = 0.10 + (charges * 0.045);
        double phaseOffset = (player.getId() * 0.73);
        double baseAngle = (gameTime * angularSpeed) + phaseOffset;

        int orbitPoints = isLocalFirstPerson
                ? Math.min(2, charges)
                : Math.max(1, Math.min(8, Math.round(charges * Math.min(density, 1.5f))));

        double radius = isLocalFirstPerson ? 0.74 : (0.62 + charges * 0.035);
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        for (int i = 0; i < orbitPoints; i++) {
            double angle = baseAngle + (i * (Math.PI * 2.0) / orbitPoints);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            double x = px + cos * radius;
            double z = pz + sin * radius;
            double y = isLocalFirstPerson
                    ? (py + 0.35)
                    : (py + 0.42 + 0.32 * Math.sin(angle * 0.5 + i));

            // Gentle tangential drift along the orbit direction
            double vx = -sin * 0.018;
            double vz = cos * 0.018;
            double vy = 0.008;

            DustParticleOptions dust;
            if (isLocalFirstPerson) {
                dust = ORBIT_CYAN_FIRST_PERSON;
            } else if (charges >= RoninPlayerData.MAX_GUST_CHARGES && i == 0 && (gameTime % 6L == 0L)) {
                dust = ORBIT_MAX_GOLD_SPARK;
            } else {
                dust = ORBIT_CYAN_DUST;
            }

            level.addParticle(dust, x, y, z, vx, vy, vz);

            // Occasional subtle wind/cloud wisp
            long wispPeriod = isLocalFirstPerson ? 20L : Math.max(6L, 14L - charges);
            if (((gameTime + i * 5L) % wispPeriod) == 0L) {
                if (!isLocalFirstPerson && charges >= 4 && level.random.nextFloat() < 0.35f) {
                    level.addParticle(ParticleTypes.SMALL_GUST, x, y + 0.05, z, vx * 0.5, 0.015, vz * 0.5);
                } else {
                    level.addParticle(ParticleTypes.CLOUD, x, y, z, vx * 0.7, 0.012, vz * 0.7);
                }
            }
        }
    }
}
