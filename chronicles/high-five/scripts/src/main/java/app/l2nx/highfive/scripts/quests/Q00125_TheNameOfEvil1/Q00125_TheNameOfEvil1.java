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
package app.l2nx.highfive.scripts.quests.Q00125_TheNameOfEvil1;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00124_MeetingTheElroki.Q00124_MeetingTheElroki;
import app.l2nx.highfive.scripts.quests.Riddle;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Name of Evil - 1 (125)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00125_TheNameOfEvil1 implements Script {
    // NPCs
    private static final int MUSHIKA = 32114;
    private static final int KARAKAWEI = 32117;
    private static final int ULU_KAIMU = 32119;
    private static final int BALU_KAIMU = 32120;
    private static final int CHUTA_KAIMU = 32121;

    // Items
    private static final int ORNITHOMIMUS_CLAW = 8779;
    private static final int DEINONYCHUS_BONE = 8780;
    private static final int EPITAPH_OF_WISDOM = 8781;
    private static final int GAZKH_FRAGMENT = 8782;

    // Skill
    private static final int REPRESENTATION_ENTER_THE_SAILREN_NEST_QUEST_ID = 5089;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_CLAW =
            Map.of(22200, 0.661, 22201, 0.330, 22202, 0.661, 22219, 0.327, 22224, 0.327);
    private static final Map<Integer, Double> CHANCES_OF_A_BONE =
            Map.of(22203, 0.651, 22204, 0.326, 22205, 0.651, 22220, 0.319, 22225, 0.319);

    // Misc
    private static final int MIN_LEVEL = 76;
    private static final int TROPHIES = 2;

    // Steps
    private static final int HEAR_THE_CHIEF = 1;
    private static final int MEET_THE_SHAMAN = 2;
    private static final int HUNT_FOR_THE_RITUAL = 3;
    private static final int BRING_THE_INGREDIENTS = 4;
    private static final int SPEAK_TO_ULU_KAIMU = 5;
    private static final int SPEAK_TO_BALU_KAIMU = 6;
    private static final int SPEAK_TO_CHUTA_KAIMU = 7;
    private static final int RETURN_TO_THE_CHIEF = 8;

    private static final int LETTERS = 4;
    private static final Riddle WORD = new Riddle(QuestCounter.named("rightLetters"), LETTERS);

    /** How far the talk with a pillar is that has woken up. */
    private static final int AWAKE = 1;

    private static final int IDENTITY_CONFIRMED = 2;
    private static final int RELIC_RECOGNISED = 3;

    private static final Pillar ULU = Pillar.builder()
            .npc(ULU_KAIMU)
            .step(SPEAK_TO_ULU_KAIMU)
            .letters(List.of("T_One", "E_One", "P_One", "U_One"))
            .talk(QuestCounter.named("talkWithUluKaimu"))
            .build();
    private static final Pillar BALU = Pillar.builder()
            .npc(BALU_KAIMU)
            .step(SPEAK_TO_BALU_KAIMU)
            .letters(List.of("T_Two", "O_Two", "O2_Two", "N_Two"))
            .talk(QuestCounter.named("talkWithBaluKaimu"))
            .build();
    private static final Pillar CHUTA = Pillar.builder()
            .npc(CHUTA_KAIMU)
            .step(SPEAK_TO_CHUTA_KAIMU)
            .letters(List.of("W_Three", "A_Three", "G_Three", "U_Three"))
            .talk(QuestCounter.named("talkWithChutaKaimu"))
            .build();

    private final Quests quests;
    private final Items items;

    /**
     * A stone that wakes up at its word.
     *
     * @param letters the links of the right letters
     */
    @Builder(toBuilder = true)
    private record Pillar(int npc, int step, List<String> letters, QuestCounter talk) {
        String page(String number) {
            return npc + "-" + number + ".html";
        }

        /** The page after the letter at this place, whichever it was: after the last one the failure. */
        String pageAfter(int place) {
            return page("0" + (place + 4));
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 125).items(ORNITHOMIMUS_CLAW, DEINONYCHUS_BONE, EPITAPH_OF_WISDOM, GAZKH_FRAGMENT);

        registerTheChief(quest);
        registerTheShaman(quest);
        registerTheHunt(quest);
        registerUluKaimu(quest);
        registerBaluKaimu(quest);
        registerChutaKaimu(quest);
    }

    private void registerTheChief(QuestRegistration quest) {
        quest.start(MUSHIKA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32114-01a.htm")
                .requires(
                        player ->
                                quests.of(player, Q00124_MeetingTheElroki.class).isCompleted(),
                        "32114-01b.htm")
                .offer("32114-01.htm")
                .pages("32114-02.htm", "32114-03.htm", "32114-04.htm")
                .accept("32114-05.html");
        quest.talk(MUSHIKA).atStep(HEAR_THE_CHIEF).open("32114-09.html");
        quest.link(MUSHIKA, "32114-06.html", "32114-07.html")
                .atStep(HEAR_THE_CHIEF)
                .open();
        quest.link(MUSHIKA, "32114-08.html").atStep(HEAR_THE_CHIEF).run(click -> {
            items.give(click.player(), GAZKH_FRAGMENT, 1);
            advanceAndOpen(click, MEET_THE_SHAMAN, "32114-08.html");
        });
        quest.talk(MUSHIKA).atStep(MEET_THE_SHAMAN).open("32114-10.html");
        quest.talk(MUSHIKA)
                .atStep(
                        HUNT_FOR_THE_RITUAL,
                        BRING_THE_INGREDIENTS,
                        SPEAK_TO_ULU_KAIMU,
                        SPEAK_TO_BALU_KAIMU,
                        SPEAK_TO_CHUTA_KAIMU)
                .open("32114-11.html");
        quest.giveAgain(
                items,
                MUSHIKA,
                GAZKH_FRAGMENT,
                MEET_THE_SHAMAN,
                HUNT_FOR_THE_RITUAL,
                BRING_THE_INGREDIENTS,
                SPEAK_TO_ULU_KAIMU,
                SPEAK_TO_BALU_KAIMU,
                SPEAK_TO_CHUTA_KAIMU);
        quest.talk(MUSHIKA).atStep(RETURN_TO_THE_CHIEF).run(this::handInTheEpitaph);
    }

    private void registerTheShaman(QuestRegistration quest) {
        quest.talk(KARAKAWEI).atStep(HEAR_THE_CHIEF).open("32117-01.html");
        quest.talk(KARAKAWEI).atStep(MEET_THE_SHAMAN).open("32117-02.html");
        quest.link(
                        KARAKAWEI,
                        "32117-03.html",
                        "32117-04.html",
                        "32117-05.html",
                        "32117-06.html",
                        "32117-07.html",
                        "32117-08.html")
                .atStep(MEET_THE_SHAMAN)
                .open();
        quest.link(KARAKAWEI, "32117-09.html")
                .atStep(MEET_THE_SHAMAN)
                .run(click -> advanceAndOpen(click, HUNT_FOR_THE_RITUAL, "32117-09.html"));
        quest.talk(KARAKAWEI).atStep(HUNT_FOR_THE_RITUAL).open("32117-10.html");

        quest.talk(KARAKAWEI)
                .atStep(BRING_THE_INGREDIENTS)
                .run(talk -> talk.open(hasAllTrophies(talk.player()) ? "32117-11.html" : "32117-10.html"));
        quest.link(KARAKAWEI, "32117-12.html", "32117-13.html", "32117-14.html")
                .atStep(BRING_THE_INGREDIENTS)
                .open();
        quest.link(KARAKAWEI, "32117-15.html").atStep(BRING_THE_INGREDIENTS).run(this::finishTheRitual);
        quest.talk(KARAKAWEI).atStep(SPEAK_TO_ULU_KAIMU).open("32117-16.html");
        quest.talk(KARAKAWEI).atStep(SPEAK_TO_BALU_KAIMU, SPEAK_TO_CHUTA_KAIMU).open("32117-17.html");
        quest.talk(KARAKAWEI).atStep(RETURN_TO_THE_CHIEF).open("32117-18.html");
    }

    private void registerTheHunt(QuestRegistration quest) {
        CHANCES_OF_A_CLAW.forEach((dinosaur, chance) -> hunt(quest, dinosaur, ORNITHOMIMUS_CLAW, chance));
        CHANCES_OF_A_BONE.forEach((dinosaur, chance) -> hunt(quest, dinosaur, DEINONYCHUS_BONE, chance));
    }

    private void hunt(QuestRegistration quest, int dinosaur, int trophy, double chance) {
        quest.kill(dinosaur)
                .atStep(HUNT_FOR_THE_RITUAL, BRING_THE_INGREDIENTS)
                .byRandomMember(player -> items.count(player, trophy) < TROPHIES)
                .run(kill -> collect(kill, trophy, chance));
    }

    private void registerUluKaimu(QuestRegistration quest) {
        quest.talk(ULU_KAIMU)
                .atStep(HEAR_THE_CHIEF, MEET_THE_SHAMAN, HUNT_FOR_THE_RITUAL, BRING_THE_INGREDIENTS)
                .open("32119-01.html");
        quest.talk(ULU_KAIMU).atStep(SPEAK_TO_ULU_KAIMU).run(talk -> {
            if (talk.progress().get(ULU.talk()) == 0) {
                touch(talk, ULU);
            } else {
                talk.open("32119-09.html");
            }
        });
        registerTheWord(quest, ULU);
        quest.link(
                        ULU_KAIMU,
                        "32119-09.html",
                        "32119-10.html",
                        "32119-11.html",
                        "32119-12.html",
                        "32119-13.html",
                        "32119-14.html",
                        "32119-15.html",
                        "32119-16.html",
                        "32119-17.html")
                .atStep(SPEAK_TO_ULU_KAIMU)
                .open();
        quest.link(ULU_KAIMU, "32119-18.html")
                .atStep(SPEAK_TO_ULU_KAIMU)
                .run(click -> advanceAndOpen(click, SPEAK_TO_BALU_KAIMU, "32119-18.html"));
        quest.talk(ULU_KAIMU).atStep(SPEAK_TO_BALU_KAIMU).open("32119-18.html");
        quest.talk(ULU_KAIMU).atStep(SPEAK_TO_CHUTA_KAIMU, RETURN_TO_THE_CHIEF).open("32119-19.html");
    }

    private void registerBaluKaimu(QuestRegistration quest) {
        quest.talk(BALU_KAIMU)
                .atStep(HEAR_THE_CHIEF, MEET_THE_SHAMAN, HUNT_FOR_THE_RITUAL, BRING_THE_INGREDIENTS, SPEAK_TO_ULU_KAIMU)
                .open("32120-01.html");
        quest.talk(BALU_KAIMU).atStep(SPEAK_TO_BALU_KAIMU).run(talk -> {
            if (talk.progress().get(BALU.talk()) == 0) {
                touch(talk, BALU);
            } else {
                talk.open("32120-09.html");
            }
        });
        registerTheWord(quest, BALU);
        quest.link(
                        BALU_KAIMU,
                        "32120-09.html",
                        "32120-10.html",
                        "32120-11.html",
                        "32120-12.html",
                        "32120-13.html",
                        "32120-14.html",
                        "32120-15.html",
                        "32120-16.html")
                .atStep(SPEAK_TO_BALU_KAIMU)
                .open();
        quest.link(BALU_KAIMU, "32120-17.html")
                .atStep(SPEAK_TO_BALU_KAIMU)
                .run(click -> advanceAndOpen(click, SPEAK_TO_CHUTA_KAIMU, "32120-17.html"));
        quest.talk(BALU_KAIMU).atStep(SPEAK_TO_CHUTA_KAIMU).open("32120-17.html");
        quest.talk(BALU_KAIMU).atStep(RETURN_TO_THE_CHIEF).open("32120-18.html");
    }

    private void registerChutaKaimu(QuestRegistration quest) {
        quest.talk(CHUTA_KAIMU)
                .atStep(
                        HEAR_THE_CHIEF,
                        MEET_THE_SHAMAN,
                        HUNT_FOR_THE_RITUAL,
                        BRING_THE_INGREDIENTS,
                        SPEAK_TO_ULU_KAIMU,
                        SPEAK_TO_BALU_KAIMU)
                .open("32121-01.html");
        quest.talk(CHUTA_KAIMU).atStep(SPEAK_TO_CHUTA_KAIMU).run(talk -> {
            switch (talk.progress().get(CHUTA.talk())) {
                case AWAKE -> talk.open("32121-09.html");
                case IDENTITY_CONFIRMED -> talk.open("32121-19.html");
                case RELIC_RECOGNISED -> talk.open("32121-20.html");
                default -> touch(talk, CHUTA);
            }
        });
        registerTheWord(quest, CHUTA);
        quest.link(
                        CHUTA_KAIMU,
                        "32121-09.html",
                        "32121-10.html",
                        "32121-12.html",
                        "32121-13.html",
                        "32121-14.html",
                        "32121-15.html",
                        "32121-17.html")
                .atStep(SPEAK_TO_CHUTA_KAIMU)
                .open();
        quest.link(CHUTA_KAIMU, "32121-11.html").atStep(SPEAK_TO_CHUTA_KAIMU).run(click -> {
            click.progress().set(CHUTA.talk(), IDENTITY_CONFIRMED);
            click.open("32121-11.html");
        });
        quest.link(CHUTA_KAIMU, "32121-16.html").atStep(SPEAK_TO_CHUTA_KAIMU).run(click -> {
            click.progress().set(CHUTA.talk(), RELIC_RECOGNISED);
            click.open("32121-16.html");
        });
        quest.link(CHUTA_KAIMU, "32121-18.html").atStep(SPEAK_TO_CHUTA_KAIMU).run(this::showTheRelic);
        quest.talk(CHUTA_KAIMU).atStep(RETURN_TO_THE_CHIEF).open("32121-21.html");
        quest.giveAgain(items, CHUTA_KAIMU, EPITAPH_OF_WISDOM, RETURN_TO_THE_CHIEF);
    }

    /** The links of the wrong letters are named after the page they lead to. */
    private void registerTheWord(QuestRegistration quest, Pillar pillar) {
        quest.link(pillar.npc(), pillar.page("03")).atStep(pillar.step()).open();
        for (int place = 0; place < LETTERS; place++) {
            final int spelled = place;
            quest.link(pillar.npc(), pillar.pageAfter(place))
                    .atStep(pillar.step())
                    .run(click -> spell(click, pillar, spelled, false));
            quest.link(pillar.npc(), pillar.letters().get(place))
                    .atStep(pillar.step())
                    .run(click -> spell(click, pillar, spelled, true));
        }
    }

    private void spell(QuestClick click, Pillar pillar, int place, boolean right) {
        WORD.answer(click.progress(), place, right);
        if ((place == (LETTERS - 1)) && WORD.isSolved(click.progress())) {
            click.progress().set(pillar.talk(), AWAKE);
            click.open(pillar.page("08"));
        } else {
            click.open(pillar.pageAfter(place));
        }
    }

    private void touch(QuestTalk talk, Pillar pillar) {
        Replication.emit(
                talk.npc(),
                SkillAnimationPlayed.of(
                        talk.npc(), talk.player(), REPRESENTATION_ENTER_THE_SAILREN_NEST_QUEST_ID, 1, 1000));
        talk.open(pillar.page("02"));
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private boolean hasAllTrophies(Player player) {
        return (items.count(player, ORNITHOMIMUS_CLAW) >= TROPHIES)
                && (items.count(player, DEINONYCHUS_BONE) >= TROPHIES);
    }

    private void collect(QuestKill kill, int trophy, double chance) {
        if (items.collectUntil(kill.player(), kill.npc(), trophy, 1, TROPHIES, chance, this::hasAllTrophies)) {
            kill.progress().advanceQuietlyTo(BRING_THE_INGREDIENTS);
        }
    }

    private void finishTheRitual(QuestClick click) {
        if (items.take(
                click.player(),
                List.of(Items.item(ORNITHOMIMUS_CLAW, TROPHIES), Items.item(DEINONYCHUS_BONE, TROPHIES)))) {
            advanceAndOpen(click, SPEAK_TO_ULU_KAIMU, "32117-15.html");
        } else {
            click.openNothingHere();
        }
    }

    private void showTheRelic(QuestClick click) {
        switch (items.exchange(click.player(), Items.item(GAZKH_FRAGMENT, 1), Items.item(EPITAPH_OF_WISDOM, 1))) {
            case DONE -> advanceAndOpen(click, RETURN_TO_THE_CHIEF, "32121-18.html");
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void handInTheEpitaph(QuestTalk talk) {
        if (!items.has(talk.player(), EPITAPH_OF_WISDOM)) {
            talk.openNothingHere();
            return;
        }

        quests.rewardExperience(talk.player(), 859_195, 86_603);
        talk.progress().finish();
        talk.open("32114-12.html");
    }
}
