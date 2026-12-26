/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.gracia;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.Reentries;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.springframework.stereotype.Component;

/**
 * The Seed of Infinity goes through five stages a week: the Halls of Suffering and Erosion are attacked (1), the Heart of Infinity is
 * attacked (2), the seed stands open for a day (3), the halls are defended (4), then the heart (5).
 */
@Slf4j
@Component
public class SeedOfInfinity {
    private static final int OPEN = 3;
    private static final long OPEN_MILLIS = Duration.ofDays(1).toMillis();
    private static final int GATE = 14240102;
    private static final int INSIDE = 60010;
    private static final Location BEFORE_THE_GATE = new Location(-183285, 205996, -12896);
    private static final Location[] PLACES_INSIDE = {
        new Location(-179537, 209551, -15504),
        new Location(-179779, 212540, -15520),
        new Location(-177028, 211135, -15520),
        new Location(-176355, 208043, -15520),
        new Location(-179284, 205990, -15520),
        new Location(-182268, 208218, -15520),
        new Location(-182069, 211140, -15520),
        new Location(-176036, 210002, -11948),
        new Location(-176039, 208203, -11949),
        new Location(-183288, 208205, -11939),
        new Location(-183290, 210004, -11939),
        new Location(-187776, 205696, -9536),
        new Location(-186327, 208286, -9536),
        new Location(-184429, 211155, -9536),
        new Location(-182811, 213871, -9504),
        new Location(-180921, 216789, -9536),
        new Location(-177264, 217760, -9536),
        new Location(-173727, 218169, -9536)
    };

    /** Goes on where the server has stopped, and makes up for a day it was down at. */
    @StartupPass
    public void resume() {
        keepTheCycle();
        if (isOpen()) {
            open();
        } else if (stage() == OPEN) {
            // The day was over while the server was down.
            begin(4);
        }

        log.info("The Seed of Infinity is at stage {}", stage());
    }

    private void keepTheCycle() {
        final long next = state().cycleEndsAt();
        if (next <= ClockBridge.wallMillis()) {
            if (next > 0) {
                begin(1);
            }
            final GraciaSettings.Infinity infinity = GameSettings.GRACIA.get().infinity();
            final long cycleEndsAt =
                    Reentries.nextReset(new InstanceReenterTimeHolder(infinity.cycleDay(), infinity.cycleHour(), 0));
            GraciaSeeds.set(
                    GraciaSeed.INFINITY,
                    state().toBuilder().cycleEndsAt(cycleEndsAt).build());
        }
        WorldPartition.loop()
                .schedule(this::keepTheCycle, state().cycleEndsAt() - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
    }

    private static SeedState state() {
        return GraciaSeeds.of(GraciaSeed.INFINITY);
    }

    public int stage() {
        return state().stage();
    }

    public boolean isOpen() {
        return openForMillis() > 0;
    }

    private long openForMillis() {
        return stage() == OPEN ? state().stageBeganAt() + OPEN_MILLIS - ClockBridge.wallMillis() : 0;
    }

    /** Does nothing when the seed is at this stage already. */
    public void begin(int stage) {
        if (stage() == stage) {
            return;
        }

        final boolean wasOpen = isOpen();
        GraciaSeeds.set(
                GraciaSeed.INFINITY,
                state().toBuilder()
                        .stage(stage)
                        .kills(0)
                        .stageBeganAt(ClockBridge.wallMillis())
                        .build());
        if (stage == OPEN) {
            open();
        } else if (wasOpen) {
            close();
        }
        log.info("The Seed of Infinity begins stage {}", stage);
        DomainEvents.publish(new SeedOfInfinityStageBegan(stage));
    }

    private void open() {
        final long millis = openForMillis();
        log.info(
                "The Seed of Infinity is open until {}",
                DateFormatUtils.format(ClockBridge.wallMillis() + millis, "dd/MM/yyyy HH:mm:ss"));
        Doors.open(DoorData.getInstance().getDoor(GATE));

        WorldPartition.loop()
                .schedule(
                        () -> {
                            // Closed by a game master before, or opened again meanwhile.
                            if ((stage() == OPEN) && !isOpen()) {
                                close();
                                begin(4);
                            }
                        },
                        millis,
                        TimeUnit.MILLISECONDS);
    }

    private void close() {
        log.info("The Seed of Infinity closes");
        Doors.close(DoorData.getInstance().getDoor(GATE));
        final ZoneType inside = ZoneManager.getInstance().getZoneById(INSIDE);
        Parting.sendAwayWithLateOnes(
                inside,
                inside.getPlayersInside(),
                // Not stage(): the day's timer closes before begin(4). The zone does not tell instances apart.
                player -> !isOpen() && (player.getInstanceId() == 0) && inside.isCharacterInZone(player),
                player -> player.teleToLocation(BEFORE_THE_GATE));
    }

    /** At one of its places, by chance. */
    public void enter(Player player) {
        player.teleToLocation(PLACES_INSIDE[ClockBridge.random().nextInt(PLACES_INSIDE.length)], false);
    }

    public void countCohemenes() {
        count(1, GameSettings.GRACIA.get().infinity().cohemenesKills());
    }

    public void countEkimus() {
        count(2, GameSettings.GRACIA.get().infinity().ekimusKills());
    }

    public void countDefenceOfErosion() {
        count(4, GameSettings.GRACIA.get().infinity().erosionDefences());
    }

    /** The last one needed ends the stage. */
    private void count(int stage, int needed) {
        if (stage() != stage) {
            return;
        }

        final int count = state().kills() + 1;
        if (count < needed) {
            GraciaSeeds.set(
                    GraciaSeed.INFINITY, state().toBuilder().kills(count).build());
        } else {
            begin(stage + 1);
        }
    }

    public int cohemenesKills() {
        return stage() == 1 ? state().kills() : 0;
    }

    public int ekimusKills() {
        return stage() == 2 ? state().kills() : 0;
    }
}
