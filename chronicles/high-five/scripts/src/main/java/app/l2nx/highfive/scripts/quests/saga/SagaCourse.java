/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.saga;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.saga.Saga.Line;
import app.l2nx.highfive.subclass.ClassTransfers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course all quests for a third class take. */
@Component
@RequiredArgsConstructor
public class SagaCourse {
    private static final int[] GUARDIAN_ANGELS = {27214, 27215, 27216};
    private static final int[] MINIONS_OF_HALISHA = {21646, 21647, 21648, 21649, 21650, 21651};
    private static final int[] HALISHA = {18212, 18214, 18215, 18216, 18218};

    private static final int ICE_CRYSTAL = 7080;
    private static final int DIVINE_STONE = 7081;
    private static final int GIANTS_CODEX = 6622;

    private static final int BLESSING_OF_A_TABLET = 4546;
    private static final int BLESSING_OF_THE_MASTER = 4339;

    private static final int MIN_LEVEL = 76;
    private static final int ANGELS_TO_KILL = 10;
    private static final int MARKS_FOR_THE_ARCHON = 700;
    private static final int MARKS_TAKEN_BY_THE_ARCHON = 20;
    private static final int BLOWS_TO_DEFEAT_THE_RIVAL = 15;
    // The rival stays with the ally, whoever strikes it.
    private static final int DETERMINED = 99_999;

    private static final int MEET_THE_INFORMANT = 1;
    private static final int MEET_THE_SMITH = 2;
    private static final int BRING_AN_ICE_CRYSTAL = 3;
    private static final int RETURN_TO_THE_INFORMANT = 4;
    private static final int FIRST_TABLET = 5;
    private static final int KILL_THE_ANGELS = 6;
    private static final int SECOND_TABLET = 7;
    private static final int THIRD_TABLET = 8;
    private static final int SPECTRE_IS_SLAIN = 9;
    private static final int MEET_THE_STONE_READER = 10;
    private static final int BRING_A_DIVINE_STONE = 11;
    private static final int BRING_A_DIVINE_STONE_OF_THE_CRAFTSMAN = 12;
    private static final int FOURTH_TABLET = 13;
    private static final int MEET_THE_HUNTER = 14;
    private static final int HUNT_FOR_HALISHA = 15;
    private static final int FIFTH_TABLET = 16;
    private static final int HELP_THE_ALLY = 17;
    private static final int SIXTH_TABLET = 18;
    private static final int RETURN_TO_THE_MASTER = 19;
    private static final int GROW_STRONGER = 20;

    private static final QuestCounter KILLS = QuestCounter.named("kills");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Called> called = ScriptState.of(Called.class, Called::new);
    private final ScriptState<Caller> callers = ScriptState.of(Caller.class, Caller::new);

    /** Whom a player has called; each player has their own. */
    private static final class Called {
        private final CalledNpc spectre = new CalledNpc();
        private final CalledNpc archon = new CalledNpc();
        private final CalledNpc rival = new CalledNpc();
        private final CalledNpc ally = new CalledNpc();
    }

    private static final class Caller {
        private int playerId;
        /** Only of the ally and the rival, who have one together. */
        private Duel duel;
    }

    private static final class Duel {
        private int blows;
        private boolean won;
    }

    /**
     * @param gifts items that only this quest gives its player besides
     * @return for what one quest has besides
     */
    public QuestRegistration register(ScriptRegistration on, Saga saga, int... gifts) {
        final Course course = new Course(on, saga, quests.define(on, saga.questId()));
        course.register(gifts);
        return course.quest;
    }

    @RequiredArgsConstructor
    private final class Course {
        private final ScriptRegistration on;
        private final Saga saga;
        private final QuestRegistration quest;

        void register(int... gifts) {
            quest.items(Stream.of(
                            IntStream.of(saga.letter(), saga.crystal(), saga.halishaMark()),
                            saga.amulets().stream().mapToInt(Integer::intValue),
                            IntStream.of(gifts))
                    .flatMapToInt(Function.identity())
                    .toArray());

            registerTheMaster();
            registerTheCrystal();
            registerTheTablets();
            registerTheStone();
            registerTheHunt();
            registerTheDuel();
        }

