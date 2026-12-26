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
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.HandysBlockCheckerEvent;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * @author BiggBoss, Gigiikun
 */
@RequiredArgsConstructor
public final class HandysBlockCheckerEvent implements Script {
    private static final int[] MANAGERS = {32521, 32522, 32523, 32524};

    private final BlockChecker blockChecker;

    @Override
    public void register(ScriptRegistration on) {
        if (!GameSettings.BLOCK_CHECKER.get().enabled()) {
            return;
        }

        on.whenLoaded(blockChecker::openArenas);
        for (int i = 0; i < MANAGERS.length; i++) {
            final int arena = i;
            on.npc(MANAGERS[arena]).firstTalk(talk -> blockChecker.register(talk.player(), arena));
        }
    }
}
