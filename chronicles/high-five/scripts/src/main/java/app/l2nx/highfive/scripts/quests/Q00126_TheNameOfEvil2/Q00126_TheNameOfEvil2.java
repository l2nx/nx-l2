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
package app.l2nx.highfive.scripts.quests.Q00126_TheNameOfEvil2;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00125_TheNameOfEvil1.Q00125_TheNameOfEvil1;
import app.l2nx.highfive.scripts.quests.Riddle;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Name of Evil - 2 (126)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00126_TheNameOfEvil2 implements Script {
    // NPCs
    private static final int SHILENS_STONE_STATUE = 32109;
    private static final int MUSHIKA = 32114;
    private static final int ASAMAH = 32115;
    private static final int ULU_KAIMU = 32119;
    private static final int BALU_KAIMU = 32120;
    private static final int CHUTA_KAIMU = 32121;
    private static final int WARRIORS_GRAVE = 32122;

    // Items
    private static final int GAZKH_FRAGMENT = 8782;
    private static final int BONE_POWDER = 8783;

    // Reward
    private static final int ENCHANT_WEAPON_A = 729;

    // Skill
    private static final int REPRESENTATION_ENTER_THE_SAILREN_NEST_QUEST_ID = 5089;

    // Misc
    private static final int MIN_LEVEL = 77;
    private static final String SONG_OF_ULU_KAIMU = "EtcSound.elcroki_song_1st";
    private static final String SONG_OF_BALU_KAIMU = "EtcSound.elcroki_song_2nd";
    private static final String SONG_OF_CHUTA_KAIMU = "EtcSound.elcroki_song_3rd";

    // Steps
    private static final int HEAR_ASAMAH = 1;
    private static final int TOUCH_ULU_KAIMU = 2;
    private static final int SPEAK_TO_ULU_KAIMU = 3;
    private static final int LEARN_THE_FIRST_VERSE = 4;
    private static final int TOUCH_BALU_KAIMU = 5;
    private static final int SPEAK_TO_BALU_KAIMU = 6;
    private static final int LEARN_THE_SECOND_VERSE = 7;
    private static final int TOUCH_CHUTA_KAIMU = 8;
    private static final int SPEAK_TO_CHUTA_KAIMU = 9;
    private static final int LEARN_THE_THIRD_VERSE = 10;
    private static final int FIND_THE_GRAVE = 11;
    private static final int PRAY_AT_THE_GRAVE = 12;
    private static final int LISTEN_TO_THE_WARRIOR = 13;
    private static final int SING_THE_FIRST_VERSE = 14;
    private static final int SING_THE_SECOND_VERSE = 15;
    private static final int SING_THE_THIRD_VERSE = 16;
    private static final int TAKE_THE_ASHES = 17;
    private static final int FIND_THE_SEAL_STONE = 18;
    private static final int TAKE_THE_OATH = 19;
    private static final int RETURN_TO_ASAMAH = 20;
    private static final int ASK_FOR_GAZKH = 21;
    private static final int GO_TO_MUSHIKA = 22;
    private static final int HEAR_THE_PASSWORD = 23;

    private static final int NOTES = 5;
    private static final Riddle SONG = new Riddle(QuestCounter.named("rightNotes"), NOTES);

    private static final List<Verse> VERSES = List.of(
            Verse.builder()
                    .step(SING_THE_FIRST_VERSE)
                    .notes(List.of("DO_One", "MI_One", "FA_One", "SOL_One", "FA2_One"))
                    .answers(List.of(
                            "32122-4d.html", "32122-4f.html", "32122-4h.html", "32122-4j.html", "32122-4l.html"))
                    .questions(List.of(
                            "32122-4a.html",
                            "32122-4b.html",
                            "32122-4c.html",
                            "32122-4e.html",
                            "32122-4g.html",
                            "32122-4i.html",
                            "32122-4k.html"))
                    .failure("32122-4m.html")
                    .success("32122-4n.html")
                    .build(),
            Verse.builder()
                    .step(SING_THE_SECOND_VERSE)
                    .notes(List.of("FA_Two", "SOL_Two", "TI_Two", "SOL2_Two", "FA2_Two"))
                    .answers(List.of(
                            "32122-5a.html", "32122-5c.html", "32122-5e.html", "32122-5g.html", "32122-5i.html"))
                    .questions(
                            List.of("32122-5.html", "32122-5b.html", "32122-5d.html", "32122-5f.html", "32122-5h.html"))
                    .failure("32122-5i.html")
                    .success("32122-5j.html")
                    .build(),
            Verse.builder()
                    .step(SING_THE_THIRD_VERSE)
                    .notes(List.of("SOL_Three", "FA_Three", "MI_Three", "FA2_Three", "MI2_Three"))
                    .answers(List.of(
                            "32122-6a.html", "32122-6c.html", "32122-6e.html", "32122-6g.html", "32122-6i.html"))
                    .questions(
                            List.of("32122-6.html", "32122-6b.html", "32122-6d.html", "32122-6f.html", "32122-6h.html"))
                    .failure("32122-6i.html")
                    .success("32122-6j.html")
                    .build());

    private final Quests quests;
    private final Items items;

    /**
     * @param notes the links of the right notes
     * @param answers the pages after each note, whichever it was; the links of the wrong notes have their names
     * @param failure after a right last note
     */
    @Builder(toBuilder = true)
    private record Verse(
            int step,
            List<String> notes,
            List<String> answers,
            List<String> questions,
            String failure,
            String success) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 126).items(GAZKH_FRAGMENT, BONE_POWDER);

        registerAsamah(quest);
        registerUluKaimu(quest);
        registerBaluKaimu(quest);
        registerChutaKaimu(quest);
        registerTheGrave(quest);
        VERSES.forEach(verse -> registerTheVerse(quest, verse));
        registerTheAshes(quest);
        registerTheSealStone(quest);
        registerMushika(quest);
    }

    private void registerAsamah(QuestRegistration quest) {
        quest.start(ASAMAH)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32115-0.htm")
                .requires(
                        player -> quests.of(player, Q00125_TheNameOfEvil1.class).isCompleted(), "32115-0b.htm")
                .offer("32115-0a.htm")
                .pages("32115-0c.htm", "32115-0d.htm")
                .accept("32115-1.html");
        quest.talk(ASAMAH).atStep(HEAR_ASAMAH).open("32115-1d.html");
        quest.link(ASAMAH, "32115-1a.html").atStep(HEAR_ASAMAH).open();
        advance(quest, ASAMAH, "32115-1b.html", HEAR_ASAMAH);
        quest.talk(ASAMAH).atStep(TOUCH_ULU_KAIMU).open("32115-1c.html");
        quest.talk(ASAMAH)
                .atStep(SPEAK_TO_ULU_KAIMU, stepsBetween(LEARN_THE_FIRST_VERSE, TAKE_THE_OATH))
                .open("32115-2.html");
        quest.talk(ASAMAH).atStep(RETURN_TO_ASAMAH).open("32115-3.html");
        quest.link(ASAMAH, "32115-3a.html").atStep(RETURN_TO_ASAMAH).open();
        advance(quest, ASAMAH, "32115-4.html", RETURN_TO_ASAMAH);
        quest.talk(ASAMAH).atStep(ASK_FOR_GAZKH).open("32115-4j.html");
        quest.link(
                        ASAMAH,
                        "32115-4a.html",
                        "32115-4b.html",
                        "32115-4c.html",
                        "32115-4d.html",
                        "32115-4e.html",
                        "32115-4f.html",
                        "32115-4g.html",
                        "32115-4h.html",
                        "32115-4i.html")
                .atStep(ASK_FOR_GAZKH)
                .open();
        advance(quest, ASAMAH, "32115-5.html", ASK_FOR_GAZKH);
        quest.talk(ASAMAH).atStep(GO_TO_MUSHIKA).open("32115-5a.html");
    }

    private void registerUluKaimu(QuestRegistration quest) {
        quest.talk(ULU_KAIMU).atStep(HEAR_ASAMAH).open("32119-1.html");
        quest.talk(ULU_KAIMU).atStep(TOUCH_ULU_KAIMU).run(talk -> touch(talk, "32119-2.html"));
        advance(quest, ULU_KAIMU, "32119-3.html", TOUCH_ULU_KAIMU);
        quest.talk(ULU_KAIMU).atStep(SPEAK_TO_ULU_KAIMU).open("32119-3c.html");
        quest.link(ULU_KAIMU, "32119-3a.html", "32119-3b.html")
                .atStep(SPEAK_TO_ULU_KAIMU)
                .open();
        advance(quest, ULU_KAIMU, "32119-4.html", SPEAK_TO_ULU_KAIMU);
        quest.talk(ULU_KAIMU).atStep(LEARN_THE_FIRST_VERSE).open("32119-4c.html");
        quest.link(ULU_KAIMU, "32119-4a.html")
                .atStep(LEARN_THE_FIRST_VERSE)
                .run(click -> listen(click, SONG_OF_ULU_KAIMU, "32119-4a.html"));
        quest.link(ULU_KAIMU, "32119-4b.html").atStep(LEARN_THE_FIRST_VERSE).open();
        advance(quest, ULU_KAIMU, "32119-5.html", LEARN_THE_FIRST_VERSE);
        quest.talk(ULU_KAIMU).atStep(TOUCH_BALU_KAIMU).open("32119-5a.html");
        quest.link(ULU_KAIMU, "32119-5b.html")
                .atStep(TOUCH_BALU_KAIMU)
                .run(click -> listen(click, SONG_OF_ULU_KAIMU, "32119-5b.html"));
    }

    private void registerBaluKaimu(QuestRegistration quest) {
        quest.talk(BALU_KAIMU)
                .atStep(HEAR_ASAMAH, stepsBetween(TOUCH_ULU_KAIMU, LEARN_THE_FIRST_VERSE))
                .open("32120-1.html");
        quest.talk(BALU_KAIMU).atStep(TOUCH_BALU_KAIMU).run(talk -> touch(talk, "32120-2.html"));
        advance(quest, BALU_KAIMU, "32120-3.html", TOUCH_BALU_KAIMU);
        quest.talk(BALU_KAIMU).atStep(SPEAK_TO_BALU_KAIMU).open("32120-3c.html");
        quest.link(BALU_KAIMU, "32120-3a.html", "32120-3b.html")
                .atStep(SPEAK_TO_BALU_KAIMU)
                .open();
        advance(quest, BALU_KAIMU, "32120-4.html", SPEAK_TO_BALU_KAIMU);
        quest.talk(BALU_KAIMU).atStep(LEARN_THE_SECOND_VERSE).open("32120-4c.html");
        quest.link(BALU_KAIMU, "32120-4a.html")
                .atStep(LEARN_THE_SECOND_VERSE)
                .run(click -> listen(click, SONG_OF_BALU_KAIMU, "32120-4a.html"));
        quest.link(BALU_KAIMU, "32120-4b.html").atStep(LEARN_THE_SECOND_VERSE).open();
        advance(quest, BALU_KAIMU, "32120-5.html", LEARN_THE_SECOND_VERSE);
        final int[] later = stepsBetween(SPEAK_TO_CHUTA_KAIMU, HEAR_THE_PASSWORD);
        quest.talk(BALU_KAIMU).atStep(TOUCH_CHUTA_KAIMU, later).open("32120-5a.html");
        quest.link(BALU_KAIMU, "32120-5b.html")
                .atStep(TOUCH_CHUTA_KAIMU, later)
                .run(click -> listen(click, SONG_OF_BALU_KAIMU, "32120-5b.html"));
    }

    private void registerChutaKaimu(QuestRegistration quest) {
        quest.talk(CHUTA_KAIMU)
                .atStep(HEAR_ASAMAH, stepsBetween(TOUCH_ULU_KAIMU, LEARN_THE_SECOND_VERSE))
                .open("32121-1.html");
        quest.talk(CHUTA_KAIMU).atStep(TOUCH_CHUTA_KAIMU).run(talk -> touch(talk, "32121-2.html"));
        advance(quest, CHUTA_KAIMU, "32121-3.html", TOUCH_CHUTA_KAIMU);
        quest.talk(CHUTA_KAIMU).atStep(SPEAK_TO_CHUTA_KAIMU).open("32121-3e.html");
        quest.link(CHUTA_KAIMU, "32121-3a.html", "32121-3b.html", "32121-3c.html", "32121-3d.html")
                .atStep(SPEAK_TO_CHUTA_KAIMU)
                .open();
        advance(quest, CHUTA_KAIMU, "32121-4.html", SPEAK_TO_CHUTA_KAIMU);
        quest.talk(CHUTA_KAIMU).atStep(LEARN_THE_THIRD_VERSE).open("32121-4e.html");
        quest.link(CHUTA_KAIMU, "32121-4a.html")
                .atStep(LEARN_THE_THIRD_VERSE)
                .run(click -> listen(click, SONG_OF_CHUTA_KAIMU, "32121-4a.html"));
        quest.link(CHUTA_KAIMU, "32121-4b.html", "32121-4c.html", "32121-4d.html")
                .atStep(LEARN_THE_THIRD_VERSE)
                .open();
        quest.link(CHUTA_KAIMU, "32121-5.html").atStep(LEARN_THE_THIRD_VERSE).run(click -> {
            items.give(click.player(), GAZKH_FRAGMENT, 1);
            click.progress().advanceTo(FIND_THE_GRAVE);
            click.open("32121-5.html");
        });
        final int[] later = stepsBetween(PRAY_AT_THE_GRAVE, HEAR_THE_PASSWORD);
        quest.talk(CHUTA_KAIMU).atStep(FIND_THE_GRAVE, later).open("32121-5a.html");
        quest.link(CHUTA_KAIMU, "32121-5b.html")
                .atStep(FIND_THE_GRAVE, later)
                .run(click -> listen(click, SONG_OF_CHUTA_KAIMU, "32121-5b.html"));
    }

    private void registerTheGrave(QuestRegistration quest) {
        quest.talk(WARRIORS_GRAVE)
                .atStep(HEAR_ASAMAH, stepsBetween(TOUCH_ULU_KAIMU, LEARN_THE_THIRD_VERSE))
                .open("32122-1.html");
        quest.talk(WARRIORS_GRAVE).atStep(FIND_THE_GRAVE).run(talk -> {
            talk.progress().advanceTo(PRAY_AT_THE_GRAVE);
            talk.open("32122-2.html");
        });
        quest.talk(WARRIORS_GRAVE).atStep(PRAY_AT_THE_GRAVE).open("32122-2l.html");
        quest.link(WARRIORS_GRAVE, "32122-2a.html").atStep(PRAY_AT_THE_GRAVE).run(click -> {
            playTheAnimation(click.npc(), click.player());
            click.open("32122-2a.html");
        });
        quest.link(WARRIORS_GRAVE, "32122-2d.html").atStep(PRAY_AT_THE_GRAVE).run(click -> {
            items.takeAll(click.player(), GAZKH_FRAGMENT);
            click.open("32122-2d.html");
        });
        quest.link(
                        WARRIORS_GRAVE,
                        "32122-2b.html",
                        "32122-2c.html",
                        "32122-2e.html",
                        "32122-2f.html",
                        "32122-2g.html",
                        "32122-2h.html",
                        "32122-2i.html",
                        "32122-2j.html",
                        "32122-2k.html")
                .atStep(PRAY_AT_THE_GRAVE)
                .open();
        advance(quest, WARRIORS_GRAVE, "32122-3.html", PRAY_AT_THE_GRAVE);
        quest.talk(WARRIORS_GRAVE).atStep(LISTEN_TO_THE_WARRIOR).open("32122-3b.html");
        quest.link(WARRIORS_GRAVE, "32122-3a.html")
                .atStep(LISTEN_TO_THE_WARRIOR)
                .open();
        advance(quest, WARRIORS_GRAVE, "32122-4.html", LISTEN_TO_THE_WARRIOR);

        quest.talk(WARRIORS_GRAVE).atStep(SING_THE_FIRST_VERSE).open("32122-4.html");
        quest.link(WARRIORS_GRAVE, "32122-4m.html").atStep(SING_THE_FIRST_VERSE).open();
        quest.talk(WARRIORS_GRAVE).atStep(SING_THE_SECOND_VERSE).open("32122-5.html");
        quest.talk(WARRIORS_GRAVE).atStep(SING_THE_THIRD_VERSE).open("32122-6.html");
    }

    private void registerTheVerse(QuestRegistration quest, Verse verse) {
        quest.link(WARRIORS_GRAVE, verse.questions().toArray(String[]::new))
                .atStep(verse.step())
                .open();
        for (int place = 0; place < NOTES; place++) {
            final int sung = place;
            quest.link(WARRIORS_GRAVE, verse.answers().get(place))
                    .atStep(verse.step())
                    .run(click -> singWrong(click, verse, sung));
            quest.link(WARRIORS_GRAVE, verse.notes().get(place))
                    .atStep(verse.step())
                    .run(click -> singRight(click, verse, sung));
        }
    }

    private void registerTheAshes(QuestRegistration quest) {
        quest.talk(WARRIORS_GRAVE)
                .atStep(TAKE_THE_ASHES)
                .run(talk -> talk.open(takeTheAshes(talk.npc(), talk.player())));
        quest.link(WARRIORS_GRAVE, "32122-7.html")
                .atStep(TAKE_THE_ASHES)
                .run(click -> click.open(takeTheAshes(click.npc(), click.player())));
        quest.link(WARRIORS_GRAVE, "32122-7a.html").atStep(TAKE_THE_ASHES).open();
        advance(quest, WARRIORS_GRAVE, "32122-8.html", TAKE_THE_ASHES);
        quest.talk(WARRIORS_GRAVE).atStep(FIND_THE_SEAL_STONE).open("32122-8.html");
        quest.talk(WARRIORS_GRAVE)
                .atStep(TAKE_THE_OATH, stepsBetween(RETURN_TO_ASAMAH, HEAR_THE_PASSWORD))
                .open("32122-9.html");
        quest.giveAgain(items, WARRIORS_GRAVE, BONE_POWDER, FIND_THE_SEAL_STONE, TAKE_THE_OATH);
    }

    private void registerTheSealStone(QuestRegistration quest) {
        quest.talk(SHILENS_STONE_STATUE)
                .atStep(HEAR_ASAMAH, stepsBetween(TOUCH_ULU_KAIMU, TAKE_THE_ASHES))
                .open("32109-1a.html");
        quest.talk(SHILENS_STONE_STATUE).atStep(FIND_THE_SEAL_STONE).run(talk -> {
            if (items.has(talk.player(), BONE_POWDER)) {
                talk.open("32109-1.html");
            } else {
                talk.openNothingHere();
            }
        });
        advance(quest, SHILENS_STONE_STATUE, "32109-2.html", FIND_THE_SEAL_STONE);
        quest.talk(SHILENS_STONE_STATUE).atStep(TAKE_THE_OATH).open("32109-2l.html");
        quest.link(
                        SHILENS_STONE_STATUE,
                        "32109-2a.html",
                        "32109-2b.html",
                        "32109-2c.html",
                        "32109-2d.html",
                        "32109-2e.html",
                        "32109-2f.html",
                        "32109-2g.html",
                        "32109-2h.html",
                        "32109-2i.html",
                        "32109-2j.html",
                        "32109-2k.html")
                .atStep(TAKE_THE_OATH)
                .open();
        quest.link(SHILENS_STONE_STATUE, "32109-3.html").atStep(TAKE_THE_OATH).run(click -> {
            if (items.take(click.player(), BONE_POWDER, 1)) {
                click.progress().advanceTo(RETURN_TO_ASAMAH);
                click.open("32109-3.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(SHILENS_STONE_STATUE).atStep(RETURN_TO_ASAMAH).open("32109-5.html");
        quest.talk(SHILENS_STONE_STATUE)
                .atStep(ASK_FOR_GAZKH, GO_TO_MUSHIKA, HEAR_THE_PASSWORD)
                .open("32109-4.html");
    }

    private void registerMushika(QuestRegistration quest) {
        quest.talk(MUSHIKA)
                .atStep(HEAR_ASAMAH, stepsBetween(TOUCH_ULU_KAIMU, ASK_FOR_GAZKH))
                .open("32114-4.html");
        quest.talk(MUSHIKA).atStep(GO_TO_MUSHIKA).open("32114-1.html");
        quest.link(MUSHIKA, "32114-2.html")
                .atStep(GO_TO_MUSHIKA, HEAR_THE_PASSWORD)
                .run(click -> {
                    // The page after the password leads back to it.
                    if (click.progress().isAtStep(GO_TO_MUSHIKA)) {
                        click.progress().advanceTo(HEAR_THE_PASSWORD);
                    }
                    click.open("32114-2.html");
                });
        quest.talk(MUSHIKA).atStep(HEAR_THE_PASSWORD).open("32114-2.html");
        quest.link(MUSHIKA, "32114-2a.html", "32114-2b.html", "32114-2c.html", "32114-2d.html", "32114-2e.html")
                .atStep(HEAR_THE_PASSWORD)
                .open();
        quest.link(MUSHIKA, "32114-3.html").atStep(HEAR_THE_PASSWORD).run(this::reward);
    }

    /** The link of this name leads to the next step and opens the page of this name. */
    private static void advance(QuestRegistration quest, int npc, String page, int step) {
        quest.link(npc, page).atStep(step).run(click -> {
            click.progress().advanceTo(step + 1);
            click.open(page);
        });
    }

    private static int[] stepsBetween(int first, int last) {
        return IntStream.rangeClosed(first, last).toArray();
    }

    private static void playTheAnimation(Npc npc, Player player) {
        Replication.emit(
                npc, SkillAnimationPlayed.of(npc, player, REPRESENTATION_ENTER_THE_SAILREN_NEST_QUEST_ID, 1, 1000));
    }

    private static void touch(QuestTalk talk, String page) {
        playTheAnimation(talk.npc(), talk.player());
        talk.open(page);
    }

    private static void listen(QuestClick click, String song, String page) {
        click.player().tell(new SoundPlayed(song));
        click.open(page);
    }

    private static void singWrong(QuestClick click, Verse verse, int place) {
        SONG.answer(click.progress(), place, false);
        click.open(verse.answers().get(place));
    }

    private static void singRight(QuestClick click, Verse verse, int place) {
        SONG.answer(click.progress(), place, true);
        if (place < (NOTES - 1)) {
            click.open(verse.answers().get(place));
        } else if (SONG.isSolved(click.progress())) {
            click.progress().advanceTo(verse.step() + 1);
            click.open(verse.success());
        } else {
            click.open(verse.failure());
        }
    }

    /** At the talk as well: the player may have closed the page after the song, whose link gives them. */
    private String takeTheAshes(Npc grave, Player player) {
        if (items.owns(player, BONE_POWDER)) {
            return "32122-7b.html";
        }

        items.give(player, BONE_POWDER, 1);
        player.tell(new SoundPlayed("EtcSound.elcroki_song_full"));
        playTheAnimation(grave, player);
        return "32122-7.html";
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.give(player, ENCHANT_WEAPON_A, 1);
        items.rewardAdena(player, 460_483);
        quests.rewardExperience(player, 1_015_973, 102_802);
        click.progress().finish();
        click.open("32114-3.html");
    }
}
