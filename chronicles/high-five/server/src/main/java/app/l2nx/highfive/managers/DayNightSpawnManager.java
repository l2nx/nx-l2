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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * @author godson
 */
@Slf4j
@SingleWriter
public class DayNightSpawnManager {

    private final ArrayList<Spawn> dayCreatures = new ArrayList<>();
    private final ArrayList<Spawn> nightCreatures = new ArrayList<>();

    protected DayNightSpawnManager() {}

    public void addDayCreature(Spawn spawnDat) {
        WorldPartition.assertOwner();
        dayCreatures.add(spawnDat);
    }

    public void addNightCreature(Spawn spawnDat) {
        WorldPartition.assertOwner();
        nightCreatures.add(spawnDat);
    }

    public void spawnDayCreatures() {
        WorldPartition.assertOwner();
        spawnCreatures(nightCreatures, dayCreatures, "night", "day");
    }

    public void spawnNightCreatures() {
        WorldPartition.assertOwner();
        spawnCreatures(dayCreatures, nightCreatures, "day", "night");
    }

    // More than a thousand, one after another: the world does not wait for them. A change that comes meanwhile goes
    // behind this one.
    private void spawnCreatures(List<Spawn> gone, List<Spawn> come, String goneName, String comeName) {
        // The walks go over copies: a spawn or a deletion runs game code that may add day or night creatures.
        try (ScratchBuffers.Snapshot<Spawn> spawns = ScratchBuffers.snapshot(gone)) {
            for (Spawn spawn : spawns) {
                MassWork.run(Kind.HOUR, () -> {
                    spawn.stopRespawn();
                    final Npc last = spawn.getLastSpawn();
                    if (last != null) {
                        last.deleteMe();
                    }
                });
            }
        }
        try (ScratchBuffers.Snapshot<Spawn> spawns = ScratchBuffers.snapshot(come)) {
            for (Spawn spawn : spawns) {
                MassWork.run(Kind.HOUR, () -> {
                    spawn.startRespawn();
                    spawn.doSpawn();
                });
            }
        }
        MassWork.run(
                Kind.HOUR,
                () -> log.info(
                        "The creatures of the {} have gone, {} of the {} have come", goneName, come.size(), comeName));
    }

    private void changeMode(int mode) {
        if (nightCreatures.isEmpty() && dayCreatures.isEmpty()) {
            return;
        }

        switch (mode) {
            case 0: {
                spawnDayCreatures();
                break;
            }
            case 1: {
                spawnNightCreatures();
                break;
            }
            default: {
                log.warn("Wrong mode sent");
                break;
            }
        }
    }

    public DayNightSpawnManager trim() {
        WorldPartition.assertOwner();
        nightCreatures.trimToSize();
        dayCreatures.trimToSize();
        return this;
    }

    public void notifyChangeMode() {
        WorldPartition.assertOwner();
        try {
            changeMode(GameTimeTaskManager.getInstance().isNight() ? 1 : 0);
        } catch (Exception e) {
            log.warn("Error while notifyChangeMode(): {}", e.getMessage(), e);
        }
    }

    public static DayNightSpawnManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DayNightSpawnManager INSTANCE = new DayNightSpawnManager();
    }
}
