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
package app.l2nx.highfive.scripts.ai.areas.PlainsOfDion;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Delu Lizardmen are having a duel: whoever interrupts it has all of them against them.
 *
 * @author Gladicek
 */
@RequiredArgsConstructor
public final class PlainsOfDion implements Script {
    private static final int[] DELU_LIZARDMEN = {21104, 21105, 21107};
    private static final NpcStringId[] TO_THE_PLAYER_BY_NAME = {
        NpcStringId.S1_HOW_DARE_YOU_INTERRUPT_OUR_FIGHT_HEY_GUYS_HELP, NpcStringId.S1_HEY_WE_RE_HAVING_A_DUEL_HERE
    };
    private static final NpcStringId[] TO_THE_OTHERS = {
        NpcStringId.THE_DUEL_IS_OVER_ATTACK,
        NpcStringId.FOUL_KILL_THE_COWARD,
        NpcStringId.HOW_DARE_YOU_INTERRUPT_A_SACRED_DUEL_YOU_MUST_BE_TAUGHT_A_LESSON
    };
    private static final NpcStringId[] ANSWERS = {
        NpcStringId.DIE_YOU_COWARD, NpcStringId.KILL_THE_COWARD, NpcStringId.WHAT_ARE_YOU_LOOKING_AT
    };

    private final Neighbours neighbours;
    private final NpcAi ai;
    private final Speech speech;

    private final ScriptState<Duel> duels = ScriptState.of(Duel.class, Duel::new);

    private static final class Duel {
        private boolean isOver;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DELU_LIZARDMEN).attack(this::callTheOthers);
    }

    private void callTheOthers(Attack attack) {
        final Npc lizardman = attack.npc();
        final Duel duel = duels.of(lizardman);
        if (duel.isOver) {
            return;
        }
        duel.isOver = false;

        final RandomGenerator random = ClockBridge.random();
        final int line = random.nextInt(TO_THE_PLAYER_BY_NAME.length + TO_THE_OTHERS.length);
        if (line < TO_THE_PLAYER_BY_NAME.length) {
            speech.say(lizardman, TO_THE_PLAYER_BY_NAME[line], attack.player().getName());
        } else {
            speech.say(lizardman, TO_THE_OTHERS[line - TO_THE_PLAYER_BY_NAME.length]);
        }
        for (Npc other :
                neighbours.inSightOf(lizardman, lizardman.getTemplate().getClanHelpRange(), DELU_LIZARDMEN)) {
            if (!other.isAttackingNow()) {
                ai.attack(other, attack.player());
                speech.say(other, ANSWERS[random.nextInt(ANSWERS.length)]);
            }
        }
    }
}
