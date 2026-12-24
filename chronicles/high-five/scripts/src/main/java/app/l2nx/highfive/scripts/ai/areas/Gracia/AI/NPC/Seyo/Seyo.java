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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Seyo;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Seyo gambles for Spirit Stone Fragments with whoever stands before him.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Seyo implements Script {
    private static final int SEYO = 32737;
    private static final int FRAGMENT = 15486;
    private static final Duration UNTIL_THE_NEXT_GAME = Duration.ofSeconds(5);

    private static final List<NpcStringId> INVITATIONS = List.of(
            NpcStringId.NO_ONE_ELSE_DON_T_WORRY_I_DON_T_BITE_HAHA,
            NpcStringId.OK_MASTER_OF_LUCK_THAT_S_YOU_HAHA_WELL_ANYONE_CAN_COME_AFTER_ALL,
            NpcStringId.SHEDDING_BLOOD_IS_A_GIVEN_ON_THE_BATTLEFIELD_AT_LEAST_IT_S_SAFE_HERE,
            NpcStringId.OK_WHO_S_NEXT_IT_ALL_DEPENDS_ON_YOUR_FATE_AND_LUCK_RIGHT_AT_LEAST_COME_AND_TAKE_A_LOOK,
            NpcStringId
                    .THERE_WAS_SOMEONE_WHO_WON_10_000_FROM_ME_A_WARRIOR_SHOULDN_T_JUST_BE_GOOD_AT_FIGHTING_RIGHT_YOU_VE_GOTTA_BE_GOOD_IN_EVERYTHING);

    private final Items items;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Table> tables = ScriptState.of(Table.class, Table::new);

    private static final class Table {
        private boolean taken;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SEYO)
                .firstTalk("32737.html")
                .link("give1", click -> play(click, 1, "32737-01.html", this::playForAHundred))
                .link("give5", click -> play(click, 5, "32737-02.html", this::playForAHandful))
                .link("give20", click -> play(click, 20, "32737-03.html", this::playForTenThousand));
    }

    private void play(Click click, int stake, String pageOfThePoor, Consumer<Click> game) {
        final Npc seyo = click.npc();
        final Table table = tables.of(seyo);
        if (table.taken) {
            click.open("32737-04.html");
        } else if (!items.take(click.player(), FRAGMENT, stake)) {
            click.open(pageOfThePoor);
        } else {
            table.taken = true;
            game.accept(click);
            timers.with(seyo).after(UNTIL_THE_NEXT_GAME, () -> {
                table.taken = false;
                speech.say(seyo, INVITATIONS.get(roll(INVITATIONS.size())));
            });
        }
    }

    private void playForAHundred(Click click) {
        final String name = click.player().getName();
        if (roll(100) == 0) {
            items.give(click.player(), FRAGMENT, 100);
            speech.say(
                    click.npc(),
                    NpcStringId.AMAZING_S1_TOOK_100_OF_THESE_SOUL_STONE_FRAGMENTS_WHAT_A_COMPLETE_SWINDLER,
                    name);
        } else {
            speech.say(click.npc(), NpcStringId.HMM_HEY_DID_YOU_GIVE_S1_SOMETHING_BUT_IT_WAS_JUST_1_HAHA, name);
        }
    }

    private void playForAHandful(Click click) {
        final String name = click.player().getName();
        final int drawn = roll(100);
        if (drawn < 20) {
            speech.say(click.npc(), NpcStringId.AHEM_S1_HAS_NO_LUCK_AT_ALL_TRY_PRAYING, name);
        } else if (drawn < 80) {
            items.give(click.player(), FRAGMENT, 1);
            speech.say(click.npc(), NpcStringId.IT_S_BETTER_THAN_LOSING_IT_ALL_RIGHT_OR_DOES_THIS_FEEL_WORSE);
        } else {
            final int won = 10 + roll(7);
            items.give(click.player(), FRAGMENT, won);
            speech.say(
                    click.npc(), NpcStringId.S1_PULLED_ONE_WITH_S2_DIGITS_LUCKY_NOT_BAD, name, Integer.toString(won));
        }
    }

    private void playForTenThousand(Click click) {
        final int drawn = roll(10_000);
        if (drawn == 0) {
            items.give(click.player(), FRAGMENT, 10_000);
            speech.say(
                    click.npc(),
                    NpcStringId.AH_IT_S_OVER_WHAT_KIND_OF_GUY_IS_THAT_DAMN_FINE_YOU_S1_TAKE_IT_AND_GET_OUTTA_HERE,
                    click.player().getName());
        } else if (drawn < 10) {
            items.give(click.player(), FRAGMENT, 1);
            speech.say(click.npc(), NpcStringId.YOU_DON_T_FEEL_BAD_RIGHT_ARE_YOU_SAD_BUT_DON_T_CRY);
        } else {
            items.give(click.player(), FRAGMENT, 1 + roll(100));
            speech.say(click.npc(), NpcStringId.A_BIG_PIECE_IS_MADE_UP_OF_LITTLE_PIECES_SO_HERE_S_A_LITTLE_PIECE);
        }
    }

    private static int roll(int sides) {
        return ClockBridge.random().nextInt(sides);
    }
}
