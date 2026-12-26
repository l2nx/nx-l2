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
package app.l2nx.highfive.scripts.quests.Q00233_TestOfTheWarSpirit;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Arrays;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The War Spirit (233)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00233_TestOfTheWarSpirit implements Script {
    // NPCs
    private static final int PRIESTESS_VIVYAN = 30030;
    private static final int TRADER_SARIEN = 30436;
    private static final int SEER_RACOY = 30507;
    private static final int SEER_SOMAK = 30510;
    private static final int SEER_MANAKIA = 30515;
    private static final int SHADOW_ORIM = 30630;
    private static final int ANCESTOR_MARTANKUS = 30649;
    private static final int SEER_PEKIRON = 30682;

    // Items
    private static final int VENDETTA_TOTEM = 2880;
    private static final int TAMLIN_ORC_HEAD = 2881;
    private static final int WARSPIRIT_TOTEM = 2882;
    private static final int ORIMS_CONTRACT = 2883;
    private static final int PORTAS_EYE = 2884;
    private static final int EXCUROS_SCALE = 2885;
    private static final int MORDEOS_TALON = 2886;
    private static final int BRAKIS_REMAINS1 = 2887;
    private static final int PEKIRONS_TOTEM = 2888;
    private static final int TONARS_SKULL = 2889;
    private static final int TONARS_RIB_BONE = 2890;
    private static final int TONARS_SPINE = 2891;
    private static final int TONARS_ARM_BONE = 2892;
    private static final int TONARS_THIGH_BONE = 2893;
    private static final int TONARS_REMAINS1 = 2894;
    private static final int MANAKIAS_TOTEM = 2895;
    private static final int HERMODTS_SKULL = 2896;
    private static final int HERMODTS_RIB_BONE = 2897;
    private static final int HERMODTS_SPINE = 2898;
    private static final int HERMODTS_ARM_BONE = 2899;
    private static final int HERMODTS_THIGH_BONE = 2900;
    private static final int HERMODTS_REMAINS1 = 2901;
    private static final int RACOYS_TOTEM = 2902;
    private static final int VIVIANTES_LETTER = 2903;
    private static final int INSECT_DIAGRAM_BOOK = 2904;
    private static final int KIRUNAS_SKULL = 2905;
    private static final int KIRUNAS_RIB_BONE = 2906;
    private static final int KIRUNAS_SPINE = 2907;
    private static final int KIRUNAS_ARM_BONE = 2908;
    private static final int KIRUNAS_THIGH_BONE = 2909;
    private static final int KIRUNAS_REMAINS1 = 2910;
    private static final int BRAKIS_REMAINS2 = 2911;
    private static final int TONARS_REMAINS2 = 2912;
    private static final int HERMODTS_REMAINS2 = 2913;
    private static final int KIRUNAS_REMAINS2 = 2914;

    // Reward
    private static final int MARK_OF_WARSPIRIT = 2879;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int NOBLE_ANT = 20089;
    private static final int NOBLE_ANT_LEADER = 20090;
    private static final int MEDUSA = 20158;
    private static final int PORTA = 20213;
    private static final int EXCURO = 20214;
    private static final int MORDERO = 20215;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int TAMLIN_ORC = 20601;
    private static final int TAMLIN_ORC_ARCHER = 20602;

    // Quest Monster
    private static final int STENOA_GORGON_QUEEN = 27108;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int HEADS = 13;
    private static final int BRAKIS_TROPHIES = 10;

    private static final int SHOW_REMAINS = 2;
    private static final int HUNT_TAMLIN_ORCS = 3;
    private static final int SHOW_HEADS = 4;
    private static final int SEEK_MARTANKUS = 5;

    private static final Errand KIRUNA = Errand.builder()
            .seer(SEER_RACOY)
            .totem(RACOYS_TOTEM)
            .remains(KIRUNAS_REMAINS1)
            .remainsReturned(KIRUNAS_REMAINS2)
            .parts(List.of(
                    INSECT_DIAGRAM_BOOK,
                    KIRUNAS_SKULL,
                    KIRUNAS_RIB_BONE,
                    KIRUNAS_SPINE,
                    KIRUNAS_ARM_BONE,
                    KIRUNAS_THIGH_BONE))
            .offerPage("30507-01.html")
            .acceptLink("30507-02.html")
            .missingPage("30507-05.html")
            .remainsPage("30507-06.html")
            .donePage("30507-07.html")
            .build();
    private static final Errand HERMODT = Errand.builder()
            .seer(SEER_MANAKIA)
            .totem(MANAKIAS_TOTEM)
            .remains(HERMODTS_REMAINS1)
            .remainsReturned(HERMODTS_REMAINS2)
            .parts(List.of(HERMODTS_SKULL, HERMODTS_RIB_BONE, HERMODTS_SPINE, HERMODTS_ARM_BONE, HERMODTS_THIGH_BONE))
            .offerPage("30515-01.html")
            .acceptLink("30515-02.html")
            .missingPage("30515-03.html")
            .remainsPage("30515-04.html")
            .donePage("30515-05.html")
            .build();
    private static final Errand TONAR = Errand.builder()
            .seer(SEER_PEKIRON)
            .totem(PEKIRONS_TOTEM)
            .remains(TONARS_REMAINS1)
            .remainsReturned(TONARS_REMAINS2)
            .parts(List.of(TONARS_SKULL, TONARS_RIB_BONE, TONARS_SPINE, TONARS_ARM_BONE, TONARS_THIGH_BONE))
            .offerPage("30682-01.html")
            .acceptLink("30682-02.html")
            .missingPage("30682-03.html")
            .remainsPage("30682-04.html")
            .donePage("30682-05.html")
            .build();
    /** Brakis asks for thirty trophies of any mix instead of one of each part. */
    private static final Errand BRAKI = Errand.builder()
            .seer(SHADOW_ORIM)
            .totem(ORIMS_CONTRACT)
            .remains(BRAKIS_REMAINS1)
            .remainsReturned(BRAKIS_REMAINS2)
            .parts(List.of(PORTAS_EYE, EXCUROS_SCALE, MORDEOS_TALON))
            .offerPage("30630-01.html")
            .acceptLink("30630-04.html")
            .missingPage("30630-05.html")
            .remainsPage("30630-06.html")
            .donePage("30630-07.html")
            .build();

    private final Quests quests;
    private final Items items;

    /** What one of the four seers asks for before they hand over the remains of a hero. */
    @Builder(toBuilder = true)
    private record Errand(
            int seer,
            int totem,
            int remains,
            int remainsReturned,
            List<Integer> parts,
            String offerPage,
            String acceptLink,
            String missingPage,
            String remainsPage,
            String donePage) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 233)
                .items(
                        VENDETTA_TOTEM,
                        TAMLIN_ORC_HEAD,
                        WARSPIRIT_TOTEM,
                        ORIMS_CONTRACT,
                        PORTAS_EYE,
                        EXCUROS_SCALE,
                        MORDEOS_TALON,
                        BRAKIS_REMAINS1,
                        PEKIRONS_TOTEM,
                        TONARS_SKULL,
                        TONARS_RIB_BONE,
                        TONARS_SPINE,
                        TONARS_ARM_BONE,
                        TONARS_THIGH_BONE,
                        TONARS_REMAINS1,
                        MANAKIAS_TOTEM,
                        HERMODTS_SKULL,
                        HERMODTS_RIB_BONE,
                        HERMODTS_SPINE,
                        HERMODTS_ARM_BONE,
                        HERMODTS_THIGH_BONE,
                        HERMODTS_REMAINS1,
                        RACOYS_TOTEM,
                        VIVIANTES_LETTER,
                        INSECT_DIAGRAM_BOOK,
                        KIRUNAS_SKULL,
                        KIRUNAS_RIB_BONE,
                        KIRUNAS_SPINE,
                        KIRUNAS_ARM_BONE,
                        KIRUNAS_THIGH_BONE,
                        KIRUNAS_REMAINS1,
                        BRAKIS_REMAINS2,
                        TONARS_REMAINS2,
                        HERMODTS_REMAINS2,
                        KIRUNAS_REMAINS2);

        quest.start(SEER_SOMAK)
                .requires(player -> player.getRace() == Race.ORC, "30510-01.html")
                .requires(player -> player.getPlayerClass() == PlayerClass.ORC_SHAMAN, "30510-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30510-03.html")
                .offer("30510-04.htm")
                .accept("ACCEPT", this::begin);

        quest.giveAgain(items, SEER_SOMAK, VENDETTA_TOTEM, HUNT_TAMLIN_ORCS, SHOW_HEADS);
        for (int item :
                List.of(WARSPIRIT_TOTEM, BRAKIS_REMAINS2, TONARS_REMAINS2, HERMODTS_REMAINS2, KIRUNAS_REMAINS2)) {
            quest.giveAgain(items, SEER_SOMAK, item, SEEK_MARTANKUS);
        }
        quest.talk(SEER_SOMAK).atAnyStep().run(this::talkToSomak);
        quest.link(SEER_SOMAK, "30510-05.html", "30510-05a.html", "30510-05b.html", "30510-05c.html", "30510-05d.html")
                .atAnyStep()
                .open();

        quest.talk(PRIESTESS_VIVYAN).atAnyStep().run(this::talkToVivyan);
        quest.link(PRIESTESS_VIVYAN, "30030-02.html", "30030-03.html")
                .atAnyStep()
                .open();
        quest.link(PRIESTESS_VIVYAN, "30030-04.html").atAnyStep().run(this::writeTheLetter);
        quest.talk(TRADER_SARIEN).atAnyStep().run(this::talkToSarien);

        for (Errand errand : List.of(KIRUNA, HERMODT, TONAR, BRAKI)) {
            quest.talk(errand.seer()).atAnyStep().run(talk -> talkToSeer(talk, errand));
            quest.link(errand.seer(), errand.acceptLink()).atAnyStep().run(click -> takeTotem(click, errand));
        }
        quest.link(SHADOW_ORIM, "30630-02.html", "30630-03.html").atAnyStep().open();

        quest.talk(ANCESTOR_MARTANKUS).atAnyStep().run(this::talkToMartankus);
        quest.link(ANCESTOR_MARTANKUS, "30649-02.html").atAnyStep().open();
        quest.link(ANCESTOR_MARTANKUS, "30649-03.html").atAnyStep().run(this::reward);

        quest.kill(NOBLE_ANT, NOBLE_ANT_LEADER).atAnyStep().byKiller().run(this::digUpKiruna);
        quest.kill(MEDUSA).atAnyStep().byKiller().run(kill -> {
            if (items.has(kill.player(), MANAKIAS_TOTEM)) {
                findFirstMissing(kill, HERMODTS_RIB_BONE, HERMODTS_SPINE, HERMODTS_ARM_BONE, HERMODTS_THIGH_BONE);
            }
        });
        quest.kill(STENOA_GORGON_QUEEN).atAnyStep().byKiller().run(kill -> {
            if (items.has(kill.player(), MANAKIAS_TOTEM)) {
                findFirstMissing(kill, HERMODTS_SKULL);
            }
        });
        quest.kill(LETO_LIZARDMAN_SHAMAN, LETO_LIZARDMAN_OVERLORD)
                .atAnyStep()
                .byKiller()
                .run(kill -> {
                    if (items.has(kill.player(), PEKIRONS_TOTEM)) {
                        findFirstMissing(
                                kill, TONARS_SKULL, TONARS_RIB_BONE, TONARS_SPINE, TONARS_ARM_BONE, TONARS_THIGH_BONE);
                    }
                });
        huntForBraki(quest, PORTA, PORTAS_EYE, 2);
        huntForBraki(quest, EXCURO, EXCUROS_SCALE, 5);
        huntForBraki(quest, MORDERO, MORDEOS_TALON, 5);
        quest.kill(TAMLIN_ORC, TAMLIN_ORC_ARCHER).atAnyStep().byKiller().run(this::takeHead);
    }

    private void huntForBraki(QuestRegistration quest, int prey, int trophy, int count) {
        quest.kill(prey).atAnyStep().byKiller().run(kill -> {
            if (items.has(kill.player(), ORIMS_CONTRACT)) {
                items.collect(kill.player(), kill.npc(), trophy, count, BRAKIS_TROPHIES);
            }
        });
    }

    private void takeHead(QuestKill kill) {
        if (items.has(kill.player(), VENDETTA_TOTEM)
                && items.collect(kill.player(), kill.npc(), TAMLIN_ORC_HEAD, 1, HEADS)) {
            kill.progress().advanceQuietlyTo(SHOW_HEADS);
        }
    }

    private void digUpKiruna(QuestKill kill) {
        final Player player = kill.player();
        if (!items.hasAll(player, RACOYS_TOTEM, INSECT_DIAGRAM_BOOK)) {
            return;
        }

        final int roll = ClockBridge.random().nextInt(100);
        if (roll >= 65) {
            findFirstMissing(kill, KIRUNAS_THIGH_BONE, KIRUNAS_ARM_BONE);
        } else if (roll >= 30) {
            findFirstMissing(kill, KIRUNAS_SPINE, KIRUNAS_RIB_BONE);
        } else {
            findFirstMissing(kill, KIRUNAS_SKULL);
        }
    }

    private void findFirstMissing(QuestKill kill, int... bones) {
        Arrays.stream(bones)
                .filter(bone -> !items.has(kill.player(), bone))
                .findFirst()
                .ifPresent(bone -> {
                    items.give(kill.player(), bone, 1);
                    quests.playMilestone(kill.player());
                });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 92);
            SecondClassDiamonds.given(player);
            click.open("30510-05e.htm");
        } else {
            click.open("30510-05.htm");
        }
    }

    private void talkToSomak(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, VENDETTA_TOTEM)) {
            if (items.count(player, TAMLIN_ORC_HEAD) < HEADS) {
                talk.open("30510-08.html");
            } else {
                items.take(player, VENDETTA_TOTEM, 1);
                items.give(player, WARSPIRIT_TOTEM, 1);
                items.give(player, BRAKIS_REMAINS2, 1);
                items.give(player, TONARS_REMAINS2, 1);
                items.give(player, HERMODTS_REMAINS2, 1);
                items.give(player, KIRUNAS_REMAINS2, 1);
                talk.progress().advanceQuietlyTo(SEEK_MARTANKUS);
                talk.open("30510-09.html");
            }
        } else if (items.has(player, WARSPIRIT_TOTEM)) {
            talk.open("30510-10.html");
        } else if (hasAllRemains(player)) {
            items.give(player, VENDETTA_TOTEM, 1);
            items.take(player, BRAKIS_REMAINS1, 1);
            items.take(player, TONARS_REMAINS1, 1);
            items.take(player, HERMODTS_REMAINS1, 1);
            items.take(player, KIRUNAS_REMAINS1, 1);
            talk.progress().advanceQuietlyTo(HUNT_TAMLIN_ORCS);
            talk.open("30510-07.html");
        } else {
            talk.open("30510-06.html");
        }
    }

    private boolean hasAllRemains(Player player) {
        return items.hasAll(player, BRAKIS_REMAINS1, HERMODTS_REMAINS1, KIRUNAS_REMAINS1, TONARS_REMAINS1);
    }

    private boolean isDone(Player player, Errand errand) {
        return items.has(player, errand.remains())
                || items.has(player, errand.remainsReturned())
                || items.has(player, VENDETTA_TOTEM);
    }

    private void takeTotem(QuestClick click, Errand errand) {
        final Player player = click.player();
        if (!items.has(player, errand.totem()) && !isDone(player, errand)) {
            items.give(player, errand.totem(), 1);
            click.open(errand.acceptLink());
        }
    }

    private void talkToSeer(QuestTalk talk, Errand errand) {
        final Player player = talk.player();
        if (items.has(player, errand.totem())) {
            if (errand.equals(KIRUNA)) {
                talkAboutTheDiagram(talk);
            } else {
                takeRemains(talk, errand);
            }
        } else if (isDone(player, errand)) {
            talk.open(errand.donePage());
        } else {
            talk.open(errand.offerPage());
        }
    }

    /** Before the bones, Racoy sends for a book with the diagram of an insect. */
    private void talkAboutTheDiagram(QuestTalk talk) {
        final boolean letter = items.has(talk.player(), VIVIANTES_LETTER);
        final boolean book = items.has(talk.player(), INSECT_DIAGRAM_BOOK);
        if (!letter && !book) {
            talk.open("30507-03.html");
        } else if (!book) {
            talk.open("30507-04.html");
        } else if (!letter) {
            takeRemains(talk, KIRUNA);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeRemains(QuestTalk talk, Errand errand) {
        final Player player = talk.player();
        final boolean braki = errand.equals(BRAKI);
        final boolean gathered = braki
                ? errand.parts().stream()
                                .mapToLong(part -> items.count(player, part))
                                .sum()
                        >= 3 * BRAKIS_TROPHIES
                : errand.parts().stream().allMatch(part -> items.has(player, part));
        if (!gathered) {
            talk.open(errand.missingPage());
            return;
        }

        items.take(player, errand.totem(), 1);
        for (int part : errand.parts()) {
            if (braki) {
                items.takeAll(player, part);
            } else {
                items.take(player, part, 1);
            }
        }
        items.give(player, errand.remains(), 1);
        if (hasAllRemains(player)) {
            talk.progress().advanceQuietlyTo(SHOW_REMAINS);
        }
        talk.open(errand.remainsPage());
    }

    private void talkToVivyan(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, RACOYS_TOTEM)) {
            talkAfterKiruna(talk, "30030-07.html");
        } else if (items.has(player, VIVIANTES_LETTER)) {
            if (items.has(player, INSECT_DIAGRAM_BOOK)) {
                talk.openNothingHere();
            } else {
                talk.open("30030-05.html");
            }
        } else {
            talk.open(items.has(player, INSECT_DIAGRAM_BOOK) ? "30030-06.html" : "30030-01.html");
        }
    }

    private void writeTheLetter(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, RACOYS_TOTEM)
                && !items.has(player, VIVIANTES_LETTER)
                && !items.has(player, INSECT_DIAGRAM_BOOK)) {
            items.give(player, VIVIANTES_LETTER, 1);
            click.open("30030-04.html");
        }
    }

    private void talkToSarien(QuestTalk talk) {
        final Player player = talk.player();
        final boolean letter = items.has(player, VIVIANTES_LETTER);
        final boolean book = items.has(player, INSECT_DIAGRAM_BOOK);
        if (!items.has(player, RACOYS_TOTEM)) {
            talkAfterKiruna(talk, "30436-03.html");
        } else if (letter && !book) {
            items.take(player, VIVIANTES_LETTER, 1);
            items.give(player, INSECT_DIAGRAM_BOOK, 1);
            talk.open("30436-01.html");
        } else if (book && !letter) {
            talk.open("30436-02.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkAfterKiruna(QuestTalk talk, String page) {
        if (isDone(talk.player(), KIRUNA)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void talkToMartankus(QuestTalk talk) {
        if (items.has(talk.player(), WARSPIRIT_TOTEM)) {
            talk.open("30649-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, TONARS_REMAINS2)) {
            return;
        }

        items.rewardAdena(player, 161806);
        items.give(player, MARK_OF_WARSPIRIT, 1);
        quests.rewardExperience(player, 894888, 61408);
        click.progress().finish();
        quests.celebrate(player);
        click.open("30649-03.html");
    }
}
