/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.entity.actor.holders.player;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.model.CoupleRow;
import java.time.Instant;
import java.util.Calendar;
import java.util.UUID;

/**
 * @author evill33t
 */
@SingleWriter
public class Couple {
    private final long id;
    private final UUID firstCharacterId;
    private final UUID secondCharacterId;
    private final int player1Id;
    private final int player2Id;
    private boolean maried;
    private final Calendar affiancedDate;

    /** Holds the engagement date until the couple marries. */
    private Calendar weddingDate;

    public Couple(CoupleRow row) {
        id = row.id();
        firstCharacterId = row.firstCharacterId();
        secondCharacterId = row.secondCharacterId();
        player1Id = IdManager.getInstance().handleOf(firstCharacterId);
        player2Id = IdManager.getInstance().handleOf(secondCharacterId);
        maried = row.marriedAt() != null;
        affiancedDate = ClockBridge.calendar();
        affiancedDate.setTimeInMillis(epochMillisOrZero(row.engagedAt()));
        weddingDate = ClockBridge.calendar();
        weddingDate.setTimeInMillis(epochMillisOrZero(maried ? row.marriedAt() : row.engagedAt()));
    }

    public CoupleRow row() {
        WorldPartition.assertOwner();
        return CoupleRow.builder()
                .id(id)
                .firstCharacterId(firstCharacterId)
                .secondCharacterId(secondCharacterId)
                .engagedAt(Instant.ofEpochMilli(affiancedDate.getTimeInMillis()))
                .marriedAt(maried ? Instant.ofEpochMilli(weddingDate.getTimeInMillis()) : null)
                .build();
    }

    public long getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public int getPlayer1Id() {
        WorldPartition.assertOwner();
        return player1Id;
    }

    public int getPlayer2Id() {
        WorldPartition.assertOwner();
        return player2Id;
    }

    /** @return a copy, the couple's own calendar stays unchanged */
    public Calendar getAffiancedDate() {
        WorldPartition.assertOwner();
        return (Calendar) affiancedDate.clone();
    }

    /** @return a copy, the couple's own calendar stays unchanged */
    public Calendar getWeddingDate() {
        WorldPartition.assertOwner();
        return (Calendar) weddingDate.clone();
    }

    public void marry() {
        WorldPartition.assertOwner();
        weddingDate = ClockBridge.calendar();
        maried = true;
    }

    public boolean getMaried() {
        WorldPartition.assertOwner();
        return maried;
    }
}
