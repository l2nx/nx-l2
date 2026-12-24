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
package app.l2nx.highfive.scripts.quests.Q00327_RecoverTheFarmland;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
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
 * Recover the Farmland (327).
 * @author GKR
 */
@RequiredArgsConstructor
public final class Q00327_RecoverTheFarmland implements Script {
    // NPCs
    private static final int IRIS = 30034;
    private static final int ASHA = 30313;
    private static final int NESTLE = 30314;
    private static final int LEIKAN = 30382;
    private static final int PIOTUR = 30597;
    private static final int TUREK_ORK_WARLORD = 20495;
    private static final int TUREK_ORK_ARCHER = 20496;
    private static final int TUREK_ORK_SKIRMISHER = 20497;
    private static final int TUREK_ORK_SUPPLIER = 20498;
    private static final int TUREK_ORK_FOOTMAN = 20499;
    private static final int TUREK_ORK_SENTINEL = 20500;
    private static final int TUREK_ORK_SHAMAN = 20501;

    // Items
    private static final int TUREK_DOG_TAG = 1846;
    private static final int TUREK_MEDALLION = 1847;
    private static final int LEIKANS_LETTER = 5012;
    private static final int CLAY_URN_FRAGMENT = 1848;
    private static final int BRASS_TRINKET_PIECE = 1849;
    private static final int BRONZE_MIRROR_PIECE = 1850;
    private static final int JADE_NECKLACE_BEAD = 1851;
    private static final int ANCIENT_CLAY_URN = 1852;
    private static final int ANCIENT_BRASS_TIARA = 1853;
    private static final int ANCIENT_BRONZE_MIRROR = 1854;
    private static final int ANCIENT_JADE_NECKLACE = 1855;
    private static final int QUICK_STEP_POTION = 734;
    private static final int SWIFT_ATTACK_POTION = 735;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int SCROLL_OF_RESURRECTION = 737;
    private static final int HEALING_POTION = 1061;
    private static final int SOULSHOT_D = 1463;
    private static final int SPIRITSHOT_D = 2510;

    // Misc
    private static final int MIN_LEVEL = 25;
    private static final int NO_LIMIT = 0;
    private static final int PIECES_OF_A_RELIC = 5;
    private static final int DOG_TAG_PRICE = 40;
    private static final int MEDALLION_PRICE = 50;
    private static final int NECKLACES_FOR_A_BONUS = 10;
    private static final int BONUS = 619;
    private static final List<Integer> FRAGMENTS =
            List.of(CLAY_URN_FRAGMENT, BRASS_TRINKET_PIECE, BRONZE_MIRROR_PIECE, JADE_NECKLACE_BEAD);

    private static final int CARRY_THE_LETTER = 2;
    private static final int HUNT = 3;
    private static final int REWARDED = 4;
    private static final int HEARD_OF_RELICS = 5;

    /** Iris takes all of one kind for experience. */
    private static final List<Study> STUDIES_OF_FRAGMENTS = List.of(
            study("30034-03.html", CLAY_URN_FRAGMENT, 307),
            study("30034-04.html", BRASS_TRINKET_PIECE, 368),
            study("30034-05.html", BRONZE_MIRROR_PIECE, 368),
            study("30034-06.html", JADE_NECKLACE_BEAD, 430));

    private static final String ALL_RELICS = "30034-07.html";
    private static final List<Study> STUDIES_OF_RELICS = List.of(
            study(ALL_RELICS, ANCIENT_CLAY_URN, 2766),
            study(ALL_RELICS, ANCIENT_BRASS_TIARA, 3227),
            study(ALL_RELICS, ANCIENT_BRONZE_MIRROR, 3227),
            study(ALL_RELICS, ANCIENT_JADE_NECKLACE, 3919));

    /** Asha fails once in as many tries as there are sides. */
    private static final List<Restoration> RESTORATIONS = List.of(
            restoration("30313-03.html", "30313-02.html", CLAY_URN_FRAGMENT, ANCIENT_CLAY_URN, 6),
            restoration("30313-05.html", "30313-04.html", BRASS_TRINKET_PIECE, ANCIENT_BRASS_TIARA, 7),
            restoration("30313-07.html", "30313-06.html", BRONZE_MIRROR_PIECE, ANCIENT_BRONZE_MIRROR, 7),
            restoration("30313-09.html", "30313-08.html", JADE_NECKLACE_BEAD, ANCIENT_JADE_NECKLACE, 8));