        private void registerTheMaster() {
            final int master = saga.master();
            final var offer = quest.start(master).onlyFor(saga::isFor).offer("0-01.htm");
            if (saga.isOfKamael()) {
                offer.pages("0-011.htm");
                for (String page : new String[] {"0-012.htm", "0-013.htm", "0-014.htm", "0-015.htm"}) {
                    link(master, page, click -> click.open(page), RETURN_TO_THE_MASTER, GROW_STRONGER);
                }
            }
            offer.link("0-1", player -> player.getLevel() < MIN_LEVEL ? "0-02.htm" : "0-05.htm")
                    .requires(click -> click.player().getLevel() >= MIN_LEVEL, "0-02.htm")
                    .accept("accept", click -> {
                        items.give(click.player(), saga.letter(), 1);
                        click.open("0-03.htm");
                    });

            page(master, MEET_THE_INFORMANT, "0-04.htm");
            page(master, RETURN_TO_THE_MASTER, "0-06.htm");
            talk(master, GROW_STRONGER, this::returnStronger);
            link(master, "0-2", this::askForTheChange, RETURN_TO_THE_MASTER, GROW_STRONGER);
        }

        private void registerTheCrystal() {
            page(saga.informant(), MEET_THE_INFORMANT, "2-01.htm");
            step(saga.informant(), "2-1", MEET_THE_INFORMANT, MEET_THE_SMITH, "2-05.htm");
            page(saga.informant(), MEET_THE_SMITH, "2-02.htm");
            page(saga.informant(), RETURN_TO_THE_INFORMANT, "2-03.htm");
            link(saga.informant(), "2-2", this::handOverTheCrystal, RETURN_TO_THE_INFORMANT);
            page(saga.informant(), FIRST_TABLET, "2-04.htm");

            page(saga.crystalSmith(), MEET_THE_SMITH, "1-01.htm");
            step(saga.crystalSmith(), "1-3", MEET_THE_SMITH, BRING_AN_ICE_CRYSTAL, "1-05.htm");
            talk(saga.crystalSmith(), BRING_AN_ICE_CRYSTAL, this::askForTheIce);
            link(saga.crystalSmith(), "1-4", this::makeTheCrystal, BRING_AN_ICE_CRYSTAL);
            page(saga.crystalSmith(), RETURN_TO_THE_INFORMANT, "1-04.htm");
        }

        private void registerTheTablets() {
            page(tablet(1), FIRST_TABLET, "5-01.htm");
            useAmulet(1, "5-1", FIRST_TABLET, KILL_THE_ANGELS, "5-02.htm");
            page(tablet(1), KILL_THE_ANGELS, "5-03.htm");

            quest.kill(GUARDIAN_ANGELS).atStep(KILL_THE_ANGELS).byKiller().run(this::countAnAngel);
            page(tablet(2), KILL_THE_ANGELS, "6-01.htm");
            page(tablet(2), SECOND_TABLET, "6-02.htm");
            useAmulet(2, "6-1", SECOND_TABLET, THIRD_TABLET, "6-03.htm");
            page(tablet(2), THIRD_TABLET, "6-04.htm");

            page(tablet(3), THIRD_TABLET, "7-01.htm");
            link(tablet(3), "7-1", this::callTheSpectre, THIRD_TABLET);
            on.npc(saga.spectre()).kill(this::spectreDied);
            page(tablet(3), SPECTRE_IS_SLAIN, "7-05.htm");
            useAmulet(3, "7-2", SPECTRE_IS_SLAIN, MEET_THE_STONE_READER, "7-06.htm");
            page(tablet(3), MEET_THE_STONE_READER, "7-07.htm");

            page(tablet(4), FOURTH_TABLET, "8-01.htm");
            useAmulet(4, "8-1", FOURTH_TABLET, MEET_THE_HUNTER, "8-02.htm");
            page(tablet(4), MEET_THE_HUNTER, "8-03.htm");

            page(tablet(5), HUNT_FOR_HALISHA, "9-01.htm");
            page(tablet(5), FIFTH_TABLET, "9-02.htm");
            useAmulet(5, "9-1", FIFTH_TABLET, HELP_THE_ALLY, "9-03.htm");
            page(tablet(5), HELP_THE_ALLY, "9-04.htm");

            page(tablet(6), HELP_THE_ALLY, "10-01.htm");
            link(tablet(6), "10-1", this::beginTheDuel, HELP_THE_ALLY);
            page(tablet(6), SIXTH_TABLET, "10-05.htm");
            useAmulet(6, "10-2", SIXTH_TABLET, RETURN_TO_THE_MASTER, "10-06.htm");
            page(tablet(6), RETURN_TO_THE_MASTER, "10-07.htm");
        }

