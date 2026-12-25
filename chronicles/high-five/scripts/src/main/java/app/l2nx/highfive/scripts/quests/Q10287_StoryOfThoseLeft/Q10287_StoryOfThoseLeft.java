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
package app.l2nx.highfive.scripts.quests.Q10287_StoryOfThoseLeft;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.JiniaHideout;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Story of Those Left (10287)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10287_StoryOfThoseLeft implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int JINIA = 32760;
    private static final int KEGOR = 32761;

    // Misc
    private static final int MIN_LEVEL = 82;
    /** The links name them by these numbers. */
    private static final int[] FORGOTTEN_SCROLLS = {10549, 10550, 10551, 10552, 10553, 14219};

    // Location
    private static final Location EXIT = new Location(113793, -109342, -845, 0);
    private static final int OPEN_WORLD = 0;

    // JiniaGuildHideout4 sets step 2.
    private static final int GO_TO_THE_HIDEOUT = 1;
    private static final int HEAR_JINIA = 2;
    private static final int HEAR_KEGOR = 3;
    private static final int LONG_FAREWELL = 4;
    private static final int CHOOSE_THE_REWARD = 5;

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10287);

        registerRafforty(quest);
        registerJinia(quest);

        quest.talk(KEGOR).atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).open("32761-04.html");
        quest.talk(KEGOR).atStep(HEAR_KEGOR).open("32761-01.html");
        quest.link(KEGOR, "32761-02.html").atStep(HEAR_KEGOR).open();
        quest.link(KEGOR, "32761-03.html").atStep(HEAR_KEGOR).run(click -> {
            click.progress().advanceTo(LONG_FAREWELL);
            click.open("32761-03.html");
        });
        quest.talk(KEGOR).atStep(LONG_FAREWELL).open("32761-05.html");
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(
                        player -> isStrongEnough(player)
                                && quests.of(player, Q10286_ReunionWithSirra.class)
                                        .isCompleted(),
                        "32020-03.htm")
                .offer("32020-01.htm")
                .accept("32020-02.htm");
        quest.talk(RAFFORTY)
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA, HEAR_KEGOR, LONG_FAREWELL)
                .run(talk -> talk.open(isStrongEnough(talk.player()) ? "32020-05.html" : "32020-06.html"));
        quest.talk(RAFFORTY).atStep(CHOOSE_THE_REWARD).open("32020-07.html");
        quest.link(RAFFORTY, "32020-08.html").atStep(CHOOSE_THE_REWARD).open();
        for (int scroll : FORGOTTEN_SCROLLS) {
            quest.link(RAFFORTY, String.valueOf(scroll))
                    .atStep(CHOOSE_THE_REWARD)
                    .run(click -> {
                        items.reward(click.player(), scroll, 1);
                        click.progress().finish();
                        click.open("32020-09.html");
                    });
        }
        quest.talkAfterwards(RAFFORTY).open("32020-04.html");
    }

    private void registerJinia(QuestRegistration quest) {
        quest.talk(JINIA).atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).open("32760-01.html");
        quest.link(JINIA, "32760-02.html").atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).open();
        quest.link(JINIA, "32760-03.html").atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).run(click -> {
            click.progress().advanceTo(HEAR_KEGOR);
            click.open("32760-03.html");
        });
        quest.talk(JINIA).atStep(HEAR_KEGOR).open("32760-04.html");
        quest.talk(JINIA).atStep(LONG_FAREWELL).run(talk -> {
            talk.progress().advanceTo(CHOOSE_THE_REWARD);
            JiniaHideout.leave(talk.npc(), talk.player());
            talk.open("32760-05.html");
        });
        // Its link leads out of the hideout.
        quest.talk(JINIA).atStep(CHOOSE_THE_REWARD).open("32760-05.html");
        quest.link(JINIA, "32760-06.html").atStep(CHOOSE_THE_REWARD).run(click -> {
            movements.teleport(click.player(), EXIT, OPEN_WORLD);
            click.open("32760-06.html"); // TODO: missing "jinia_npc_q10287_06.htm"
        });
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }
}
