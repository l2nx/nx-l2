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
package app.l2nx.highfive.scripts.quests.Q00635_IntoTheDimensionalRift;

import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.sevensigns.RiftEntered;
import app.l2nx.highfive.sevensigns.RiftLeft;
import lombok.RequiredArgsConstructor;

/**
 * Into the Dimensional Rift (635): stands in the quest log of a player while they are in the rift. No NPC gives it.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00635_IntoTheDimensionalRift implements Script {
    private final Quests quests;

    @Override
    public void register(ScriptRegistration on) {
        quests.define(on, 635);
        on.happened(RiftEntered.class, entered -> begin(quests.of(entered.player(), getClass())));
        on.happened(RiftLeft.class, left -> end(quests.of(left.player(), getClass())));
        // Who was inside when the server stopped enters the game in the waiting room.
        on.players().entered(player -> forget(quests.of(player, getClass())));
    }

    private static void begin(QuestProgress progress) {
        if (progress.mayBegin()) {
            progress.start();
        }
    }

    private static void end(QuestProgress progress) {
        if (progress.isAtStep(1)) {
            progress.finishRepeatable();
        }
    }

    private static void forget(QuestProgress progress) {
        if (progress.isStarted()) {
            progress.drop();
        }
    }
}
