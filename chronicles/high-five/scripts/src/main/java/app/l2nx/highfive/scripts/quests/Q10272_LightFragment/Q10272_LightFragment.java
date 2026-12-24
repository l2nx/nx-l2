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
package app.l2nx.highfive.scripts.quests.Q10272_LightFragment;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10271_TheEnvelopingDarkness.Q10271_TheEnvelopingDarkness;
import lombok.RequiredArgsConstructor;

/**
 * Light Fragment (10272)
 * @author Gladicek
 */
@RequiredArgsConstructor
public final class Q10272_LightFragment implements Script {
    // NPCs
    private static final int ORBYU = 32560;
    private static final int ARTIUS = 32559;
    private static final int GINBY = 32566;
    private static final int LELRIKIA = 32567;
    private static final int LEKON = 32557;

    // Monsters
    private static final int[] MOBS = {
        22536, // Royal Guard Captain
        22537, // Dragon Steed Troop Grand Magician
        22538, // Dragon Steed Troop Commander
        22539, // Dragon Steed Troops No 1 Battalion Commander
        22540, // White Dragon Leader
        22541, // Dragon Steed Troop Infantry
        22542, // Dragon Steed Troop Magic Leader
        22543, // Dragon Steed Troop Magician
        22544, // Dragon Steed Troop Magic Soldier
        22547, // Dragon Steed Troop Healer
        22550, // Savage Warrior
        22551, // Priest of Darkness
        22552, // Mutation Drake
        22596, // White Dragon Leader
    };

    // Items
    private static final int FRAGMENT_POWDER = 13853;
    private static final int LIGHT_FRAGMENT_POWDER = 13854;
    private static final int LIGHT_FRAGMENT = 13855;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int BRIBE = 10_000;
    private static final int POWDERS = 100;
    private static final double DROP_CHANCE = 0.6;

    private static final int DELIVER_THE_DOCUMENTS = 1;
    private static final int HEAR_ARTIUS = 2;
    private static final int MEET_LELRIKIA = 3;
    private static final int REPORT_TO_ARTIUS = 4;
    private static final int COLLECT_THE_POWDER = 5;
    private static final int PURIFY_THE_POWDER = 6;
    private static final int MAKE_THE_FRAGMENT = 7;
    private static final int SHOW_THE_FRAGMENT = 8;