        private void registerTheStone() {
            final int reader = saga.stoneReader();
            page(reader, MEET_THE_STONE_READER, "3-01.htm");
            link(
                    reader,
                    "3-5",
                    click -> click.open("3-07.htm"),
                    MEET_THE_STONE_READER,
                    BRING_A_DIVINE_STONE,
                    BRING_A_DIVINE_STONE_OF_THE_CRAFTSMAN);
            step(reader, "3-6", MEET_THE_STONE_READER, BRING_A_DIVINE_STONE, "3-02.htm");
            step(reader, "3-7", MEET_THE_STONE_READER, BRING_A_DIVINE_STONE_OF_THE_CRAFTSMAN, "3-03.htm");
            quest.talk(reader)
                    .atStep(BRING_A_DIVINE_STONE, BRING_A_DIVINE_STONE_OF_THE_CRAFTSMAN)
                    .run(ofTheClass(
                            talk -> talk.open(items.has(talk.player(), DIVINE_STONE) ? "3-05.htm" : "3-04.htm")));
            link(reader, "3-8", this::readTheStone, BRING_A_DIVINE_STONE, BRING_A_DIVINE_STONE_OF_THE_CRAFTSMAN);
            page(reader, FOURTH_TABLET, "3-06.htm");
        }

        private void registerTheHunt() {
            page(saga.hunter(), MEET_THE_HUNTER, "11-01.htm");
            step(saga.hunter(), "11-9", MEET_THE_HUNTER, HUNT_FOR_HALISHA, "11-03.htm");
            page(saga.hunter(), HUNT_FOR_HALISHA, "11-02.htm");

            quest.kill(MINIONS_OF_HALISHA)
                    .atStep(HUNT_FOR_HALISHA)
                    .byRandomMember(saga::isFor)
                    .run(this::findAMark);
            quest.kill(HALISHA).atStep(HUNT_FOR_HALISHA).byKiller().run(kill -> {
                if (saga.isFor(kill.player())) {
                    slayHalisha(kill.npc(), kill.player(), kill.progress());
                }
            });
            on.npc(saga.archon())
                    .attack(this::archonStruck)
                    .skillSeen(this::archonSeesASkill)
                    .kill(this::archonDied);
        }

        private void registerTheDuel() {
            on.npc(saga.rival()).attack(this::rivalStruck).kill(this::rivalDied);
            on.npc(saga.ally())
                    .firstTalk(this::talkToTheAlly)
                    .link("4-1", click -> openWhenWon(click.player(), click.npc(), () -> click.open("4-010.htm")))
                    .link(
                            "4-2",
                            click -> openWhenWon(click.player(), click.npc(), () -> {
                                takeTheLastAmulet(click.player());
                                click.open("4-011.htm");
                            }))
                    .link(
                            "4-3",
                            click -> openWhenWon(click.player(), click.npc(), () -> {
                                takeTheLastAmulet(click.player());
                                say(click.npc(), Line.ALLY_SAYS_GOODBYE, click.player());
                                spawns.despawn(click.npc());
                            }));
        }

        private int tablet(int number) {
            return saga.tablets().get(number - 1);
        }

        private int amulet(int number) {
            return saga.amulets().get(number - 1);
        }

        /** The quest stays with the class: a player who plays another one meanwhile hears nothing of it. */
        private Consumer<QuestTalk> ofTheClass(Consumer<QuestTalk> handler) {
            return talk -> {
                if (saga.isFor(talk.player())) {
                    handler.accept(talk);
                } else {
                    talk.openNothingHere();
                }
            };
        }

        private void talk(int npcId, int step, Consumer<QuestTalk> handler) {
            quest.talk(npcId).atStep(step).run(ofTheClass(handler));
        }

