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
package app.l2nx.highfive.scripts.quests.Q00215_TrialOfThePilgrim;

import app.l2nx.highfive.data.enums.CategoryType;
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
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import lombok.RequiredArgsConstructor;

/**
 * Trial Of The Pilgrim (215)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00215_TrialOfThePilgrim implements Script {
    // NPCs
    private static final int PRIEST_PETRON = 30036;
    private static final int PRIEST_PRIMOS = 30117;
    private static final int ANDELLIA = 30362;
    private static final int GAURI_TWINKLEROCK = 30550;
    private static final int SEER_TANAPI = 30571;
    private static final int ELDER_CASIAN = 30612;
    private static final int HERMIT_SANTIAGO = 30648;
    private static final int ANCESTOR_MARTANKUS = 30649;
    private static final int PRIEST_OF_THE_EARTH_GERALD = 30650;
    private static final int WANDERER_DORF = 30651;
    private static final int URUHA = 30652;

    // Items
    private static final int BOOK_OF_SAGE = 2722;
    private static final int VOUCHER_OF_TRIAL = 2723;
    private static final int SPIRIT_OF_FLAME = 2724;
    private static final int ESSENSE_OF_FLAME = 2725;
    private static final int BOOK_OF_GERALD = 2726;
    private static final int GREY_BADGE = 2727;
    private static final int PICTURE_OF_NAHIR = 2728;
    private static final int HAIR_OF_NAHIR = 2729;
    private static final int STATUE_OF_EINHASAD = 2730;
    private static final int BOOK_OF_DARKNESS = 2731;
    private static final int DEBRIS_OF_WILLOW = 2732;
    private static final int TAG_OF_RUMOR = 2733;

    // Reward
    private static final int MARK_OF_PILGRIM = 2721;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Quest Monster
    private static final int LAVA_SALAMANDER = 27116;
    private static final int NAHIR = 27117;
    private static final int BLACK_WILLOW = 27118;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int DONATION = 100_000;

    private static final int MEET_TANAPI = 1;
    private static final int MEET_MARTANKUS = 2;
    private static final int FIND_THE_ESSENCE = 3;
    private static final int BRING_THE_ESSENCE = 4;
    private static final int TELL_TANAPI = 5;
    private static final int MEET_GAURI = 6;
    private static final int LEARN_OF_MAPHR = 7;
    private static final int MEET_PRIMOS = 8;
    private static final int MEET_PETRON = 9;
    private static final int KILL_NAHIR = 10;
    private static final int RETURN_TO_PETRON = 11;
    private static final int MEET_ANDELLIA = 12;
    private static final int KILL_THE_WILLOW = 13;
    private static final int WARN_URUHA = 14;
    private static final int SHOW_THE_BOOK = 15;
    private static final int MEET_CASIAN = 16;
    private static final int RETURN_TO_SANTIAGO = 17;

    /** 1 while Gerald has the donation of the player and has not given it back. */
    private static final QuestCounter DONATED = QuestCounter.named("donated");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 215)
                .items(
                        BOOK_OF_SAGE,
                        VOUCHER_OF_TRIAL,
                        SPIRIT_OF_FLAME,
                        ESSENSE_OF_FLAME,
                        BOOK_OF_GERALD,
                        GREY_BADGE,
                        PICTURE_OF_NAHIR,
                        HAIR_OF_NAHIR,
                        STATUE_OF_EINHASAD,
                        BOOK_OF_DARKNESS,
                        DEBRIS_OF_WILLOW,
                        TAG_OF_RUMOR);

        registerSantiago(quest);
        registerTheWayOfPaagrio(quest);
        registerTheWayOfMaphr(quest);
        registerTheWayOfEinhasad(quest);
        registerTheWayOfEva(quest);
        registerCasian(quest);
    }

    private void registerSantiago(QuestRegistration quest) {
        quest.start(HERMIT_SANTIAGO)
                .requires(player -> player.isInCategory(CategoryType.HEAL_GROUP), "30648-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30648-01.html")
                .offer("30648-03.htm")
                .accept("ACCEPT", this::begin);
        quest.link(HERMIT_SANTIAGO, "30648-05.html", "30648-06.html", "30648-07.html", "30648-08.html")
                .atStep(MEET_TANAPI)
                .open();
        quest.talk(HERMIT_SANTIAGO)
                .atStep(
                        MEET_TANAPI,
                        MEET_MARTANKUS,
                        FIND_THE_ESSENCE,
                        BRING_THE_ESSENCE,
                        TELL_TANAPI,
                        MEET_GAURI,
                        LEARN_OF_MAPHR,
                        MEET_PRIMOS,
                        MEET_PETRON,
                        KILL_NAHIR,
                        RETURN_TO_PETRON,
                        MEET_ANDELLIA,
                        KILL_THE_WILLOW,
                        WARN_URUHA,
                        SHOW_THE_BOOK,
                        MEET_CASIAN)
                .open("30648-09.html");
        quest.talk(HERMIT_SANTIAGO).atStep(RETURN_TO_SANTIAGO).run(this::reward);
        quest.giveAgain(items, HERMIT_SANTIAGO, VOUCHER_OF_TRIAL, MEET_TANAPI);
    }

    private void registerTheWayOfPaagrio(QuestRegistration quest) {
        quest.talk(SEER_TANAPI).atStep(MEET_TANAPI).run(this::bringTheVoucher);
        quest.talk(SEER_TANAPI).atStep(MEET_MARTANKUS).open("30571-02.html");
        quest.talk(SEER_TANAPI).atStep(TELL_TANAPI).run(talk -> {
            talk.progress().advanceTo(MEET_GAURI);
            talk.open("30571-03.html");
        });
        quest.talk(SEER_TANAPI).atStep(MEET_GAURI).open("30571-03.html");

        quest.talk(ANCESTOR_MARTANKUS).atStep(MEET_MARTANKUS).run(talk -> {
            talk.progress().advanceTo(FIND_THE_ESSENCE);
            talk.open("30649-01.html");
        });
        quest.talk(ANCESTOR_MARTANKUS).atStep(FIND_THE_ESSENCE).open("30649-02.html");
        quest.talk(ANCESTOR_MARTANKUS)
                .atStep(BRING_THE_ESSENCE)
                .run(talk -> talk.open(items.has(talk.player(), ESSENSE_OF_FLAME) ? "30649-03.html" : "30649-02.html"));
        quest.link(ANCESTOR_MARTANKUS, "30649-04.html")
                .atStep(BRING_THE_ESSENCE)
                .run(this::swallowTheEssence);
        quest.giveAgain(items, ANCESTOR_MARTANKUS, SPIRIT_OF_FLAME, TELL_TANAPI, MEET_GAURI);

        // Also at the next step: who has lost the essence finds another one.
        quest.kill(LAVA_SALAMANDER)
                .atStep(FIND_THE_ESSENCE, BRING_THE_ESSENCE)
                .byKiller()
                .run(kill -> find(kill, ESSENSE_OF_FLAME, BRING_THE_ESSENCE));
    }

    private void registerTheWayOfMaphr(QuestRegistration quest) {
        // Who does not go back to Tanapi first may do without.
        quest.talk(GAURI_TWINKLEROCK).atStep(TELL_TANAPI, MEET_GAURI).run(this::showTheSpirit);
        quest.talk(GAURI_TWINKLEROCK).atStep(LEARN_OF_MAPHR).open("30550-02.html");
        quest.giveAgain(items, GAURI_TWINKLEROCK, TAG_OF_RUMOR, LEARN_OF_MAPHR);

        quest.talk(PRIEST_OF_THE_EARTH_GERALD).atStep(LEARN_OF_MAPHR).run(this::askGerald);
        quest.link(PRIEST_OF_THE_EARTH_GERALD, "30650-02.html")
                .atStep(LEARN_OF_MAPHR)
                .run(this::donate);
        quest.link(PRIEST_OF_THE_EARTH_GERALD, "30650-03.html")
                .atStep(LEARN_OF_MAPHR)
                .open();
        quest.talk(PRIEST_OF_THE_EARTH_GERALD)
                .atStep(
                        MEET_PRIMOS,
                        MEET_PETRON,
                        KILL_NAHIR,
                        RETURN_TO_PETRON,
                        MEET_ANDELLIA,
                        KILL_THE_WILLOW,
                        WARN_URUHA,
                        SHOW_THE_BOOK,
                        MEET_CASIAN)
                .run(this::showTheBadge);

        quest.talk(WANDERER_DORF).atStep(LEARN_OF_MAPHR).run(this::listenToDorf);
        quest.talk(WANDERER_DORF).atStep(MEET_PRIMOS).open("30651-03.html");
    }

    private void registerTheWayOfEinhasad(QuestRegistration quest) {
        quest.talk(PRIEST_PRIMOS).atStep(MEET_PRIMOS).run(talk -> {
            talk.progress().advanceTo(MEET_PETRON);
            talk.open("30117-01.html");
        });
        quest.talk(PRIEST_PRIMOS).atStep(MEET_PETRON).open("30117-02.html");

        quest.talk(PRIEST_PETRON).atStep(MEET_PETRON).run(talk -> {
            items.give(talk.player(), PICTURE_OF_NAHIR, 1);
            talk.progress().advanceTo(KILL_NAHIR);
            talk.open("30036-01.html");
        });
        quest.talk(PRIEST_PETRON).atStep(KILL_NAHIR).open("30036-02.html");
        quest.talk(PRIEST_PETRON).atStep(RETURN_TO_PETRON).run(talk -> {
            items.takeAll(talk.player(), PICTURE_OF_NAHIR, HAIR_OF_NAHIR);
            items.give(talk.player(), STATUE_OF_EINHASAD, 1);
            talk.progress().advanceTo(MEET_ANDELLIA);
            talk.open("30036-03.html");
        });
        quest.talk(PRIEST_PETRON).atStep(MEET_ANDELLIA).open("30036-04.html");

        quest.kill(NAHIR).atStep(KILL_NAHIR).byKiller().run(kill -> find(kill, HAIR_OF_NAHIR, RETURN_TO_PETRON));
    }

    private void registerTheWayOfEva(QuestRegistration quest) {
        quest.talk(ANDELLIA).atStep(MEET_ANDELLIA).run(talk -> {
            talk.progress().advanceTo(KILL_THE_WILLOW);
            talk.open("30362-01.html");
        });
        quest.talk(ANDELLIA).atStep(KILL_THE_WILLOW).open("30362-02.html");
        quest.talk(ANDELLIA)
                .atStep(WARN_URUHA)
                .run(talk ->
                        talk.open(items.has(talk.player(), DEBRIS_OF_WILLOW) ? "30362-02a.html" : "30362-02.html"));
        quest.talk(ANDELLIA)
                .atStep(SHOW_THE_BOOK)
                .run(talk -> talk.open(items.has(talk.player(), BOOK_OF_DARKNESS) ? "30362-03.html" : "30362-07.html"));
        quest.link(ANDELLIA, "30362-04.html").atStep(SHOW_THE_BOOK).run(this::keepTheBook);
        quest.link(ANDELLIA, "30362-05.html").atStep(SHOW_THE_BOOK).run(this::burnTheBook);
        quest.talk(ANDELLIA).atStep(MEET_CASIAN).open("30362-06.html");

        quest.talk(URUHA).atStep(WARN_URUHA).run(talk -> {
            if (items.has(talk.player(), DEBRIS_OF_WILLOW)) {
                talk.open("30652-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(URUHA, "30652-02.html").atStep(WARN_URUHA).run(this::warnUruha);
        quest.talk(URUHA).atStep(SHOW_THE_BOOK).open("30652-03.html");
        quest.giveAgain(items, URUHA, BOOK_OF_DARKNESS, SHOW_THE_BOOK);

        // Also at the next step: who has lost the debris finds another piece.
        quest.kill(BLACK_WILLOW)
                .atStep(KILL_THE_WILLOW, WARN_URUHA)
                .byKiller()
                .run(kill -> find(kill, DEBRIS_OF_WILLOW, WARN_URUHA));
    }

    private void registerCasian(QuestRegistration quest) {
        quest.talk(ELDER_CASIAN).atStep(MEET_CASIAN).run(this::listenToCasian);
        quest.talk(ELDER_CASIAN).atStep(RETURN_TO_SANTIAGO).open("30612-02.html");
        quest.giveAgain(items, ELDER_CASIAN, BOOK_OF_SAGE, RETURN_TO_SANTIAGO);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, VOUCHER_OF_TRIAL, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 49);
            click.open("30648-04a.htm");
        } else {
            click.open("30648-04.htm");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, BOOK_OF_SAGE)) {
            talk.open("30648-09.html");
            return;
        }

        items.rewardAdena(player, 229298);
        items.give(player, MARK_OF_PILGRIM, 1);
        quests.rewardExperience(player, 1258250, 81606);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30648-10.html");
    }

    private void bringTheVoucher(QuestTalk talk) {
        if (!items.take(talk.player(), VOUCHER_OF_TRIAL, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(MEET_MARTANKUS);
        talk.open("30571-01.html");
    }

    private void swallowTheEssence(QuestClick click) {
        if (items.take(click.player(), ESSENSE_OF_FLAME, 1)) {
            items.give(click.player(), SPIRIT_OF_FLAME, 1);
            click.progress().advanceTo(TELL_TANAPI);
            click.open("30649-04.html");
        }
    }

    private void showTheSpirit(QuestTalk talk) {
        if (!items.take(talk.player(), SPIRIT_OF_FLAME, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), TAG_OF_RUMOR, 1);
        talk.progress().advanceTo(LEARN_OF_MAPHR);
        talk.open("30550-01.html");
    }

    private void askGerald(QuestTalk talk) {
        if (hasDonated(talk.progress())) {
            talk.openNothingHere();
        } else {
            talk.open("30650-01.html");
        }
    }

    private void donate(QuestClick click) {
        if (hasDonated(click.progress())) {
            return;
        }
        if (!items.take(click.player(), Inventory.ADENA_ID, DONATION)) {
            click.open("30650-03.html");
            return;
        }

        click.progress().set(DONATED, 1);
        items.give(click.player(), BOOK_OF_GERALD, 1);
        click.open("30650-02.html");
    }

    private void showTheBadge(QuestTalk talk) {
        if (!hasDonated(talk.progress())) {
            talk.openNothingHere();
            return;
        }

        talk.progress().set(DONATED, 0);
        items.takeAll(talk.player(), BOOK_OF_GERALD);
        items.give(talk.player(), Inventory.ADENA_ID, DONATION);
        talk.open("30650-04.html");
    }

    private void listenToDorf(QuestTalk talk) {
        if (!items.take(talk.player(), TAG_OF_RUMOR, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), GREY_BADGE, 1);
        talk.progress().advanceTo(MEET_PRIMOS);
        talk.open(hasDonated(talk.progress()) ? "30651-02.html" : "30651-01.html");
    }

    private void warnUruha(QuestClick click) {
        if (items.take(click.player(), DEBRIS_OF_WILLOW, 1)) {
            items.give(click.player(), BOOK_OF_DARKNESS, 1);
            click.progress().advanceTo(SHOW_THE_BOOK);
            click.open("30652-02.html");
        }
    }

    private void keepTheBook(QuestClick click) {
        if (items.has(click.player(), BOOK_OF_DARKNESS)) {
            click.progress().advanceTo(MEET_CASIAN);
            click.open("30362-04.html");
        }
    }

    private void burnTheBook(QuestClick click) {
        if (items.take(click.player(), BOOK_OF_DARKNESS, 1)) {
            click.progress().advanceTo(MEET_CASIAN);
            click.open("30362-05.html");
        }
    }

    private void listenToCasian(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, BOOK_OF_SAGE, 1);
        items.takeAll(player, GREY_BADGE, STATUE_OF_EINHASAD);
        if (items.take(player, BOOK_OF_DARKNESS, 1)) {
            quests.rewardExperience(player, 5000, 500);
        }
        talk.progress().advanceTo(RETURN_TO_SANTIAGO);
        talk.open("30612-01.html");
    }

    private void find(QuestKill kill, int trophy, int nextStep) {
        if (!items.has(kill.player(), trophy)) {
            items.give(kill.player(), trophy, 1);
            kill.progress().advanceTo(nextStep);
        }
    }

    private static boolean hasDonated(QuestProgress progress) {
        return progress.get(DONATED) > 0;
    }
}
