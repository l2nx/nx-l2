/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.highfive.boot.integration.recording.Ground;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedState;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.awt.Rectangle;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.lang3.ObjectUtils;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** The seeds of Gracia and the halls that lead to them. */
abstract class GraciaScenes extends HighFiveServerTest {
    private static final int ALENOS = 32_526;

    void askAlenos(Player leader) {
        talk("SeedOfDestruction", new Npc(NpcData.getInstance().getTemplate(ALENOS)), leader);
    }

    /** As a game master, who needs no command channel. */
    void enterAlone(Player player) {
        player.setAccessLevel(100);
        askAlenos(player);
        player.onTeleported();
        player.setAccessLevel(0);
    }

    /** @return the first of them, who leads the party */
    private static Player gather(RecordedFight fight, List<String> names) {
        final Player leader = fight.creature(names.getFirst());
        final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
        leader.setParty(party);
        names.stream().skip(1).forEach(name -> fight.<Player>creature(name).joinParty(party));
        return leader;
    }

    /** #661: the goal of the approach lay inside the door, and the door barred the way to it. */
    @Nested
    @Order(3)
    class ApproachToADoor {
        private static final int DUAL_SWORDS = 2_516;
        private static final int BOW = 13;
        private static final int ARROWS = 17;
        private static final int WIND_STRIKE = 1_177;
        private static final int KAT = 14_111;

        /** Their boxes are so deep that a weapon reaches the place of the door only from inside, or from an angle. */
        private enum Goal {
            SCHUTTGART(22_130_011, 74_780, -152_613, -40, 0, 1),
            GODDARD(24_160_017, 150_256, -48_549, -1_768, 0, 1),
            FORTRESS(18_200_001, -54_253, 89_640, -2_864, 0, 1),
            /** Stands in the Seed of Destruction. */
            SHIELD(12_240_005, -241_094, 218_059, -12_400, 1, 0);

            private final int door;
            /** The middle of its face, on the side of the attacker. */
            private final Location face;

            private final int outX;
            private final int outY;

            Goal(int door, int x, int y, int floor, int outX, int outY) {
                this.door = door;
                face = new Location(x, y, floor);
                this.outX = outX;
                this.outY = outY;
            }

            private Location from(int steps, int angle) {
                final int forward = (int) (steps * Math.cos(Math.toRadians(angle)));
                final int aside = (int) (steps * Math.sin(Math.toRadians(angle)));
                return new Location(
                        face.getX() + (outX * forward) + (outY * aside),
                        face.getY() + (outY * forward) + (outX * aside),
                        face.getZ());
            }
        }

        static Stream<Arguments> approaches() {
            final Stream<Arguments> bySword = Stream.of(Goal.values())
                    .flatMap(goal -> IntStream.of(134, 600)
                            .boxed()
                            .flatMap(
                                    steps -> Stream.of(0, 60).map(angle -> Arguments.of(goal, "sword", steps, angle))));
            // No magic hurts the shield.
            final Stream<Arguments> otherwise = Stream.of(
                            Arguments.of(Goal.FORTRESS, "bow"),
                            Arguments.of(Goal.SHIELD, "bow"),
                            Arguments.of(Goal.FORTRESS, "summon"),
                            Arguments.of(Goal.SHIELD, "summon"),
                            Arguments.of(Goal.FORTRESS, "skill"),
                            Arguments.of(Goal.SCHUTTGART, "skill"))
                    .map(Arguments::get)
                    .flatMap(who ->
                            Stream.of(Arguments.of(who[0], who[1], 134, 0), Arguments.of(who[0], who[1], 600, 60)));
            return Stream.concat(bySword, otherwise);
        }

