/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.config.custom.HellboundStatusConfig;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.handlers.chat.commands.admin.AdminHellbound;
import app.l2nx.highfive.scripts.handlers.chat.commands.voiced.Hellbound;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * Hellbound Engine.
 * @author Zoey76
 */
@Slf4j
public class HellboundEngine extends Script {
    // @formatter:off
    private static final ServerValue LEVEL = ServerValue.named("HellboundEngine", "level");
    private static final ServerValue TRUST = ServerValue.named("HellboundEngine", "trust");
    private static final int[][] DOOR_LIST = {
        {19250001, 5},
        {19250002, 5},
        {20250001, 9},
        {20250002, 7}
    };
    private static final int[] MAX_TRUST = {
        0, 300000, 600000, 1000000, 1010000, 1400000, 1490000, 2000000, 2000001, 2500000, 4000000, 0
    };
    // @formatter:on

    // Monsters
    private static final int DEREK = 18465;

    // Engine
    private static final int UPDATE_INTERVAL = 60000; // 1 minute.
    private static final String UPDATE_EVENT = "UPDATE";

    @Getter
    private int cachedLevel = -1;

    @Getter
    private int maxTrust = 0;

    @Getter
    private int minTrust = 0;

    private final InTurns turns = new InTurns();

    private static HellboundEngine instance;

    public HellboundEngine() {
        addKillId(HellboundPointData.getInstance().getPointsInfo().keySet());
        addHandler(AdminCommandHandler.getInstance(), new AdminHellbound());
        if (HellboundStatusConfig.HELLBOUND_STATUS) {
            addHandler(VoicedCommandHandler.getInstance(), new Hellbound());
        }

        startQuestTimer(UPDATE_EVENT, 1000, null, null);

        log.info("Level: {}", getLevel());
        log.info("Trust: {}", getTrust());
        log.info("Status: {}", (isLocked() ? "locked." : "unlocked."));
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equals(UPDATE_EVENT)) {
            int level = getLevel();
            if ((level > 0) && (level == cachedLevel)) {
                if ((getTrust() == maxTrust) && (level != 4)) // Only exclusion is kill of Derek.
                {
                    level++;
                    setLevel(level);
                    onLevelChange(level);
                }
            } else {
                onLevelChange(level); // First run or changed by administrator.
            }

            startQuestTimer(UPDATE_EVENT, UPDATE_INTERVAL, null, null);
        }

