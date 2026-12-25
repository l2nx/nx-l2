/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Zones, regions, doors and who is in them. */
abstract class WorldScenes extends HighFiveServerTest {
    /** The next scene has a loop of its own, on which nothing of this one can end. */
    @Nested
    @Order(3)
    class AfterAScene {
        private static final int SYMBOL_MAKER_OF_GIRAN = 31_049;
        private static final int INCREASE_RAGE_MIGHT = 4_317;

        @Test
        void inhabitantOfTheWorld_shouldKeepNoEffectOfTheScene_andItsRegionSleep() {
            onLoop(() -> {
                final Npc inhabitant = World.getNpc(SYMBOL_MAKER_OF_GIRAN);
                RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> {
                        fight.player("hero", PlayerClass.MAGE, 1).teleToLocation(inhabitant.getLocation(), 0, 0);
                        fight.<Player>creature("hero").onTeleported();
                        SkillData.getInstance().getSkill(INCREASE_RAGE_MIGHT, 1).applyEffects(inhabitant, inhabitant);
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.act(() -> {
                        assertThat(inhabitant.isAffectedBySkill(INCREASE_RAGE_MIGHT))
                                .isTrue();
                        assertThat(inhabitant.getWorldRegion().isActive()).isTrue();
                    });
                });

                assertThat(inhabitant.isAffectedBySkill(INCREASE_RAGE_MIGHT)).isFalse();
                assertThat(inhabitant.getWorldRegion().isActive()).isFalse();
                return null;
            });
        }
    }

    /** Ninety seconds after the last player has left, a monster stops thinking, but the world goes on for it. */
    @Nested
    @Order(3)
    class AsleepRegion {
        private static final int GREYCLAW_KUTUS = 25_001;
        private static final int KNORIKS = 22_857;
        private static final String PATROL_OF_KNORIKS = "knoriks_06";
        private static final int CURSE_OF_DESTRUCTION = 4_361;
        private static final int FAR_AWAY = 60_000;
        private static final Duration UNTIL_ALL_SLEEP = Duration.ofSeconds(95);

        @Test
        void raidBoss_shouldBeAtHomeHealingAndFreeOfDebuffs_afterThePlayersLeftIt() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final double[] hp = new double[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 900);
                    final NpcTemplate template = NpcData.getInstance().getTemplate(GREYCLAW_KUTUS);
                    final RaidBoss boss = fight.place("boss", new RaidBoss(template), 1);
                    boss.setSpawn(spawnAt(GREYCLAW_KUTUS, boss.getLocation()));
                    boss.setXYZ(800, 1, 0);
                    Health.setHp(boss, boss.getMaxHp() / 2.0);
                    SkillData.getInstance().getSkill(CURSE_OF_DESTRUCTION, 1).applyEffects(hero, boss);
                    assertThat(boss.isAffectedBySkill(CURSE_OF_DESTRUCTION)).isTrue();

                    hero.setXYZ(FAR_AWAY, 1, 0);
                });
                fight.play(UNTIL_ALL_SLEEP);

                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    assertThat(boss.getWorldRegion().areNeighborsActive()).isFalse();
                    assertThat(boss.calculateDistance2D(1, 1, 0))
                            .isLessThan(GameSettings.MONSTER.get().leash().drift());
                    hp[0] = boss.getCurrentHp();
                });
                fight.play(Duration.ofSeconds(30));

                fight.act(() -> {
                    assertThat(fight.creature("boss").getCurrentHp()).isGreaterThan(hp[0]);
                    fight.creature("hero").setXYZ(900, 1, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    assertThat(boss.getWorldRegion().areNeighborsActive()).isTrue();
                    assertThat(boss.isAffectedBySkill(CURSE_OF_DESTRUCTION)).isFalse();
                });
            }));
        }

        @Test
        void patrol_shouldGoOnWalking_afterThePlayersLeftIt() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Location[] before = new Location[1];
                fight.act(() -> {
                    final Npc knoriks = fight.monster("knoriks", KNORIKS, 1);
                    knoriks.setXYZ(146_901, 116_472, -3_703);
                    knoriks.setSpawn(spawnAt(KNORIKS, knoriks.getLocation()));
                    fight.player("hero", PlayerClass.MAGE, 1).setXYZ(146_901, 115_000, -3_703);
                    WalkingManager.getInstance().startMoving(knoriks, PATROL_OF_KNORIKS);
                });
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> fight.creature("hero").setXYZ(FAR_AWAY, 1, 0));
                fight.play(UNTIL_ALL_SLEEP.plusSeconds(10));

                fight.act(() -> {
                    final Creature knoriks = fight.creature("knoriks");
                    assertThat(knoriks.getWorldRegion().areNeighborsActive()).isFalse();
                    // As the movement of the server does for everybody on the way; a scene has none.
                    knoriks.updatePosition();
                    before[0] = new Location(knoriks);
                });
                fight.play(Duration.ofSeconds(10));

                fight.act(() -> {
                    final Creature knoriks = fight.creature("knoriks");
                    knoriks.updatePosition();
                    assertThat(knoriks.calculateDistance2D(before[0])).isGreaterThan(100);
                });
            }));
        }

        private static Spawn spawnAt(int npcId, ILocational place) {
            try {
                final Spawn spawn = new Spawn(npcId);
                spawn.setXYZ(place);
                return spawn;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Nobody looks different for the sake of a border, so a click would go by the answer from before. */
    @Nested
    class BorderOfAZone {
        private static final int KAT = 14_111;

        private record Crossing(Consumer<Pair> before, Consumer<Pair> happens) {}

        private record Pair(Player hero, Player rival) {
            private List<Player> both() {
                return List.of(hero, rival);
            }
        }

        static Map<String, Crossing> crossings() {
            final Consumer<Pair> flag = pair -> PvpFlag.set(pair.rival, 1);
            final Map<String, Crossing> crossings = new LinkedHashMap<>();
            crossings.put("both into an arena", new Crossing(_ -> {}, pair -> cross(pair.both(), ZoneId.PVP, true)));
            crossings.put(
                    "one out of the arena",
                    new Crossing(
                            pair -> cross(pair.both(), ZoneId.PVP, true),
                            pair -> cross(List.of(pair.hero), ZoneId.PVP, false)));
            for (ZoneId peace : List.of(ZoneId.PEACE, ZoneId.NO_PVP)) {
                crossings.put(
                        "who has a flag into " + peace,
                        new Crossing(flag, pair -> cross(List.of(pair.rival), peace, true)));
                crossings.put(
                        "who sees one with a flag into " + peace,
                        new Crossing(flag, pair -> cross(List.of(pair.hero), peace, true)));
                crossings.put(
                        "who has a flag out of " + peace,
                        new Crossing(
                                flag.andThen(pair -> cross(List.of(pair.rival), peace, true)),
                                pair -> cross(List.of(pair.rival), peace, false)));
            }
            crossings.put(
                    "the arena becomes the zone of a siege around two of one clan",
                    new Crossing(
                            pair -> {
                                clanOf(pair);
                                cross(pair.both(), ZoneId.PVP, true);
                            },
                            pair -> cross(pair.both(), ZoneId.SIEGE, true)));
            return crossings;
        }

        static Stream<Arguments> names() {
            return crossings().keySet().stream().map(Arguments::of);
        }

        private static void cross(List<Player> players, ZoneId zone, boolean inside) {
            players.forEach(player -> player.setInsideZone(zone, inside));
        }

        private static void clanOf(Pair pair) {
            final Clan clan = new Clan(pair.hero.getObjectId(), EntityIds.next(), "Mates");
            clan.addClanMember(pair.hero, 0);
            clan.setLeader(clan.getClanMember(pair.hero.getObjectId()));
            clan.addClanMember(pair.rival, 0);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("names")
        void clients_shouldKnowWhomAClickAttacks(String name) {
            final Crossing crossing = crossings().get(name);
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Pair[] pair = new Pair[1];
                fight.act(() -> pair[0] = new Pair(
                        fight.player("hero", PlayerClass.WARRIOR, 1), fight.player("rival", PlayerClass.WARRIOR, 40)));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> crossing.before.accept(pair[0]));
                fight.play(Duration.ofSeconds(1));
                final List<Boolean> before = new ArrayList<>();
                fight.act(() -> {
                    // Whatever the scene has begun with, both know it now.
                    pair[0].both().forEach(RelationUpdates::tellChanged);
                    before.addAll(answers(pair[0]));
                });

                fight.act(() -> crossing.happens.accept(pair[0]));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(answers(pair[0]))
                            .as("somebody may attack another one")
                            .isNotEqualTo(before);
                    assertThat(isKnown(pair[0].hero, pair[0].rival))
                            .as("to the hero")
                            .isTrue();
                    assertThat(isKnown(pair[0].rival, pair[0].hero))
                            .as("to the rival")
                            .isTrue();
                });
            }));
        }

        /** The summon stands where it stands: in peace it is safe, whatever a click on its master does. */
        @ParameterizedTest(name = "{0}")
        @EnumSource(names = {"PEACE", "NO_PVP"})
        void clients_shouldKnowWhetherAClickAttacksASummon_whenItCrossesAlone(ZoneId peace) {
            withASummon((fight, pair, summon) -> {
                fight.act(() -> summon.setInsideZone(peace, true));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair.rival, summon, false));

                fight.act(() -> summon.setInsideZone(peace, false));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair.rival, summon, true));
            });
        }

        @Test
        void clients_shouldKnowThatASummonIsSafe_whenItsMasterIsShownAnew() {
            withASummon((fight, pair, summon) -> {
                fight.act(() -> summon.setInsideZone(ZoneId.PEACE, true));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> Karma.set(pair.hero, 1_000));
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(isKnown(pair.rival, pair.hero)).as("the master").isTrue();
                    assertThatItIsKnown(pair.rival, summon, false);
                });
            });
        }

        private interface SceneWithASummon {
            void play(RecordedFight fight, Pair pair, Servitor summon);
        }

        private void withASummon(SceneWithASummon scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Pair[] pair = new Pair[1];
                final Servitor[] summon = new Servitor[1];
                fight.act(() -> {
                    pair[0] = new Pair(
                            fight.player("hero", PlayerClass.WARRIOR, 1),
                            fight.player("rival", PlayerClass.WARRIOR, 40));
                    summon[0] = new Servitor(NpcData.getInstance().getTemplate(KAT), pair[0].hero);
                    summon[0].setLifeTime((int) Duration.ofHours(1).toMillis());
                    Health.fillHpMp(summon[0]);
                    pair[0].hero.setPet(summon[0]);
                    fight.place("kat", summon[0], 20);
                    PvpFlag.set(pair[0].hero, 1);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThatItIsKnown(pair[0].rival, summon[0], true));

                scene.play(fight, pair[0], summon[0]);
            }));
        }

        private static void assertThatItIsKnown(Player viewer, Servitor summon, boolean attackable) {
            assertThat(Hostility.attacksOnClick(viewer, summon))
                    .as("a click attacks the summon")
                    .isEqualTo(attackable);
            assertThat(isKnown(viewer, summon)).as("the client knows").isTrue();
        }

        private static List<Boolean> answers(Pair pair) {
            return List.of(
                    Hostility.attacksOnClick(pair.hero, pair.rival), Hostility.attacksOnClick(pair.rival, pair.hero));
        }

        private static boolean isKnown(Player viewer, Playable shown) {
            return !viewer.clientView()
                    .learnRelation(
                            shown, Relations.of(shown.controller(), viewer), Hostility.attacksOnClick(viewer, shown));
        }
    }

    /** Whom a leader brings by the data comes back by the data, on a started server with its real files. */
    @Nested
    @Order(3)
    class MinionBornAgain {
        private static final ServerValue LEVEL_OF_HELLBOUND = ServerValue.named("HellboundEngine", "level");
        private static final int PASSAGEWAY_CAPTAIN = 22_370;
        private static final int PASSAGEWAY_GUARD = 22_371;
        private static final Duration GUARD_RETURNS = Duration.ofMinutes(2);
        /** Far from the recorded fights, which see every monster around them. */
        private static final Location PLACE = new Location(-172_000, 40_000, 0);

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "a raid with the usual six minutes, 25001, 25002, 360",
            "a raid with a time of its own, 29040, 29041, 30",
            "an ordinary leader, 22370, 22371, 120",
            "sooner than the body of the former is gone, 22163, 22165, 1",
            "another time by the setting, 22423, 22424, 30"
        })
        void minion_shouldComeBackOnce_afterItsTime(String what, int leaderId, int minionId, int seconds) {
            withTheLeader(leaderId, (fight, leader) -> {
                final long all = ask(fight, () -> standing(leader, minionId));
                fight.act(() -> fell(leader, minionId));
                fight.play(Duration.ofSeconds(seconds).minusMillis(500));
                fight.require("not before its time", () -> standing(leader, minionId) == (all - 1));
                fight.play(Duration.ofSeconds(1));
                fight.require("then it is back", () -> standing(leader, minionId) == all);
                fight.require(
                        "and its leader knows of no other",
                        () -> leader.getMinionList().getSpawnedMinions().stream()
                                .noneMatch(Monster::isDead));
                fight.play(Duration.ofSeconds(seconds).multipliedBy(2).plusSeconds(10));
                fight.require("once", () -> standing(leader, minionId) == all);
            });
        }

        @Test
        void minion_shouldNeverComeBack_whenTheDataSayNothing() {
            final int watchman = 22_320;
            final int slave = 22_322;
            whileTheIslandHasSlaves(() -> withTheLeader(watchman, (fight, leader) -> {
                fight.act(() -> fell(leader, slave));
                fight.play(Duration.ofMinutes(30));
                fight.require("its place stays empty", () -> standing(leader, slave) == 0);
            }));
        }

        @Test
        void leader_shouldHaveNoMoreMinionsThanTheDataSay_whenItReturnsBeforeAFallenOne() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                fight.act(() -> {
                    letItReturn(leader, 30);
                    fell(leader, PASSAGEWAY_GUARD);
                    leader.doDie(null);
                });
                fight.play(Duration.ofMinutes(1));
                fight.require(
                        "it returns with four", () -> !leader.isDead() && (standing(leader, PASSAGEWAY_GUARD) == 4));
                fight.play(GUARD_RETURNS);
                fight.require("and no fifth follows", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
            });
        }

        /** The slaves of a watchman run away when it is slain, and leave the world alive. */
        @Test
        void leader_shouldReturnWithItsMinions_whenTheFormerHaveLeftAlive() {
            final int watchman = 22_320;
            final int slave = 22_322;
            whileTheIslandHasSlaves(() -> withTheLeader(watchman, (fight, leader) -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    letItReturn(leader, 60);
                    leader.reduceCurrentHp(leader.getMaxHp() + 1, hero, null);
                });
                fight.play(Duration.ofSeconds(30));
                fight.require("they are free", () -> standing(leader, slave) == 0);
                fight.play(Duration.ofMinutes(1));
                fight.require("the next one has its own", () -> !leader.isDead() && (standing(leader, slave) == 1));
            }));
        }

        @Test
        void minion_shouldNotBeReplaced_whenItIsRaised() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                final Monster fallen = ask(fight, () -> {
                    final Monster minion =
                            minions(leader, PASSAGEWAY_GUARD).findFirst().orElseThrow();
                    minion.doDie(null);
                    return minion;
                });
                fight.play(Duration.ofSeconds(3));
                fight.act(() -> {
                    DecayTaskManager.getInstance().cancel(fallen);
                    fallen.doRevive();
                });
                fight.require("the leader has it again", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
                fight.play(GUARD_RETURNS);
                fight.require("and nobody in its place", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
                fight.act(() -> fallen.doDie(null));
                fight.play(GUARD_RETURNS.plusSeconds(1));
                fight.require("it falls again, and one comes back", () -> standing(leader, PASSAGEWAY_GUARD) == 4);
            });
        }

        /** The data say six minutes for her guards, her script knows better. */
        @Test
        void royalGuard_shouldComeBackAfterTheTimeOfTheScript() {
            final int queenAnt = 29_001;
            final int royalGuard = 29_005;
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    World.getVisibleObjects().stream()
                            .filter(object -> object.getId() == queenAnt)
                            .toList()
                            .forEach(queen -> ((Monster) queen).deleteMe());
                    callTheBoss("QueenAnt", "queen_unlock");
                });
                final Monster queen = ask(fight, () -> World.getNpc(queenAnt).asMonster());
                final long all = ask(fight, () -> standing(queen, royalGuard));
                fight.act(() -> fell(queen, royalGuard));
                fight.play(Duration.ofSeconds(279));
                fight.require("not before 280 seconds", () -> standing(queen, royalGuard) == (all - 1));
                fight.play(Duration.ofSeconds(42));
                fight.require("within 320", () -> standing(queen, royalGuard) == all);
                fight.play(Duration.ofMinutes(2));
                fight.require("and once", () -> standing(queen, royalGuard) == all);
            }));
        }

        @Test
        void minion_shouldNotComeBack_toADeadLeader() {
            withTheLeader(PASSAGEWAY_CAPTAIN, (fight, leader) -> {
                fight.act(() -> {
                    fell(leader, PASSAGEWAY_GUARD);
                    leader.doDie(null);
                    fell(leader, PASSAGEWAY_GUARD);
                });
                fight.play(GUARD_RETURNS.plusSeconds(5));
                fight.require("two are left of four", () -> standing(leader, PASSAGEWAY_GUARD) == 2);
            });
        }

        @Test
        void minion_shouldNotComeBack_afterTheInstanceIsClosed() {
            final int[] instance = new int[1];
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    instance[0] = InstanceManager.getInstance()
                            .createDynamicInstance(0)
                            .getId();
                    final Monster leader = Quest.addSpawn(
                                    PASSAGEWAY_CAPTAIN,
                                    PLACE.getX(),
                                    PLACE.getY(),
                                    PLACE.getZ(),
                                    0,
                                    false,
                                    0,
                                    false,
                                    instance[0])
                            .asMonster();
                    fell(leader, PASSAGEWAY_GUARD);
                    InstanceManager.getInstance().destroyInstance(instance[0]);
                });
                fight.play(GUARD_RETURNS.plusSeconds(5));
                fight.require(
                        "nobody stands where the instance was",
                        () -> World.getVisibleObjects().stream()
                                .filter(object -> object.getId() == PASSAGEWAY_GUARD)
                                .noneMatch(guard -> (guard.getInstanceId() == instance[0])
                                        || ((Npc) guard).isInsideRadius2D(PLACE, 1_000)));
            }));
        }

        /** It goes for whom its leader hates most, and is not paid for the blows its leader took. */
        @Test
        void minion_shouldTakeTheHateOfItsLeader_withoutTheDamage() {
            final int highPriest = 22_163;
            final int layperson = 22_165;
            withTheLeader(highPriest, (fight, leader) -> {
                fight.act(() -> {
                    final Monster hitter = fight.monster("hitter", 40);
                    final Monster taunter = fight.monster("taunter", 80);
                    List.of(leader, hitter, taunter).forEach(monster -> monster.disableCoreAI(true));
                    List.of(hitter, taunter).forEach(monster -> monster.teleToLocation(PLACE, 0, 0));
                    fell(leader, layperson);
                    leader.addDamageHate(hitter, 900, 10);
                    leader.addDamageHate(taunter, 1, 50);
                });
                final Set<Monster> former =
                        ask(fight, () -> Set.copyOf(minions(leader, layperson).toList()));
                fight.play(Duration.ofMillis(1_100));
                fight.act(() -> {
                    final Monster minion = minions(leader, layperson)
                            .filter(each -> !former.contains(each))
                            .findFirst()
                            .orElseThrow();
                    final Creature hitter = fight.creature("hitter");
                    final Creature taunter = fight.creature("taunter");
                    assertThat(List.of(
                                    minion.getAggroInfo(hitter).getHate(),
                                    minion.getAggroInfo(taunter).getHate()))
                            .containsExactly(10L, 50L);
                    assertThat(List.of(
                                    minion.getAggroInfo(hitter).getDamage(),
                                    minion.getAggroInfo(taunter).getDamage()))
                            .containsOnly(0L);
                    assertThat(minion.getMostHated()).isSameAs(taunter);
                });
            });
        }

        /** The island alone: its inhabitants stay as they are. */
        private void whileTheIslandHasSlaves(Runnable scene) {
            final long before = onLoop(LEVEL_OF_HELLBOUND::get);
            setLevel(1);
            try {
                scene.run();
            } finally {
                setLevel(before);
            }
        }

        private static void setLevel(long level) {
            onLoop(() -> {
                LEVEL_OF_HELLBOUND.set(level);
                return null;
            });
        }

        private void withTheLeader(int leaderId, BiConsumer<RecordedFight, Monster> life) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Monster leader = ask(
                        fight, () -> Quest.addSpawn(leaderId, PLACE, false, 0).asMonster());
                try {
                    life.accept(fight, leader);
                } finally {
                    fight.act(() -> {
                        leader.getSpawn().stopRespawn();
                        leader.deleteMe();
                    });
                    // Until the bodies are gone.
                    fight.play(Duration.ofSeconds(10));
                }
            }));
        }

        private static <T> T ask(RecordedFight fight, Supplier<T> question) {
            final List<T> answer = new ArrayList<>(1);
            fight.act(() -> answer.add(question.get()));
            return answer.getFirst();
        }

        private static void letItReturn(Monster leader, int seconds) {
            leader.getSpawn().setAmount(1);
            leader.getSpawn().setRespawnDelay(seconds);
            leader.getSpawn().startRespawn();
        }

        private static void fell(Monster leader, int minionId) {
            minions(leader, minionId).findFirst().orElseThrow().doDie(null);
        }

        private static long standing(Monster leader, int minionId) {
            return minions(leader, minionId).count();
        }

        private static Stream<Monster> minions(Monster leader, int minionId) {
            return leader.getMinionList().getSpawnedMinions().stream()
                    .filter(minion -> minion.isSpawned() && !minion.isDead() && (minion.getId() == minionId));
        }
    }

    /** Each of these zones ends 45 units before a line of the zone grid, or nearer. */
    @Nested
    @Order(3)
    class ZoneThatEndsAtAGridLine {
        private static final int ADEN = 5;

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "WATER, -245744, 163885, -4000, -245744, 163830",
            "SIEGE, 151593, 45, 0, 151593, -10",
            "PEACE, 32813, -50427, 0, 32758, -50427"
        })
        void step_shouldEndTheZone_whenItCrossesTheLine(ZoneId zone, int x, int y, int z, int nextX, int nextY) {
            final SiegeZone aden = onLoop(() -> ZoneManager.getInstance().getZoneByResidenceId(ADEN, SiegeZone.class));
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    aden.setActive(true);
                    final Player walker = fight.player("walker", PlayerClass.WARRIOR, 1);
                    walker.setXYZ(x, y, z);
                    walker.revalidateZone(true);
                    assertThat(walker.isInsideZone(zone)).isTrue();
                    walker.moveToLocation(nextX, nextY, z, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    final Player walker = fight.creature("walker");
                    // As the movement of the server does; a scene has none.
                    walker.updatePosition();
                    aden.setActive(false);
                    assertThat(walker.getX()).isEqualTo(nextX);
                    assertThat(walker.getY()).isEqualTo(nextY);
                    assertThat(walker.isInsideZone(zone)).isFalse();
                });
            }));
        }
    }
}
