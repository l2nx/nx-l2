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
package app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.JiniaHideout;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Reunion with Sirra (10286)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10286_ReunionWithSirra implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int JINIA = 32760;
    private static final int SIRRA = 32762;
    private static final int JINIA2 = 32781;

    // Item
    private static final int BLACK_FROZEN_CORE = 15470;
    private static final int CORES = 5;

    // Misc
    private static final int MIN_LEVEL = 82;

    // Location
    private static final Location EXIT = new Location(113793, -109342, -845, 0);
    private static final int OPEN_WORLD = 0;

    private static final NpcStringId SIRRAS_WORDS = NpcStringId.YOU_ADVANCED_BRAVELY_BUT_GOT_SUCH_A_TINY_RESULT_HOHOHO;

    // JiniaGuildHideout3 sets step 2, IceQueensCastleBattle 6 and 7.
    private static final int GO_TO_THE_HIDEOUT = 1;
    private static final int HEAR_JINIA = 2;
    private static final int MEET_SIRRA = 3;
    private static final int ALL_PREPARED = 4;
    private static final int GO_TO_THE_CASTLE = 5;
    private static final int PUNISH_FREYA = 6;
    private static final int CYCLE_OF_TRAGEDY = 7;

    private final Quests quests;
    private final Items items;
    private final Movements movements;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10286).items(BLACK_FROZEN_CORE);

        registerRafforty(quest);
        registerJinia(quest);

        quest.talk(SIRRA).atStep(MEET_SIRRA).open("32762-01.html");
        quest.link(SIRRA, "32762-02.html", "32762-03.html").atStep(MEET_SIRRA).open();
        quest.link(SIRRA, "32762-04.html").atStep(MEET_SIRRA).run(this::takeTheCores);
        quest.talk(SIRRA).atStep(ALL_PREPARED).open("32762-05.html");

        quest.talk(JINIA2).atStep(CYCLE_OF_TRAGEDY).run(talk -> {
            quests.rewardExperience(talk.player(), 2_152_200, 181_070);
            talk.progress().finish();
            talk.open("32781-01.html");
        });
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(
                        player -> isStrongEnough(player)
                                && quests.of(player, Q10285_MeetingSirra.class).isCompleted(),
                        "32020-04.htm")
                .offer("32020-01.htm")
                .accept("32020-02.htm");
        quest.talk(RAFFORTY)
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA, MEET_SIRRA, ALL_PREPARED)
                .run(talk -> talk.open(isStrongEnough(talk.player()) ? "32020-06.html" : "32020-08.html"));
        quest.link(RAFFORTY, "32020-03.html")
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA, MEET_SIRRA, ALL_PREPARED)
                .open();
        quest.talk(RAFFORTY).atStep(GO_TO_THE_CASTLE, PUNISH_FREYA).open("32020-07.html");
        quest.talkAfterwards(RAFFORTY).open("32020-05.html");
    }

    private void registerJinia(QuestRegistration quest) {
        quest.talk(JINIA).atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).open("32760-01.html");
        quest.link(JINIA, "32760-02.html", "32760-03.html", "32760-04.html")
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .open();
        quest.link(JINIA, "32760-05.html").atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).run(click -> {
            JiniaHideout.bringSirra(spawns, click.npc(), SIRRAS_WORDS);
            click.progress().advanceTo(MEET_SIRRA);
            click.open("32760-05.html");
        });
        quest.talk(JINIA).atStep(MEET_SIRRA).run(talk -> {
            JiniaHideout.bringSirra(spawns, talk.npc(), SIRRAS_WORDS);
            talk.open("32760-05.html");
        });
        quest.talk(JINIA).atStep(ALL_PREPARED).open("32760-06.html");
        quest.link(JINIA, "32760-07.html").atStep(ALL_PREPARED).run(click -> {
            click.progress().advanceTo(GO_TO_THE_CASTLE);
            JiniaHideout.leave(click.npc(), click.player());
            click.open("32760-07.html");
        });
        // Its link leads out of the hideout.
        quest.talk(JINIA).atStep(GO_TO_THE_CASTLE).open("32760-07.html");
        quest.link(JINIA, "32760-08.html").atStep(GO_TO_THE_CASTLE).run(click -> {
            movements.teleport(click.player(), EXIT, OPEN_WORLD);
            click.open("32760-08.html"); // TODO: missing "jinia_npc_q10286_10.htm"
        });
    }

    private void takeTheCores(QuestClick click) {
        if (!items.has(click.player(), BLACK_FROZEN_CORE)) {
            items.give(click.player(), BLACK_FROZEN_CORE, CORES);
        }
        click.progress().advanceTo(ALL_PREPARED);
        click.open("32762-04.html");
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }
}