        private void page(int npcId, int step, String page) {
            on.requirePage(page);
            talk(npcId, step, talk -> talk.open(page));
        }

        private void link(int npcId, String event, Consumer<QuestClick> handler, int step, int... more) {
            quest.link(npcId, event).atStep(step, more).run(click -> {
                if (saga.isFor(click.player())) {
                    handler.accept(click);
                }
            });
        }

        private void step(int npcId, String event, int step, int next, String page) {
            on.requirePage(page);
            link(
                    npcId,
                    event,
                    click -> {
                        click.progress().advanceQuietlyTo(next);
                        click.open(page);
                    },
                    step);
        }

        private void useAmulet(int number, String event, int step, int next, String page) {
            on.requirePage(page);
            link(
                    tablet(number),
                    event,
                    click -> {
                        items.takeAll(click.player(), amulet(number));
                        casting.show(click.npc(), click.player(), BLESSING_OF_A_TABLET);
                        click.progress().advanceTo(next);
                        click.open(page);
                    },
                    step);
        }

        private void askForTheIce(QuestTalk talk) {
            if (items.has(talk.player(), ICE_CRYSTAL)) {
                talk.open(hasTheMaterial(talk.player()) ? "1-03.htm" : "1-02.htm");
            } else {
                talk.openNothingHere();
            }
        }

        private boolean hasTheMaterial(Player player) {
            return (saga.material() == null) || items.has(player, saga.material());
        }

        private void makeTheCrystal(QuestClick click) {
            final Player player = click.player();
            if (hasTheMaterial(player) && items.take(player, ICE_CRYSTAL, 1)) {
                if (saga.material() != null) {
                    items.take(player, saga.material(), 1);
                }
                items.give(player, saga.crystal(), 1);
                click.progress().advanceQuietlyTo(RETURN_TO_THE_INFORMANT);
                click.open("1-06.htm");
            }
        }

        private void handOverTheCrystal(QuestClick click) {
            items.takeAll(click.player(), saga.crystal());
            items.give(click.player(), amulet(1), 1);
            click.progress().advanceQuietlyTo(FIRST_TABLET);
            click.open("2-06.htm");
        }

        private void countAnAngel(QuestKill kill) {
            if (!saga.isFor(kill.player())) {
                return;
            }

            final int kills = kill.progress().get(KILLS) + 1;
            if (kills < ANGELS_TO_KILL) {
                kill.progress().set(KILLS, kills);
            } else {
                items.give(kill.player(), amulet(2), 1);
                kill.progress().advanceTo(SECOND_TABLET);
            }
        }

        private void callTheSpectre(QuestClick click) {
            final Player player = click.player();
            final CalledNpc spectre = called.of(player).spectre;
            if (spectre.isThere()) {
                click.open("7-03.htm");
                return;
            }

            spectre.set(
                    call(
                            player,
                            saga.spectre(),
                            saga.spectrePlace(),
                            Duration.ofMinutes(5),
                            Line.SPECTRE_COMES,
                            Line.SPECTRE_LEAVES),
                    player);
            click.open("7-02.htm");
        }

        /** The NPC leaves with its caller, or when its time is over. */
        private Npc call(Player caller, int npcId, Location place, Duration stay, Line coming, Line leaving) {
            final Npc npc = spawns.spawn(npcId, place);
            remember(npc, caller);
            final TimerScope untilItLeaves = timers.with(npc);
            untilItLeaves.after(Duration.ofMillis(500), () -> say(npc, coming, caller));
            untilItLeaves.after(stay, () -> {
                // The kill is told a while after the death.
                if (!npc.isDead()) {
                    say(npc, leaving, caller);
                    spawns.despawn(npc);
                }
            });
            return npc;
        }

        private void remember(Npc npc, Player player) {
            final int playerId = player.getObjectId();
            callers.of(npc).playerId = playerId;
            timers.with(npc).every(Duration.ofSeconds(1), () -> {
                // Who has come back is another object.
                if (World.getPlayer(playerId) != player) {
                    spawns.despawn(npc);
                }
            });
        }

        private void say(Npc npc, Line line, Player player) {
            speech.say(npc, saga.line(line), player.getName());
        }

