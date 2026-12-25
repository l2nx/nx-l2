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
package app.l2nx.highfive.scripts.quests.Q00712_PathToBecomingALordOren;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Oren (712)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00712_PathToBecomingALordOren implements Script {
    private static final int OREN_CASTLE = 4;

    // NPCs
    private static final int BRASSEUR = 35226;
    private static final int CROOP = 30676;
    private static final int MARTY = 30169;
    private static final int VALLERIA = 30176;

    private static final int[] OEL_MAHUMS = {
        20575, // Oel Mahum Warrior
        20576 // Oel Mahum Witch Doctor
    };

    private static final int NEBULITE_ORB = 13851;
    private static final int ORBS_NEEDED = 299;

    // Steps
    private static final int WAIT_FOR_BRASSEUR = 1;
    private static final int MEET_CROOP = 2;
    private static final int SEND_A_MEMBER_TO_MARTY = 3;
    private static final int SEND_A_MEMBER_TO_VALLERIA = 4;
    private static final int INFORM_CROOP = 5;
    private static final int SWEEP_THE_OEL_MAHUMS = 6;
    private static final int BRING_THE_ORBS = 7;
    private static final int RETURN_TO_BRASSEUR = 8;

    private final Quests quests;
    private final Items items;
    private final CastleLords lords;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 712).items(NEBULITE_ORB);

        lords.offer(quest, OREN_CASTLE, BRASSEUR).pages("35226-02.html").accept("35226-03.html");
        quest.talk(BRASSEUR).atStep(WAIT_FOR_BRASSEUR).run(lords.atCourt(OREN_CASTLE, talk -> {
            talk.progress().advanceTo(MEET_CROOP);
            talk.open("35226-04.html");
        }));
        quest.talk(BRASSEUR).atStep(MEET_CROOP).run(lords.atCourt(OREN_CASTLE, "35226-04.html"));
        quest.talk(BRASSEUR).atStep(RETURN_TO_BRASSEUR).run(lords.atCourt(OREN_CASTLE, "35226-05.html"));
        quest.link(BRASSEUR, "35226-06.html")
                .atStep(RETURN_TO_BRASSEUR)
                .run(lords.crowning(
                        OREN_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_OREN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_OREN,
                        "35226-06.html"));

        registerCroop(quest);
        registerTheIvoryTower(on, quest);

        quest.kill(OEL_MAHUMS)
                .atStep(SWEEP_THE_OEL_MAHUMS, BRING_THE_ORBS)
                .byKiller()
                .run(this::findAnOrb);
    }

    private void registerCroop(QuestRegistration quest) {
        quest.talk(CROOP).atStep(MEET_CROOP).run(lords.toLord(OREN_CASTLE, "30676-01.html"));
        quest.link(CROOP, "30676-02.html").atStep(MEET_CROOP).open();
        quest.link(CROOP, "30676-03.html").atStep(MEET_CROOP).run(lords.byLord(OREN_CASTLE, click -> {
            click.progress().advanceTo(SEND_A_MEMBER_TO_MARTY);
            click.open("30676-03.html");
        }));
        quest.talk(CROOP)
                .atStep(SEND_A_MEMBER_TO_MARTY, SEND_A_MEMBER_TO_VALLERIA)
                .run(lords.toLord(OREN_CASTLE, "30676-03.html"));
        quest.talk(CROOP).atStep(INFORM_CROOP).run(lords.toLord(OREN_CASTLE, "30676-04.html"));
        quest.link(CROOP, "30676-05.html").atStep(INFORM_CROOP).run(lords.byLord(OREN_CASTLE, click -> {
            click.progress().advanceTo(SWEEP_THE_OEL_MAHUMS);
            click.open("30676-05.html");
        }));
        quest.talk(CROOP).atStep(SWEEP_THE_OEL_MAHUMS).run(lords.toLord(OREN_CASTLE, "30676-05.html"));
        quest.talk(CROOP)
                .atStep(BRING_THE_ORBS)
                .run(lords.toLord(
                        OREN_CASTLE, talk -> talk.open(hasTheOrbs(talk.player()) ? "30676-06.html" : "30676-05.html")));
        quest.link(CROOP, "30676-07.html").atStep(BRING_THE_ORBS).run(lords.byLord(OREN_CASTLE, this::returnTheOrbs));
        quest.talk(CROOP).atStep(RETURN_TO_BRASSEUR).run(lords.toLord(OREN_CASTLE, "30676-08.html"));
    }

    /** Any member of the clan may ask there for the lord. */
    private void registerTheIvoryTower(ScriptRegistration on, QuestRegistration quest) {
        lords.toMember(quest, MARTY, member -> {
            if (isLordAtStep(member, SEND_A_MEMBER_TO_MARTY)) {
                return "30169-01.html";
            }
            return isLordAtStep(member, SEND_A_MEMBER_TO_VALLERIA) ? "30169-00.html" : null;
        });
        on.npc(MARTY)
                .link(
                        "30169-02.html",
                        askForTheLord(SEND_A_MEMBER_TO_MARTY, SEND_A_MEMBER_TO_VALLERIA, "30169-02.html"));
        lords.toMember(
                quest, VALLERIA, member -> isLordAtStep(member, SEND_A_MEMBER_TO_VALLERIA) ? "30176-01.html" : null);
        on.npc(VALLERIA).link("30176-02.html", askForTheLord(SEND_A_MEMBER_TO_VALLERIA, INFORM_CROOP, "30176-02.html"));
    }

    private boolean isLordAtStep(Player member, int step) {
        final QuestProgress progress = lords.questOfLord(member, OREN_CASTLE, getClass());
        return (progress != null) && progress.isAtStep(step);
    }

    private Consumer<Click> askForTheLord(int step, int next, String page) {
        return click -> {
            if (!isLordAtStep(click.player(), step)) {
                click.openNothingHere();
                return;
            }

            lords.questOfLord(click.player(), OREN_CASTLE, getClass()).advanceTo(next);
            click.open(page);
        };
    }

    private boolean hasTheOrbs(Player player) {
        return items.count(player, NEBULITE_ORB) >= ORBS_NEEDED;
    }

    private void findAnOrb(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), NEBULITE_ORB, 1, ORBS_NEEDED)
                && kill.progress().isAtStep(SWEEP_THE_OEL_MAHUMS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_ORBS);
        }
    }

    private void returnTheOrbs(QuestClick click) {
        if (!hasTheOrbs(click.player())) {
            click.open("30676-05.html");
            return;
        }

        items.takeAll(click.player(), NEBULITE_ORB);
        click.progress().advanceTo(RETURN_TO_BRASSEUR);
        click.open("30676-07.html");
    }
}
