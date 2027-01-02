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
package app.l2nx.highfive.scripts.instances.SSQElcadiasTent;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt.Q10292_SevenSignsGirlOfDoubt;
import app.l2nx.highfive.scripts.quests.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom;
import app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence.Q10294_SevenSignsToTheMonasteryOfSilence;
import app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;

/**
 * @author Adry_85
 */
public final class SSQElcadiasTent implements Script {
    private static final int ELCADIA = 32784;
    private static final int GRUFF_LOOKING_MAN = 32862;

    private static final int TEMPLATE_ID = 158;
    private static final Location START = new Location(89797, -238081, -9632);
    private static final Location EXIT = new Location(43347, -87923, -2820);

    private static final int MEET_FRANZ = 1;

    private final Quests quests;
    private final ReflectionScope<Object> tent;

    SSQElcadiasTent(Reflections reflections, Quests quests) {
        tent = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GRUFF_LOOKING_MAN).firstTalk("32862.html").talk(this::letIn);
        tent.npc(on, ELCADIA).firstTalk("32784.html").talk(talk -> tent.leave(talk.player(), EXIT));
    }

    private void letIn(Talk talk) {
        if (isExpected(talk.player())) {
            tent.enter(talk.player(), START);
        } else {
            talk.open("32862-01.html");
        }
    }

    private boolean isExpected(Player player) {
        final QuestProgress doubt = quests.of(player, Q10292_SevenSignsGirlOfDoubt.class);
        final QuestProgress book = quests.of(player, Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.class);
        final QuestProgress monastery = quests.of(player, Q10294_SevenSignsToTheMonasteryOfSilence.class);
        return (doubt.isStarted() && !doubt.isAtStep(MEET_FRANZ))
                || (doubt.isCompleted() && book.mayBegin())
                || book.isStarted()
                || (book.isCompleted() && monastery.mayBegin())
                || Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.isExpectedInTheTent(quests, player);
    }
}
