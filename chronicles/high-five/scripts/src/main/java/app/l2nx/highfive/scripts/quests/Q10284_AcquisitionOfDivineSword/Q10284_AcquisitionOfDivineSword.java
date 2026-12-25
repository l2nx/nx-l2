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
package app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.JiniaHideout;
import app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant.Q10283_RequestOfIceMerchant;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Acquisition of Divine Sword (10284)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10284_AcquisitionOfDivineSword implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int KRUN = 32653;
    private static final int TARUN = 32654;
    private static final int JINIA = 32760;

    // Misc
    private static final int MIN_LEVEL = 82;

    // Item
    private static final int COLD_RESISTANCE_POTION = 15514;

    // Location
    private static final Location EXIT = new Location(113793, -109342, -845, 0);
    private static final int OPEN_WORLD = 0;

    // JiniaGuildHideout1 sets step 2, MithrilMine 4 to 6; the mine asks for its own steps and pays the reward too.
    private static final int GO_TO_THE_HIDEOUT = 1;
    private static final int HEAR_JINIA = 2;
    private static final int GO_TO_THE_MINE = 3;
    private static final int CURE_KEGOR = 4;
    private static final int PROTECT_KEGOR = 5;
    private static final int KEGOR_IS_SAFE = 6;

    /** The sum of the stories Jinia has told. */
    private static final QuestCounter STORIES = QuestCounter.named("storiesHeard");

    private static final int ICE_QUEEN = 1;
    private static final int GUILD = 2;
    private static final int DIVINE_SWORD = 4;

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10284).items(COLD_RESISTANCE_POTION);

        registerRafforty(quest);
        registerJinia(quest);
        registerGuard(quest, TARUN, "32654");
        registerGuard(quest, KRUN, "32653");
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q10283_RequestOfIceMerchant.class)
                                        .isCompleted(),
                        "32020-04.html")
                .offer("32020-01.htm")
                .accept("32020-02.html");
        quest.talk(RAFFORTY)
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .run(talk -> talk.open(isStrongEnough(talk.player()) ? "32020-06.html" : "32020-08.html"));
        quest.link(RAFFORTY, "32020-03.html")
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .open();
        quest.talk(RAFFORTY).atStep(GO_TO_THE_MINE, CURE_KEGOR, PROTECT_KEGOR).open("32020-07.html");
        quest.talkAfterwards(RAFFORTY).open("32020-05.html");
    }

    private void registerJinia(QuestRegistration quest) {
        quest.talk(JINIA)
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .run(talk -> talk.open(
                        switch (talk.progress().get(STORIES)) {
                            case ICE_QUEEN -> "32760-01a.html";
                            case GUILD -> "32760-01b.html";
                            case DIVINE_SWORD -> "32760-01c.html";
                            case GUILD + DIVINE_SWORD -> "32760-01d.html";
                            case ICE_QUEEN + DIVINE_SWORD -> "32760-01e.html";
                            case ICE_QUEEN + GUILD -> "32760-01f.html";
                            case ICE_QUEEN + GUILD + DIVINE_SWORD -> "32760-01g.html";
                            default -> "32760-01.html";
                        }));
        quest.link(
                        JINIA,
                        "32760-02a.html",
                        "32760-02b.html",
                        "32760-03a.html",
                        "32760-03b.html",
                        "32760-04a.html",
                        "32760-04b.html")
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .open();
        registerEndOfAStory(quest, "32760-02c.html", ICE_QUEEN);
        registerEndOfAStory(quest, "32760-03c.html", GUILD);
        registerEndOfAStory(quest, "32760-04c.html", DIVINE_SWORD);
        quest.link(JINIA, "another_story")
                .atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA)
                .run(Q10284_AcquisitionOfDivineSword::offerAnotherStory);
        quest.link(JINIA, "32760-06.html").atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).run(click -> {
            if (hasHeardAll(click.progress())) {
                click.open("32760-06.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(JINIA, "32760-07.html").atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).run(click -> {
            if (hasHeardAll(click.progress())) {
                click.progress().advanceTo(GO_TO_THE_MINE);
                JiniaHideout.leave(click.npc(), click.player());
                click.open("32760-07.html");
            } else {
                click.openNothingHere();
            }
        });
        // Its link leads out of the hideout.
        quest.talk(JINIA).atStep(GO_TO_THE_MINE).open("32760-07.html");
        quest.link(JINIA, "exit_instance")
                .atStep(GO_TO_THE_MINE, CURE_KEGOR, PROTECT_KEGOR)
                .run(click -> movements.teleport(click.player(), EXIT, OPEN_WORLD));
    }

    private static void registerEndOfAStory(QuestRegistration quest, String page, int story) {
        quest.link(JINIA, page).atStep(GO_TO_THE_HIDEOUT, HEAR_JINIA).run(click -> {
            click.progress().set(STORIES, click.progress().get(STORIES) | story);
            click.open(page);
        });
    }

    /** Both guards say the same, each on pages of their own. */
    private void registerGuard(QuestRegistration quest, int guard, String pages) {
        quest.talk(guard)
                .atStep(GO_TO_THE_MINE, CURE_KEGOR, PROTECT_KEGOR)
                .run(talk -> talk.open(pages + (isStrongEnough(talk.player()) ? "-01.html" : "-05.html")));
        quest.link(guard, pages + "-02.html", pages + "-03.html")
                .atStep(GO_TO_THE_MINE, CURE_KEGOR, PROTECT_KEGOR)
                .open();
        quest.talk(guard).atStep(KEGOR_IS_SAFE).run(talk -> reward(talk, pages + "-04.html"));
    }

    private static void offerAnotherStory(QuestClick click) {
        switch (click.progress().get(STORIES)) {
            case ICE_QUEEN -> click.open("32760-05a.html");
            case GUILD -> click.open("32760-05b.html");
            case DIVINE_SWORD -> click.open("32760-05c.html");
            case GUILD + DIVINE_SWORD -> click.open("32760-05d.html");
            case ICE_QUEEN + DIVINE_SWORD -> click.open("32760-05e.html");
            case ICE_QUEEN + GUILD -> click.open("32760-05f.html");
            case ICE_QUEEN + GUILD + DIVINE_SWORD -> click.open("32760-05g.html");
            default -> click.openNothingHere();
        }
    }

    private static boolean hasHeardAll(QuestProgress progress) {
        return progress.get(STORIES) == (ICE_QUEEN + GUILD + DIVINE_SWORD);
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    private void reward(QuestTalk talk, String page) {
        items.rewardAdena(talk.player(), 296_425);
        quests.rewardExperience(talk.player(), 921_805, 82_230);
        talk.progress().finish();
        talk.open(page);
    }
}