        @ParameterizedTest(name = "{0} by {1} from {2} steps at {3} degrees")
        @MethodSource("approaches")
        void attacker_shouldGoToADoorAndStrikeIt_andStandWhoReachesIt(Goal goal, String by, int steps, int angle) {
            final Location start = goal.from(steps, angle);
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Door[] door = new Door[1];
                fight.playOn(new Ground(start.getX(), start.getY(), start.getZ(), List.of()));
                fight.act(() -> {
                    final Player hero =
                            fight.player("hero", by.equals("skill") ? PlayerClass.MAGE : PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    if (goal == Goal.SHIELD) {
                        enterAlone(hero);
                        door[0] = InstanceManager.getInstance()
                                .getInstance(hero.getInstanceId())
                                .getDoor(goal.door);
                    } else {
                        door[0] = DoorData.getInstance().getDoor(goal.door);
                    }
                    door[0].setIsAttackableDoor(true);
                    fight.name("door", door[0]);
                    hero.teleToLocation(start.getX(), start.getY(), start.getZ());
                    hero.onTeleported();
                    switch (by) {
                        case "sword" -> fight.equip(hero, DUAL_SWORDS);
                        case "bow" -> {
                            fight.equip(hero, BOW);
                            fight.give(hero, ARROWS, 100);
                        }
                        case "skill" ->
                            Skills.add(
                                    hero,
                                    SkillSource.LEARNED,
                                    SkillData.getInstance().getSkill(WIND_STRIKE, 1));
                        default -> summon(fight, hero, door[0]);
                    }
                });
                try {
                    if (by.equals("skill")) {
                        // Past the rule that a skill is for a door under siege only.
                        fight.act(() -> {
                            final Player hero = fight.creature("hero");
                            hero.setTarget(door[0]);
                            hero.getAI()
                                    .setIntentionCast(SkillData.getInstance().getSkill(WIND_STRIKE, 1), door[0]);
                        });
                    } else if (!by.equals("summon")) {
                        fight.send("hero", "1f <door> 00000000 00000000 00000000 00");
                        fight.play(Duration.ofSeconds(1));
                        fight.send("hero", "1f <door> 00000000 00000000 00000000 00");
                    }
                    fight.playUntil(() -> door[0].getCurrentHp() < door[0].getMaxHp());

                    final Player hero = fight.creature("hero");
                    fight.require(
                            "the hero has not gone into the door",
                            () -> !DoorData.getInstance()
                                    .checkIfDoorsBetween(
                                            start.getX(),
                                            start.getY(),
                                            start.getZ() + 20,
                                            hero.getX(),
                                            hero.getY(),
                                            start.getZ() + 20,
                                            hero.getInstanceId(),
                                            false));
                    final boolean reached = by.equals("skill") || (by.equals("bow") && (steps == 134));
                    fight.require(
                            reached ? "the hero stands where it stood" : "the hero or its summon has come nearer",
                            () -> by.equals("summon") || (reached == (hero.calculateDistance2D(start) < 1)));
                } finally {
                    fight.act(() -> {
                        Health.setHp(door[0], door[0].getMaxHp());
                        if (goal == Goal.SHIELD) {
                            InstanceManager.getInstance().destroyInstance(door[0].getInstanceId());
                        } else {
                            door[0].setIsAttackableDoor(false);
                        }
                    });
                }
            }));
        }

        /**
         * Whom or what they want is behind the gate, and the ground leads there: only the gate bars the way. A summon goes back
         * to its owner then, so what counts is how near they have come.
         */
        @ParameterizedTest(name = "a {0} from {1} degrees")
        @CsvSource({"player,0", "player,10", "summon,0", "summon,10", "monster,0", "monster,10"})
        void walker_shouldGoUpToAClosedGate_whenItsGoalIsBehind(String who, int angle) {
            final Goal gate = Goal.FORTRESS;
            final Location start = gate.from(600, angle);
            final Location behind = gate.from(-600, 0);
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.playOn(new Ground(start.getX(), start.getY(), start.getZ(), List.of()));
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    final Monster monster = fight.monster("monster", 100);
                    monster.setInvul(true);
                    final Location place = who.equals("monster") ? behind : start;
                    hero.teleToLocation(place.getX(), place.getY(), place.getZ());
                    hero.onTeleported();
                    final Location other = who.equals("monster") ? start : behind;
                    monster.teleToLocation(other.getX(), other.getY(), other.getZ());
                });
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    switch (who) {
                        case "player" -> hero.getAI().setIntentionMoveTo(behind);
                        case "summon" -> summon(fight, hero, fight.<Monster>creature("monster"));
                        default -> {
                            final Monster monster = fight.creature("monster");
                            monster.setRunning();
                            monster.addDamageHate(hero, 1, 1_000);
                            monster.getAI().setIntentionAttack(hero);
                        }
                    }
                });
                final int[] nearest = {Integer.MAX_VALUE};
                for (int step = 0; step < 100; step++) {
                    fight.play(Duration.ofMillis(100));
                    fight.act(() -> {
                        final Creature walker = fight.creature(
                                who.equals("player") ? "hero" : who.equals("summon") ? "kat" : "monster");
                        nearest[0] = Math.min(nearest[0], gate.outY * (walker.getY() - gate.face.getY()));
                    });
                }
                assertThat(nearest[0]).as("steps from the gate to the %s", who).isBetween(0, 45);
            }));
        }

        private static void summon(RecordedFight fight, Player hero, Damageable target) {
            final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), hero);
            kat.setLifeTime((int) Duration.ofHours(1).toMillis());
            hero.setPet(kat);
            Health.fillHpMp(kat);
            fight.place("kat", kat, 0);
            kat.setInstanceId(hero.getInstanceId());
            kat.teleToLocation(hero.getX(), hero.getY(), hero.getZ());
            kat.getAI().setIntentionAttack(target);
        }
    }

    /** The attack on the Hall of Erosion by a channel of two parties: won, lost, and out of time. */
    @Nested
    @Order(3)
    class AttacksOnTheHallOfErosion {
        private static final int TEMPLATE = 119;
        private static final int MOUTH_OF_EKIMUS = 32_537;
        private static final int TUMOR = 18_708;
        private static final int DESTROYED_TUMOR = 32_535;
        private static final int COFFIN = 18_710;
        private static final int COHEMENES = 25_634;
        private static final String QUEST = "Q00696_ConquerTheHallOfErosion";
        private static final int PARTY = 9;
        private static final List<String> CHANNEL = IntStream.range(0, 2 * PARTY)
                .mapToObj(number -> "raider" + number)
                .toList();
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);
        private static final Duration UNTIL_TUMORS_REVIVE = Duration.ofMinutes(3);

        @Test
        void channel_shouldDrawOutCohemenes_andWaitForTheNextDay() {
            inTheHall((fight, run) -> {
                destroy(fight, run, 3);
                fight.require("one tumor is enough to hide him", () -> alive(run, COHEMENES) == 0);
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("the others come back to life", () -> alive(run, TUMOR) == 4);
                destroy(fight, run, 4);
                fight.require("without them he has to show himself", () -> alive(run, COHEMENES) == 1);
                fight.act(() -> strike(fight, run.getAliveNpcs(COHEMENES).getFirst()));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require(
                        "everybody has done the quest",
                        () -> raiders(fight)
                                .allMatch(raider -> raider.getQuestState(QUEST).getInt("cohemenes") == 1));

                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("five minutes later the hall is closed", () -> isClosed(run));
                fight.require(
                        "and everybody outside", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() == 0));
                fight.act(() -> ask(fight));
                fight.require(
                        "nobody comes again on the same day",
                        () -> leader(fight).getInstanceId() == 0);
                fight.skip(Duration.ofDays(1));
                fight.act(() -> ask(fight));
                fight.require("but the next one", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() > 0));
            });
        }

        @Test
        void channel_shouldLose_whenAllTumorsLiveAgainBesideHim() {
            inTheHall((fight, run) -> {
                destroy(fight, run, 4);
                fight.require("he is there", () -> alive(run, COHEMENES) == 1);
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("he hides again", () -> alive(run, COHEMENES) == 0);
                fight.require("the tumors go with him", () -> alive(run, TUMOR) == 0);
                fight.require(
                        "and nobody has done the quest",
                        () -> raiders(fight)
                                .allMatch(raider -> raider.getQuestState(QUEST).getInt("cohemenes") == 0));
            });
        }

        @Test
        void hall_shouldLeaveNothingInTheOpenWorld_whenItsTimeIsOverBeforeATumorRevives() {
            inTheHall((fight, run) -> {
                final long[] before = new long[1];
                fight.act(() -> before[0] = inTheOpenWorld());
                // In steps: the hall counts its time by a timer after another.
                for (int second = 0; second < Duration.ofMinutes(38).toSeconds(); second++) {
                    fight.skip(Duration.ofSeconds(1));
                }
                destroy(fight, run, 4);
                fight.play(Duration.ofMinutes(2).plusSeconds(20));
                fight.require("its time is over", () -> isClosed(run));
                fight.play(UNTIL_TUMORS_REVIVE);
                fight.require("no tumor and no coffin stands outside", () -> inTheOpenWorld() == before[0]);
            });
        }

        private void inTheHall(BiConsumer<RecordedFight, InstanceWorld> attack) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    CHANNEL.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    final CommandChannel channel = new CommandChannel(gather(fight, CHANNEL.subList(0, PARTY)));
                    channel.addParty(
                            gather(fight, CHANNEL.subList(PARTY, 2 * PARTY)).getParty());
                    raiders(fight).skip(1).forEach(AttacksOnTheHallOfErosion::takeTheQuest);
                    ask(fight);
                });
                fight.require(
                        "one without the quest keeps all of them out",
                        () -> leader(fight).getInstanceId() == 0);
                fight.act(() -> {
                    takeTheQuest(leader(fight));
                    ask(fight);
                    run[0] = InstanceManager.getInstance().getWorld(leader(fight));
                });
                try {
                    fight.require(
                            "both parties are in the hall",
                            () -> (run[0].getTemplateId() == TEMPLATE)
                                    && raiders(fight)
                                            .allMatch(raider -> raider.getInstanceId() == run[0].getInstanceId()));
                    fight.require("four tumors live there", () -> alive(run[0], TUMOR) == 4);
                    attack.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        raiders(fight).forEach(raider -> {
                            InstanceManager.getInstance().destroyInstance(raider.getInstanceId());
                            InstanceManager.getInstance().deleteInstanceTime(raider, TEMPLATE);
                            forget(raider);
                        });
                    });
                }
            }));
        }

        private static void takeTheQuest(Player player) {
            ScriptManager.getInstance().getScript(QUEST).newQuestState(player).startQuest();
        }

        private void ask(RecordedFight fight) {
            talk("HallOfErosionAttack", new Npc(NpcData.getInstance().getTemplate(MOUTH_OF_EKIMUS)), leader(fight));
            arrive(fight);
        }

        private static void arrive(RecordedFight fight) {
            raiders(fight).forEach(Player::onTeleported);
        }

        private static Stream<Player> raiders(RecordedFight fight) {
            return CHANNEL.stream().map(fight::creature);
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature(CHANNEL.getFirst());
        }

        private static void destroy(RecordedFight fight, InstanceWorld run, int tumors) {
            fight.act(() -> run.getAliveNpcs(TUMOR).stream()
                    .filter(Npc::isSpawned)
                    .limit(tumors)
                    .toList()
                    .forEach(tumor -> strike(fight, tumor)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void strike(RecordedFight fight, Npc npc) {
            npc.reduceCurrentHp(npc.getMaxHp() + 1, leader(fight), null);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static long inTheOpenWorld() {
            final Set<Integer> ofTheHall = Set.of(TUMOR, DESTROYED_TUMOR, COFFIN);
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc)
                            && (npc.getInstanceId() == 0)
                            && ofTheHall.contains(npc.getId()))
                    .count();
        }
    }

    /** The attack on the Heart of Infinity by a channel of two parties, won and given up. */
    @Nested
    @Order(3)
    class AttacksOnTheHeartOfInfinity {
        private static final int TEMPLATE = 121;
        private static final int ABYSS_GAZE = 32_539;
        private static final int EKIMUS = 29_150;
        private static final int HOUND = 29_151;
        private static final int TUMOR = 18_708;
        private static final int DESTROYED_TUMOR = 32_535;
        private static final int PASSAGE = 32_536;
        private static final int TEAR_OF_A_FREED_SOUL = 13_797;
        private static final int PARTY = 9;
        private static final List<String> CHANNEL = IntStream.range(0, 2 * PARTY)
                .mapToObj(number -> "raider" + number)
                .toList();
        private static final Location ROOM_OF_EKIMUS = new Location(-179_548, 209_584, -15_504);
        private static final Location BEFORE_THE_ROOM = new Location(-179_537, 211_233, -15_472);
        private static final Duration OPENING_FILM = Duration.ofSeconds(84);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void channel_shouldSlayEkimus_andItsSecondPartyComeToHimThroughATumor() {
            inTheHeart((fight, run) -> {
                destroy(fight, run, 1);
                fight.act(() -> {
                    final Player neighbour = fight.player("neighbour", PlayerClass.WARLORD, 80, 0);
                    final Instance other = InstanceManager.getInstance().createDynamicInstance(TEMPLATE);
                    neighbour.teleToLocation(ROOM_OF_EKIMUS, other.getId(), 0);
                    neighbour.onTeleported();
                    final Player second = fight.creature(CHANNEL.get(PARTY));
                    final Npc way = run.getAliveNpcs(DESTROYED_TUMOR).getFirst();
                    fight.give(second, TEAR_OF_A_FREED_SOUL, 3);
                    party(fight, 1).forEach(raider -> {
                        raider.teleToLocation(way, run.getInstanceId(), 0);
                        raider.onTeleported();
                    });
                    click("HeartInfinityAttack", "reenterechmus", way, second);
                    arrive(fight);
                    neighbour.onTeleported();
                });
                fight.require(
                        "the second party pays its tears",
                        () -> fight.<Player>creature(CHANNEL.get(PARTY))
                                        .getInventory()
                                        .getInventoryItemCount(TEAR_OF_A_FREED_SOUL, -1)
                                == 0);
                fight.require("and stands before Ekimus", () -> areAt(party(fight, 1), ROOM_OF_EKIMUS));
                fight.require("the first is put out", () -> areAt(party(fight, 0), BEFORE_THE_ROOM));
                fight.require(
                        "and nobody of another heart",
                        () -> areAt(Stream.of(fight.<Player>creature("neighbour")), ROOM_OF_EKIMUS));
                fight.act(() -> InstanceManager.getInstance()
                        .destroyInstance(fight.creature("neighbour").getInstanceId()));

                destroy(fight, run, 5);
                fight.require(
                        "without tumors the hounds stand helpless",
                        () -> hounds(run).allMatch(Npc::isCoreAIDisabled));
                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 0));
                fight.play(Duration.ofMinutes(2).plusSeconds(50));
                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 0));
                fight.play(Duration.ofSeconds(15));
                fight.require("the tumors live again", () -> alive(run, TUMOR) == 6);
                fight.require("and the hounds obey him", () -> hounds(run).noneMatch(Npc::isCoreAIDisabled));

                fight.act(() -> strike(fight, run.getNpc(EKIMUS), 1));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require(
                        "he is slain, and nobody is left of his", () -> alive(run, TUMOR) + alive(run, HOUND) == 0);
                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("five minutes later the heart is closed", () -> isClosed(run));
                fight.act(() -> ask(fight));
                fight.require(
                        "nobody comes again on the same day",
                        () -> leader(fight).getInstanceId() == 0);
                fight.skip(Duration.ofDays(1));
                fight.act(() -> ask(fight));
                fight.require("but the next one", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() > 0));
            });
        }

        @Test
        void channel_shouldLose_whenNobodyStrikesEkimusForThreeMinutes() {
            inTheHeart((fight, run) -> {
                fight.play(Duration.ofMinutes(2));
                fight.require("he waits", () -> alive(run, EKIMUS) == 1);
                fight.play(Duration.ofSeconds(75));
                fight.require("but no longer than three minutes", () -> alive(run, EKIMUS) == 0);
                fight.play(Duration.ofMinutes(5));
                fight.act(() -> arrive(fight));
                fight.require("the heart is closed", () -> isClosed(run));
                fight.act(() -> ask(fight));
                fight.require(
                        "who has not struck may try again", () -> leader(fight).getInstanceId() > 0);
            });
        }

        private void inTheHeart(BiConsumer<RecordedFight, InstanceWorld> attack) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final SeedState[] seed = new SeedState[1];
                fight.act(() -> {
                    seed[0] = GraciaSeeds.of(GraciaSeed.INFINITY);
                    CHANNEL.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    final CommandChannel channel = new CommandChannel(gather(fight, CHANNEL.subList(0, PARTY)));
                    channel.addParty(
                            gather(fight, CHANNEL.subList(PARTY, 2 * PARTY)).getParty());
                    ask(fight);
                    run[0] = InstanceManager.getInstance().getWorld(leader(fight));
                });
                try {
                    fight.require(
                            "both parties are in",
                            () -> (run[0].getTemplateId() == TEMPLATE)
                                    && raiders(fight)
                                            .allMatch(raider -> raider.getInstanceId() == run[0].getInstanceId()));
                    fight.act(() -> {
                        click("HeartInfinityAttack", "warpechmus", run[0].getNpc(PASSAGE), leader(fight));
                        arrive(fight);
                    });
                    fight.require("the first goes to Ekimus", () -> areAt(party(fight, 0), ROOM_OF_EKIMUS));
                    fight.require(
                            "the second stays",
                            () -> party(fight, 1).noneMatch(raider -> areAt(Stream.of(raider), ROOM_OF_EKIMUS)));
                    fight.play(OPENING_FILM);
                    fight.require("he shows himself", () -> alive(run[0], EKIMUS) == 1);
                    fight.require("with two hounds", () -> alive(run[0], HOUND) == 2);
                    fight.require("six tumors feed him", () -> alive(run[0], TUMOR) == 6);
                    attack.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        GraciaSeeds.set(GraciaSeed.INFINITY, seed[0]);
                        raiders(fight).forEach(raider -> {
                            InstanceManager.getInstance().destroyInstance(raider.getInstanceId());
                            InstanceManager.getInstance().deleteInstanceTime(raider, TEMPLATE);
                            forget(raider);
                        });
                    });
                }
            }));
        }

        private void ask(RecordedFight fight) {
            talk("HeartInfinityAttack", new Npc(NpcData.getInstance().getTemplate(ABYSS_GAZE)), leader(fight));
            arrive(fight);
        }

        private static void arrive(RecordedFight fight) {
            raiders(fight).forEach(Player::onTeleported);
        }

        private static Stream<Player> raiders(RecordedFight fight) {
            return CHANNEL.stream().map(fight::creature);
        }

        private static Stream<Player> party(RecordedFight fight, int number) {
            return raiders(fight).skip((long) number * PARTY).limit(PARTY);
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature(CHANNEL.getFirst());
        }

        private static boolean areAt(Stream<Player> players, Location place) {
            return players.allMatch(player -> player.isInsideRadius2D(place, 300));
        }

        private static void destroy(RecordedFight fight, InstanceWorld run, int tumors) {
            fight.act(() -> run.getAliveNpcs(TUMOR).stream()
                    .filter(Npc::isSpawned)
                    .limit(tumors)
                    .toList()
                    .forEach(tumor -> strike(fight, tumor, 1)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void strike(RecordedFight fight, Npc npc, double partOfItsLife) {
            npc.reduceCurrentHp((npc.getMaxHp() * partOfItsLife) + 1, leader(fight), null);
        }

        private static Stream<Npc> hounds(InstanceWorld run) {
            return run.getAliveNpcs(HOUND).stream();
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }
    }

    /** The four battles of quest 693, each won by a party of two. */
    @Nested
    @Order(3)
    class BattlesAgainstTheMountedTroops {
        private static final int EDRIC = 32_527;
        private static final int MACHINE = 18_703;
        private static final int[] TROOPS =
                IntStream.rangeClosed(18_783, 18_790).toArray();
        private static final int[] DOORS = {12_240_001, 12_240_002};
        private static final String QUEST = "Q00693_DefeatingDragonkinRemnants";
        private static final List<String> PARTY = List.of("leader", "member");
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "chamberlains, 123, 18786, 12",
            "soldiers, 124, 18786, 18",
            "warriors, 125, 18785, 18",
            "greatWarriors, 126, 18783, 19"
        })
        void party_shouldWinTheBattle_onceADay(String troop, int template, int doorman, int fighters) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    PARTY.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    gather(fight, PARTY);
                    players(fight)
                            .forEach(player -> ScriptManager.getInstance()
                                    .getScript(QUEST)
                                    .newQuestState(player)
                                    .startQuest());
                    choose(fight, troop);
                    run[0] = InstanceManager.getInstance().getWorld(fight.creature("leader"));
                });
                try {
                    fight.require(
                            "both are in",
                            () -> (run[0].getTemplateId() == template)
                                    && players(fight)
                                            .allMatch(player -> player.getInstanceId() == run[0].getInstanceId()));
                    fight.require(
                            "the troop is there",
                            () -> run[0].getAliveNpcs(TROOPS).size() == fighters);
                    fight.require("the second hall is shut", () -> doors(run[0]).noneMatch(Door::isOpen));
                    slay(fight, run[0], doorman);
                    fight.require("the doorman held it", () -> doors(run[0]).allMatch(Door::isOpen));
                    slay(fight, run[0], MACHINE);
                    fight.require(
                            "nobody of the troop is left",
                            () -> run[0].getAliveNpcs(TROOPS).isEmpty());
                    fight.require(
                            "both have won",
                            () -> players(fight)
                                    .allMatch(player ->
                                            player.getQuestState(QUEST).getInt("won") == 1));

                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> players(fight).forEach(Player::onTeleported));
                    fight.require(
                            "five minutes later both are outside",
                            () -> players(fight).allMatch(player -> player.getInstanceId() == 0));
                    fight.act(() -> choose(fight, troop));
                    fight.require(
                            "nobody fights again on the same day",
                            () -> players(fight).allMatch(player -> player.getInstanceId() == 0));
                } finally {
                    fight.act(() -> players(fight).forEach(player -> {
                        InstanceManager.getInstance().destroyInstance(player.getInstanceId());
                        InstanceManager.getInstance().deleteInstanceTime(player, template);
                        forget(player);
                    }));
                }
            }));
        }

        private void choose(RecordedFight fight, String troop) {
            click("MountedTroop", troop, new Npc(NpcData.getInstance().getTemplate(EDRIC)), fight.creature("leader"));
            players(fight).forEach(Player::onTeleported);
        }

        private static Stream<Player> players(RecordedFight fight) {
            return PARTY.stream().map(fight::creature);
        }

        private static Stream<Door> doors(InstanceWorld run) {
            return IntStream.of(DOORS)
                    .mapToObj(id -> InstanceManager.getInstance()
                            .getInstance(run.getInstanceId())
                            .getDoor(id));
        }

        private static void slay(RecordedFight fight, InstanceWorld run, int npcId) {
            fight.act(() -> {
                final Npc npc = run.getAliveNpcs(npcId).getFirst();
                npc.reduceCurrentHp(npc.getMaxHp() + 1, fight.<Player>creature("leader"), null);
            });
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }
    }

    /** The real scripts, monsters and places; time is played. */
    @Nested
    @Order(3)
    class DefencesOfTheSeedOfInfinity {
        private static final Rectangle WALL = new Rectangle(5_200, 4_700, 50, 600);

        /** Nobody fights. The player stands far from every monster, or unseen among them. */
        @ParameterizedTest
        @CsvSource({
            // The first of them leave after three minutes, the way and the seed take less than a minute.
            "HallOfErosionDefence, 32537, -183290, 209100, -11948, 180, 260",
            "HallOfErosionDefence, 32537, -179600, 209100, -11948, 180, 260",
            // The twentieth leaves after 20 seconds and 19 minutes.
            "HeartInfinityDefence, 32539, -179303, 213090, -15504, 1160, 1260",
            "HeartInfinityDefence, 32539, -179500, 207500, -15504, 1160, 1260"
        })
        void defence_shouldBeLost_whenNobodyDefends(
                String name, int gatekeeper, int x, int y, int z, int earliest, int latest) {
            final int[] lostAfter = {-1};
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] run = new int[1];
                fight.act(() -> {
                    final Player player = fight.player("player", PlayerClass.WARRIOR, 0);
                    player.setAccessLevel(100);
                    player.setInvul(true);
                    player.setInvisible(true);
                    talk(name, new Npc(NpcData.getInstance().getTemplate(gatekeeper)), player);
                    run[0] = player.getInstanceId();
                    player.teleToLocation(x, y, z);
                    player.onTeleported();
                });
                fight.requireWaysAroundWalls(() -> InstanceManager.getInstance().getInstance(run[0]).getNpcs().stream()
                        .filter(Attackable.class::isInstance)
                        .map(Attackable.class::cast)
                        .filter(Attackable::isSleepless)
                        .toList());
                for (int second = 1; (second <= latest) && (lostAfter[0] < 0); second++) {
                    fight.play(Duration.ofSeconds(1));
                    final int now = second;
                    fight.act(() -> {
                        final boolean over = InstanceManager.getInstance()
                                .getInstance(run[0])
                                .getNpcs()
                                .isEmpty();
                        if (over && (now > 30)) {
                            lostAfter[0] = now;
                        }
                    });
                }
                fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0]));
            }));

            assertThat(lostAfter[0]).isBetween(earliest, latest);
        }

        @Test
        void sleepless_shouldGoAroundAWall_whereNobodyIsNear() {
            assertThat(farthestAside(new Ground(5_000, 5_000, 0, List.of(WALL)), 0, walker -> {}))
                    .isGreaterThan(250);
        }

        /** It has selected itself for that, and it always sees itself. */
        @Test
        void sleepless_shouldGoAroundAWall_upASlopeAfterItHasBuffedItself() {
            assertThat(farthestAside(
                            new Ground(5_000, 5_000, 0, List.of(WALL), 25),
                            25 * Ground.RISE,
                            walker -> walker.setTarget(walker)))
                    .isGreaterThan(250);
        }

        /** The way is searched beside the loop; a second click comes before the answer to the first one. */
        @Test
        void player_shouldGoAroundAWall_toTheLastPlaceItHasClicked() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] farthest = new int[1];
                fight.playOn(new Ground(5_000, 5_000, 0, List.of(WALL)));
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.teleToLocation(5_000, 5_000, 0);
                    hero.onTeleported();
                });
                fight.requireWaysAroundWalls(() -> List.of(fight.<Player>creature("hero")));

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hero.getAI().setIntentionMoveTo(new Location(5_600, 5_200, 0));
                    hero.getAI().setIntentionMoveTo(new Location(5_500, 5_000, 0));
                    assertThat(hero.isMoving()).as("before the answer").isFalse();
                });
                for (int step = 0; step < 100; step++) {
                    fight.play(Duration.ofMillis(100));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        farthest[0] = Math.max(farthest[0], Math.abs(hero.getY() - 5_000));
                    });
                }

                fight.act(() -> assertThat(
                                fight.<Player>creature("hero").calculateDistance2D(new Location(5_500, 5_000, 0)))
                        .isLessThan(20));
                assertThat(farthest[0]).as("aside, around the wall").isGreaterThan(250);
            }));
        }

        /** How far it has gone from the straight line to a place behind the wall. */
        private int farthestAside(Ground ground, int goalHeight, Consumer<Attackable> before) {
            final int monster = 20_148;
            final int[] aside = new int[1];
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Attackable[] walker = new Attackable[1];
                fight.playOn(ground);
                fight.act(() -> {
                    walker[0] = Quest.addSpawn(monster, 5_000, 5_000, 0, 0, false, 0)
                            .asAttackable();
                    walker[0].setSleepless(true);
                    walker[0].setCanReturnToSpawnPoint(false);
                    before.accept(walker[0]);
                    walker[0].getAI().setIntentionMoveTo(new Location(5_500, 5_000, goalHeight));
                });
                fight.requireWaysAroundWalls(() -> List.of(walker[0]));
                fight.playUntil(() -> {
                    aside[0] = Math.max(aside[0], Math.abs(walker[0].getY() - 5_000));
                    return walker[0].isInsideRadius2D(5_500, 5_000, 0, 30);
                });
                fight.act(walker[0]::deleteMe);
            }));
            return aside[0];
        }
    }

    /** Each of the four halls once: who stands there, and who comes later. */
    @Nested
    @Order(3)
    class HallsOfTheSeedOfInfinity {
        private static final int MOUTH_OF_EKIMUS = 32_537;
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        private static final int TUMOR_OF_A_ROOM = 18_704;
        private static final int DESTROYED_TUMOR_OF_A_ROOM = 32_531;
        private static final List<Map<Integer, Long>> ROOMS = List.of(
                Map.of(22_509, 3L, 22_510, 2L, TUMOR_OF_A_ROOM, 1L),
                Map.of(22_509, 1L, 22_510, 3L, 22_511, 2L, TUMOR_OF_A_ROOM, 1L),
                Map.of(22_509, 1L, 22_510, 2L, 22_511, 2L, 22_512, 3L, TUMOR_OF_A_ROOM, 1L),
                Map.of(22_511, 2L, 22_512, 2L, 22_513, 2L, 22_514, 3L, TUMOR_OF_A_ROOM, 1L),
                Map.of(22_512, 3L, 22_513, 2L, 22_514, 3L, 22_515, 2L, TUMOR_OF_A_ROOM, 1L));
        private static final int KLODEKUS = 25_665;
        private static final int KLANIKUS = 25_666;
        private static final int TEPIOS = 32_530;
        private static final int FIRST_CHEST = 13_777;

        private static final Map<Integer, Long> UNDEAD =
                Map.of(22_516, 10L, 22_520, 10L, 22_522, 8L, 22_524, 6L, 22_526, 12L, 22_532, 11L);
        private static final int TUMOR = 18_708;
        private static final int DESTROYED_TUMOR = 32_535;
        private static final int WARD = 18_668;
        private static final int SYMBOL_OF_COHEMENES = 18_780;
        private static final int COFFIN_AFTER_A_TUMOR = 18_710;
        private static final int COFFIN_BEFORE_A_TUMOR = 18_709;
        private static final int COFFIN_OF_THE_HALL = 18_711;
        private static final int WARD_OF_THE_DEFENCE = 18_667;
        private static final int SEED_OF_LIFE = 32_541;
        private static final int COHEMENES = 25_634;
        private static final int RAVENOUS_SOUL_DEVOURER = 25_636;

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "attack, 115, Q00694_BreakThroughTheHallOfSuffering",
            "defence, 116, Q00695_DefendTheHallOfSuffering"
        })
        void party_shouldClearTheHallOfSuffering_andBringDownBothTwins(String side, int template, String quest) {
            final Consumer<RecordedFight> enter = fight -> {
                final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                final Player mate = fight.player("mate", PlayerClass.WARLORD, 80, 0);
                hero.setParty(new Party(hero, PartyDistributionType.FINDERS_KEEPERS));
                mate.joinParty(hero.getParty());
                for (Player player : List.of(hero, mate)) {
                    ScriptManager.getInstance()
                            .getScript(quest)
                            .newQuestState(player)
                            .startQuest();
                }
                click("HallOfSuffering", side, mouthOfEkimus(), hero);
                mate.onTeleported();
            };
            inTheHall(template, enter, (fight, run) -> {
                fight.require(
                        "the mate is there too",
                        () -> fight.<Player>creature("mate").getInstanceId() == run.getInstanceId());
                for (int room = 0; room < ROOMS.size(); room++) {
                    final Map<Integer, Long> expected = new HashMap<>(ROOMS.get(room));
                    if (room > 0) {
                        expected.put(DESTROYED_TUMOR_OF_A_ROOM, (long) room);
                    }
                    requireInside(fight, run, expected);
                    fight.act(() -> run.getAliveNpcs(Monster.class).forEach(npc -> strikeDown(fight, npc)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                }
                requireInside(
                        fight, run, Map.of(KLODEKUS, 1L, KLANIKUS, 1L, DESTROYED_TUMOR_OF_A_ROOM, (long) ROOMS.size()));

                bringDownTheTwins(fight, run);
                fight.act(() -> talk(quest, run.getNpc(TEPIOS), hero(fight)));
                fight.require(
                        "each has the chest of a fast run",
                        () -> Stream.of("hero", "mate")
                                .map(fight::<Player>creature)
                                .allMatch(player -> player.getInventory().getInventoryItemCount(FIRST_CHEST, -1) == 1));
            });
        }

        private static void bringDownTheTwins(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> {
                hero(fight).teleToLocation(run.getNpc(KLODEKUS).getLocation(), run.getInstanceId(), 0);
                hero(fight).onTeleported();
                run.getNpcs(KLODEKUS, KLANIKUS).forEach(twin -> twin.reduceCurrentHp(1, hero(fight), null));
            });
            fight.play(Duration.ofSeconds(1));
            fight.act(() -> strikeDown(fight, run.getNpc(KLODEKUS)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
            fight.require("one twin lies there", () -> run.getNpc(KLODEKUS).isDead());
            fight.play(Duration.ofSeconds(20));
            fight.require("and gets up", () -> !run.getNpc(KLODEKUS).isDead());
            fight.require("nobody has won yet", () -> run.getNpc(TEPIOS) == null);

            // The other one is spared for a while, and a minute after the first blow guards would come.
            fight.play(Duration.ofSeconds(23));
            fight.act(() -> strikeDown(fight, run.getNpc(KLANIKUS)));
            fight.play(Duration.ofSeconds(1));
            fight.require("the other falls", () -> run.getNpc(KLANIKUS).isDead());
            fight.act(() -> strikeDown(fight, run.getNpc(KLODEKUS)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
            requireInside(fight, run, Map.of(TEPIOS, 1L, DESTROYED_TUMOR_OF_A_ROOM, (long) ROOMS.size()));
        }

        @Test
        void hallOfErosion_shouldHoldTumorsAndCohemenes_whenItIsAttacked() {
            inTheHall(119, enterHallOfErosion("HallOfErosionAttack"), (fight, run) -> {
                requireInside(fight, run, with(UNDEAD, Map.of(SYMBOL_OF_COHEMENES, 4L, WARD, 12L, TUMOR, 4L)));
                fight.act(() -> run.getAliveNpcs(TUMOR).forEach(tumor -> strikeDown(fight, tumor)));
                fight.play(Duration.ofSeconds(30));
                requireInside(
                        fight,
                        run,
                        with(
                                UNDEAD,
                                Map.of(
                                        SYMBOL_OF_COHEMENES,
                                        4L,
                                        WARD,
                                        12L,
                                        DESTROYED_TUMOR,
                                        4L,
                                        COFFIN_AFTER_A_TUMOR,
                                        16L,
                                        COHEMENES,
                                        1L)));
            });
        }

        @Test
        void hallOfErosion_shouldHoldSeedsAndTumors_whenItIsDefended() {
            inTheHall(120, enterHallOfErosion("HallOfErosionDefence"), (fight, run) -> {
                final Map<Integer, Long> always = with(
                        UNDEAD, Map.of(WARD_OF_THE_DEFENCE, 3L, WARD, 4L, COFFIN_OF_THE_HALL, 5L, SEED_OF_LIFE, 4L));
                requireInside(fight, run, with(always, Map.of(DESTROYED_TUMOR, 4L)));
                fight.play(Duration.ofSeconds(2));
                requireInside(fight, run, with(always, Map.of(DESTROYED_TUMOR, 4L, COFFIN_BEFORE_A_TUMOR, 16L)));
                fight.play(Duration.ofMinutes(3));
                requireInside(fight, run, with(always, Map.of(TUMOR, 4L)));
                fight.act(() -> run.getAliveNpcs(TUMOR).forEach(tumor -> strikeDown(fight, tumor)));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                requireInside(fight, run, with(always, Map.of(DESTROYED_TUMOR, 4L, RAVENOUS_SOUL_DEVOURER, 1L)));
            });
        }

        /** As a game master, who needs no channel, and whom nobody sees. */
        private Consumer<RecordedFight> enterHallOfErosion(String script) {
            return fight -> {
                final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                hero.setAccessLevel(100);
                hero.setInvisible(true);
                talk(script, mouthOfEkimus(), hero);
            };
        }

        private void inTheHall(
                int template, Consumer<RecordedFight> enter, BiConsumer<RecordedFight, InstanceWorld> visit) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    enter.accept(fight);
                    hero(fight).setInvul(true);
                    hero(fight).onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                });
                try {
                    fight.require("the hall is open", () -> run[0].getTemplateId() == template);
                    visit.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        Stream.of("hero", "mate")
                                .map(fight::<Player>creature)
                                .filter(Objects::nonNull)
                                .forEach(HighFiveServerTest::forget);
                    });
                }
            }));
        }

        private static Npc mouthOfEkimus() {
            return new Npc(NpcData.getInstance().getTemplate(MOUTH_OF_EKIMUS));
        }

        private static void strikeDown(RecordedFight fight, Npc npc) {
            npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null);
        }

        private static Map<Integer, Long> with(Map<Integer, Long> some, Map<Integer, Long> others) {
            final Map<Integer, Long> all = new HashMap<>(some);
            all.putAll(others);
            return all;
        }

        /** So many of each kind live there, and nobody else. */
        private static void requireInside(RecordedFight fight, InstanceWorld run, Map<Integer, Long> expected) {
            fight.act(() -> assertThat(run.getAliveNpcs().stream()
                            .filter(Npc::isSpawned)
                            .collect(Collectors.groupingBy(Npc::getId, Collectors.counting())))
                    .containsExactlyInAnyOrderEntriesOf(expected));
        }
    }

    @Nested
    @Order(3)
    class OpenSeedOfInfinity {
        private static List<Integer> inside() {
            return onLoop(() -> World.getVisibleObjects().stream()
                    .filter(Npc.class::isInstance)
                    .filter(npc -> (npc.getInstanceId() == 0) && (npc.getZ() < -9_000))
                    .filter(npc -> (npc.getX() > -188_714) && (npc.getX() < -171_874))
                    .filter(npc -> (npc.getY() > 204_665) && (npc.getY() < 220_348))
                    .map(npc -> npc.getId())
                    .toList());
        }

        private static void stage(int stage) {
            onLoop(() -> {
                new SeedOfInfinity().begin(stage);
                return stage;
            });
        }

        /** 116 energy seeds, 22 stabilized seeds and the tumor in their middle. */
        @Test
        void npcs_shouldStandInTheSeed_whileItIsOpen() {
            final int before = inside().size();

            stage(3);
            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(inside()).hasSize(before + 139));
            stage(1);

            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(inside()).hasSize(before));
        }
    }

    /** A command channel of four parties goes through the fortress once, from Alenos to the way out. */
    @Nested
    @Order(3)
    class RunsOfTheSeedOfDestruction {
        private static final int TEMPLATE = 110;
        private static final int MOVING_DEVICE = 32_601;
        private static final int OBELISK = 18_776;
        private static final int GREAT_DEVICE = 18_777;
        private static final int DEVICE_OF_THE_THRONE = 18_778;
        private static final int PORTAL = 18_696;
        private static final int TIAT = 29_163;
        private static final int BODYGUARD = 29_162;
        private static final int[] KINDS_OF_THE_ENTRANCE = {22_541, 22_550, 22_551, 22_552, 22_596};
        private static final Location SQUARE = new Location(-245_802, 220_528, -12_104);
        private static final Location BEFORE_THE_THRONE = new Location(-251_450, 212_500, -12_020);
        private static final Location BEHIND_ITS_DOOR = new Location(-250_940, 211_668, -11_950);
        private static final Location BEFORE_TIAT = new Location(-250_400, 208_200, -11_960);
        private static final int PARTY = 9;
        private static final List<String> CHANNEL = IntStream.range(0, 4 * PARTY)
                .mapToObj(number -> "raider" + number)
                .toList();
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);
        private static final Duration STEP = Duration.ofMillis(100);
        /** From one pass to the next: a crowd has its share of each such interval, as on a server. */
        private static final Duration INTERVAL = Duration.ofMillis(10);

        private static final Duration LONGEST_PASS = Duration.ofMillis(50);

        /** What one run has shown so far. */
        private static final class Watched {
            private final Map<String, Duration> longestPasses = new LinkedHashMap<>();
            private final Set<Integer> known = new HashSet<>();
            /** Who has come since the last question, also those who are gone again. */
            private int newcomers;
        }

        /** Another program may take the time of one run, hardly of the same stage in both. */
        @Test
        void channel_shouldSlayTiat_whileNoPassOfTheWorldTakesTooLong() {
            final Map<String, Duration> passes = goThrough();
            goThrough().forEach((stage, longest) -> passes.merge(stage, longest, ObjectUtils::min));

            assertThat(passes)
                    .allSatisfy((stage, longest) ->
                            assertThat(longest).as("the longest pass: " + stage).isLessThan(LONGEST_PASS));
        }

        private Map<String, Duration> goThrough() {
            final Watched watched = new Watched();
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final SeedState[] seed = new SeedState[1];
                fight.act(() -> {
                    seed[0] = GraciaSeeds.of(GraciaSeed.DESTRUCTION);
                    CHANNEL.forEach(name ->
                            fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true));
                    final CommandChannel channel = new CommandChannel(gather(fight, CHANNEL.subList(0, PARTY)));
                    IntStream.of(PARTY, 2 * PARTY, 3 * PARTY)
                            .mapToObj(first -> gather(fight, CHANNEL.subList(first, first + PARTY)))
                            .forEach(other -> channel.addParty(other.getParty()));
                });
                try {
                    play(fight, watched, "the entry", Duration.ofSeconds(1), () -> {
                        askAlenos(leader(fight));
                        run[0] = InstanceManager.getInstance().getWorld(leader(fight));
                    });
                    fight.require(
                            "everybody is in",
                            () -> raiders(fight).allMatch(raider -> raider.getInstanceId() == run[0].getInstanceId()));
                    fightToTheThrone(fight, run[0], watched);
                    slayTiat(fight, run[0], watched);
                    fight.require(
                            "the kill counts for the seed",
                            () -> GraciaSeeds.of(GraciaSeed.DESTRUCTION).kills() == seed[0].kills() + 1);
                    leave(fight, run[0], watched);
                } finally {
                    fight.act(() -> {
                        GraciaSeeds.set(GraciaSeed.DESTRUCTION, seed[0]);
                        raiders(fight).forEach(raider -> {
                            InstanceManager.getInstance().destroyInstance(raider.getInstanceId());
                            InstanceManager.getInstance().deleteInstanceTime(raider, TEMPLATE);
                            forget(raider);
                        });
                    });
                }
            }));
            return watched.longestPasses;
        }

        private void fightToTheThrone(RecordedFight fight, InstanceWorld run, Watched watched) {
            requireNewcomers(watched, 38);
            slayAll(fight, run, watched, "the square", KINDS_OF_THE_ENTRANCE);
            requireNewcomers(watched, 60);
            fight.require("the square is open", () -> isOpen(run, 12_240_001));
            clickTheMovingDevice(fight, run, watched, "the moving device");
            fight.require(
                    "it leads everybody to the square",
                    () -> raiders(fight).allMatch(raider -> raider.isInsideRadius2D(SQUARE, 300)));
            play(
                    fight,
                    watched,
                    "a blow at the Obelisk",
                    Duration.ofSeconds(1),
                    () -> strike(fight, run.getNpc(OBELISK), 0.1));
            requireNewcomers(watched, 57);
            fight.require("the corridors are shut", () -> !isOpen(run, 12_240_003));
            slayAll(fight, run, watched, "the corridors", OBELISK);
            requireNewcomers(watched, 196 + 26);
            fight.require("the corridors are open", () -> isOpen(run, 12_240_003));
            slayAll(fight, run, watched, "the fortress", GREAT_DEVICE);
            requireNewcomers(watched, 235);
            fight.require("the fortress is open", () -> isOpen(run, 12_240_027));
            slayAll(fight, run, watched, "the throne", DEVICE_OF_THE_THRONE);
            fight.require("the throne is open", () -> isOpen(run, 12_240_031));
        }

        private void slayTiat(RecordedFight fight, InstanceWorld run, Watched watched) {
            bringEverybody(fight, run, BEFORE_THE_THRONE);
            play(fight, watched, "before Tiat", Duration.ofSeconds(56), () -> {
                leader(fight).setXYZ(BEHIND_ITS_DOOR);
                leader(fight).revalidateZone(true);
            });
            requireNewcomers(watched, 49);
            bringEverybody(fight, run, BEFORE_TIAT);
            play(
                    fight,
                    watched,
                    "Tiat is wounded",
                    Duration.ofSeconds(31),
                    () -> strike(fight, run.getNpc(TIAT), 0.51));
            fight.require(
                    "she opens more portals", () -> run.getAliveNpcs(PORTAL).size() == 6);
            play(
                    fight,
                    watched,
                    "a bodyguard falls",
                    UNTIL_A_DEATH_IS_TOLD,
                    () -> strike(fight, run.getNpc(BODYGUARD), 1));
            fight.require(
                    "the bodyguard is back", () -> run.getAliveNpcs(BODYGUARD).size() == 4);
            play(fight, watched, "Tiat falls", UNTIL_A_DEATH_IS_TOLD, () -> strike(fight, run.getNpc(TIAT), 1));
            fight.require(
                    "only the way out is left",
                    () -> run.getNpcs().stream().map(Npc::getId).toList().equals(List.of(MOVING_DEVICE)));
        }

        private void leave(RecordedFight fight, InstanceWorld run, Watched watched) {
            clickTheMovingDevice(fight, run, watched, "the way out");
            play(fight, watched, "the way out", Duration.ofMinutes(2), () -> {});
            fight.require("everybody is outside", () -> raiders(fight).allMatch(raider -> raider.getInstanceId() == 0));
            fight.require(
                    "and the fortress is closed",
                    () -> InstanceManager.getInstance().getInstance(run.getInstanceId()) == null);
            fight.act(() -> askAlenos(leader(fight)));
            fight.require(
                    "nobody comes again before the next reset",
                    () -> leader(fight).getInstanceId() == 0);
        }

        private void clickTheMovingDevice(RecordedFight fight, InstanceWorld run, Watched watched, String stage) {
            raiders(fight)
                    .forEach(raider -> play(
                            fight,
                            watched,
                            stage,
                            STEP,
                            () -> talk("SeedOfDestruction", run.getNpc(MOVING_DEVICE), raider)));
        }

        /** One by one: how long the fight itself takes is not the question here. */
        private void slayAll(RecordedFight fight, InstanceWorld run, Watched watched, String stage, int... npcIds) {
            final List<Npc> standing = new ArrayList<>();
            fight.act(() -> standing.addAll(run.getAliveNpcs(npcIds)));
            standing.forEach(npc -> play(fight, watched, stage, STEP, () -> strike(fight, npc, 1)));
            play(fight, watched, stage, UNTIL_A_DEATH_IS_TOLD, () -> {});
        }

        private static void strike(RecordedFight fight, Npc npc, double partOfItsLife) {
            npc.reduceCurrentHp((npc.getMaxHp() * partOfItsLife) + 1, leader(fight), null);
        }

        private static void requireNewcomers(Watched watched, int expected) {
            assertThat(watched.newcomers).as("newcomers").isEqualTo(expected);
            watched.newcomers = 0;
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return InstanceManager.getInstance()
                    .getInstance(run.getInstanceId())
                    .getDoor(door)
                    .isOpen();
        }

        /** Begins with this piece, and remembers the longest pass. */
        private void play(RecordedFight fight, Watched watched, String stage, Duration time, Runnable piece) {
            watch(watched, stage, () -> fight.act(piece));
            for (long step = 0; step < time.dividedBy(STEP); step++) {
                for (long pass = 0; pass < STEP.dividedBy(INTERVAL); pass++) {
                    watch(watched, stage, () -> fight.play(INTERVAL, INTERVAL));
                }
                fight.act(() -> {
                    raiders(fight).filter(Player::isTeleporting).forEach(Player::onTeleported);
                    lookAround(fight, watched);
                });
            }
        }

        private static void watch(Watched watched, String stage, Runnable pass) {
            final long begin = System.nanoTime();
            pass.run();
            watched.longestPasses.merge(stage, Duration.ofNanos(System.nanoTime() - begin), ObjectUtils::max);
        }

        private static void lookAround(RecordedFight fight, Watched watched) {
            final InstanceWorld run = InstanceManager.getInstance().getWorld(leader(fight));
            if (run != null) {
                run.getNpcs().stream()
                        .filter(npc -> watched.known.add(npc.getObjectId()))
                        .forEach(_ -> watched.newcomers++);
            }
        }

        /** Nobody asks how long that takes: here they come all at once. */
        private static void bringEverybody(RecordedFight fight, InstanceWorld run, Location place) {
            fight.act(() -> raiders(fight).forEach(raider -> {
                raider.teleToLocation(place, run.getInstanceId(), 0);
                raider.onTeleported();
            }));
            fight.play(Duration.ofSeconds(3));
        }

        private static Stream<Player> raiders(RecordedFight fight) {
            return CHANNEL.stream().map(fight::creature);
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature(CHANNEL.getFirst());
        }
    }

    /** Monsters choose no door: it is the players and their summons who break the shields. */
    @Nested
    @Order(3)
    class ShieldsOfTheSeedOfDestruction {
        private static final int SHIELD = 12_240_005;
        /** Behind the first, it covers the other half of the passage. */
        private static final int SECOND_SHIELD = 12_240_006;

        private static final int OBELISK = 18_776;
        private static final int[] KINDS_OF_THE_ENTRANCE = {22_541, 22_550, 22_551, 22_552, 22_596};
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        private static final int MONSTER = 20_148;
        private static final int KAT = 14_111;
        private static final int DUAL_SWORDS = 2_516;
        /** The way beside the second shield. */
        private static final int WAY = 217_990;

        private static final int FLOOR = -12_400;
        private static final int BEFORE_THE_SHIELD = -241_050;
        private static final int BEHIND_IT = -241_190;
        private static final Duration SOME_SWINGS = Duration.ofSeconds(10);
        /** The passage and nothing else leads from one side to the other. */
        private static final Ground CORRIDOR = new Ground(
                BEFORE_THE_SHIELD,
                WAY,
                FLOOR,
                List.of(
                        new Rectangle(-241_140, 196_608, 50, 217_964 - 196_608),
                        new Rectangle(-241_140, 218_246, 50, 229_376 - 218_246)));

        private Door enter(Player player) {
            enterAlone(player);
            return shield(player, SHIELD);
        }

        private static Door shield(Player player, int id) {
            return InstanceManager.getInstance()
                    .getInstance(player.getInstanceId())
                    .getDoor(id);
        }

        /** The shields can be struck from then on. Nobody else is in the fortress afterwards. */
        private static void comeToTheCorridors(RecordedFight fight) {
            final Player hero = fight.creature("hero");
            fight.act(() -> hero.setInvul(true));
            slay(fight, KINDS_OF_THE_ENTRANCE);
            slay(fight, OBELISK);
            fight.act(() -> {
                InstanceManager.getInstance().getInstance(hero.getInstanceId()).removeNpcs();
                hero.setInvul(false);
            });
        }

        private static void slay(RecordedFight fight, int... npcIds) {
            final Player hero = fight.creature("hero");
            fight.act(() -> InstanceManager.getInstance()
                    .getWorld(hero)
                    .getAliveNpcs(npcIds)
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero, null)));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static boolean isWhole(Door shield) {
            return !shield.isDead() && (shield.getCurrentHp() == shield.getMaxHp()) && bars(shield);
        }

        private static boolean bars(Door shield) {
            return DoorData.getInstance()
                    .checkIfDoorsBetween(
                            BEFORE_THE_SHIELD,
                            WAY,
                            FLOOR + 20,
                            BEHIND_IT,
                            WAY,
                            FLOOR + 20,
                            shield.getInstanceId(),
                            false);
        }

        private static void strike(RecordedFight fight, String shield) {
            // The first click takes the target, the second one strikes it.
            fight.send("hero", "1f <%s> 00000000 00000000 00000000 00".formatted(shield));
            fight.play(Duration.ofSeconds(1));
            fight.send("hero", "1f <%s> 00000000 00000000 00000000 00".formatted(shield));
        }

        @Test
        void shield_shouldKeepAMonsterFromThePlayers_untilTheyAndTheirSummonHaveBrokenIt() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                // Of the hero, of the other run, of the hero's next run.
                final Door[] shield = new Door[3];
                final Door[] second = new Door[1];
                final double[] hp = new double[1];
                final List<Integer> runs = new ArrayList<>();
                fight.playOn(CORRIDOR);
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    final Player neighbour = fight.player("neighbour", PlayerClass.WARRIOR, 100);
                    fight.equip(hero, DUAL_SWORDS);
                    shield[0] = enter(hero);
                    shield[1] = enter(neighbour);
                    fight.name("shield", shield[0]);
                    runs.addAll(List.of(hero.getInstanceId(), neighbour.getInstanceId()));
                });
                try {
                    comeToTheCorridors(fight);
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.teleToLocation(BEFORE_THE_SHIELD, WAY, FLOOR);
                        hero.onTeleported();
                        final Attackable monster = Quest.addSpawn(
                                        MONSTER, BEHIND_IT, WAY, FLOOR, 0, false, 0, false, hero.getInstanceId())
                                .asAttackable();
                        monster.addDamageHate(hero, 0, 100_000);
                        monster.getAI().setIntentionAttack(hero);
                    });
                    fight.play(SOME_SWINGS);
                    fight.require("the monster has not reached the hero", () -> isUnhurt(fight));
                    fight.require("nobody has struck the shield", () -> isWhole(shield[0]));

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.teleToLocation(-241_075, 218_100, FLOOR);
                        hero.onTeleported();
                    });
                    strike(fight, "shield");
                    fight.play(SOME_SWINGS);
                    fight.require("the hero has hurt the shield", () -> {
                        hp[0] = shield[0].getCurrentHp();
                        return !shield[0].isDead() && (hp[0] < shield[0].getMaxHp());
                    });

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.abortAttack();
                        hero.getAI().setIntentionIdle();
                        final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), hero);
                        kat.setLifeTime((int) Duration.ofHours(1).toMillis());
                        hero.setPet(kat);
                        Health.fillHpMp(kat);
                        fight.place("kat", kat, 0);
                        kat.setInstanceId(hero.getInstanceId());
                        kat.teleToLocation(hero.getX(), hero.getY(), hero.getZ());
                        hp[0] = shield[0].getCurrentHp();
                        kat.getAI().setIntentionAttack(shield[0]);
                    });
                    fight.play(SOME_SWINGS);
                    fight.require("the summon has hurt it too", () -> shield[0].getCurrentHp() < hp[0]);

                    fight.require("the monster has not reached the hero in the fight", () -> isUnhurt(fight));

                    // Its 10,000 HP would take minutes. The summon breaks the first one, the hero the second.
                    fight.act(() -> Health.setHp(shield[0], 1));
                    fight.playUntil(shield[0]::isDead);
                    fight.require("half of the way is open", () -> !bars(shield[0]));
                    fight.require("the shield of the other run is whole", () -> isWhole(shield[1]));
                    fight.act(() -> {
                        second[0] = shield(fight.creature("hero"), SECOND_SHIELD);
                        fight.name("second", second[0]);
                        Health.setHp(second[0], 1);
                    });
                    strike(fight, "second");
                    fight.playUntil(second[0]::isDead);
                    fight.playUntil(() -> !isUnhurt(fight));

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        InstanceManager.getInstance().destroyInstance(runs.getFirst());
                        hero.onTeleported();
                        shield[2] = enter(hero);
                        runs.add(hero.getInstanceId());
                    });
                    fight.require(
                            "the next run is another one",
                            () -> runs.stream().distinct().count() == 3);
                    fight.require("its shield is whole", () -> isWhole(shield[2]));
                } finally {
                    fight.act(() -> runs.forEach(InstanceManager.getInstance()::destroyInstance));
                }
            }));
        }

        private static boolean isUnhurt(RecordedFight fight) {
            final Player hero = fight.creature("hero");
            return hero.getCurrentHp() == hero.getMaxHp();
        }
    }
}
