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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GraciaSeedsConfig;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.OnSeedOfInfinityStage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.Reentries;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;

@Slf4j
public class SeedOfInfinityManager {

    private static final String NEXT_CYCLE = "SoI_nextCycle";
    private static final long SOI_OPEN_TIME = 24 * 60 * 60 * 1000;

    private static final Location[] openSeedTeleportLocs = {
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

    protected SeedOfInfinityManager() {
        keepTheCycle();
        if (isSeedOpen()) {
            openSeed(getOpenedTime());
        } else if (getCurrentStage() == 3) {
            // The day was over while the server was down.
            setCurrentStage(4);
        }

        log.info("Seed of Infinity Manager: Loaded. Current stage is: {}", getCurrentStage());
    }

    /** The start of the server makes up for a day it was down at. */
    private static void keepTheCycle() {
        final GlobalVariablesManager variables = GlobalVariablesManager.getInstance();
        final long next = variables.getLong(NEXT_CYCLE, 0);
        if (next <= ClockBridge.wallMillis()) {
            if (next > 0) {
                setCurrentStage(1);
            }
            variables.set(
                    NEXT_CYCLE,
                    Reentries.nextReset(new InstanceReenterTimeHolder(
                            GraciaSeedsConfig.SOI_CYCLE_DAY, GraciaSeedsConfig.SOI_CYCLE_HOUR, 0)));
        }
        WorldPartition.loop()
                .schedule(
                        SeedOfInfinityManager::keepTheCycle,
                        variables.getLong(NEXT_CYCLE, 0) - ClockBridge.wallMillis(),
                        TimeUnit.MILLISECONDS);
    }

    public static int getCurrentStage() {
        return GlobalVariablesManager.getInstance().getInt("SoI_stage", 1);
    }

    public static long getOpenedTime() {
        if (getCurrentStage() != 3) {
            return 0;
        }

        return (GlobalVariablesManager.getInstance().getLong("SoI_opened", 0) * 1000) - ClockBridge.wallMillis();
    }

    public static void setCurrentStage(int stage) {
        if (getCurrentStage() == stage) {
            return;
        }

        if (stage == 3) {
            openSeed(SOI_OPEN_TIME);
        } else if (isSeedOpen()) {
            closeSeed();
        }

        GlobalVariablesManager.getInstance().set("SoI_stage", stage);
        setCohemenesCount(0);
        setEkimusCount(0);
        setHoEDefCount(0);
        EventDispatcher.getInstance().notifyEvent(new OnSeedOfInfinityStage(stage));
        log.info("Seed of Infinity Manager: Set to stage {}", stage);
    }

    public static boolean isSeedOpen() {
        return getOpenedTime() > 0;
    }

    public static void openSeed(long time) {
        if (time <= 0) {
            return;
        }

        final long closeTime = ClockBridge.wallMillis() + time;
        GlobalVariablesManager.getInstance().set("SoI_opened", closeTime / 1000);
        log.info(
                "Seed of Infinity Manager: Opening the seed until {}",
                DateFormatUtils.format(closeTime, "dd/MM/yyyy HH:mm:ss"));
        Doors.open(DoorData.getInstance().getDoor(14240102));

        WorldPartition.loop()
                .schedule(
                        () -> {
                            // Closed by a game master before, or opened again meanwhile.
                            if ((getCurrentStage() == 3) && !isSeedOpen()) {
                                closeSeed();
                                setCurrentStage(4);
                            }
                        },
                        time,
                        TimeUnit.MILLISECONDS);
    }

    public static void closeSeed() {
        log.info("Seed of Infinity Manager: Closing the seed.");
        GlobalVariablesManager.getInstance().remove("SoI_opened");

        Doors.close(DoorData.getInstance().getDoor(14240102));
        for (Player ch : ZoneManager.getInstance().getZoneById(60010).getPlayersInside()) {
            if (ch != null) {
                ch.teleToLocation(-183285, 205996, -12896);
            }
        }
    }

    public static void notifyCohemenesKill() {
        count(1, "SoI_CohemenesCount", GraciaSeedsConfig.SOI_COHEMENES_KILL_COUNT);
    }

    public static void notifyEkimusKill() {
        count(2, "SoI_EkimusCount", GraciaSeedsConfig.SOI_EKIMUS_KILL_COUNT);
    }

    public static void notifyHoEDefSuccess() {
        count(4, "SoI_hoedefkillcount", GraciaSeedsConfig.SOI_EROSION_DEFENCE_COUNT);
    }

    /** The last one needed ends the stage. */
    private static void count(int stage, String counter, int needed) {
        if (getCurrentStage() != stage) {
            return;
        }

        final int count = GlobalVariablesManager.getInstance().getInt(counter, 0) + 1;
        if (count < needed) {
            GlobalVariablesManager.getInstance().set(counter, count);
        } else {
            setCurrentStage(stage + 1);
        }
    }

    public static void setCohemenesCount(int i) {
        GlobalVariablesManager.getInstance().set("SoI_CohemenesCount", i);
    }

    public static void setEkimusCount(int i) {
        GlobalVariablesManager.getInstance().set("SoI_EkimusCount", i);
    }

    public static void setHoEDefCount(int i) {
        GlobalVariablesManager.getInstance().set("SoI_hoedefkillcount", i);
    }

    public static int getCohemenesCount() {
        return GlobalVariablesManager.getInstance().getInt("SoI_CohemenesCount", 0);
    }

    public static int getEkimusCount() {
        return GlobalVariablesManager.getInstance().getInt("SoI_EkimusCount", 0);
    }

    public static int getHoEDefCount() {
        return GlobalVariablesManager.getInstance().getInt("SoI_hoedefkillcount", 0);
    }

    public static void teleportInSeed(Player player) {
        player.teleToLocation(openSeedTeleportLocs[ClockBridge.random().nextInt(openSeedTeleportLocs.length)], false);
    }

    /**
     * Gets the single instance of {@code GraciaSeedsManager}.
     * @return single instance of {@code GraciaSeedsManager}
     */
    public static SeedOfInfinityManager getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SeedOfInfinityManager INSTANCE = new SeedOfInfinityManager();
    }
}
