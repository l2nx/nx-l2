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
package app.l2nx.highfive.scripts.quests.Q00178_IconicTrinity;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Iconic Trinity (178)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00178_IconicTrinity implements Script {
    // NPCs
    private static final int HIERARCH_KEKROPUS = 32138;
    private static final int ICON_OF_THE_PAST = 32255;
    private static final int ICON_OF_THE_PRESENT = 32256;
    private static final int ICON_OF_THE_FUTURE = 32257;

    // Reward
    private static final int SCROLL_ENCHANT_ARMOR_D_GRADE = 956;

    // Misc
    private static final int MIN_LEVEL = 17;
    private static final int TWENTY_LEVEL = 20;

    private static final int RETURN = 4;

    private static final QuestCounter PHASE = QuestCounter.named("phase");
    private static final int GUESSING = 1;
    private static final int PASSED = 2;
    private static final QuestCounter RIGHT_LETTERS = QuestCounter.named("rightLetters");

    private static final List<Icon> ICONS = List.of(
            new Icon(ICON_OF_THE_PAST, 1, 3, 13),
            new Icon(ICON_OF_THE_PRESENT, 2, 3, 14),
            new Icon(ICON_OF_THE_FUTURE, 3, 4, 12));

    /**
     * An icon lets nobody pass without its password. Each page asks for one letter: the right one is a link PASS, any
     * other link opens the same next page.
     *
     * @param letters of the password without the last one, which also tells whether all were right
     * @param lastPage of what the icon tells then
     */
    private record Icon(int npcId, int step, int letters, int lastPage) {
        String page(int number) {
            return String.format("%d-%02d.html", npcId, number);
        }

        String rightLetter(int number) {
            return "PASS" + step + "_" + number;
        }
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 178);

        quest.start(HIERARCH_KEKROPUS)
                .requires(player -> player.getRace() == Race.KAMAEL, "32138-03.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32138-02.htm")
                .offer("32138-01.htm")
                .accept("32138-05.htm");
        ICONS.forEach(icon -> register(quest, icon));

        quest.talk(HIERARCH_KEKROPUS)
                .atStep(RETURN)
                .run(talk -> talk.open(isYoungSoldier(talk.player()) ? "32138-12.html" : "32138-15.html"));
        quest.link(HIERARCH_KEKROPUS, "32138-13.html", "32138-16.html")
                .atStep(RETURN)
                .open();
        quest.link(HIERARCH_KEKROPUS, "32138-14.html").atStep(RETURN).run(this::rewardAYoungSoldier);
        quest.link(HIERARCH_KEKROPUS, "32138-17.html").atStep(RETURN).run(this::reward);
    }

    private void register(QuestRegistration quest, Icon icon) {
        final int npcId = icon.npcId();
        final int step = icon.step();
        final int passed = icon.letters() + 4;
        final int failed = icon.letters() + 5;

        quest.talk(HIERARCH_KEKROPUS).atStep(step).run(talk -> talk.open(hierarchPage(step, talk.progress())));
        quest.talk(npcId).atStep(step).run(talk -> greet(talk, icon));
        quest.talk(npcId).atStep(step + 1).open(icon.page(icon.lastPage() + 1));

        quest.link(npcId, icon.page(2)).atStep(step).run(click -> {
            click.progress().set(PHASE, GUESSING);
            click.open(icon.page(2));
        });
        quest.link(npcId, icon.page(3)).atStep(step).run(click -> {
            click.progress().set(RIGHT_LETTERS, 0);
            click.open(icon.page(3));
        });
        for (int letter = 1; letter <= icon.letters(); letter++) {
            final String next = icon.page(letter + 3);
            quest.link(npcId, next).atStep(step).open();
            quest.link(npcId, icon.rightLetter(letter)).atStep(step).run(click -> {
                click.progress().set(RIGHT_LETTERS, click.progress().get(RIGHT_LETTERS) + 1);
                click.open(next);
            });
        }
        quest.link(npcId, icon.page(failed)).atStep(step).open();
        quest.link(npcId, icon.rightLetter(icon.letters() + 1)).atStep(step).run(click -> {
            final boolean allRight = click.progress().get(RIGHT_LETTERS) == icon.letters();
            if (allRight) {
                click.progress().set(PHASE, PASSED);
            }
            click.open(icon.page(allRight ? passed : failed));
        });

        for (int page = failed + 1; page < icon.lastPage(); page++) {
            quest.link(npcId, icon.page(page)).atStep(step).open();
        }
        quest.link(npcId, icon.page(icon.lastPage())).atStep(step).run(click -> learn(click, icon));
    }

    private static String hierarchPage(int step, QuestProgress progress) {
        final int page = (2 * step) + (progress.get(PHASE) == PASSED ? 5 : 4);
        return String.format("%d-%02d.html", HIERARCH_KEKROPUS, page);
    }

    private static void greet(QuestTalk talk, Icon icon) {
        switch (talk.progress().get(PHASE)) {
            case GUESSING -> {
                talk.progress().set(RIGHT_LETTERS, 0);
                talk.open(icon.page(3));
            }
            case PASSED -> talk.open(icon.page(icon.letters() + 6));
            default -> talk.open(icon.page(1));
        }
    }

    private static void learn(QuestClick click, Icon icon) {
        if (click.progress().get(PHASE) == PASSED) {
            click.progress().set(PHASE, 0);
            click.progress().advanceTo(icon.step() + 1);
            click.open(icon.page(icon.lastPage()));
        }
    }

    private static boolean isYoungSoldier(Player player) {
        return (player.getPlayerClass() == PlayerClass.FEMALE_SOLDIER)
                || ((player.getPlayerClass() == PlayerClass.MALE_SOLDIER) && (player.getLevel() <= TWENTY_LEVEL));
    }

    private void rewardAYoungSoldier(QuestClick click) {
        if (isYoungSoldier(click.player())) {
            items.give(click.player(), SCROLL_ENCHANT_ARMOR_D_GRADE, 1);
            quests.rewardExperience(click.player(), 20123, 976);
            click.progress().finish();
            click.open("32138-14.html");
        }
    }

    private void reward(QuestClick click) {
        items.give(click.player(), SCROLL_ENCHANT_ARMOR_D_GRADE, 1);
        click.progress().finish();
        click.open("32138-17.html");
    }
}
