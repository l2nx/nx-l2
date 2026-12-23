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

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.model.CastleMercenary;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class SiegeGuardManager {

    private final Castle castle;

    // Replaced whole on every change, so a walk over it walks a snapshot.
    private List<Spawn> siegeGuardSpawn = List.of();

    public SiegeGuardManager(Castle castle) {
        this.castle = castle;
    }

    public List<Spawn> getSiegeGuardSpawn() {
        WorldPartition.assertOwner();
        return siegeGuardSpawn;
    }

    public void hireMerc(Player player, int npcId) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        hireMerc(player.getX(), player.getY(), player.getZ(), player.getHeading(), npcId);
    }

    public void hireMerc(int x, int y, int z, int heading, int npcId) {
        WorldPartition.assertOwner();
        MercTicketManager.getInstance()
                .saveMercenary(CastleMercenary.builder()
                        .id(EntityIds.next())
                        .castleId(castle.getResidenceId())
                        .npcId(npcId)
                        .x(x)
                        .y(y)
                        .z(z)
                        .heading(heading)
                        .build());
    }

    public void removeMerc(int npcId, int x, int y, int z) {
        WorldPartition.assertOwner();
        MercTicketManager.getInstance().deleteMercenary(npcId, x, y, z);
    }

    public void removeMercs() {
        WorldPartition.assertOwner();
        MercTicketManager.getInstance().deleteMercenaries(castle.getResidenceId());
    }

    /** Hundreds of them, and each looks for enemies as it appears. */
    public void spawnSiegeGuard() {
        WorldPartition.assertOwner();
        unspawnSiegeGuard();
        loadSiegeGuard();
        final List<Spawn> spawns = siegeGuardSpawn;
        final boolean isHired = castle.getOwnerId() > 0;
        final int hiredMax = MercTicketManager.getInstance().getMaxAllowedMerc(castle.getResidenceId());
        final int count = isHired ? Math.min(hiredMax + 1, spawns.size()) : spawns.size();
        for (Spawn spawn : spawns.subList(0, count)) {
            MassWork.run(Kind.CROWD, () -> {
                // Guards unspawned or spawned anew meanwhile end these.
                if (siegeGuardSpawn != spawns) {
                    return;
                }

                spawn.init();
                if (isHired || spawn.getRespawnDelay() == 0) {
                    spawn.stopRespawn();
                }
            });
        }
    }

    public void unspawnSiegeGuard() {
        WorldPartition.assertOwner();
        final List<Spawn> spawns = siegeGuardSpawn;
        siegeGuardSpawn = List.of();
        for (Spawn spawn : spawns) {
            // A killed guard has no last spawn and waits to appear again.
            spawn.stopRespawn();
            MassWork.run(Kind.CROWD, () -> {
                if (spawn.getLastSpawn() != null) {
                    spawn.getLastSpawn().deleteMe();
                }
            });
        }
    }

    private void loadSiegeGuard() {
        final List<Spawn> spawns = new ArrayList<>();
        try {
            if (castle.getOwnerId() > 0) {
                for (CastleMercenary mercenary :
                        MercTicketManager.getInstance().findMercenaries(castle.getResidenceId())) {
                    spawns.add(spawn(
                            mercenary.npcId(), mercenary.x(), mercenary.y(), mercenary.z(), mercenary.heading(), 0));
                }
            } else {
                for (SiegeGuardSpawn guard : CastleData.getInstance()
                        .getCastle(castle.getResidenceId())
                        .siegeGuards()) {
                    spawns.add(spawn(
                            guard.npcId(),
                            guard.spawnPoint().x(),
                            guard.spawnPoint().y(),
                            guard.spawnPoint().z(),
                            guard.spawnPoint().heading(),
                            guard.respawnDelay()));
                }
            }
        } catch (Exception e) {
            log.warn("Error loading siege guard for castle {}: {}", castle.getName(), e.getMessage(), e);
        }

        siegeGuardSpawn = List.copyOf(spawns);
    }

    private static Spawn spawn(int npcId, int x, int y, int z, int heading, int respawnDelay)
            throws ClassNotFoundException, NoSuchMethodException {
        final Spawn spawn = new Spawn(npcId);
        spawn.setAmount(1);
        spawn.setXYZ(x, y, z);
        spawn.setHeading(heading);
        spawn.setRespawnDelay(respawnDelay);
        spawn.setLocationId(0);
        return spawn;
    }
}