    private final Quests quests;
    private final Items items;

    @Builder(toBuilder = true)
    private record Study(String link, int item, int experience) {}

    @Builder(toBuilder = true)
    private record Restoration(String link, String shortPage, int piece, int relic, int sides) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 327).items(TUREK_DOG_TAG, TUREK_MEDALLION, LEIKANS_LETTER);

        quest.start(LEIKAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30382-01.htm")
                .offer("30382-02.htm")
                .accept("30382-03.htm", this::takeTheLetter);
        quest.talk(LEIKAN).atAnyStep().run(this::talkToLeikan);
        quest.link(LEIKAN, "30382-05a.html", "30382-05b.html").atAnyStep().open();

        quest.start(PIOTUR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30597-01.htm")
                .offer("30597-02.htm")
                .accept("30597-03.htm");
        quest.talk(PIOTUR).atAnyStep().run(this::talkToPiotur);
        quest.link(PIOTUR, "30597-03.html", "30597-07.html").atAnyStep().open();
        quest.link(PIOTUR, "30597-06.html").atAnyStep().run(this::quit);

        quest.talk(IRIS).atAnyStep().open("30034-01.html");
        quest.link(IRIS, "30034-01.html").atAnyStep().open();
        STUDIES_OF_FRAGMENTS.forEach(
                study -> quest.link(IRIS, study.link()).atAnyStep().run(click -> study(click, List.of(study))));
        quest.link(IRIS, ALL_RELICS).atAnyStep().run(click -> study(click, STUDIES_OF_RELICS));

        quest.talk(ASHA).atAnyStep().open("30313-01.html");
        quest.link(ASHA, "30313-01.html").atAnyStep().open();
        RESTORATIONS.forEach(restoration ->
                quest.link(ASHA, restoration.link()).atAnyStep().run(click -> restore(click, restoration)));

        quest.talk(NESTLE).atAnyStep().open("30314-01.html");
        quest.link(NESTLE, "30314-02.html", "30314-08.html", "30314-09.html")
                .atAnyStep()
                .open();
        quest.link(NESTLE, "30314-03.html").atAnyStep().run(this::buyTheUrn);
        quest.link(NESTLE, "30314-04.html").atAnyStep().run(this::buyTheTiara);
        quest.link(NESTLE, "30314-05.html").atAnyStep().run(this::buyTheMirror);
        quest.link(NESTLE, "30314-06.html").atAnyStep().run(this::buyTheNecklace);

        hunt(quest, TUREK_ORK_WARLORD, TUREK_MEDALLION, 0.26);
        hunt(quest, TUREK_ORK_ARCHER, TUREK_DOG_TAG, 0.21);
        hunt(quest, TUREK_ORK_SKIRMISHER, TUREK_DOG_TAG, 0.21);
        hunt(quest, TUREK_ORK_SUPPLIER, TUREK_DOG_TAG, 0.2);
        hunt(quest, TUREK_ORK_FOOTMAN, TUREK_DOG_TAG, 0.19);
        hunt(quest, TUREK_ORK_SENTINEL, TUREK_DOG_TAG, 0.18);
        hunt(quest, TUREK_ORK_SHAMAN, TUREK_MEDALLION, 0.22);
    }

    private static Study study(String link, int item, int experience) {
        return Study.builder().link(link).item(item).experience(experience).build();
    }

    private static Restoration restoration(String link, String shortPage, int piece, int relic, int sides) {
        return Restoration.builder()
                .link(link)
                .shortPage(shortPage)
                .piece(piece)
                .relic(relic)
                .sides(sides)
                .build();
    }

    private void hunt(QuestRegistration quest, int orc, int necklace, double fragmentChance) {
        quest.kill(orc).atAnyStep().byKiller().run(kill -> loot(kill, necklace, fragmentChance));
    }

    private void loot(QuestKill kill, int necklace, double fragmentChance) {
        items.collect(kill.player(), necklace, 1);
        final int fragment = FRAGMENTS.get(ClockBridge.random().nextInt(FRAGMENTS.size()));
        items.collect(kill.player(), kill.npc(), fragment, 1, 1, NO_LIMIT, fragmentChance, false);
    }

    private void takeTheLetter(QuestClick click) {
        items.give(click.player(), LEIKANS_LETTER, 1);
        click.progress().advanceQuietlyTo(CARRY_THE_LETTER);
        click.open("30382-03.htm");
    }

    private void talkToLeikan(QuestTalk talk) {
        if (items.has(talk.player(), LEIKANS_LETTER)) {
            talk.open("30382-04.html");
        } else {
            talk.progress().advanceTo(HEARD_OF_RELICS);
            talk.open("30382-05.html");
        }
    }

    private void talkToPiotur(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, LEIKANS_LETTER)) {
            items.takeAll(player, LEIKANS_LETTER);
            talk.progress().advanceTo(HUNT);
            talk.open("30597-03a.htm");
            return;
        }

        final long dogTags = items.count(player, TUREK_DOG_TAG);
        final long medallions = items.count(player, TUREK_MEDALLION);
        if ((dogTags == 0) && (medallions == 0)) {
            talk.open("30597-04.html");
            return;
        }

        final int bonus = (dogTags + medallions) >= NECKLACES_FOR_A_BONUS ? BONUS : 0;
        items.rewardAdena(player, (dogTags * DOG_TAG_PRICE) + (medallions * MEDALLION_PRICE) + bonus);
        items.takeAll(player, TUREK_DOG_TAG, TUREK_MEDALLION);
        talk.progress().advanceTo(REWARDED);
        talk.open("30597-05.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30597-06.html");
    }

    private void study(QuestClick click, List<Study> studies) {
        final Player player = click.player();
        String page = "30034-02.html";
        for (Study study : studies) {
            final long count = items.count(player, study.item());
            if (count > 0) {
                quests.rewardExperience(player, count * study.experience(), 0);
                items.takeAll(player, study.item());
                player.tell(new SoundPlayed("ItemSound.quest_itemget"));
                page = study.link();
            }
        }
        click.open(page);
    }

    private void restore(QuestClick click, Restoration restoration) {
        final Player player = click.player();
        if (items.count(player, restoration.piece()) < PIECES_OF_A_RELIC) {
            click.open(restoration.shortPage());
            return;
        }

        items.take(player, restoration.piece(), PIECES_OF_A_RELIC);
        if (ClockBridge.random().nextInt(restoration.sides()) == 0) {
            click.open("30313-10.html");
            return;
        }

        items.give(player, restoration.relic(), 1);
        click.open(restoration.link());
    }

    private void buyTheUrn(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, ANCIENT_CLAY_URN)) {
            click.open("30314-07.html");
            return;
        }

        items.reward(player, SOULSHOT_D, ClockBridge.random().nextInt(70, 111));
        items.take(player, ANCIENT_CLAY_URN, 1);
        click.open("30314-03.html");
    }

    private void buyTheTiara(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, ANCIENT_BRASS_TIARA)) {
            click.open("30314-07.html");
            return;
        }

        final int draw = ClockBridge.random().nextInt(100);
        final int potion = draw < 40 ? HEALING_POTION : draw < 84 ? QUICK_STEP_POTION : SWIFT_ATTACK_POTION;
        items.reward(player, potion, 1);
        items.take(player, ANCIENT_BRASS_TIARA, 1);
        click.open("30314-04.html");
    }

    private void buyTheMirror(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, ANCIENT_BRONZE_MIRROR)) {
            click.open("30314-07.html");
            return;
        }

        final boolean escape = ClockBridge.random().nextInt(100) < 59;
        items.reward(player, escape ? SCROLL_OF_ESCAPE : SCROLL_OF_RESURRECTION, 1);
        items.take(player, ANCIENT_BRONZE_MIRROR, 1);
        click.open("30314-05.html");
    }

    private void buyTheNecklace(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, ANCIENT_JADE_NECKLACE)) {
            click.open("30314-07.html");
            return;
        }

        items.reward(player, SPIRITSHOT_D, ClockBridge.random().nextInt(50, 91));
        items.take(player, ANCIENT_JADE_NECKLACE, 1);
        click.open("30314-06.html");
    }
}