        private boolean isCalledBy(Player player, Npc npc) {
            return callers.of(npc).playerId == player.getObjectId();
        }

        private QuestProgress progressOf(Player player) {
            return quests.of(player, on.script().getClass());
        }

        private boolean isAt(Player player, int step) {
            return saga.isFor(player) && progressOf(player).isAtStep(step);
        }

        private void spectreDied(Kill kill) {
            final Player player = kill.player();
            if (isCalledBy(player, kill.npc()) && !player.isInParty() && isAt(player, THIRD_TABLET)) {
                say(kill.npc(), Line.SPECTRE_DIES, player);
                items.give(player, amulet(3), 1);
                progressOf(player).advanceTo(SPECTRE_IS_SLAIN);
            }
        }

        private void readTheStone(QuestClick click) {
            if (items.take(click.player(), DIVINE_STONE, 1)) {
                items.give(click.player(), amulet(4), 1);
                click.progress().advanceQuietlyTo(FOURTH_TABLET);
                click.open("3-08.htm");
            } else {
                click.open("3-04.htm");
            }
        }

        private void findAMark(QuestKill kill) {
            final Player player = kill.player();
            final CalledNpc archon = called.of(player).archon;
            if (archon.isThere()) {
                return;
            }

            if (items.count(player, saga.halishaMark()) < MARKS_FOR_THE_ARCHON) {
                items.collect(player, saga.halishaMark(), ClockBridge.random().nextInt(1, 5));
                return;
            }

            items.take(player, saga.halishaMark(), MARKS_TAKEN_BY_THE_ARCHON);
            final Npc npc = call(
                    player,
                    saga.archon(),
                    player.getLocation(),
                    Duration.ofMinutes(10),
                    Line.ARCHON_COMES,
                    Line.ARCHON_LEAVES);
            archon.set(npc, player);
            ai.attack(npc, player, DETERMINED);
        }

        /** The caller has to fight alone. */
        private void archonStruck(Attack hit) {
            if (!isCalledBy(hit.player(), hit.npc()) || hit.player().isInParty()) {
                disturb(hit.npc(), hit.player());
            }
        }

        private void archonSeesASkill(SkillSeen seen) {
            if (!isCalledBy(seen.caster(), seen.npc())
                    && seen.targets().stream()
                            .anyMatch(target -> (target == seen.npc())
                                    || (target.getObjectId() == callers.of(seen.npc()).playerId))) {
                disturb(seen.npc(), seen.caster());
            }
        }

        private void disturb(Npc archon, Player who) {
            // A monster of that kind that nobody has called stays.
            if (callers.of(archon).playerId != 0) {
                say(archon, Line.ARCHON_IS_DISTURBED, who);
                spawns.despawn(archon);
            }
        }

        private void archonDied(Kill kill) {
            final Player player = kill.player();
            if (isCalledBy(player, kill.npc()) && !player.isInParty() && isAt(player, HUNT_FOR_HALISHA)) {
                slayHalisha(kill.npc(), player, progressOf(player));
            }
        }

        private void slayHalisha(Npc npc, Player player, QuestProgress progress) {
            say(npc, Line.ARCHON_DIES, player);
            items.give(player, amulet(5), 1);
            items.takeAll(player, saga.halishaMark());
            progress.advanceTo(FIFTH_TABLET);
        }

        private void beginTheDuel(QuestClick click) {
            final Player player = click.player();
            final Called mine = called.of(player);
            if (mine.ally.isThere() || mine.rival.isThere()) {
                click.open("10-03.htm");
                return;
            }

            final Duel duel = new Duel();
            final Npc rival = call(
                    player,
                    saga.rival(),
                    saga.rivalPlace(),
                    Duration.ofSeconds(59),
                    Line.RIVAL_COMES,
                    Line.RIVAL_LEAVES);
            final Npc ally = spawns.spawn(saga.ally(), saga.allyPlace());
            mine.rival.set(rival, player);
            mine.ally.set(ally, player);
            remember(ally, player);
            callers.of(ally).duel = duel;
            callers.of(rival).duel = duel;
            ai.attack(rival, ally, DETERMINED);
            ai.attack(ally, rival, DETERMINED);

            final TimerScope stay = timers.with(ally);
            stay.after(Duration.ofMillis(500), () -> say(ally, Line.ALLY_COMES, player));
            stay.after(Duration.ofSeconds(2), () -> say(ally, Line.ALLY_CALLS_FOR_HELP, player));
            stay.every(Duration.ofSeconds(12), Duration.ofSeconds(13), () -> urge(ally, duel, player));
            stay.after(Duration.ofSeconds(60), () -> {
                say(ally, duel.won ? Line.ALLY_LEAVES : Line.ALLY_GIVES_UP, player);
                spawns.despawn(ally);
            });
            click.open("10-02.htm");
        }

