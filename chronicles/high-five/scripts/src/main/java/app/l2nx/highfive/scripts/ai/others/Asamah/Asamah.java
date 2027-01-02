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
package app.l2nx.highfive.scripts.ai.others.Asamah;

import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q00111_ElrokianHuntersProof.Q00111_ElrokianHuntersProof;
import lombok.RequiredArgsConstructor;

/**
 * Asamah greets who has proven to be an Elrokian hunter otherwise than the others.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Asamah implements Script {
    private static final int ASAMAH = 32115;

    private final Quests quests;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ASAMAH).firstTalk(this::welcome).pages("32115-03.htm", "32115-04.htm");
    }

    private void welcome(Talk talk) {
        final boolean proven =
                quests.of(talk.player(), Q00111_ElrokianHuntersProof.class).isCompleted();
        talk.open(proven ? "32115-01.htm" : "32115-02.htm");
    }
}
