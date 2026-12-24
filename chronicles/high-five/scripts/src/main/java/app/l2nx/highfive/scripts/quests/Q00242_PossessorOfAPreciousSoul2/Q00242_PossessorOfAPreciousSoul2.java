/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00241_PossessorOfAPreciousSoul1.Q00241_PossessorOfAPreciousSoul1;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Possessor Of A PreciousSoul part 2 (242)<br>
 * Original Jython script by disKret.
 * @author Janiko, Joxit
 */
@RequiredArgsConstructor
public final class Q00242_PossessorOfAPreciousSoul2 implements Script {
    // NPCs
    private static final int VIRGIL = 31742;
    private static final int KASSANDRA = 31743;
    private static final int OGMAR = 31744;
    private static final int FALLEN_UNICORN = 31746;
    private static final int PURE_UNICORN = 31747;
    private static final int CORNERSTONE = 31748;
    private static final int MYSTERIOUS_KNIGHT = 31751;
    private static final int ANGEL_CORPSE = 31752;
    private static final int KALIS = 30759;
    private static final int MATILD = 30738;
    private static final int RESTRAINER_OF_GLORY = 27317;

    // Items
    private static final int VIRGILS_LETTER = 7677;
    private static final int GOLDEN_HAIR = 7590;
    private static final int ORB_OF_BINDING = 7595;
    private static final int SORCERY_INGREDIENT = 7596;
    private static final int CARADINE_LETTER = 7678;

    // Skill
    private static final SkillHolder COMMUNE_TO_SLATE = new SkillHolder(4546, 1);

    // Location
    private static final Location PLACE_OF_THE_UNICORN = new Location(85884, -76588, -3470);

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int CORNERSTONES = 4;
    private static final double CHANCE_FOR_HAIR = 0.21;
    private static final Duration UNTIL_IT_CHANGES = Duration.ofSeconds(3);
    /** As long as the fallen one, which the datapack spawns, takes to come back. */
    private static final Duration STAY_OF_THE_PURE_UNICORN = Duration.ofMinutes(1);

    private static final String NO_SUBCLASS = "no_sub.html";

    private static final int MEET_KASSANDRA = 1;
    private static final int MEET_OGMAR = 2;
    private static final int GO_TO_THE_SWAMP = 3;
    private static final int SEARCH_THE_CORPSES = 4;
    private static final int SHOW_THE_HAIR = 5;
    private static final int MEET_KALIS = 6;
    private static final int MEET_MATILD = 7;
    private static final int BRING_THE_INGREDIENT = 8;
    private static final int BREAK_THE_CORNERSTONES = 9;
    private static final int CHECK_ON_THE_UNICORN = 10;
    private static final int RETURN_TO_VIRGIL = 11;