        private void urge(Npc ally, Duel duel, Player player) {
            if (duel.blows == 0) {
                say(ally, ClockBridge.random().nextBoolean() ? Line.ALLY_URGES : Line.ALLY_URGES_AGAIN, player);
            }
        }

        private void rivalStruck(Attack hit) {
            final Duel duel = callers.of(hit.npc()).duel;
            if ((duel == null) || !isCalledBy(hit.player(), hit.npc()) || !isAt(hit.player(), HELP_THE_ALLY)) {
                return;
            }

            duel.blows++;
            if (duel.blows == 1) {
                say(hit.npc(), Line.RIVAL_IS_STRUCK, hit.player());
            } else if (duel.blows == BLOWS_TO_DEFEAT_THE_RIVAL) {
                duel.won = true;
                say(hit.npc(), Line.RIVAL_IS_DEFEATED, hit.player());
                spawns.despawn(hit.npc());
            }
        }

        private void rivalDied(Kill kill) {
            final Caller caller = callers.of(kill.npc());
            if (caller.duel == null) {
                return;
            }

            caller.duel.won = true;
            final Player player = World.getPlayer(caller.playerId);
            if ((player != null) && isAt(player, HELP_THE_ALLY)) {
                say(kill.npc(), Line.RIVAL_IS_DEFEATED, player);
                progressOf(player).advanceTo(SIXTH_TABLET);
            }
        }

        /** Whoever else is at this step may use the victory as well. */
        private void talkToTheAlly(Talk talk) {
            final Player player = talk.player();
            final Duel duel = callers.of(talk.npc()).duel;
            if (isAt(player, SIXTH_TABLET)) {
                talk.open("4-08.htm");
            } else if ((duel == null) || !isAt(player, HELP_THE_ALLY)) {
                talk.openNothingHere();
            } else if (isCalledBy(player, talk.npc())) {
                talk.open(duel.won ? "4-06.htm" : duel.blows == 0 ? "4-01.htm" : "4-03.htm");
            } else {
                talk.open(duel.won ? "4-07.htm" : "4-02.htm");
            }
        }

        private void openWhenWon(Player player, Npc ally, Runnable answer) {
            final Duel duel = callers.of(ally).duel;
            if ((duel != null) && duel.won && isAt(player, HELP_THE_ALLY)) {
                answer.run();
            }
        }

        private void takeTheLastAmulet(Player player) {
            items.give(player, amulet(6), 1);
            progressOf(player).advanceTo(SIXTH_TABLET);
        }

        private void askForTheChange(QuestClick click) {
            if (click.player().getLevel() >= MIN_LEVEL) {
                change(click.npc(), click.player(), click.progress());
                click.open("0-07.htm");
            } else {
                click.progress().advanceTo(GROW_STRONGER);
                click.open("0-08.htm");
            }
        }

        private void returnStronger(QuestTalk talk) {
            if (talk.player().getLevel() < MIN_LEVEL) {
                talk.open("0-010.htm");
                return;
            }

            if (!saga.isOfKamael()) {
                change(talk.npc(), talk.player(), talk.progress());
            }
            talk.open("0-09.htm");
        }

        private void change(Npc master, Player player, QuestProgress progress) {
            final PlayerClass next = saga.classes().get(player.getPlayerClass());
            quests.rewardExperience(player, 2_299_404, 0);
            items.rewardAdena(player, 5_000_000);
            items.give(player, GIANTS_CODEX, 1);
            progress.finish();
            ClassTransfers.transfer(player, next.getId());
            casting.show(master, player, BLESSING_OF_THE_MASTER);
        }
    }
}
