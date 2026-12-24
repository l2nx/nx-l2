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
package app.l2nx.highfive.scripts.quests.Q00411_PathOfTheAssassin;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Assassin (411)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00411_PathOfTheAssassin implements Script {
    // NPCs
    private static final int TRISKEL = 30416;
    private static final int GUARD_LEIKAN = 30382;
    private static final int ARKENIA = 30419;

    // Items
    private static final int SHILENS_CALL = 1245;
    private static final int ARKENIAS_LETTER = 1246;
    private static final int LEIKANS_NOTE = 1247;
    private static final int MOONSTONE_BEASTS_MOLAR = 1248;
    private static final int SHILENS_TEARS = 1250;
    private static final int ARKENIAS_RECOMMENDATION = 1251;

    // Reward
    private static final int IRON_HEART = 1252;

    // Monster
    private static final int MOONSTONE_BEAST = 20369;

    // Quest Monster
    private static final int CALPICO = 27036;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int MOLARS = 10;

    private static final int BRING_THE_LETTER = 2;
    private static final int HUNT_THE_BEASTS = 3;
    private static final int BRING_THE_MOLARS = 4;
    private static final int KILL_CALPICO = 5;
    private static final int BRING_THE_TEARS = 6;
    private static final int RETURN = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 411)
                .items(
                        SHILENS_CALL,
                        ARKENIAS_LETTER,
                        LEIKANS_NOTE,
                        MOONSTONE_BEASTS_MOLAR,
                        SHILENS_TEARS,
                        ARKENIAS_RECOMMENDATION);

        quest.start(TRISKEL)
                .offer(player -> items.has(player, IRON_HEART) ? "30416-04.htm" : "30416-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ASSASSIN, "30416-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.DARK_FIGHTER, "30416-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30416-03.htm")
                .requires(click -> !items.has(click.player(), IRON_HEART), "30416-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talkAfterwards(TRISKEL, player -> items.has(player, IRON_HEART)).open("30416-04.htm");
        // At any step: the items tell how far the player is.
        quest.talk(TRISKEL).atAnyStep().run(this::talkToTriskel);
        quest.talk(GUARD_LEIKAN).atAnyStep().run(this::talkToLeikan);
        quest.talk(ARKENIA).atAnyStep().run(this::talkToArkenia);

        quest.link(GUARD_LEIKAN, "30382-02.html", "30382-04.html").atAnyStep().open();
        quest.link(GUARD_LEIKAN, "30382-03.html").atAnyStep().run(this::takeTheNote);
        quest.link(ARKENIA, "30419-02.html", "30419-03.html", "30419-04.html", "30419-06.html")
                .atAnyStep()
                .open();
        quest.link(ARKENIA, "30419-05.html").atAnyStep().run(this::takeTheLetter);

        quest.kill(MOONSTONE_BEAST).atAnyStep().byKiller().run(this::collectAMolar);
        quest.kill(CALPICO).atStep(KILL_CALPICO, BRING_THE_TEARS).byKiller().run(this::takeTheTears);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), SHILENS_CALL, 1);
        click.open("30416-05.htm");
    }

    private void takeTheNote(QuestClick click) {
        if (items.take(click.player(), ARKENIAS_LETTER, 1)) {
            items.give(click.player(), LEIKANS_NOTE, 1);
            click.progress().advanceTo(HUNT_THE_BEASTS);
            click.open("30382-03.html");
        }
    }

    private void takeTheLetter(QuestClick click) {
        if (items.take(click.player(), SHILENS_CALL, 1)) {
            items.give(click.player(), ARKENIAS_LETTER, 1);
            click.progress().advanceTo(BRING_THE_LETTER);
            click.open("30419-05.html");
        }
    }

    private void talkToTriskel(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAny(player, ARKENIAS_LETTER, LEIKANS_NOTE, SHILENS_TEARS, IRON_HEART)
                && items.has(player, ARKENIAS_RECOMMENDATION)) {
            reward(talk);
        } else if (hasOnly(player, ARKENIAS_LETTER)) {
            talk.open("30416-07.html");
        } else if (hasOnly(player, LEIKANS_NOTE)) {
            talk.open("30416-08.html");
        } else if (hasOnly(player, 0)) {
            talk.open("30416-09.html");
        } else if (hasOnly(player, SHILENS_TEARS)) {
            talk.open("30416-10.html");
        } else if (hasOnly(player, SHILENS_CALL)) {
            talk.open("30416-11.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        items.give(player, IRON_HEART, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 35830);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 35830);
        } else {
            quests.rewardExperience(player, 591724, 42528);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30416-06.html");
    }

    private void talkToLeikan(QuestTalk talk) {
        final Player player = talk.player();
        final boolean noMolars = !items.has(player, MOONSTONE_BEASTS_MOLAR);
        if (noMolars && hasOnly(player, ARKENIAS_LETTER)) {
            talk.open("30382-01.html");
        } else if (noMolars && hasOnly(player, LEIKANS_NOTE)) {
            talk.open("30382-05.html");
        } else if (hasOnly(player, LEIKANS_NOTE)) {
            if (items.count(player, MOONSTONE_BEASTS_MOLAR) < MOLARS) {
                talk.open("30382-06.html");
            } else {
                items.take(player, LEIKANS_NOTE, 1);
                items.takeAll(player, MOONSTONE_BEASTS_MOLAR);
                talk.progress().advanceTo(KILL_CALPICO);
                talk.open("30382-07.html");
            }
        } else if (items.has(player, SHILENS_TEARS)) {
            talk.open("30382-08.html");
        } else if (noMolars && hasOnly(player, 0)) {
            talk.open("30382-09.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkToArkenia(QuestTalk talk) {
        final Player player = talk.player();
        if (hasOnly(player, SHILENS_CALL)) {
            talk.open("30419-01.html");
        } else if (hasOnly(player, ARKENIAS_LETTER)) {
            talk.open("30419-07.html");
        } else if (hasOnly(player, SHILENS_TEARS)) {
            items.take(player, SHILENS_TEARS, 1);
            items.give(player, ARKENIAS_RECOMMENDATION, 1);
            talk.progress().advanceTo(RETURN);
            talk.open("30419-08.html");
        } else if (hasOnly(player, ARKENIAS_RECOMMENDATION)) {
            talk.open("30419-09.html");
        } else if (hasOnly(player, LEIKANS_NOTE)) {
            talk.open("30419-10.html");
        } else if (hasOnly(player, 0)) {
            talk.open("30419-11.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void collectAMolar(QuestKill kill) {
        if (items.has(kill.player(), LEIKANS_NOTE)
                && items.collect(kill.player(), kill.npc(), MOONSTONE_BEASTS_MOLAR, 1, MOLARS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_MOLARS);
        }
    }

    private void takeTheTears(QuestKill kill) {
        if (!items.has(kill.player(), SHILENS_TEARS)) {
            items.give(kill.player(), SHILENS_TEARS, 1);
            kill.progress().advanceTo(BRING_THE_TEARS);
        }
    }

    /**
     * Whether of the things that mark how far the player is they hold this one and no other.
     *
     * @param itemId 0 for whether they hold none of them
     */
    private boolean hasOnly(Player player, int itemId) {
        return Arrays.stream(new int[] {
                    SHILENS_CALL, ARKENIAS_LETTER, LEIKANS_NOTE, SHILENS_TEARS, ARKENIAS_RECOMMENDATION, IRON_HEART
                })
                .allMatch(mark -> items.has(player, mark) == (mark == itemId));
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }
}
