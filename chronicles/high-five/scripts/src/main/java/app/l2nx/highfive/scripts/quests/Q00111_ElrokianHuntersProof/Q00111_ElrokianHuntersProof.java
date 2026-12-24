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
package app.l2nx.highfive.scripts.quests.Q00111_ElrokianHuntersProof;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Elrokian Hunter's Proof (111)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00111_ElrokianHuntersProof implements Script {
    // NPCs
    private static final int MARQUEZ = 32113;
    private static final int MUSHIKA = 32114;
    private static final int ASAMAH = 32115;
    private static final int KIRIKACHIN = 32116;

    // Items
    private static final int ELROKIAN_TRAP = 8763;
    private static final int TRAP_STONE = 8764;
    private static final int DIARY_FRAGMENT = 8768;
    private static final int EXPEDITION_MEMBERS_LETTER = 8769;
    private static final int ORNITHOMINUS_CLAW = 8770;
    private static final int DEINONYCHUS_BONE = 8771;
    private static final int PACHYCEPHALOSAURUS_SKIN = 8772;
    private static final int PRACTICE_ELROKIAN_TRAP = 8773;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_FRAGMENT = Map.of(
            22196, 0.51, // velociraptor_leader
            22197, 0.51, // velociraptor
            22198, 0.51, // velociraptor_s
            22218, 0.25, // velociraptor_n
            22223, 0.26); // velociraptor_leader2
    private static final Map<Integer, Map<Integer, Double>> CHANCES_OF_THE_TRAP_PARTS = Map.of(
            ORNITHOMINUS_CLAW,
            Map.of(
                    22200, 0.66, // ornithomimus_leader
                    22201, 0.33, // ornithomimus
                    22202, 0.66, // ornithomimus_s
                    22219, 0.33, // ornithomimus_n
                    22224, 0.33), // ornithomimus_leader2
            DEINONYCHUS_BONE,
            Map.of(
                    22203, 0.65, // deinonychus_leader
                    22204, 0.32, // deinonychus
                    22205, 0.66, // deinonychus_s
                    22220, 0.32, // deinonychus_n
                    22225, 0.32), // deinonychus_leader2
            PACHYCEPHALOSAURUS_SKIN,
            Map.of(
                    22208, 0.50, // pachycephalosaurus_ldr
                    22209, 0.50, // pachycephalosaurus
                    22210, 0.50, // pachycephalosaurus_s
                    22221, 0.49, // pachycephalosaurus_n
                    22226, 0.50)); // pachycephalosaurus_ldr2

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int FRAGMENTS = 50;
    private static final int PARTS_OF_A_KIND = 10;

    private static final int FIND_THE_CHIEF = 1;
    private static final int FIND_HIS_SON = 2;
    private static final int RETURN_TO_MARQUEZ = 3;
    private static final int HUNT_FOR_THE_DIARY = 4;
    private static final int BRING_THE_DIARY = 5;
    private static final int FIND_KIRIKACHIN = 6;
    private static final int COMFORT_KIRIKACHIN = 7;
    private static final int SING_FOR_ASAMAH = 8;
    private static final int BEFRIEND_THE_TRIBE = 9;
    private static final int HUNT_FOR_TRAP_PARTS = 10;
    private static final int BRING_THE_TRAP_PARTS = 11;
    private static final int LEARN_TO_TRAP = 12;

    /** Marquez has the diary and reads it with the player. */
    private static final QuestCounter DIARY_HANDED_OVER = QuestCounter.named("diaryHandedOver");

    private static final QuestCounter SONG_HEARD = QuestCounter.named("songHeard");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 111)
                .items(
                        DIARY_FRAGMENT,
                        EXPEDITION_MEMBERS_LETTER,
                        ORNITHOMINUS_CLAW,
                        DEINONYCHUS_BONE,
                        PACHYCEPHALOSAURUS_SKIN,
                        PRACTICE_ELROKIAN_TRAP);

        registerMarquez(quest);
        registerMushika(quest);
        registerAsamah(quest);
        registerKirikachin(quest);

        CHANCES_OF_A_FRAGMENT.forEach((monster, chance) -> quest.kill(monster)
                .atStep(HUNT_FOR_THE_DIARY, BRING_THE_DIARY)
                .byRandomMember(this::needsFragments)
                .run(kill -> collectFragment(kill, chance)));
        CHANCES_OF_THE_TRAP_PARTS.forEach((part, chances) -> chances.forEach((monster, chance) -> quest.kill(monster)
                .atStep(HUNT_FOR_TRAP_PARTS, BRING_THE_TRAP_PARTS)
                .byRandomMember(player -> items.count(player, part) < PARTS_OF_A_KIND)
                .run(kill -> collectPart(kill, part, chance))));
    }

    private void registerMarquez(QuestRegistration quest) {
        quest.start(MARQUEZ)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32113-06.html")
                .offer("32113-01.htm")
                .pages("32113-02.htm", "32113-05.htm")
                .accept("32113-03.html");
        quest.talk(MARQUEZ).atStep(FIND_THE_CHIEF).open("32113-07.html");
        quest.link(MARQUEZ, "32113-04.html").atStep(FIND_THE_CHIEF).open();
        quest.talk(MARQUEZ).atStep(FIND_HIS_SON).open("32113-08.html");
        quest.talk(MARQUEZ).atStep(RETURN_TO_MARQUEZ).open("32113-09.html");
        quest.link(MARQUEZ, "32113-10.html", "32113-11.html", "32113-12.html", "32113-13.html", "32113-14.html")
                .atStep(RETURN_TO_MARQUEZ)
                .open();
        quest.link(MARQUEZ, "32113-15.html").atStep(RETURN_TO_MARQUEZ).run(click -> {
            click.progress().advanceTo(HUNT_FOR_THE_DIARY);
            click.open("32113-15.html");
        });

        // Also at the step of the hunt: fragments that come back from the warehouse do not move the quest on.
        quest.talk(MARQUEZ).atStep(HUNT_FOR_THE_DIARY, BRING_THE_DIARY).run(this::takeTheDiary);
        quest.link(
                        MARQUEZ,
                        "32113-18.html",
                        "32113-19.html",
                        "32113-20.html",
                        "32113-21.html",
                        "32113-22.html",
                        "32113-23.html",
                        "32113-24.html")
                .atStep(HUNT_FOR_THE_DIARY, BRING_THE_DIARY)
                .open();
        quest.link(MARQUEZ, "32113-25.html")
                .atStep(HUNT_FOR_THE_DIARY, BRING_THE_DIARY)
                .run(this::takeTheLetter);

        quest.talk(MARQUEZ).atStep(FIND_KIRIKACHIN).open("32113-27.html");
        quest.giveAgain(items, MARQUEZ, EXPEDITION_MEMBERS_LETTER, FIND_KIRIKACHIN);
        quest.talk(MARQUEZ).atStep(COMFORT_KIRIKACHIN).open("32113-28.html");
        quest.talk(MARQUEZ).atStep(SING_FOR_ASAMAH).open("32113-29.html");
        quest.talk(MARQUEZ)
                .atStep(BEFRIEND_THE_TRIBE, HUNT_FOR_TRAP_PARTS, BRING_THE_TRAP_PARTS, LEARN_TO_TRAP)
                .open("32113-30.html");
    }

    private void registerMushika(QuestRegistration quest) {
        quest.talk(MUSHIKA).atStep(FIND_THE_CHIEF).run(talk -> {
            talk.progress().advanceTo(FIND_HIS_SON);
            talk.open("32114-01.html");
        });
        quest.talk(MUSHIKA)
                .atStep(
                        FIND_HIS_SON,
                        RETURN_TO_MARQUEZ,
                        HUNT_FOR_THE_DIARY,
                        BRING_THE_DIARY,
                        FIND_KIRIKACHIN,
                        COMFORT_KIRIKACHIN,
                        SING_FOR_ASAMAH)
                .open("32114-02.html");
        quest.talk(MUSHIKA)
                .atStep(BEFRIEND_THE_TRIBE, HUNT_FOR_TRAP_PARTS, BRING_THE_TRAP_PARTS, LEARN_TO_TRAP)
                .open("32114-03.html");
    }

    private void registerAsamah(QuestRegistration quest) {
        quest.talk(ASAMAH).atStep(FIND_THE_CHIEF).open("32115-01.html");
        quest.talk(ASAMAH).atStep(FIND_HIS_SON).open("32115-02.html");
        quest.link(ASAMAH, "32115-03.html").atStep(FIND_HIS_SON).run(click -> {
            click.progress().advanceTo(RETURN_TO_MARQUEZ);
            click.open("32115-03.html");
        });
        quest.talk(ASAMAH)
                .atStep(RETURN_TO_MARQUEZ, HUNT_FOR_THE_DIARY, BRING_THE_DIARY, FIND_KIRIKACHIN, COMFORT_KIRIKACHIN)
                .open("32115-04.html");
        quest.talk(ASAMAH).atStep(SING_FOR_ASAMAH).open("32115-05.html");
        quest.link(ASAMAH, "32115-06.html").atStep(SING_FOR_ASAMAH).run(click -> {
            click.progress().advanceQuietlyTo(BEFRIEND_THE_TRIBE);
            playTheSong(click.player());
            click.open("32115-06.html");
        });
        quest.talk(ASAMAH).atStep(BEFRIEND_THE_TRIBE).open("32115-07.html");
        quest.link(ASAMAH, "32115-08.html").atStep(BEFRIEND_THE_TRIBE).open();
        quest.link(ASAMAH, "32115-09.html").atStep(BEFRIEND_THE_TRIBE).run(click -> {
            click.progress().advanceTo(HUNT_FOR_TRAP_PARTS);
            click.open("32115-09.html");
        });
        quest.talk(ASAMAH).atStep(HUNT_FOR_TRAP_PARTS, BRING_THE_TRAP_PARTS).run(this::makeTheTrap);
        quest.talk(ASAMAH).atStep(LEARN_TO_TRAP).open("32115-12.html");
        quest.giveAgain(items, ASAMAH, PRACTICE_ELROKIAN_TRAP, LEARN_TO_TRAP);
    }

    private void registerKirikachin(QuestRegistration quest) {
        quest.talk(KIRIKACHIN)
                .atStep(FIND_THE_CHIEF, FIND_HIS_SON, RETURN_TO_MARQUEZ, HUNT_FOR_THE_DIARY, BRING_THE_DIARY)
                .open("32116-01.html");
        quest.talk(KIRIKACHIN).atStep(FIND_KIRIKACHIN).run(this::deliverTheLetter);
        quest.talk(KIRIKACHIN)
                .atStep(COMFORT_KIRIKACHIN)
                .run(talk -> talk.open(talk.progress().get(SONG_HEARD) > 0 ? "32116-06.html" : "32116-05.html"));
        quest.link(KIRIKACHIN, "32116-03.html").atStep(COMFORT_KIRIKACHIN).open();
        quest.link(KIRIKACHIN, "32116-04.html").atStep(COMFORT_KIRIKACHIN).run(this::hearTheSong);
        quest.link(KIRIKACHIN, "32116-07.html").atStep(COMFORT_KIRIKACHIN).run(this::learnTheSong);
        quest.talk(KIRIKACHIN)
                .atStep(SING_FOR_ASAMAH, BEFRIEND_THE_TRIBE, HUNT_FOR_TRAP_PARTS, BRING_THE_TRAP_PARTS)
                .open("32116-08.html");
        quest.talk(KIRIKACHIN).atStep(LEARN_TO_TRAP).open("32116-09.html");
        quest.link(KIRIKACHIN, "32116-10.html").atStep(LEARN_TO_TRAP).run(this::reward);
    }

    private boolean needsFragments(Player player) {
        return (items.count(player, DIARY_FRAGMENT) < FRAGMENTS)
                && (quests.of(player, getClass()).get(DIARY_HANDED_OVER) == 0);
    }

    private void collectFragment(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), DIARY_FRAGMENT, 1, FRAGMENTS, chance)) {
            kill.progress().advanceQuietlyTo(BRING_THE_DIARY);
        }
    }

    private void collectPart(QuestKill kill, int part, double chance) {
        if (items.collect(kill.player(), kill.npc(), part, 1, PARTS_OF_A_KIND, chance) && hasAllParts(kill.player())) {
            kill.progress().advanceQuietlyTo(BRING_THE_TRAP_PARTS);
        }
    }

    private boolean hasAllParts(Player player) {
        return CHANCES_OF_THE_TRAP_PARTS.keySet().stream()
                .allMatch(part -> items.count(player, part) >= PARTS_OF_A_KIND);
    }

    private void takeTheDiary(QuestTalk talk) {
        if (talk.progress().get(DIARY_HANDED_OVER) > 0) {
            talk.open("32113-26.html");
            return;
        }
        if (items.count(talk.player(), DIARY_FRAGMENT) < FRAGMENTS) {
            talk.open("32113-16.html");
            return;
        }

        items.takeAll(talk.player(), DIARY_FRAGMENT);
        talk.progress().set(DIARY_HANDED_OVER, 1);
        talk.open("32113-17.html");
    }

    private void takeTheLetter(QuestClick click) {
        if (click.progress().get(DIARY_HANDED_OVER) == 0) {
            return;
        }

        click.progress().advanceTo(FIND_KIRIKACHIN);
        items.give(click.player(), EXPEDITION_MEMBERS_LETTER, 1);
        click.open("32113-25.html");
    }

    private void deliverTheLetter(QuestTalk talk) {
        if (!items.has(talk.player(), EXPEDITION_MEMBERS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(COMFORT_KIRIKACHIN);
        items.takeAll(talk.player(), EXPEDITION_MEMBERS_LETTER);
        talk.open("32116-02.html");
    }

    private void hearTheSong(QuestClick click) {
        if (click.progress().get(SONG_HEARD) > 0) {
            return;
        }

        click.progress().set(SONG_HEARD, 1);
        playTheSong(click.player());
        click.open("32116-04.html");
    }

    private void learnTheSong(QuestClick click) {
        if (click.progress().get(SONG_HEARD) == 0) {
            return;
        }

        click.progress().advanceTo(SING_FOR_ASAMAH);
        click.open("32116-07.html");
    }

    private static void playTheSong(Player player) {
        player.tell(QuestSound.ETCSOUND_ELROKI_SONG_FULL.getEvent());
    }

    private void makeTheTrap(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAllParts(player)) {
            talk.open("32115-10.html");
            return;
        }

        talk.progress().advanceTo(LEARN_TO_TRAP);
        items.give(player, PRACTICE_ELROKIAN_TRAP, 1);
        items.takeAll(player, ORNITHOMINUS_CLAW, DEINONYCHUS_BONE, PACHYCEPHALOSAURUS_SKIN);
        talk.open("32115-11.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, PRACTICE_ELROKIAN_TRAP)) {
            return;
        }

        items.takeAll(player, PRACTICE_ELROKIAN_TRAP);
        items.give(player, ELROKIAN_TRAP, 1);
        items.give(player, TRAP_STONE, 100);
        items.rewardAdena(player, 1071691);
        quests.rewardExperience(player, 553524, 55538);
        click.progress().finish();
        click.open("32116-10.html");
    }
}
