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
package app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00194_SevenSignsMammonsContract.Q00194_SevenSignsMammonsContract;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Secret Ritual of the Priests (195)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00195_SevenSignsSecretRitualOfThePriests implements Script {
    // NPCs
    private static final int RAYMOND = 30289;
    private static final int IASON_HEINE = 30969;
    private static final int CLAUDIA_ATHEBALDT = 31001;
    private static final int LIGHT_OF_DAWN = 32575;
    private static final int JOHN = 32576;
    private static final int PASSWORD_ENTRY_DEVICE = 32577;
    private static final int IDENTITY_CONFIRM_DEVICE = 32578;
    private static final int DARKNESS_OF_DAWN = 32579;
    private static final int SHELF = 32580;

    // Items
    private static final int IDENTITY_CARD = 13822;
    private static final int SHUNAIMANS_CONTRACT = 13823;

    // Misc
    private static final int MIN_LEVEL = 79;
    private static final SkillHolder TRANSFORMATION = new SkillHolder(6204, 1);
    private static final int SHAPE_OF_A_GUARD = 113;
    private static final Location AFTER_A_WRONG_CODE = new Location(-78240, 205858, -7856);

    private static final int GET_THE_CARD = 1;
    private static final int BECOME_A_GUARD = 2;
    private static final int STEAL_THE_CONTRACT = 3;
    private static final int DELIVER_THE_CONTRACT = 4;

    private final Quests quests;
    private final Items items;
    private final Casting casting;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 195).items(IDENTITY_CARD, SHUNAIMANS_CONTRACT);

        quest.start(CLAUDIA_ATHEBALDT)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00194_SevenSignsMammonsContract.class)
                                        .isCompleted(),
                        "31001-02.html")
                .offer("31001-01.htm")
                .pages("31001-03.html", "31001-04.html", "31001-05.html")
                .accept("31001-06.html");
        quest.talk(CLAUDIA_ATHEBALDT).atStep(GET_THE_CARD).open("31001-07.html");

        quest.talk(JOHN).atStep(GET_THE_CARD).open("32576-01.html");
        quest.link(JOHN, "32576-02.html").atStep(GET_THE_CARD).run(click -> {
            items.give(click.player(), IDENTITY_CARD, 1);
            click.progress().advanceTo(BECOME_A_GUARD);
            click.open("32576-02.html");
        });
        quest.talk(JOHN).atStep(BECOME_A_GUARD).open("32576-03.html");
        quest.giveAgain(items, JOHN, IDENTITY_CARD, BECOME_A_GUARD, STEAL_THE_CONTRACT);

        registerRaymond(quest);
        registerTheSanctum(on, quest);

        quest.talk(IASON_HEINE)
                .atStep(DELIVER_THE_CONTRACT)
                .run(talk -> openFor(talk, SHUNAIMANS_CONTRACT, "30969-01.html"));
        quest.link(IASON_HEINE, "30969-02.html").atStep(DELIVER_THE_CONTRACT).open();
        quest.link(IASON_HEINE, "reward").atStep(DELIVER_THE_CONTRACT).run(this::reward);
    }

    private void registerRaymond(QuestRegistration quest) {
        // Also to a guard: the shape stays with who gives the quest up, and the skill leaves them as they are.
        quest.talk(RAYMOND).atStep(BECOME_A_GUARD).run(talk -> openFor(talk, IDENTITY_CARD, "30289-01.html"));
        quest.link(RAYMOND, "30289-02.html", "30289-03.html", "30289-05.html")
                .atStep(BECOME_A_GUARD)
                .open();
        quest.link(RAYMOND, "30289-04.html").atStep(BECOME_A_GUARD).run(click -> {
            casting.cast(click.npc(), click.player(), TRANSFORMATION);
            click.progress().advanceTo(STEAL_THE_CONTRACT);
            click.open("30289-04.html");
        });

        quest.talk(RAYMOND)
                .atStep(STEAL_THE_CONTRACT)
                .run(talk -> openFor(
                        talk,
                        IDENTITY_CARD,
                        items.has(talk.player(), SHUNAIMANS_CONTRACT) ? "30289-06.html" : "30289-09.html"));
        quest.link(RAYMOND, "30289-07.html").atStep(STEAL_THE_CONTRACT).open();
        quest.link(RAYMOND, "30289-08.html").atStep(STEAL_THE_CONTRACT).run(this::showTheContract);
        quest.link(RAYMOND, "30289-10.html").atStep(STEAL_THE_CONTRACT).run(click -> {
            casting.cast(click.npc(), click.player(), TRANSFORMATION);
            click.open("30289-10.html");
        });
        quest.link(RAYMOND, "30289-11.html").atStep(STEAL_THE_CONTRACT).run(click -> {
            endTheShape(click.player());
            click.open("30289-11.html");
        });

        quest.talk(RAYMOND).atStep(DELIVER_THE_CONTRACT).open("30289-12.html");
        quest.giveAgain(items, RAYMOND, SHUNAIMANS_CONTRACT, DELIVER_THE_CONTRACT);
    }

    private void registerTheSanctum(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(LIGHT_OF_DAWN).atStep(STEAL_THE_CONTRACT).run(talk -> openFor(talk, IDENTITY_CARD, "31001-07.html"));

        on.npc(IDENTITY_CONFIRM_DEVICE).firstTalk("32578-01.html");

        on.npc(PASSWORD_ENTRY_DEVICE).firstTalk("32577-01.html");
        quest.talk(PASSWORD_ENTRY_DEVICE).atStep(STEAL_THE_CONTRACT).run(this::enterAWrongCode);

        on.npc(SHELF).firstTalk("32580-01.html");
        quest.talk(SHELF).atStep(STEAL_THE_CONTRACT).run(this::searchTheShelf);
        quest.link(SHELF, "32580-03.html").atStep(STEAL_THE_CONTRACT).open();

        on.npc(DARKNESS_OF_DAWN).firstTalk("32579-01.html");
        quest.talk(DARKNESS_OF_DAWN).atStep(STEAL_THE_CONTRACT).run(talk -> {
            if (items.has(talk.player(), SHUNAIMANS_CONTRACT)) {
                talk.openNothingHere();
            } else {
                talk.open("32579-02.html");
            }
        });
    }

    private void openFor(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    /** The right code is a link of the instanced zone. */
    private void enterAWrongCode(QuestTalk talk) {
        if (items.has(talk.player(), IDENTITY_CARD)) {
            movements.teleport(talk.player(), AFTER_A_WRONG_CODE);
            talk.open("32577-02.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void searchTheShelf(QuestTalk talk) {
        if (items.has(talk.player(), SHUNAIMANS_CONTRACT)) {
            talk.open("32580-03.html");
        } else {
            items.give(talk.player(), SHUNAIMANS_CONTRACT, 1);
            talk.open("32580-02.html");
        }
    }

    private void showTheContract(QuestClick click) {
        if (items.hasAll(click.player(), IDENTITY_CARD, SHUNAIMANS_CONTRACT)) {
            items.takeAll(click.player(), IDENTITY_CARD);
            click.progress().advanceTo(DELIVER_THE_CONTRACT);
            endTheShape(click.player());
            click.open("30289-08.html");
        }
    }

    private void endTheShape(Player player) {
        if (Shapes.idOf(player) == SHAPE_OF_A_GUARD) {
            casting.endTransformation(player);
        }
    }

    private void reward(QuestClick click) {
        if (!items.has(click.player(), SHUNAIMANS_CONTRACT)) {
            return;
        }
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("30969-03.html");
    }
}
