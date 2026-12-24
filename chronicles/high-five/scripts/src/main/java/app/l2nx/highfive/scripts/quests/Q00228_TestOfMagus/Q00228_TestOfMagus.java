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
package app.l2nx.highfive.scripts.quests.Q00228_TestOfMagus;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.List;
import java.util.Set;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Test Of Magus (228)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00228_TestOfMagus implements Script {
    // NPCs
    private static final int PARINA = 30391;
    private static final int EARTH_SNAKE = 30409;
    private static final int FLAME_SALAMANDER = 30411;
    private static final int WIND_SYLPH = 30412;
    private static final int WATER_UNDINE = 30413;
    private static final int ELDER_CASIAN = 30612;
    private static final int BARD_RUKAL = 30629;

    // Items
    private static final int RUKALS_LETTER = 2841;
    private static final int PARINAS_LETTER = 2842;
    private static final int LILAC_CHARM = 2843;
    private static final int GOLDEN_SEED_1ST = 2844;
    private static final int GOLDEN_SEED_2ND = 2845;
    private static final int GOLDEN_SEED_3RD = 2846;
    private static final int SCORE_OF_ELEMENTS = 2847;
    private static final int DAZZLING_DROP = 2848;
    private static final int FLAME_CRYSTAL = 2849;
    private static final int HARPYS_FEATHER = 2850;
    private static final int WYRMS_WINGBONE = 2851;
    private static final int WINDSUS_MANE = 2852;
    private static final int ENCHANTED_MONSTER_EYE_SHELL = 2853;
    private static final int ENCHANTED_GOLEM_POWDER = 2854;
    private static final int ENCHANTED_IRON_GOLEM_SCRAP = 2855;
    private static final int TONE_OF_WATER = 2856;
    private static final int TONE_OF_FIRE = 2857;
    private static final int TONE_OF_WIND = 2858;
    private static final int TONE_OF_EARTH = 2859;
    private static final int SALAMANDER_CHARM = 2860;
    private static final int SYLPH_CHARM = 2861;
    private static final int UNDINE_CHARM = 2862;
    private static final int SERPENT_CHARM = 2863;

    // Reward
    private static final int MARK_OF_MAGUS = 2840;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int HARPY = 20145;
    private static final int MARSH_STAKATO = 20157;
    private static final int WYRM = 20176;
    private static final int MARSH_STAKATO_WORKER = 20230;
    private static final int TOAD_LORD = 20231;
    private static final int MARSH_STAKATO_SOLDIER = 20232;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int WINDSUS = 20553;
    private static final int ENCHANTED_MONSTEREYE = 20564;
    private static final int ENCHANTED_STOLEN_GOLEM = 20565;
    private static final int ENCHANTED_IRON_GOLEM = 20566;

    // Quest Monster
    private static final int SINGING_FLOWER_PHANTASM = 27095;
    private static final int SINGING_FLOWER_NIGTMATE = 27096;
    private static final int SINGING_FLOWER_DARKLING = 27097;
    private static final int GHOST_FIRE = 27098;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.WIZARD, PlayerClass.ELVEN_WIZARD, PlayerClass.DARK_WIZARD);

    private static final int SEEK_CASIAN = 2;
    private static final int GATHER_SEEDS = 3;
    private static final int SHOW_THE_SEEDS = 4;
    private static final int GATHER_TONES = 5;
    private static final int RETURN = 6;

    private static final List<Element> ELEMENTS = List.of(
            Element.builder()
                    .spirit(EARTH_SNAKE)
                    .charm(SERPENT_CHARM)
                    .charmLink("30409-03.html")
                    .tone(TONE_OF_EARTH)
                    .trophies(List.of(
                            Items.item(ENCHANTED_MONSTER_EYE_SHELL, 10),
                            Items.item(ENCHANTED_GOLEM_POWDER, 10),
                            Items.item(ENCHANTED_IRON_GOLEM_SCRAP, 10)))
                    .offerPage("30409-01.html")
                    .missingPage("30409-04.html")
                    .tonePage("30409-05.html")
                    .donePage("30409-06.html")
                    .build(),
            Element.builder()
                    .spirit(FLAME_SALAMANDER)
                    .charm(SALAMANDER_CHARM)
                    .tone(TONE_OF_FIRE)
                    .trophies(List.of(Items.item(FLAME_CRYSTAL, 5)))
                    .offerPage("30411-01.html")
                    .missingPage("30411-02.html")
                    .tonePage("30411-03.html")
                    .donePage("30411-04.html")
                    .build(),
            Element.builder()
                    .spirit(WIND_SYLPH)
                    .charm(SYLPH_CHARM)
                    .charmLink("30412-02.html")
                    .tone(TONE_OF_WIND)
                    .trophies(List.of(
                            Items.item(HARPYS_FEATHER, 20),
                            Items.item(WYRMS_WINGBONE, 10),
                            Items.item(WINDSUS_MANE, 10)))
                    .offerPage("30412-01.html")
                    .missingPage("30412-03.html")
                    .tonePage("30412-04.html")
                    .donePage("30412-05.html")
                    .build(),
            Element.builder()
                    .spirit(WATER_UNDINE)
                    .charm(UNDINE_CHARM)
                    .tone(TONE_OF_WATER)
                    .trophies(List.of(Items.item(DAZZLING_DROP, 20)))
                    .offerPage("30413-01.html")
                    .missingPage("30413-02.html")
                    .tonePage("30413-03.html")
                    .donePage("30413-04.html")
                    .build());

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    /** {@code charmLink} is {@code null} where the spirit hands the charm over at once. */
    @Builder(toBuilder = true)
    private record Element(
            int spirit,
            int charm,
            String charmLink,
            int tone,
            List<ItemHolder> trophies,
            String offerPage,
            String missingPage,
            String tonePage,
            String donePage) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 228)
                .items(
                        RUKALS_LETTER,
                        PARINAS_LETTER,
                        LILAC_CHARM,
                        GOLDEN_SEED_1ST,
                        GOLDEN_SEED_2ND,
                        GOLDEN_SEED_3RD,
                        SCORE_OF_ELEMENTS,
                        DAZZLING_DROP,
                        FLAME_CRYSTAL,
                        HARPYS_FEATHER,
                        WYRMS_WINGBONE,
                        WINDSUS_MANE,
                        ENCHANTED_MONSTER_EYE_SHELL,
                        ENCHANTED_GOLEM_POWDER,
                        ENCHANTED_IRON_GOLEM_SCRAP,
                        TONE_OF_WATER,
                        TONE_OF_FIRE,
                        TONE_OF_WIND,
                        TONE_OF_EARTH,
                        SALAMANDER_CHARM,
                        SYLPH_CHARM,
                        UNDINE_CHARM,
                        SERPENT_CHARM);

        quest.start(BARD_RUKAL)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30629-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30629-02.html")
                .offer("30629-03.htm")
                .accept("ACCEPT", this::begin);

        quest.talk(BARD_RUKAL).atAnyStep().run(this::talkToRukal);
        quest.link(BARD_RUKAL, "30629-09.html").atAnyStep().open();
        quest.link(BARD_RUKAL, "30629-10.html").atAnyStep().run(this::makeTheScore);

        quest.talk(PARINA).atAnyStep().run(this::talkToParina);
        quest.link(PARINA, "30391-02.html").atAnyStep().run(this::takeParinasLetter);

        quest.talk(ELDER_CASIAN).atAnyStep().run(this::talkToCasian);
        quest.link(ELDER_CASIAN, "30612-02.html").atAnyStep().run(this::takeTheCharm);

        quest.link(EARTH_SNAKE, "30409-02.html").atAnyStep().open();
        for (Element element : ELEMENTS) {
            quest.talk(element.spirit()).atAnyStep().run(talk -> talkToSpirit(talk, element));
            if (element.charmLink() != null) {
                quest.link(element.spirit(), element.charmLink()).atAnyStep().run(click -> takeCharm(click, element));
            }
        }

        hunt(quest, SYLPH_CHARM, HARPYS_FEATHER, 20, 1, HARPY);
        hunt(
                quest,
                UNDINE_CHARM,
                DAZZLING_DROP,
                20,
                1,
                MARSH_STAKATO,
                MARSH_STAKATO_WORKER,
                TOAD_LORD,
                MARSH_STAKATO_SOLDIER,
                MARSH_STAKATO_DRONE);
        hunt(quest, SYLPH_CHARM, WYRMS_WINGBONE, 10, 0.5, WYRM);
        hunt(quest, SYLPH_CHARM, WINDSUS_MANE, 10, 0.5, WINDSUS);
        hunt(quest, SERPENT_CHARM, ENCHANTED_MONSTER_EYE_SHELL, 10, 1, ENCHANTED_MONSTEREYE);
        hunt(quest, SERPENT_CHARM, ENCHANTED_GOLEM_POWDER, 10, 1, ENCHANTED_STOLEN_GOLEM);
        hunt(quest, SERPENT_CHARM, ENCHANTED_IRON_GOLEM_SCRAP, 10, 1, ENCHANTED_IRON_GOLEM);
        hunt(quest, SALAMANDER_CHARM, FLAME_CRYSTAL, 5, 0.5, GHOST_FIRE);

        flower(
                quest,
                SINGING_FLOWER_PHANTASM,
                GOLDEN_SEED_1ST,
                NpcStringId.I_AM_A_TREE_OF_NOTHING_A_TREE_THAT_KNOWS_WHERE_TO_RETURN);
        flower(
                quest,
                SINGING_FLOWER_NIGTMATE,
                GOLDEN_SEED_2ND,
                NpcStringId.I_AM_A_CREATURE_THAT_SHOWS_THE_TRUTH_OF_THE_PLACE_DEEP_IN_MY_HEART);
        flower(
                quest,
                SINGING_FLOWER_DARKLING,
                GOLDEN_SEED_3RD,
                NpcStringId.I_AM_A_MIRROR_OF_DARKNESS_A_VIRTUAL_IMAGE_OF_DARKNESS);
    }

    private void hunt(QuestRegistration quest, int charm, int trophy, int limit, double chance, int... prey) {
        quest.kill(prey).atAnyStep().byKiller().run(kill -> {
            if (items.hasAll(kill.player(), SCORE_OF_ELEMENTS, charm)) {
                items.collect(kill.player(), kill.npc(), trophy, 1, limit, chance);
            }
        });
    }

    private void flower(QuestRegistration quest, int flower, int seed, NpcStringId line) {
        quest.kill(flower).atAnyStep().byKiller().run(kill -> takeSeed(kill, seed, line));
    }

    private void takeSeed(QuestKill kill, int seed, NpcStringId line) {
        final Player player = kill.player();
        if (!items.has(player, LILAC_CHARM) || items.has(player, seed)) {
            return;
        }

        items.give(player, seed, 1);
        quests.playMilestone(player);
        speech.say(kill.npc(), line);
        if (hasAllSeeds(player)) {
            kill.progress().advanceQuietlyTo(SHOW_THE_SEEDS);
        }
    }

    private boolean hasAllSeeds(Player player) {
        return items.hasAll(player, GOLDEN_SEED_1ST, GOLDEN_SEED_2ND, GOLDEN_SEED_3RD);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, RUKALS_LETTER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 122);
            SecondClassDiamonds.given(player);
            click.open("30629-04a.htm");
        } else {
            click.open("30629-04.htm");
        }
    }

    private void talkToRukal(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, RUKALS_LETTER)) {
            talk.open("30629-05.html");
        } else if (items.has(player, PARINAS_LETTER)) {
            talk.open("30629-06.html");
        } else if (items.has(player, LILAC_CHARM)) {
            talk.open(hasAllSeeds(player) ? "30629-08.html" : "30629-07.html");
        } else if (!items.has(player, SCORE_OF_ELEMENTS)) {
            talk.openNothingHere();
        } else if (hasAllTones(player)) {
            reward(talk);
        } else {
            talk.open("30629-11.html");
        }
    }

    private boolean hasAllTones(Player player) {
        return items.hasAll(player, TONE_OF_WATER, TONE_OF_FIRE, TONE_OF_WIND, TONE_OF_EARTH);
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 372154);
        items.give(player, MARK_OF_MAGUS, 1);
        quests.rewardExperience(player, 2058244, 141240);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30629-12.html");
    }

    private void makeTheScore(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, GOLDEN_SEED_3RD)) {
            return;
        }

        items.take(player, LILAC_CHARM, 1);
        items.take(player, GOLDEN_SEED_1ST, 1);
        items.take(player, GOLDEN_SEED_2ND, 1);
        items.take(player, GOLDEN_SEED_3RD, 1);
        items.give(player, SCORE_OF_ELEMENTS, 1);
        click.progress().advanceTo(GATHER_TONES);
        click.open("30629-10.html");
    }

    private void talkToParina(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, RUKALS_LETTER)) {
            talk.open("30391-01.html");
        } else if (items.has(player, PARINAS_LETTER)) {
            talk.open("30391-03.html");
        } else if (items.has(player, LILAC_CHARM)) {
            talk.open("30391-04.html");
        } else if (items.has(player, SCORE_OF_ELEMENTS)) {
            talk.open("30391-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void takeParinasLetter(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, RUKALS_LETTER)) {
            items.take(player, RUKALS_LETTER, 1);
            items.give(player, PARINAS_LETTER, 1);
            click.progress().advanceTo(SEEK_CASIAN);
            click.open("30391-02.html");
        }
    }

    private void talkToCasian(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, PARINAS_LETTER)) {
            talk.open("30612-01.html");
        } else if (items.has(player, LILAC_CHARM)) {
            talk.open(hasAllSeeds(player) ? "30612-04.html" : "30612-03.html");
        } else if (items.has(player, SCORE_OF_ELEMENTS)) {
            talk.open("30612-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheCharm(QuestClick click) {
        final Player player = click.player();
        if (items.take(player, PARINAS_LETTER, 1)) {
            items.give(player, LILAC_CHARM, 1);
            click.progress().advanceTo(GATHER_SEEDS);
            click.open("30612-02.html");
        }
    }

    private void takeCharm(QuestClick click, Element element) {
        final Player player = click.player();
        if (items.has(player, SCORE_OF_ELEMENTS)
                && !items.has(player, element.tone())
                && !items.has(player, element.charm())) {
            items.give(player, element.charm(), 1);
            click.open(element.charmLink());
        }
    }

    private void talkToSpirit(QuestTalk talk, Element element) {
        final Player player = talk.player();
        if (!items.has(player, SCORE_OF_ELEMENTS)) {
            talk.openNothingHere();
        } else if (items.has(player, element.charm())) {
            if (element.trophies().stream()
                    .allMatch(trophy -> items.count(player, trophy.getId()) >= trophy.getCount())) {
                sing(talk, element);
            } else {
                talk.open(element.missingPage());
            }
        } else if (items.has(player, element.tone())) {
            talk.open(element.donePage());
        } else {
            if (element.charmLink() == null) {
                items.give(player, element.charm(), 1);
            }
            talk.open(element.offerPage());
        }
    }

    private void sing(QuestTalk talk, Element element) {
        final Player player = talk.player();
        element.trophies().forEach(trophy -> items.takeAll(player, trophy.getId()));
        items.give(player, element.tone(), 1);
        items.take(player, element.charm(), 1);
        if (hasAllTones(player)) {
            talk.progress().advanceTo(RETURN);
        }
        talk.open(element.tonePage());
    }
}
