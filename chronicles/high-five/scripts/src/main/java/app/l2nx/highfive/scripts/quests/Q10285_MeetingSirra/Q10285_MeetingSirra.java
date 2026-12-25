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
package app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.JiniaHideout;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Meeting Sirra (10285)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10285_MeetingSirra implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int FREYAS_STEWARD = 32029;
    private static final int JINIA = 32760;
    private static final int KEGOR = 32761;
    private static final int SIRRA = 32762;
    private static final int JINIA2 = 32781;

    // Misc
    private static final int MIN_LEVEL = 82;

    // Locations
    private static final Location EXIT = new Location(113793, -109342, -845, 0);
    private static final Location GARDEN_OF_FREYA = new Location(103045, -124361, -2768, 0);
    private static final int OPEN_WORLD = 0;

    private static final NpcStringId SIRRAS_WORDS =
            NpcStringId.THERE_S_NOTHING_YOU_CAN_T_SAY_I_CAN_T_LISTEN_TO_YOU_ANYMORE;

    // JiniaGuildHideout2 sets step 2, IceQueensCastle 10; nobody is set to 9.
    private static final int GO_TO_THE_HIDEOUT = 1;
    private static final int MEET_JINIA = 2;
    private static final int MEET_KEGOR = 3;
    private static final int RETURN_TO_JINIA = 4;
    private static final int UNEXPECTED_VISIT = 5;
    private static final int THE_UNFORGIVEN = 6;
    private static final int GO_TO_THE_GARDEN = 7;
    private static final int GO_TO_THE_CASTLE = 8;
    private static final int DEFEAT = 10;

    private final Quests quests;
    private final Items items;
    private final Movements movements;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10285);

        registerRafforty(quest);
        registerJinia(quest);
        registerKegor(quest);
        registerSirra(quest);
        registerTheWayToTheCastle(quest);
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(
                        player -> isStrongEnough(player)
                                && quests.of(player, Q10284_AcquisitionOfDivineSword.class)
                                        .isCompleted(),
                        "32020-04.htm")
                .offer("32020-01.htm")
                .pages("32020-02.htm")
                .accept("32020-03.htm");
        quest.talk(RAFFORTY)
                .atStep(GO_TO_THE_HIDEOUT, MEET_JINIA, MEET_KEGOR, RETURN_TO_JINIA, UNEXPECTED_VISIT, THE_UNFORGIVEN)
                .run(talk -> talk.open(isStrongEnough(talk.player()) ? "32020-06.html" : "32020-09.html"));
        quest.talk(RAFFORTY).atStep(GO_TO_THE_GARDEN, GO_TO_THE_CASTLE).open("32020-07.html");
        quest.talk(RAFFORTY).atStep(DEFEAT).run(this::reward);
        quest.talkAfterwards(RAFFORTY).open("32020-05.htm");
    }

    private void registerJinia(QuestRegistration quest) {
        quest.talk(JINIA).atStep(GO_TO_THE_HIDEOUT, MEET_JINIA).open("32760-01.html");
        quest.link(JINIA, "32760-02.html").atStep(GO_TO_THE_HIDEOUT, MEET_JINIA).run(click -> {
            click.progress().advanceTo(MEET_KEGOR);
            click.open("32760-02.html");
        });
        quest.talk(JINIA).atStep(MEET_KEGOR).open("32760-03.html");
        quest.talk(JINIA).atStep(RETURN_TO_JINIA).open("32760-04.html");
        quest.link(JINIA, "32760-05.html").atStep(RETURN_TO_JINIA).open();
        quest.link(JINIA, "32760-06.html").atStep(RETURN_TO_JINIA).run(click -> {
            JiniaHideout.bringSirra(spawns, click.npc(), SIRRAS_WORDS);
            click.progress().advanceTo(UNEXPECTED_VISIT);
            click.open("32760-06.html");
        });
        quest.talk(JINIA).atStep(UNEXPECTED_VISIT).run(talk -> {
            JiniaHideout.bringSirra(spawns, talk.npc(), SIRRAS_WORDS);
            talk.open("32760-07.html");
        });
        quest.talk(JINIA).atStep(THE_UNFORGIVEN).open("32760-08.html");
        quest.link(JINIA, "32760-09.html", "32760-10.html", "32760-11.html")
                .atStep(THE_UNFORGIVEN)
                .open();
        quest.link(JINIA, "32760-12.html").atStep(THE_UNFORGIVEN).run(click -> {
            click.progress().advanceTo(GO_TO_THE_GARDEN);
            JiniaHideout.leave(click.npc(), click.player());
            click.open("32760-12.html");
        });
        quest.talk(JINIA).atStep(GO_TO_THE_GARDEN).open("32760-15.html");
        quest.link(JINIA, "32760-13.html").atStep(GO_TO_THE_GARDEN).open();
        quest.link(JINIA, "32760-14.html")
                .atStep(GO_TO_THE_GARDEN, GO_TO_THE_CASTLE)
                .run(click -> {
                    movements.teleport(click.player(), EXIT, OPEN_WORLD);
                    click.open("32760-14.html");
                });
    }

    private static void registerKegor(QuestRegistration quest) {
        quest.talk(KEGOR).atStep(MEET_KEGOR).open("32761-01.html");
        quest.link(KEGOR, "32761-02.html").atStep(MEET_KEGOR).run(click -> {
            click.progress().advanceTo(RETURN_TO_JINIA);
            click.open("32761-02.html");
        });
        quest.talk(KEGOR).atStep(RETURN_TO_JINIA).open("32761-03.html");
        quest.talk(KEGOR).atStep(UNEXPECTED_VISIT).open("32761-04.html");
    }

    private void registerSirra(QuestRegistration quest) {
        quest.talk(SIRRA).atStep(UNEXPECTED_VISIT).open("32762-01.html");
        quest.link(
                        SIRRA,
                        "32762-02.html",
                        "32762-03.html",
                        "32762-04.html",
                        "32762-05.html",
                        "32762-06.html",
                        "32762-07.html")
                .atStep(UNEXPECTED_VISIT)
                .open();
        quest.link(SIRRA, "32762-08.html").atStep(UNEXPECTED_VISIT).run(click -> {
            click.progress().advanceTo(THE_UNFORGIVEN);
            click.open("32762-08.html");
            spawns.despawn(click.npc());
        });
        quest.talk(SIRRA).atStep(THE_UNFORGIVEN).open("32762-09.html");
    }

    private void registerTheWayToTheCastle(QuestRegistration quest) {
        quest.talk(FREYAS_STEWARD).atStep(GO_TO_THE_GARDEN).run(talk -> {
            talk.progress().advanceTo(GO_TO_THE_CASTLE);
            talk.open("32029-01.html");
        });
        quest.talk(FREYAS_STEWARD).atStep(GO_TO_THE_CASTLE).open("32029-01.html");
        quest.link(FREYAS_STEWARD, "TELEPORT").atStep(GO_TO_THE_CASTLE).run(click -> {
            if (isStrongEnough(click.player())) {
                movements.teleport(click.player(), GARDEN_OF_FREYA, OPEN_WORLD);
            } else {
                click.openNothingHere();
            }
        });

        quest.talk(JINIA2).atStep(GO_TO_THE_GARDEN, GO_TO_THE_CASTLE).open("32781-01.html");
        quest.link(JINIA2, "32781-02.html", "32781-03.html")
                .atStep(GO_TO_THE_GARDEN, GO_TO_THE_CASTLE)
                .open();
        quest.talk(JINIA2).atStep(DEFEAT).open("32781-04.html");
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 283_425);
        quests.rewardExperience(talk.player(), 939_075, 83_855);
        talk.progress().finish();
        talk.open("32020-08.html");
    }
}