    /** 1 from the bribe on: who comes to Ginby again on the way to Lelrikia does not pay twice. */
    private static final QuestCounter BRIBED = QuestCounter.named("bribed");
    /** 1 while Lekon has the powder and works on it. */
    private static final QuestCounter POWDER_DELIVERED = QuestCounter.named("powderDelivered");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10272).items(FRAGMENT_POWDER, LIGHT_FRAGMENT_POWDER);

        quest.start(ORBYU)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32560-03.html")
                .requires(
                        player -> quests.of(player, Q10271_TheEnvelopingDarkness.class)
                                .isCompleted(),
                        "32560-02.html")
                .offer("32560-01.htm")
                .pages("32560-05.htm")
                .accept("32560-06.html");
        quest.talk(ORBYU).atAnyStep().open("32560-06.html");
        quest.talkAfterwards(ORBYU).open("32560-04.html");

        registerArtius(quest);
        registerTheWayToLelrikia(quest);
        registerLekon(quest);

        quest.kill(MOBS)
                .atStep(COLLECT_THE_POWDER, PURIFY_THE_POWDER, MAKE_THE_FRAGMENT)
                .byKiller()
                .run(this::findPowder);
    }

    private void registerArtius(QuestRegistration quest) {
        quest.talk(ARTIUS).atStep(DELIVER_THE_DOCUMENTS).open("32559-01.html");
        quest.link(ARTIUS, "32559-02.html").atStep(DELIVER_THE_DOCUMENTS).open();
        moveOn(quest, "32559-03.html", DELIVER_THE_DOCUMENTS, HEAR_ARTIUS);
        quest.talk(ARTIUS).atStep(HEAR_ARTIUS).open("32559-04.html");
        quest.link(ARTIUS, "32559-05.html", "32559-06.html").atStep(HEAR_ARTIUS).open();
        moveOn(quest, "32559-07.html", HEAR_ARTIUS, MEET_LELRIKIA);
        quest.talk(ARTIUS).atStep(MEET_LELRIKIA).open("32559-08.html");
        quest.talk(ARTIUS).atStep(REPORT_TO_ARTIUS).open("32559-10.html");
        quest.link(ARTIUS, "32559-11.html").atStep(REPORT_TO_ARTIUS).open();
        moveOn(quest, "32559-12.html", REPORT_TO_ARTIUS, COLLECT_THE_POWDER);
        quest.talk(ARTIUS).atStep(COLLECT_THE_POWDER).run(this::showThePowder);
        quest.talk(ARTIUS).atStep(PURIFY_THE_POWDER, MAKE_THE_FRAGMENT).run(this::showTheLightPowder);
        quest.talk(ARTIUS).atStep(SHOW_THE_FRAGMENT).run(this::reward);
        quest.talkAfterwards(ARTIUS).open("32559-19.html");
    }

    private void moveOn(QuestRegistration quest, String page, int step, int nextStep) {
        quest.link(ARTIUS, page).atStep(step).run(click -> {
            click.progress().advanceTo(nextStep);
            click.open(page);
        });
    }

    /** The links into the hiding place and out of it are answered by the instance {@code SecretArea}. */
    private void registerTheWayToLelrikia(QuestRegistration quest) {
        quest.talk(GINBY).atStep(DELIVER_THE_DOCUMENTS, HEAR_ARTIUS).open("32566-02.html");
        quest.talk(GINBY)
                .atStep(MEET_LELRIKIA)
                .run(talk -> talk.open(isBribed(talk.progress()) ? "32566-06.html" : "32566-01.html"));
        quest.link(GINBY, "32566-04.html")
                .atStep(MEET_LELRIKIA)
                .run(click -> click.open(isBribed(click.progress()) ? "32566-06.html" : "32566-04.html"));
        quest.link(GINBY, "pay").atStep(MEET_LELRIKIA).run(this::bribeGinby);
        quest.link(GINBY, "32566-06.html").atStep(MEET_LELRIKIA).run(click -> {
            if (isBribed(click.progress())) {
                click.open("32566-06.html");
            }
        });
        quest.talk(GINBY).atStep(REPORT_TO_ARTIUS).open("32566-09.html");
        quest.talk(GINBY).atStep(COLLECT_THE_POWDER, PURIFY_THE_POWDER).open("32566-10.html");

        quest.talk(LELRIKIA).atStep(MEET_LELRIKIA).open("32567-01.html");
        quest.link(LELRIKIA, "32567-02.html", "32567-03.html")
                .atStep(MEET_LELRIKIA)
                .open();
        quest.link(LELRIKIA, "32567-04.html").atStep(MEET_LELRIKIA).run(click -> {
            click.progress().advanceTo(REPORT_TO_ARTIUS);
            click.open("32567-04.html");
        });
        quest.talk(LELRIKIA).atStep(REPORT_TO_ARTIUS).open("32567-05.html");
    }

    private void registerLekon(QuestRegistration quest) {
        quest.talk(LEKON).atStep(MAKE_THE_FRAGMENT).run(this::askForTheFragment);
        quest.link(LEKON, "32557-02.html").atStep(MAKE_THE_FRAGMENT).open();
        quest.link(LEKON, "32557-03.html").atStep(MAKE_THE_FRAGMENT).run(this::deliverThePowder);
        quest.talk(LEKON).atStep(SHOW_THE_FRAGMENT).open("32557-06.html");
    }

    private static boolean isBribed(QuestProgress progress) {
        return progress.get(BRIBED) > 0;
    }

    private void bribeGinby(QuestClick click) {
        if (!isBribed(click.progress())) {
            if (!items.take(click.player(), Inventory.ADENA_ID, BRIBE)) {
                click.open("32566-04a.html");
                return;
            }
            click.progress().set(BRIBED, 1);
        }
        click.open("32566-05.html");
    }

    private void findPowder(QuestKill kill) {
        final int needed = kill.progress().isAtStep(COLLECT_THE_POWDER)
                ? POWDERS
                : powdersToPurify(kill.player(), kill.progress());
        if (needed > 0) {
            items.collect(kill.player(), kill.npc(), FRAGMENT_POWDER, 1, needed, DROP_CHANCE);
        }
    }

    /** @return 0 or less for who has purified enough */
    private int powdersToPurify(Player player, QuestProgress progress) {
        return progress.get(POWDER_DELIVERED) > 0 ? 0 : (int) (POWDERS - items.count(player, LIGHT_FRAGMENT_POWDER));
    }

    private void showThePowder(QuestTalk talk) {
        if (items.count(talk.player(), FRAGMENT_POWDER) >= POWDERS) {
            talk.progress().advanceTo(PURIFY_THE_POWDER);
            talk.open("32559-15.html");
        } else {
            talk.open(items.has(talk.player(), FRAGMENT_POWDER) ? "32559-14.html" : "32559-13.html");
        }
    }

    private void showTheLightPowder(QuestTalk talk) {
        if (powdersToPurify(talk.player(), talk.progress()) > 0) {
            talk.open("32559-16.html");
            return;
        }

        if (talk.progress().isAtStep(PURIFY_THE_POWDER)) {
            talk.progress().advanceTo(MAKE_THE_FRAGMENT);
        }
        talk.open("32559-17.html");
    }

    private void deliverThePowder(QuestClick click) {
        if (click.progress().get(POWDER_DELIVERED) == 0) {
            if (!items.take(click.player(), LIGHT_FRAGMENT_POWDER, POWDERS)) {
                click.open("32557-04.html");
                return;
            }
            click.progress().set(POWDER_DELIVERED, 1);
        }
        click.open("32557-03.html");
    }

    private void askForTheFragment(QuestTalk talk) {
        if (talk.progress().get(POWDER_DELIVERED) == 0) {
            talk.open("32557-01.html");
            return;
        }

        items.give(talk.player(), LIGHT_FRAGMENT, 1);
        talk.progress().advanceTo(SHOW_THE_FRAGMENT);
        talk.open("32557-05.html");
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 556_980);
        quests.rewardExperience(talk.player(), 1_009_016, 91_363);
        talk.progress().finish();
        talk.open("32559-18.html");
    }
}
