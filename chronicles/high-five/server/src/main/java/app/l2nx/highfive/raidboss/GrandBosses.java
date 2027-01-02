/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What of an epic boss outlives a restart: its status, where it stood, its health and the date of its return. */
@Component
@RequiredArgsConstructor
public class GrandBosses {
    private static final BossStatus[] BY_CODE = BossStatus.values();

    private final GrandBossManager stored;
    private final Spawns spawns;
    private final Map<Integer, Return> returns = new HashMap<>();

    @Builder(toBuilder = true)
    private record Return(ScheduledFuture<?> timer, Runnable code) {}

    public BossStatus status(int bossId) {
        return BY_CODE[stored.getStatus(bossId)];
    }

    public void setStatus(int bossId, BossStatus status) {
        stored.setStatus(bossId, status.ordinal());
    }

    /** A new boss in full health. */
    public Npc spawn(int bossId, Location place) {
        final Npc boss = spawns.spawn(bossId, place);
        stored.addBoss((GrandBoss) boss);
        return boss;
    }

    /** The one that is stored, also when a game master has put up another; {@code null} before the first has come. */
    public Npc find(int bossId) {
        return stored.getBoss(bossId);
    }

    /** The boss as the last save knew it, but at this place. */
    public Npc restore(int bossId, Location place) {
        final Npc boss = spawn(bossId, place);
        final StatSet state = stored.getStatSet(bossId);
        Health.setHp(boss, state.getDouble("currentHP"));
        Health.setMp(boss, state.getDouble("currentMP"));
        return boss;
    }

    /** Where the last save saw the boss. */
    public Location storedPlace(int bossId) {
        final StatSet state = stored.getStatSet(bossId);
        return new Location(
                state.getInt("loc_x"), state.getInt("loc_y"), state.getInt("loc_z"), state.getInt("heading"));
    }

    public Instant storedReturn(int bossId) {
        return Instant.ofEpochMilli(stored.getStatSet(bossId).getLong("respawn_time"));
    }

    /**
     * Stores the date and runs the code then, or in the next pass if it is past. A later call for the boss
     * replaces it. After a restart the script calls again with {@link #storedReturn}.
     */
    public void returnAt(int bossId, Instant date, Runnable code) {
        cancelReturn(bossId);
        storeReturn(bossId, date.toEpochMilli());
        final long delay = Math.max(0, date.toEpochMilli() - ClockBridge.wallMillis());
        final ScheduledFuture<?> timer = WorldPartition.loop()
                .schedule(
                        () -> {
                            returns.remove(bossId);
                            code.run();
                        },
                        delay,
                        TimeUnit.MILLISECONDS);
        returns.put(bossId, Return.builder().timer(timer).code(code).build());
    }

    /** The boss is dead until then; the code runs as by {@link #returnAt}. */
    public void died(int bossId, Instant comesBack, Runnable code) {
        returnAt(bossId, comesBack, code);
        stored.recordDeath(bossId, BossStatus.DEAD.ordinal(), comesBack);
    }

    /** Runs the code of {@link #returnAt} without waiting for the date. */
    public void returnNow(int bossId) {
        final Return waiting = cancelReturn(bossId);
        storeReturn(bossId, ClockBridge.wallMillis());
        waiting.code().run();
    }

    private Return cancelReturn(int bossId) {
        final Return waiting = returns.remove(bossId);
        if (waiting != null) {
            waiting.timer().cancel(false);
        }
        return waiting;
    }

    private void storeReturn(int bossId, long wallMillis) {
        stored.getStatSet(bossId).set("respawn_time", wallMillis);
    }

    /** Lets game masters reach the fight. */
    public void operate(int bossId, BossFight fight) {
        stored.addFight(bossId, fight);
    }
}