    private static final QuestCounter BROKEN_CORNERSTONES = QuestCounter.named("brokenCornerstones");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Death death;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 242).items(GOLDEN_HAIR, ORB_OF_BINDING, SORCERY_INGREDIENT);

        quest.start(VIRGIL)
                .onlyFor(player -> quests.of(player, Q00241_PossessorOfAPreciousSoul1.class)
                        .isCompleted())
                .requires(player -> playsSubclass(player) && (player.getLevel() >= MIN_LEVEL), "31742-00.htm")
                .offer("31742-01.htm")
                .accept("31742-02.html", click -> {
                    items.takeAll(click.player(), VIRGILS_LETTER);
                    click.open("31742-02.html");
                });
        talk(quest, VIRGIL, Map.of(MEET_KASSANDRA, page("31742-03.html"), RETURN_TO_VIRGIL, this::reward));

        registerTheDream(quest);
        registerTheHair(quest);
        registerTheUnicorn(quest);
    }

    private void registerTheDream(QuestRegistration quest) {
        talk(
                quest,
                KASSANDRA,
                Map.of(
                        MEET_KASSANDRA, page("31743-01.html"),
                        MEET_OGMAR, page("31743-06.html"),
                        RETURN_TO_VIRGIL, page("31743-07.html")));
        link(quest, KASSANDRA, MEET_KASSANDRA, "31743-02.html", click -> click.open("31743-02.html"));
        link(quest, KASSANDRA, MEET_KASSANDRA, "31743-03.html", click -> click.open("31743-03.html"));
        link(quest, KASSANDRA, MEET_KASSANDRA, "31743-04.html", click -> click.open("31743-04.html"));
        link(quest, KASSANDRA, MEET_KASSANDRA, "31743-05.html", moveOn("31743-05.html", MEET_OGMAR));
        talk(quest, OGMAR, Map.of(MEET_OGMAR, page("31744-01.html"), GO_TO_THE_SWAMP, page("31744-03.html")));
        link(quest, OGMAR, MEET_OGMAR, "31744-02.html", moveOn("31744-02.html", GO_TO_THE_SWAMP));
    }

    private void registerTheHair(QuestRegistration quest) {
        talk(
                quest,
                MYSTERIOUS_KNIGHT,
                Map.of(
                        GO_TO_THE_SWAMP, page("31751-01.html"),
                        SEARCH_THE_CORPSES, page("31751-03.html"),
                        SHOW_THE_HAIR, this::showTheHair,
                        MEET_KALIS, page("31751-05.html")));
        link(quest, MYSTERIOUS_KNIGHT, GO_TO_THE_SWAMP, "31751-02.html", moveOn("31751-02.html", SEARCH_THE_CORPSES));
        talk(
                quest,
                ANGEL_CORPSE,
                Map.of(SEARCH_THE_CORPSES, this::searchTheCorpse, SHOW_THE_HAIR, this::searchTheCorpse));

        talk(
                quest,
                KALIS,
                Map.of(
                        MEET_KALIS,
                        page("30759-01.html"),
                        MEET_MATILD,
                        page("30759-03.html"),
                        BRING_THE_INGREDIENT,
                        talk -> talk.open(hasTheIngredient(talk.player()) ? "30759-04.html" : "30759-03.html"),
                        BREAK_THE_CORNERSTONES,
                        page("30759-06.html")));
        link(quest, KALIS, MEET_KALIS, "30759-02.html", moveOn("30759-02.html", MEET_MATILD));
        link(quest, KALIS, BRING_THE_INGREDIENT, "30759-05.html", this::castTheSpell);

        talk(quest, MATILD, Map.of(MEET_MATILD, page("30738-01.html"), BRING_THE_INGREDIENT, page("30738-03.html")));
        link(quest, MATILD, MEET_MATILD, "30738-02.html", click -> {
            items.give(click.player(), SORCERY_INGREDIENT, 1);
            click.progress().advanceTo(BRING_THE_INGREDIENT);
            click.open("30738-02.html");
        });
        quest.giveAgain(items, MATILD, SORCERY_INGREDIENT, BRING_THE_INGREDIENT);
    }

    private void registerTheUnicorn(QuestRegistration quest) {
        quest.kill(RESTRAINER_OF_GLORY)
                .atStep(BREAK_THE_CORNERSTONES)
                .byRandomMember(player -> items.count(player, ORB_OF_BINDING) < neededOrbs(player))
                .run(kill -> items.collect(kill.player(), kill.npc(), ORB_OF_BINDING, 1, neededOrbs(kill.player())));
        talk(quest, CORNERSTONE, Map.of(BREAK_THE_CORNERSTONES, this::breakTheCornerstone));
        talk(
                quest,
                FALLEN_UNICORN,
                Map.of(BREAK_THE_CORNERSTONES, page("31746-01.html"), CHECK_ON_THE_UNICORN, this::freeTheUnicorn));
        talk(
                quest,
                PURE_UNICORN,
                Map.of(
                        CHECK_ON_THE_UNICORN,
                        talk -> {
                            talk.progress().advanceTo(RETURN_TO_VIRGIL);
                            talk.open("31747-01.html");
                        },
                        RETURN_TO_VIRGIL,
                        page("31747-02.html")));
    }

    private void showTheHair(QuestTalk talk) {
        if (items.has(talk.player(), GOLDEN_HAIR)) {
            talk.progress().advanceTo(MEET_KALIS);
            talk.open("31751-04.html");
        } else {
            talk.open("31751-03.html");
        }
    }

    private void searchTheCorpse(QuestTalk talk) {
        if (items.has(talk.player(), GOLDEN_HAIR)) {
            talk.open("31752-02.html");
            return;
        }

        death.kill(talk.npc(), null);
        if (items.collect(talk.player(), talk.npc(), GOLDEN_HAIR, 1, 1, CHANCE_FOR_HAIR)) {
            talk.progress().advanceQuietlyTo(SHOW_THE_HAIR);
            talk.open("31752-01.html");
        } else {
            talk.open("31752-02.html");
        }
    }

    private boolean hasTheIngredient(Player player) {
        return items.has(player, SORCERY_INGREDIENT);
    }

    private void castTheSpell(QuestClick click) {
        if (!hasTheIngredient(click.player())) {
            click.open("30759-03.html");
            return;
        }

        items.takeAll(click.player(), GOLDEN_HAIR, SORCERY_INGREDIENT);
        click.progress().advanceTo(BREAK_THE_CORNERSTONES);
        click.open("30759-05.html");
    }

    /** One for each cornerstone that still stands. */
    private int neededOrbs(Player player) {
        return CORNERSTONES - quests.of(player, getClass()).get(BROKEN_CORNERSTONES);
    }

    private void breakTheCornerstone(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ORB_OF_BINDING, 1)) {
            talk.open("31748-01.html");
            return;
        }

        final QuestProgress progress = talk.progress();
        final int broken = progress.get(BROKEN_CORNERSTONES) + 1;
        progress.set(BROKEN_CORNERSTONES, broken);
        if (broken >= CORNERSTONES) {
            progress.advanceTo(CHECK_ON_THE_UNICORN);
        } else {
            quests.playMilestone(player);
        }
        death.kill(talk.npc(), null);
        casting.cast(talk.npc(), player, COMMUNE_TO_SLATE);
        talk.open("31748-02.html");
    }

    private void freeTheUnicorn(QuestTalk talk) {
        final Npc fallen = talk.npc();
        // Several players may ask: their timers end with the unicorn, so only the first one changes it.
        timers.with(fallen).after(UNTIL_IT_CHANGES, () -> changeTheUnicorn(fallen));
        talk.open("31746-02.html");
    }

    private void changeTheUnicorn(Npc fallen) {
        spawns.despawn(fallen);
        final Npc pure = spawns.spawn(PURE_UNICORN, PLACE_OF_THE_UNICORN);
        timers.with(pure).after(STAY_OF_THE_PURE_UNICORN, () -> spawns.despawn(pure));
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), CARADINE_LETTER, 1);
        quests.rewardExperience(talk.player(), 455_764, 0);
        talk.progress().finish();
        talk.open("31742-04.html");
    }

    /** At a step without an answer the NPC has nothing for the player; a base class hears at every step why. */
    private static void talk(QuestRegistration quest, int npc, Map<Integer, Consumer<QuestTalk>> answers) {
        quest.talk(npc).atAnyStep().run(talk -> {
            if (!playsSubclass(talk.player())) {
                talk.open(NO_SUBCLASS);
                return;
            }

            answers.entrySet().stream()
                    .filter(answer -> talk.progress().isAtStep(answer.getKey()))
                    .findFirst()
                    .ifPresentOrElse(answer -> answer.getValue().accept(talk), talk::openNothingHere);
        });
    }

    private static Consumer<QuestTalk> page(String page) {
        return talk -> talk.open(page);
    }

    private static void link(QuestRegistration quest, int npc, int step, String event, Consumer<QuestClick> handler) {
        quest.link(npc, event).atStep(step).run(click -> {
            if (playsSubclass(click.player())) {
                handler.accept(click);
            } else {
                click.open(NO_SUBCLASS);
            }
        });
    }

    private static Consumer<QuestClick> moveOn(String page, int nextStep) {
        return click -> {
            click.progress().advanceTo(nextStep);
            click.open(page);
        };
    }

    private static boolean playsSubclass(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay();
    }
}
