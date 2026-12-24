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
package app.l2nx.highfive.scripts.custom.events.Elpies;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.EventMonster;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Elpies extends Event {
    // NPC
    private static final int ELPY = 900100;

    // Amount of Elpies to spawn when the event starts.
    private static final int ELPY_AMOUNT = 100;

    // Event duration in minutes
    private static final int EVENT_DURATION_MINUTES = 2;
    // @formatter:off
    private static final int[][] DROPLIST_CONSUMABLES = {
        // itemId, chance, min amount, max amount
        {1540, 80, 10, 15}, // Quick Healing Potion
        {1538, 60, 5, 10}, // Blessed Scroll of Escape
        {3936, 40, 5, 10}, // Blessed Scroll of Ressurection
        {6387, 25, 5, 10}, // Blessed Scroll of Ressurection Pets
        {22025, 15, 5, 10}, // Powerful Healing Potion
        {6622, 10, 1, 1}, // Giant's Codex
        {20034, 5, 1, 1}, // Revita Pop
        {20004, 1, 1, 1}, // Energy Ginseng
        {20004, 0, 1, 1} // Energy Ginseng
    };

    private static final int[][] DROPLIST_CRYSTALS = {
        {1458, 80, 50, 100}, // Crystal D-Grade
        {1459, 60, 40, 80}, // Crystal C-Grade
        {1460, 40, 30, 60}, // Crystal B-Grade
        {1461, 20, 20, 30}, // Crystal A-Grade
        {1462, 0, 10, 20} // Crystal S-Grade
    };
    // @formatter:on

    // Non-final variables
    private static boolean EVENT_ACTIVE = false;
    private ScheduledFuture<?> eventTask = null;
    private final Set<Npc> elpies = new LinkedHashSet<>(ELPY_AMOUNT);
    private final InTurns turns = new InTurns();

    // With those who still come.
    private int alive;

    private Elpies() {
        addSpawnId(ELPY);
        addKillId(ELPY);
    }

    @Override
    public void onActivate() {
        loadSchedules("data/scripts/custom/events/Elpies/config.xml");
    }

    @Override
    public void onTimerEvent(String event, StatSet params, Npc npc, Player player) {
        if (event.startsWith(SCHEDULE_TIMER)) {
            eventStart(null);
            scheduleStart(event, params);
        }
    }

    @Override
    public boolean eventBypass(Player player, String bypass) {
        return false;
    }

    @Override
    public boolean eventStart(Player eventMaker) {
        if (EVENT_ACTIVE) {
            return false;
        }

        // Check Custom Table - we use custom NPCs.
        if (!GeneralConfig.CUSTOM_NPC_DATA) {
            log.info("{}: Event can't be started because custom NPC table is disabled!", getName());
            refuse(eventMaker, "Event " + getName() + " can't be started because custom NPC table is disabled!");
            return false;
        }

        EVENT_ACTIVE = true;

        final EventLocation randomLoc = getRandomEntry(EventLocation.values());
        final long despawnDelay = EVENT_DURATION_MINUTES * 60000;
        alive = ELPY_AMOUNT;
        turns.bring(
                Collections.nCopies(ELPY_AMOUNT, randomLoc),
                place -> elpies.add(
                        addSpawn(ELPY, place.getRandomX(), place.getRandomY(), place.getZ(), 0, true, despawnDelay)));

        World.broadcastToAllOnlinePlayers("*Squeak Squeak*");
        World.broadcastToAllOnlinePlayers("Elpy invasion in " + randomLoc.getName());
        World.broadcastToAllOnlinePlayers("Help us exterminate them!");
        World.broadcastToAllOnlinePlayers("You have " + EVENT_DURATION_MINUTES + " minutes!");
        eventTask = WorldPartition.loop()
                .schedule(
                        () -> {
                            World.broadcastToAllOnlinePlayers("Time is up!");
                            eventStop();
                        },
                        despawnDelay,
                        TimeUnit.MILLISECONDS);
        return true;
    }

    @Override
    public boolean eventStop() {
        if (!EVENT_ACTIVE) {
            return false;
        }

        EVENT_ACTIVE = false;
        if (eventTask != null) {
            eventTask.cancel(true);
            eventTask = null;
        }

        turns.sendAway(elpies, Npc::deleteMe);
        elpies.clear();

        World.broadcastToAllOnlinePlayers("*Squeak Squeak*");
        World.broadcastToAllOnlinePlayers("Elpy Event finished!");
        return true;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        if (EVENT_ACTIVE) {
            elpies.remove(npc);

            dropItem(npc, killer, DROPLIST_CONSUMABLES);
            dropItem(npc, killer, DROPLIST_CRYSTALS);
            alive--;
            if (alive == 0) {
                World.broadcastToAllOnlinePlayers("All elpies have been killed!");
                eventStop();
            }
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        ((EventMonster) npc).eventSetDropOnGround(true);
        ((EventMonster) npc).eventSetBlockOffensiveSkills(true);
    }

    private enum EventLocation {
        ADEN("Aden", 146558, 148341, 26622, 28560, -2200),
        DION("Dion", 18564, 19200, 144377, 145782, -3081),
        GLUDIN("Gludin", -84040, -81420, 150257, 151175, -3125),
        HV("Hunters Village", 116094, 117141, 75776, 77072, -2700),
        OREN("Oren", 82048, 82940, 53240, 54126, -1490);

        @Getter
        private final String name;

        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;

        @Getter
        private final int z;

        EventLocation(String name, int minX, int maxX, int minY, int maxY, int z) {
            this.name = name;
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.z = z;
        }

        public int getRandomX() {
            return getRandom(minX, maxX);
        }

        public int getRandomY() {
            return getRandom(minY, maxY);
        }
    }

    private void dropItem(Npc mob, Player player, int[][] droplist) {
        final int chance = getRandom(100);
        for (int[] drop : droplist) {
            if (chance >= drop[1]) {
                mob.dropItem(player, drop[0], getRandom(drop[2], drop[3]));
                break;
            }
        }
    }

    public static void main(String[] args) {
        new Elpies();
    }
}
