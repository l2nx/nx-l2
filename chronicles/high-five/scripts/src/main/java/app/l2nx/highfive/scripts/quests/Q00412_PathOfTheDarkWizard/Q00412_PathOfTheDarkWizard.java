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
package app.l2nx.highfive.scripts.quests.Q00412_PathOfTheDarkWizard;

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
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Dark Wizard (412)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00412_PathOfTheDarkWizard implements Script {
    // NPCs
    private static final int CHARKEREN = 30415;
    private static final int ANNIKA = 30418;
    private static final int ARKENIA = 30419;
    private static final int VARIKA = 30421;

    // Items
    private static final int SEEDS_OF_ANGER = 1253;
    private static final int SEEDS_OF_DESPAIR = 1254;
    private static final int SEEDS_OF_HORROR = 1255;
    private static final int SEEDS_OF_LUNACY = 1256;
    private static final int FAMILYS_REMAINS = 1257;
    private static final int KNEE_BONE = 1259;
    private static final int HEART_OF_LUNACY = 1260;
    private static final int LUCKY_KEY = 1277;
    private static final int CANDLE = 1278;
    private static final int HUB_SCENT = 1279;

    // Reward
    private static final int JEWEL_OF_DARKNESS = 1261;

    // Monsters
    private static final int MARSH_ZOMBIE = 20015;
    private static final int MISERY_SKELETON = 20022;
    private static final int SKELETON_SCOUT = 20045;
    private static final int SKELETON_HUNTER = 20517;
    private static final int SKELETON_HUNTER_ARCHER = 20518;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final double CHANCE = 0.5;

    private static final int GATHER_THE_SEEDS = 1;

    private static final Errand FOR_CHARKEREN = Errand.builder()
            .npc(CHARKEREN)
            .keepsake(LUCKY_KEY)
            .monsters(List.of(MARSH_ZOMBIE))
            .trophy(FAMILYS_REMAINS)
            .needed(3)
            .seed(SEEDS_OF_ANGER)
            .acceptedPage(3)
            .advicePage("30421-08.html")
            .build();
    private static final Errand FOR_ANNIKA = Errand.builder()
            .npc(ANNIKA)
            .keepsake(CANDLE)
            .monsters(List.of(MISERY_SKELETON, SKELETON_HUNTER, SKELETON_HUNTER_ARCHER))
            .trophy(KNEE_BONE)
            .needed(2)
            .seed(SEEDS_OF_HORROR)
            .acceptedPage(2)
            .advicePage("30421-15.html")
            .build();
    private static final Errand FOR_ARKENIA = Errand.builder()
            .npc(ARKENIA)
            .keepsake(HUB_SCENT)
            .monsters(List.of(SKELETON_SCOUT))
            .trophy(HEART_OF_LUNACY)
            .needed(3)
            .seed(SEEDS_OF_LUNACY)
            .acceptedPage(1)
            .advicePage("30421-12.html")
            .build();
    private static final List<Errand> ERRANDS = List.of(FOR_CHARKEREN, FOR_ANNIKA, FOR_ARKENIA);

    /**
     * What someone asks for their seed.
     *
     * @param keepsake given to the player for the way
     * @param acceptedPage the number of the page that gives the keepsake; the pages of the errand follow it
     * @param advicePage what Varika says of it meanwhile
     */
    @Builder(toBuilder = true)
    private record Errand(
            int npc,
            int keepsake,
            List<Integer> monsters,
            int trophy,
            int needed,
            int seed,
            int acceptedPage,
            String advicePage) {
        String page(int number) {
            return String.format("%d-%02d.html", npc, number);
        }
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 412)
                .items(
                        SEEDS_OF_ANGER,
                        SEEDS_OF_DESPAIR,
                        SEEDS_OF_HORROR,
                        SEEDS_OF_LUNACY,
                        FAMILYS_REMAINS,
                        KNEE_BONE,
                        HEART_OF_LUNACY,
                        LUCKY_KEY,
                        CANDLE,
                        HUB_SCENT);

        quest.start(VARIKA)
                .requires(player -> !items.has(player, JEWEL_OF_DARKNESS), "30421-04.htm")
                .offer("30421-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.DARK_WIZARD, "30421-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.DARK_MAGE, "30421-03.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30421-02.htm")
                .accept("ACCEPT", this::begin);
        quest.talkAfterwards(VARIKA, player -> items.has(player, JEWEL_OF_DARKNESS))
                .open("30421-04.htm");
        quest.talk(VARIKA).atStep(GATHER_THE_SEEDS).run(this::countTheSeeds);
        quest.link(VARIKA, "30421-06.html")
                .atStep(GATHER_THE_SEEDS)
                .run(click -> tellOf(click, SEEDS_OF_ANGER, "30421-06.html", "30421-07.html"));
        quest.link(VARIKA, "30421-09.html")
                .atStep(GATHER_THE_SEEDS)
                .run(click -> tellOf(click, SEEDS_OF_HORROR, "30421-09.html", "30421-10.html"));
        quest.link(VARIKA, "30421-11.html")
                .atStep(GATHER_THE_SEEDS)
                .run(click -> tellOf(click, SEEDS_OF_LUNACY, "30421-11.html", "30421-12.html"));

        quest.talk(CHARKEREN).atStep(GATHER_THE_SEEDS).run(talk -> {
            if (items.has(talk.player(), SEEDS_OF_ANGER)) {
                talk.open("30415-06.html");
            } else {
                showProgress(talk, FOR_CHARKEREN);
            }
        });
        quest.link(CHARKEREN, "30415-02.html").atStep(GATHER_THE_SEEDS).open();
        quest.link(CHARKEREN, "30415-03.html").atStep(GATHER_THE_SEEDS).run(click -> accept(click, FOR_CHARKEREN));

        quest.talk(ANNIKA).atStep(GATHER_THE_SEEDS).run(talk -> {
            if (items.has(talk.player(), SEEDS_OF_HORROR)) {
                talk.openNothingHere();
            } else {
                showProgress(talk, FOR_ANNIKA);
            }
        });
        quest.link(ANNIKA, "30418-02.html").atStep(GATHER_THE_SEEDS).run(click -> accept(click, FOR_ANNIKA));

        quest.talk(ARKENIA).atStep(GATHER_THE_SEEDS).run(this::talkToArkenia);

        ERRANDS.forEach(errand -> errand.monsters()
                .forEach(monster ->
                        quest.kill(monster).atStep(GATHER_THE_SEEDS).byKiller().run(kill -> collect(kill, errand))));
    }

    private void begin(QuestClick click) {
        items.give(click.player(), SEEDS_OF_DESPAIR, 1);
        click.open("30421-05.htm");
    }

    private void tellOf(QuestClick click, int seed, String hasItPage, String whereToFindItPage) {
        click.open(items.has(click.player(), seed) ? hasItPage : whereToFindItPage);
    }

    private void countTheSeeds(QuestTalk talk) {
        final Player player = talk.player();
        if (items.hasAll(player, SEEDS_OF_HORROR, SEEDS_OF_LUNACY, SEEDS_OF_ANGER)) {
            reward(talk);
            return;
        }

        talk.open(ERRANDS.stream()
                .filter(errand -> isOn(player, errand))
                .findFirst()
                .map(Errand::advicePage)
                .orElse("30421-14.html"));
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        items.give(player, JEWEL_OF_DARKNESS, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 28630);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 28630);
        } else {
            quests.rewardExperience(player, 591724, 35328);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30421-13.html");
    }

    private void talkToArkenia(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SEEDS_OF_LUNACY)) {
            talk.openNothingHere();
            return;
        }

        // She does not ask: the first talk gives the scent.
        if (!isOn(player, FOR_ARKENIA)) {
            items.give(player, HUB_SCENT, 1);
            talk.open("30419-01.html");
            return;
        }
        showProgress(talk, FOR_ARKENIA);
    }

    private void showProgress(QuestTalk talk, Errand errand) {
        final Player player = talk.player();
        if (!isOn(player, errand)) {
            talk.open(errand.page(1));
        } else if (items.count(player, errand.trophy()) < errand.needed()) {
            talk.open(errand.page(errand.acceptedPage() + 1));
        } else {
            items.give(player, errand.seed(), 1);
            items.takeAll(player, errand.trophy(), errand.keepsake());
            talk.open(errand.page(errand.acceptedPage() + 2));
        }
    }

    private void accept(QuestClick click, Errand errand) {
        final Player player = click.player();
        if (!items.has(player, errand.seed()) && !isOn(player, errand)) {
            items.give(player, errand.keepsake(), 1);
            click.open(errand.page(errand.acceptedPage()));
        }
    }

    private void collect(QuestKill kill, Errand errand) {
        if (isOn(kill.player(), errand)) {
            items.collect(kill.player(), kill.npc(), errand.trophy(), 1, errand.needed(), CHANCE);
        }
    }

    /** The trophies count as well: who has lost the keepsake goes on. */
    private boolean isOn(Player player, Errand errand) {
        return items.has(player, errand.keepsake()) || items.has(player, errand.trophy());
    }
}