        return super.onEvent(event, npc, player);
    }

    private void doSpawn() {
        final HellboundSpawns hellboundSpawns = HellboundSpawns.getInstance();
        final int level = getLevel();
        final Map<Boolean, List<Spawn>> ofThisLevel = hellboundSpawns.getSpawns().stream()
                .collect(Collectors.partitioningBy(spawn -> level >= hellboundSpawns.getSpawnMinLevel(spawn)
                        && level <= hellboundSpawns.getSpawnMaxLevel(spawn)));

        turns.sendAwaySpawned(ofThisLevel.get(false), npc -> {
            if (npc.isSpawned()) {
                npc.deleteMe();
            }
        });
        turns.bring(ofThisLevel.get(true), HellboundEngine::bring);

        log.info(
                "Level {} has {} spawns, {} others do not belong to it.",
                level,
                ofThisLevel.get(true).size(),
                ofThisLevel.get(false).size());
    }

    private static void bring(Spawn spawn) {
        spawn.startRespawn();
        final Npc npc = spawn.getLastSpawn();
        if (npc == null) {
            spawn.doSpawn();
            return;
        }

        if (npc.isDecayed()) {
            npc.setDecayed(false);
        }

        if (npc.isDead()) {
            npc.doRevive();
        }

        if (!npc.isSpawned()) {
            npc.spawnMe();
        }

        Health.fillHpMp(npc);
    }

    /**
     * Gets the Hellbound level.
     * @return the level
     */
    public int getLevel() {
        return (int) LEVEL.get();
    }

    /**
     * Sets the Hellbound level.
     * @param lvl the level to set
     */
    public void setLevel(int lvl) {
        if (lvl == getLevel()) {
            return;
        }

        log.info("Changing level from {} to {}.", getLevel(), lvl);

        LEVEL.set(lvl);
    }

    /**
     * Gets the trust.
     * @return the trust
     */
    public int getTrust() {
        return (int) TRUST.get();
    }

    /**
     * Sets the truest.
     * @param trust the trust to set
     */
    private void setTrust(int trust) {
        TRUST.set(trust);
    }

    /**
     * Verifies if Hellbound is locked.
     * @return {@code true} if Hellbound is locked, {@code false} otherwise
     */
    public boolean isLocked() {
        return getLevel() <= 0;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int npcId = npc.getId();
        final HellboundPointData hellboundPointData = HellboundPointData.getInstance();
        if (hellboundPointData.getPointsInfo().containsKey(npcId)) {
            if ((getLevel() >= hellboundPointData.getMinHbLvl(npcId))
                    && (getLevel() <= hellboundPointData.getMaxHbLvl(npcId))
                    && ((hellboundPointData.getLowestTrustLimit(npcId) == 0)
                            || (getTrust() > hellboundPointData.getLowestTrustLimit(npcId)))) {
                updateTrust(hellboundPointData.getPointsAmount(npcId), true);
            }

            if ((npcId == DEREK) && (getLevel() == 4)) {
                setLevel(5);
            }
        }
    }

    /**
     * Called on every level change.
     * @param newLevel the new level
     */
    public void onLevelChange(int newLevel) {
        try {
            setMaxTrust(MAX_TRUST[newLevel]);
            setMinTrust(MAX_TRUST[newLevel - 1]);
        } catch (Exception e) {
            setMaxTrust(0);
            setMinTrust(0);
        }

        updateTrust(0, false);

        doSpawn();

        for (int[] doorData : DOOR_LIST) {
            try {
                final Door door = DoorData.getInstance().getDoor(doorData[0]);
                if (door.isOpen()) {
                    if (newLevel < doorData[1]) {
                        Doors.close(door);
                    }
                } else {
                    if (newLevel >= doorData[1]) {
                        Doors.open(door);
                    }
                }
            } catch (Exception e) {
                log.warn(": Doors problem!{}", e.getMessage());
            }
        }

        if (cachedLevel > 0) {
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.HELLBOUND_LEVEL_REACHED)
                    .number(newLevel)
                    .build());
            log.info("New level: {}", newLevel);
        }

        cachedLevel = newLevel;
    }

    /**
     * Sets the maximum trust for the current level.
     * @param trust the maximum trust
     */
    private void setMaxTrust(int trust) {
        maxTrust = trust;
        if ((maxTrust > 0) && (getTrust() > maxTrust)) {
            setTrust(maxTrust);
        }
    }

    /**
     * Sets the minimum trust for the current level.
     * @param trust the minimum trust
     */
    private void setMinTrust(int trust) {
        minTrust = trust;

        if (getTrust() >= maxTrust) {
            setTrust(minTrust);
        }
    }

    @Override
    public void onActivate() {
        instance = this;
    }

    /**
     * Updates the trust.
     * @param trust the trust
     * @param useRates if {@code true} it will use Hellbound trust rates
     */
    public void updateTrust(int trust, boolean useRates) {
        if (isLocked()) {
            return;
        }

        int reward = trust;
        if (useRates) {
            reward = (int)
                    (trust * (trust > 0 ? RatesConfig.RATE_HB_TRUST_INCREASE : RatesConfig.RATE_HB_TRUST_DECREASE));
        }

        final int finalTrust = Math.max(getTrust() + reward, minTrust);
        if (maxTrust > 0) {
            setTrust(Math.min(finalTrust, maxTrust));
        } else {
            setTrust(finalTrust);
        }
    }

    public static HellboundEngine getInstance() {
        return instance;
    }
}
