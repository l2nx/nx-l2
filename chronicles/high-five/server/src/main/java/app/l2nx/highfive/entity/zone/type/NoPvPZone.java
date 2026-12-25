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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpSettings.PeaceZones;
import app.l2nx.highfive.siege.SiegeSides;

/**
 * No PVP Zone
 * @author Edoo
 */
@SingleWriter
public class NoPvPZone extends ZoneType {
    private final ZoneMark noPvp = new ZoneMark(ZoneId.NO_PVP);

    public NoPvPZone(int id) {
        super(id);
    }

    @Override
    protected void onEnter(Creature creature) {
        final PeaceZones peaceZones = GameSettings.PVP.get().peaceZones();
        if (creature instanceof Player player) {
            if ((peaceZones == PeaceZones.ALL_BUT_SIEGE_SIDES) && (SiegeSides.shown(player) != null)) {
                return;
            }
        }

        if (peaceZones != PeaceZones.NOBODY) {
            noPvp.give(creature);
        }

        if (creature.isPlayer()) {
            creature.broadcastInfo();
        }
    }

    @Override
    protected void onExit(Creature creature) {
        noPvp.takeBack(creature);

        if (creature.isPlayer() && !creature.isTeleporting()) {
            creature.broadcastInfo();
        }
    }

    @Override
    public void setEnabled(boolean value) {
        WorldPartition.assertOwner();
        super.setEnabled(value);
        if (value) {
            for (Player player : World.getPlayers()) {
                if ((player != null) && isInsideZone(player)) {
                    revalidateInZone(player);

                    if (player.getSummon() != null) {
                        revalidateInZone(player.getSummon());
                    }
                }
            }
        } else {
            try (Snapshot<Creature> inside = ScratchBuffers.empty()) {
                collectCharactersInside(inside);
                for (Creature creature : inside) {
                    removeCharacter(creature);
                }
            }
        }
    }
}
