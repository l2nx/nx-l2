/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBossData;
import app.l2nx.highfive.raidboss.GrandBossManager;
import app.l2nx.highfive.raidboss.GrandBossSpawn;
import app.l2nx.highfive.raidboss.RaidBossPointsManager;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.script.ServerValue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.util.ReflectionTestUtils;

/** Bosses and what their deaths leave. */
abstract class RaidScenes extends HighFiveServerTest {
    /** Baium is woken twice: left alone he turns to stone again, and slain he is one another week. */
    @Nested
    @Order(3)
    class AwakeningsOfBaium {
        private static final String SCRIPT = "Baium";
        private static final int BAIUM = 29_020;
        private static final int STONE = 29_025;
        private static final int ARCHANGEL = 29_021;
        private static final int VORTEX = 31_862;
        private static final int CUBE = 31_842;
        private static final int BLOODED_FABRIC = 4_295;
        private static final int ASLEEP = 0;
        private static final int FIGHTING = 2;
        private static final int DEAD = 3;
        private static final Location ON_THE_ROOF = new Location(114_077, 15_882, 10_078);
        private static final Location BEFORE_BAIUM = new Location(115_910, 17_337, 10_105);
        private static final List<String> RAID = List.of("hero", "mate");
        /** The tremor, the gestures, the first victim, and the angels. */
        private static final Duration AWAKENING = Duration.ofSeconds(28);

        @Test
        void raid_shouldFindHimAsleepAgain_whetherItLeavesHimOrSlaysHim() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    putToSleep();
                    for (String name : List.of("hero", "mate", "late")) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                        player.teleToLocation(World.getNpc(VORTEX).getLocation(), 0, 0);
                        player.onTeleported();
                    }
                });
                try {
                    fight.act(() -> enter(fight, "hero"));
                    fight.require(
                            "nobody gets in for nothing", () -> !hero(fight).isInsideRadius2D(ON_THE_ROOF, 300));
                    wake(fight);
                    fight.act(() -> {
                        fight.give(fight.creature("late"), BLOODED_FABRIC, 1);
                        enter(fight, "late");
                    });
                    fight.require("who is late keeps the fabric", () -> count(fight, "late") == 1);

                    fight.play(Duration.ofMinutes(32));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes him for half an hour, and he is stone again",
                            () -> (status() == ASLEEP) && (standing(STONE) == 1) && (standing(BAIUM) == 0));
                    fight.require("without his angels", () -> standing(ARCHANGEL) == 0);
                    fight.require("and without the raid", () -> RAID.stream().noneMatch(name -> isInside(fight, name)));

                    wake(fight);
                    fight.act(() -> {
                        final Npc baium = World.getNpc(BAIUM);
                        baium.reduceCurrentHp(baium.getMaxHp() + 1, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(8));
                    fight.require("he is slain", () -> status() == DEAD);
                    fight.act(() -> {
                        enter(fight, "late");
                        click("EXIT", World.getNpc(CUBE), fight.creature("mate"));
                        arrive(fight);
                    });
                    fight.require("nobody comes after his death", () -> count(fight, "late") == 1);
                    fight.require("a cube leads out", () -> !isInside(fight, "mate"));
                    fight.require("who wants to go", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(15));
                    fight.act(() -> arrive(fight));
                    fight.require("after a quarter of an hour everybody is out", () -> !isInside(fight, "hero"));
                    fight.require("with the cube and the angels", () -> standing(CUBE) + standing(ARCHANGEL) == 0);
                    fight.require("and he does not stand there yet", () -> standing(STONE) == 0);

                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .baium()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().baium().respawnSpread()));
                    fight.require("until his time has come", () -> (status() == ASLEEP) && (standing(STONE) == 1));
                    fight.act(() -> enter(fight, "late"));
                    fight.require("for who has kept the fabric", () -> isInside(fight, "late"));
                } finally {
                    fight.act(() -> {
                        putToSleep();
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        @Test
        void angels_shouldStrikeBaium_whenNobodyElseIsNear() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    putToSleep();
                    for (String name : RAID) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                        player.teleToLocation(World.getNpc(VORTEX).getLocation(), 0, 0);
                        player.onTeleported();
                    }
                });
                try {
                    wake(fight);
                    fight.act(() -> {
                        RAID.forEach(name -> {
                            final Player player = fight.creature(name);
                            player.teleToLocation(World.getNpc(VORTEX).getLocation(), 0, 0);
                            player.onTeleported();
                        });
                        Health.fillHpMp(World.getNpc(BAIUM));
                    });
                    // He recovers fast, so the end of the time would not tell.
                    final boolean[] wounded = new boolean[1];
                    for (int second = 0; (second < 40) && !wounded[0]; second++) {
                        fight.play(Duration.ofSeconds(1));
                        fight.act(() -> wounded[0] = World.getNpc(BAIUM).getCurrentHp()
                                < World.getNpc(BAIUM).getMaxHp());
                    }
                    fight.require("they have gone to him and struck", () -> wounded[0]);
                } finally {
                    fight.act(() -> {
                        putToSleep();
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        /** Whatever another scene has left on the roof. */
        private void putToSleep() {
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                GrandBossManager.getInstance().getFight(BAIUM).respawn();
                ReflectionTestUtils.invokeMethod(newScript(SCRIPT), "giveUp");
                return;
            }
            old.cancelAllQuestTimers();
            old.onEvent("CLEAR_ZONE", null, null);
            old.onEvent("CLEAR_STATUS", null, null);
        }

        private void click(String event, Npc npc, Player player) {
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                context.getBean(Scripts.class).click(SCRIPT, event, player, npc);
            } else {
                old.onEvent(event, npc, player);
            }
        }

        private void wake(RecordedFight fight) {
            fight.act(() -> RAID.forEach(name -> {
                fight.give(fight.creature(name), BLOODED_FABRIC, 1);
                enter(fight, name);
            }));
            fight.require(
                    "the raid is on the roof",
                    () -> RAID.stream()
                            .allMatch(name -> fight.<Player>creature(name).isInsideRadius2D(ON_THE_ROOF, 300)));
            fight.require("for a fabric each", () -> RAID.stream().allMatch(name -> count(fight, name) == 0));
            fight.act(() -> click("WAKE_UP", World.getNpc(STONE), hero(fight)));
            fight.require(
                    "he wakes up", () -> (status() != ASLEEP) && (standing(BAIUM) == 1) && (standing(STONE) == 0));
            fight.play(Duration.ofSeconds(17));
            fight.act(() -> arrive(fight));
            fight.require("who woke him is taken before him", () -> hero(fight).isInsideRadius2D(BEFORE_BAIUM, 300));
            fight.play(AWAKENING.minusSeconds(17));
            fight.require("five angels come", () -> standing(ARCHANGEL) == 5);
            fight.play(Duration.ofSeconds(5));
            fight.require(
                    "and he fights",
                    () -> (status() == FIGHTING) && World.getNpc(BAIUM).isInCombat());
        }

        private void enter(RecordedFight fight, String name) {
            final Player player = fight.creature(name);
            click("ENTER", World.getNpc(VORTEX), player);
            player.onTeleported();
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getZ() > ON_THE_ROOF.getZ() - 500;
        }

        private static long count(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(BLOODED_FABRIC, -1);
        }

        private static long standing(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .count();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(BAIUM);
        }
    }

    @Nested
    @Order(2)
    class DeathOfABoss {
        private static final int BAIUM = 29_020;
        private static final int STONE_OF_BAIUM = 29_025;
        private static final int ARCHANGEL = 29_021;
        private static final int ORFEN = 29_014;
        private static final int DEAD = 3;
        /** Far less than the 30 seconds of the write-behind window. */
        private static final Duration AT_ONCE = Duration.ofSeconds(5);

        @Autowired
        JdbcClient jdbc;

        /** All of the datapack: a new one whose script does not record the death stands there again after a restart. */
        @Test
        void everyGrandBoss_shouldBeStoredAsDeadWithTheTimeOfItsReturn_whenAnNpcKilledIt() {
            final int alive = 0;
            final List<Integer> bosses = onLoop(() -> {
                final GrandBossManager stored = GrandBossManager.getInstance();
                final List<Integer> ids = GrandBossData.getInstance().getBosses().stream()
                        .map(GrandBossSpawn::npcId)
                        .toList();
                for (int id : ids) {
                    stored.getStatSet(id).set("respawn_time", 0);
                    stored.setStatus(id, alive);
                    final Location place = new Location(116_033, 17_447, 10_107);
                    Quest.addSpawn(id, place).doDie(Quest.addSpawn(ARCHANGEL, place));
                }
                return ids;
            });

            assertThat(bosses).isNotEmpty();
            await().atMost(AT_ONCE)
                    .untilAsserted(() -> assertThat(jdbc.sql("""
                                    SELECT npc_id FROM grand_boss_states
                                    WHERE status <> :alive AND respawn_at > now() + interval '1 hour'
                                    """)
                                    .param("alive", alive)
                                    .query(Integer.class)
                                    .list())
                            .containsAll(bosses));
        }

        /** Of the instance, its boss; an NPC gives the last hit, and the character has left the game before. */
        @ParameterizedTest(name = "{2}")
        @CsvSource({
            "136, 29047, Frintezza",
            "110, 29163, Tiat",
            "139, 29179, Freya",
            "144, 29180, Freya for the strong",
            "133, 29176, Zaken by day",
            "114, 29022, Zaken by night",
            "135, 29181, Zaken for the strong",
            "57, 18554, Kamaloka",
            "73, 25616, the small boss of a labyrinth",
            "73, 29129, the boss of a labyrinth",
            "131, 25694, Chamber of Delusion"
        })
        void bossOfARun_shouldLockItForWhoHasLeft_withItsDeath(int template, int bossId, String name) {
            final UUID characterId = insertCharacter(jdbc);
            final Player whoLeft = mock(Player.class);

            onLoop(() -> {
                when(whoLeft.getObjectId()).thenReturn(IdManager.getInstance().handleOf(characterId));
                final InstanceWorld run = new InstanceWorld();
                run.setInstance(InstanceManager.getInstance().createDynamicInstance(template));
                InstanceManager.getInstance().addWorld(run);
                run.addAllowed(whoLeft);
                final Location place = new Location(116_033, 17_447, 10_107);
                final Npc boss = Quest.addSpawn(
                        bossId, place.getX(), place.getY(), place.getZ(), 0, false, 0, false, run.getInstanceId());
                return boss.doDie(Quest.addSpawn(ARCHANGEL, place));
            });

            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(jdbc.sql("""
                                    SELECT instance_template_id FROM character_instance_times
                                    WHERE character_id = ? AND reenter_at > now()
                                    """)
                                    .param(characterId)
                                    .query(Integer.class)
                                    .list())
                            .containsExactly(template));
        }

        /** Its target is drawn from all it sees, but it goes on fighting whom it hates. */
        @Test
        void confusedMonster_shouldNotHurtABoss_unlessItHatesTheBossItself() {
            final int madness = 1_105;
            final Set<String> targets = new HashSet<>();
            final List<Boolean> hurt = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    fight.player("player", PlayerClass.WARRIOR, 1).setInvul(true);
                    fight.monster("monster", 20);
                    final GrandBoss boss = fight.place(
                            "boss", new GrandBoss(NpcData.getInstance().getTemplate(ORFEN)), 40);
                    Health.fillHpMp(boss);
                    boss.disableCoreAI(true);
                });
                hurt.add(isHurtWithin(fight, Duration.ofMinutes(2), monster -> {
                    SkillData.getInstance().getSkill(madness, 18).applyEffects(fight.creature("player"), monster);
                    // In the first pass it has seen nobody yet.
                    if (monster.getTarget() != null) {
                        targets.add(monster.getTarget().getName());
                    }
                }));
                hurt.add(isHurtWithin(fight, Duration.ofMinutes(2), monster -> {
                    monster.clearAggroList();
                    monster.addDamageHate(fight.creature("boss"), 1, 100);
                }));
            }));

            assertThat(targets).contains("Orfen");
            assertThat(hurt).as("confused, then hating the boss").containsExactly(false, true);
        }

        private static boolean isHurtWithin(RecordedFight fight, Duration time, Consumer<Monster> every) {
            final AtomicBoolean hurt = new AtomicBoolean();
            for (int second = 0; second < time.toSeconds(); second++) {
                fight.act(() -> every.accept(fight.creature("monster")));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature boss = fight.creature("boss");
                    if (boss.getCurrentHp() < boss.getMaxHp()) {
                        hurt.set(true);
                    }
                });
            }
            return hurt.get();
        }

        /** The script hears of the death itself: a kill by an NPC is no kill of a player. */
        @Test
        void baium_shouldBeStoredAsDeadWithTheTimeOfHisReturn_whenAnNpcKilledHim() {
            onLoop(() -> {
                final Location place = new Location(116_033, 17_447, 10_107);
                try (StatScenario scenario = new StatScenario("player", CombatScenes.StatCalculation.WARRIOR, 60, 0)) {
                    context.getBean(Scripts.class)
                            .click("Baium", "WAKE_UP", scenario.owner, Quest.addSpawn(STONE_OF_BAIUM, place));
                }
                return GrandBossManager.getInstance().getBoss(BAIUM).doDie(Quest.addSpawn(ARCHANGEL, place));
            });

            await().atMost(AT_ONCE)
                    .untilAsserted(() -> assertThat(
                                    jdbc.sql("""
                                    SELECT status, respawn_at > now() + interval '1 day' AS returns_later
                                    FROM grand_boss_states WHERE npc_id = :boss
                                    """).param("boss", BAIUM).query().listOfRows())
                            .singleElement()
                            .satisfies(row -> {
                                assertThat(row).containsEntry("status", DEAD);
                                assertThat(row).containsEntry("returns_later", true);
                            }));
        }
    }

    /** #675: whoever struck the last blow was thrown out of the lair, away from the drop and the cubes. */
    @Nested
    @Order(3)
    class DeathOfValakas {
        private static final int VALAKAS = 29_028;
        private static final int CUBE = 31_759;
        private static final int LAIR_ZONE = 12_010;
        private static final Location LAIR = new Location(212_852, -114_842, -1_632);
        private static final int ASLEEP = 0;
        private static final int FIGHTING = 2;

        @Test
        void valakas_shouldLeaveHisKillerInTheLair_whoSeesTheCubesThatLeadOut() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Npc[] valakas = new Npc[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    bosses().setStatus(VALAKAS, ASLEEP);
                    lair().allowPlayerEntry(hero, 30);
                    hero.setInvul(true);
                    hero.teleToLocation(LAIR.getX() + 300, LAIR.getY(), LAIR.getZ());
                    hero.onTeleported();
                    valakas[0] = Quest.addSpawn(VALAKAS, LAIR);
                    script().notifyEvent("VALAKAS_START_ENCOUNTER", valakas[0], null);
                });
                try {
                    fight.playUntil(() -> bosses().getStatus(VALAKAS) == FIGHTING);
                    fight.play(Duration.ofSeconds(3));
                    fight.act(() -> valakas[0].reduceCurrentHp(valakas[0].getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("Valakas is dead", valakas[0]::isDead);
                    fight.require("his killer is in the lair", () -> lair().isInsideZone(hero(fight)));
                    fight.play(Duration.ofSeconds(17));
                    fight.require(
                            "the killer sees cubes",
                            () -> World.getVisibleObjects(hero(fight), Npc.class).stream()
                                    .anyMatch(npc -> npc.getId() == CUBE));
                } finally {
                    fight.act(() -> {
                        script().cancelAllQuestTimers();
                        World.getVisibleObjects().stream()
                                .filter(object -> (object instanceof Npc npc) && (npc.getId() == CUBE))
                                .toList()
                                .forEach(cube -> ((Npc) cube).deleteMe());
                        valakas[0].deleteMe();
                        bosses().setStatus(VALAKAS, ASLEEP);
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static GrandBossManager bosses() {
            return GrandBossManager.getInstance();
        }

        private static BossZone lair() {
            return ZoneManager.getInstance().getZoneById(LAIR_ZONE, BossZone.class);
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("Valakas");
        }
    }

    /** Anais lights a furnace at each quarter of his health, and a ward of the grail comes out of it. */
    @Nested
    @Order(3)
    class FightsWithAnais {
        private static final int ANAIS = 25_701;
        private static final int FURNACE = 18_915;
        private static final int WARD = 18_929;
        private static final int BURNING = 1;
        private static final int BURNT_OUT = 2;
        private static final Location BETWEEN_THE_FURNACES = new Location(112_798, -76_800, -10);

        @Test
        void furnaces_shouldBeLitOneAfterAnother_andAgainInTheNextFight() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    npcs(ANAIS).forEach(Npc::deleteMe);
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 84, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(BETWEEN_THE_FURNACES, 0, 0);
                    hero.onTeleported();
                });
                try {
                    for (int time = 0; time < 2; time++) {
                        fight.act(() -> {
                            npcs(FURNACE).forEach(furnace -> furnace.setDisplayEffect(0));
                            Quest.addSpawn(ANAIS, BETWEEN_THE_FURNACES, false, 0);
                        });
                        fight.play(Duration.ofSeconds(1));
                        for (int quarter = 0; quarter < 4; quarter++) {
                            final int lit = quarter + 1;
                            final double left = 1 - (quarter * 0.25) - 0.01;
                            fight.act(() -> {
                                final Npc anais = npcs(ANAIS).findFirst().orElseThrow();
                                Health.setHp(anais, anais.getMaxHp() * left);
                                anais.reduceCurrentHp(1, hero(fight), null);
                            });
                            fight.play(Duration.ofSeconds(4));
                            fight.require("one more furnace burns", () -> furnaces(BURNING) == 1);
                            fight.require(
                                    "and a ward comes out of it",
                                    () -> npcs(WARD).count() == 1);
                            fight.play(Duration.ofSeconds(21));
                            fight.require(
                                    "the ward goes with its fire",
                                    () -> npcs(WARD).count() == 0);
                            fight.require("which does not burn again", () -> furnaces(BURNT_OUT) == lit);
                        }
                        fight.act(() -> npcs(ANAIS).forEach(Npc::deleteMe));
                    }
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static long furnaces(int display) {
            return npcs(FURNACE)
                    .filter(furnace -> furnace.getDisplayEffect() == display)
                    .count();
        }

        private static Stream<Npc> npcs(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }
    }

    /** Doctor Chaos: his golem goes when nobody fights it, and slain it keeps him away for days. */
    @Nested
    @Order(3)
    class RagesOfDoctorChaos {
        private static final int DOCTOR = 32_033;
        private static final int GOLEM = 25_512;
        private static final int CALM = 0;
        private static final Location FAR_AWAY = new Location(83_400, 147_943, -3_404);
        private static final Duration UNTIL_THE_GOLEM_STANDS = Duration.ofSeconds(18);

        @Test
        void doctor_shouldComeBack_whetherHisGolemIsLeftOrDestroyed() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    if (script() != null) {
                        script().cancelAllQuestTimers();
                    }
                    all(DOCTOR).forEach(Npc::deleteMe);
                    all(GOLEM).forEach(Npc::deleteMe);
                    callTheBoss("DrChaos", "reset_drchaos");
                    fight.player("hero", PlayerClass.WARLORD, 50, 0).setInvul(true);
                    go(fight, FAR_AWAY);
                });
                try {
                    fight.play(Duration.ofMinutes(2));
                    fight.require("nobody troubles him", () -> (status() == CALM) && (standing(DOCTOR) == 1));
                    anger(fight);
                    fight.act(() -> go(fight, FAR_AWAY));
                    fight.play(Duration.ofMinutes(32));
                    fight.require(
                            "nobody strikes the golem for half an hour, and he is himself again",
                            () -> (status() == CALM) && (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));
                    fight.play(Duration.ofMinutes(3));
                    fight.require("and stays alone", () -> (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));

                    anger(fight);
                    fight.act(() -> {
                        all(GOLEM).forEach(Npc::deleteMe);
                        restartTheBoss("DrChaos");
                    });
                    fight.require("after a restart of the server the golem still stands", () -> standing(GOLEM) == 1);
                    final Location[] stood = new Location[1];
                    fight.act(() -> {
                        stood[0] = new Location(one(GOLEM));
                        one(GOLEM)
                                .teleToLocation(
                                        new Location(stood[0].getX() + 11_000, stood[0].getY(), stood[0].getZ()), 0, 0);
                    });
                    fight.play(Duration.ofSeconds(11));
                    fight.require("and is fetched from afar", () -> one(GOLEM).isInsideRadius2D(stood[0], 1_000));
                    fight.act(() -> one(GOLEM).reduceCurrentHp(one(GOLEM).getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(8));
                    fight.require("the golem is destroyed", () -> (status() != CALM) && (standing(GOLEM) == 0));
                    fight.act(() -> go(fight, FAR_AWAY));
                    fight.play(Duration.ofMinutes(35));
                    fight.require("and he does not come in its place", () -> standing(DOCTOR) + standing(GOLEM) == 0);
                    fight.skip(Duration.ofHours(60));
                    fight.require(
                            "until his time has come",
                            () -> (status() == CALM) && (standing(DOCTOR) == 1) && (standing(GOLEM) == 0));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static void anger(RecordedFight fight) {
            fight.act(() -> go(fight, one(DOCTOR).getLocation()));
            fight.play(Duration.ofSeconds(20));
            fight.require("he bears a guest for a while", () -> status() == CALM);
            fight.play(Duration.ofSeconds(12));
            fight.require("but not for half a minute", () -> (status() != CALM) && (standing(GOLEM) == 0));
            fight.play(UNTIL_THE_GOLEM_STANDS);
            fight.require("his golem takes his place", () -> (standing(GOLEM) == 1) && (standing(DOCTOR) == 0));
        }

        private static void go(RecordedFight fight, Location to) {
            hero(fight).teleToLocation(to, 0, 0);
            hero(fight).onTeleported();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(GOLEM);
        }

        private static long standing(int id) {
            return all(id).count();
        }

        private static Npc one(int id) {
            return all(id).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private static Quest script() {
            return ScriptManager.getInstance().getScript("DrChaos");
        }
    }

    /** The points of a kill are those of the datapack. */
    @Nested
    @Order(3)
    class RaidPoints {
        private static final int GREYCLAW_KUTUS = 25_001;
        private static final Pattern NPC = Pattern.compile("<npc id=\"(\\d+)\".*?</npc>", Pattern.DOTALL);
        private static final Pattern POINTS = Pattern.compile("<acquire [^>]*raidPoints=\"(\\d+)");

        @Test
        void everyBoss_shouldGiveTheNumberOfItsData_andNothingWithoutOne() throws IOException {
            final Map<Integer, Integer> data = pointsOfTheDatapack();
            final List<NpcTemplate> bosses = NpcData.getInstance().getAllNpcOfClassType("RaidBoss", "GrandBoss");
            final Map<Integer, Integer> expected = bosses.stream()
                    .map(NpcTemplate::getId)
                    .filter(data::containsKey)
                    .collect(Collectors.toMap(Function.identity(), data::get));
            assertThat(expected).isNotEmpty().hasSizeLessThan(bosses.size());

            final Map<Integer, Integer> given = new HashMap<>();
            kill(
                    bosses,
                    fight -> List.of(fight.player("killer", PlayerClass.WARRIOR, 1)),
                    (_, points) -> given.putAll(points));

            assertThat(given).isEqualTo(expected);
        }

        @Test
        void everyMemberOfTheParty_shouldGetTheWholeNumber() throws IOException {
            final int whole = pointsOfTheDatapack().get(GREYCLAW_KUTUS);

            final Map<String, Map<Integer, Integer>> given = new HashMap<>();
            kill(
                    List.of(NpcData.getInstance().getTemplate(GREYCLAW_KUTUS)),
                    fight -> {
                        final Player killer = fight.player("killer", PlayerClass.WARRIOR, 1);
                        final Player member = fight.player("member", PlayerClass.MAGE, 20);
                        final Party party = new Party(killer, PartyDistributionType.FINDERS_KEEPERS);
                        killer.setParty(party);
                        member.joinParty(party);
                        return List.of(killer, member);
                    },
                    (player, points) -> given.put(player.getName(), points));

            assertThat(given)
                    .isEqualTo(
                            Map.of("killer", Map.of(GREYCLAW_KUTUS, whole), "member", Map.of(GREYCLAW_KUTUS, whole)));
        }

        /** The first of the players kills; the scripts and the respawn of the bosses hear nothing of it. */
        private void kill(
                List<NpcTemplate> bosses,
                Function<RecordedFight, List<Player>> players,
                BiConsumer<Player, Map<Integer, Integer>> points) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                try (MockedStatic<EventDispatcher> _ = mockStatic(EventDispatcher.class, RETURNS_MOCKS);
                        MockedStatic<RaidBossSpawnManager> _ = mockStatic(RaidBossSpawnManager.class, RETURNS_MOCKS)) {
                    fight.act(() -> {
                        final List<Player> party = players.apply(fight);
                        final RaidBossPointsManager manager = RaidBossPointsManager.getInstance();
                        try {
                            for (NpcTemplate template : bosses) {
                                final Monster boss =
                                        template.isType("RaidBoss") ? new RaidBoss(template) : new GrandBoss(template);
                                fight.place("boss " + template.getId(), boss, 40)
                                        .doDie(party.getFirst());
                            }
                            party.forEach(player -> points.accept(player, manager.getList(player)));
                        } finally {
                            // They are in no database, so their points must not be saved.
                            party.forEach(
                                    player -> manager.forgetCharacter(player.getObjectId(), player.getCharacterId()));
                        }
                    });
                }
            }));
        }

        private static Map<Integer, Integer> pointsOfTheDatapack() throws IOException {
            final Map<Integer, Integer> points = new HashMap<>();
            try (Stream<Path> files =
                    Files.walk(ServerConfig.DATAPACK_ROOT.toPath().resolve("data/stats/npcs"))) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                    NPC.matcher(Files.readString(file))
                            .results()
                            .forEach(npc -> POINTS.matcher(npc.group())
                                    .results()
                                    .forEach(number -> points.put(
                                            Integer.valueOf(npc.group(1)), Integer.valueOf(number.group(1)))));
                }
            }
            return points;
        }
    }

    /** Two raids: the first one wins, the second one leaves him alone. */
    @Nested
    @Order(3)
    class RaidsOfBeleth {
        private static final int BELETH = 29_118;
        private static final int FALSE_BELETH = 29_119;
        private static final int COFFIN = 32_470;
        private static final int RING = 10_314;
        private static final int CHAMBER = 12_018;
        private static final int ENTRANCE = 20_240_001;
        private static final int WAY_TO_THE_COFFIN = 20_240_002;
        private static final int CUBE = 32_376;
        private static final int ALIVE = 0;
        private static final int GATHERING = 1;
        private static final int FIGHTING = 2;
        private static final int DEAD = 3;
        private static final int WAVES = 5;

        @Test
        void beleth_shouldGiveOneRing_alsoAfterARestart_andOpenHisChamberToTheNextRaid() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                @SuppressWarnings("unchecked")
                final ChangedSetting<RaidBossSettings>[] alone = new ChangedSetting[1];
                fight.act(() -> {
                    alone[0] = ChangedSetting.of(GameSettings.RAID_BOSS, "beleth.min-players=1");
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    // Coming into the game begins it, and with it the timers of the player.
                    Lives.begin(hero);
                    hero.setParty(new Party(hero, PartyDistributionType.FINDERS_KEEPERS));
                    new CommandChannel(hero);
                    callTheBoss("Beleth", "BELETH_UNLOCK");
                });
                try {
                    enter(fight);
                    fight.require("the entrance is open while the raid gathers", () -> isOpen(ENTRANCE));
                    fight.play(Duration.ofMinutes(5).plusSeconds(20));
                    fight.require("the entrance is shut", () -> !isOpen(ENTRANCE));
                    fight.require("the player looks on", () -> hero(fight).isImmobilized());
                    fight.play(Duration.ofSeconds(70));
                    fight.require("the player may move", () -> !hero(fight).isImmobilized());
                    fight.require(
                            "and is as invulnerable as before the scene",
                            () -> hero(fight).isInvul());
                    for (int wave = 1; wave <= WAVES; wave++) {
                        final int now = wave;
                        fight.play(Duration.ofSeconds(62));
                        fight.require("wave %d of false Beleths".formatted(now), () -> count(FALSE_BELETH) == 32);
                        fight.require("the real one does not show himself yet", () -> count(BELETH) == 0);
                        fight.act(() -> strikeDown(fight, FALSE_BELETH));
                        fight.play(Duration.ofSeconds(8));
                        fight.require("they are gone after wave %d".formatted(now), () -> count(FALSE_BELETH) == 0);
                    }
                    fight.play(Duration.ofSeconds(62));
                    fight.require("the real one comes", () -> count(BELETH) == 1);
                    fight.act(() -> strikeDown(fight, BELETH));
                    fight.require("his death is recorded at once", () -> status() == DEAD);
                    fight.play(Duration.ofSeconds(40));
                    fight.require("the way to the coffin is open", () -> isOpen(WAY_TO_THE_COFFIN));
                    fight.require("the player may go there", () -> !hero(fight).isImmobilized());
                    fight.act(this::restart);
                    fight.require(
                            "the coffin stands there after a restart too",
                            () -> (count(COFFIN) == 1) && isOpen(WAY_TO_THE_COFFIN));
                    fight.act(() -> {
                        talkToTheCoffin(fight);
                        talkToTheCoffin(fight);
                    });
                    fight.require("there is one ring", () -> rings(fight) == 1);
                    fight.act(() -> {
                        restart();
                        talkToTheCoffin(fight);
                    });
                    fight.require("and no other after another restart", () -> rings(fight) == 1);

                    fight.act(() -> {
                        hero(fight).teleToLocation(TeleportWhereType.TOWN);
                        hero(fight).onTeleported();
                        callTheBoss("Beleth", "BELETH_UNLOCK");
                    });
                    fight.require("he is back and his entrance is open", () -> (status() == ALIVE) && isOpen(ENTRANCE));
                    enter(fight);
                    fight.require("the coffin of the last raid is gone", () -> count(COFFIN) == 0);
                    fight.play(Duration.ofMinutes(8));
                    fight.require("the second raid meets false Beleths", () -> count(FALSE_BELETH) == 32);
                    fight.act(() -> chamber().allowPlayerEntry(fight.player("away", PlayerClass.WARRIOR, 0), 30));
                    fight.require("whoever is let in but away may still come", () -> mayCome(fight));
                    fight.play(Duration.ofMinutes(17));
                    fight.require("nobody fights, so he is asleep again", () -> status() == ALIVE);
                    fight.require("nothing is left of the raid", () -> count(FALSE_BELETH) == 0);
                    fight.require("the players are out", () -> !chamber().isInsideZone(hero(fight)));
                    fight.require("the next raid may enter", () -> isOpen(ENTRANCE));
                    fight.require("and nobody of the last one is on its list", () -> !mayCome(fight));
                } finally {
                    fight.act(() -> {
                        GrandBossManager.getInstance().getFight(BELETH).abort();
                        chamber().getCharactersInside().stream()
                                .filter(Npc.class::isInstance)
                                .forEach(npc -> ((Npc) npc).deleteMe());
                        GrandBossManager.getInstance().setStatus(BELETH, ALIVE);
                        alone[0].close();
                        forget(hero(fight));
                    });
                }
            }));
        }

        private void enter(RecordedFight fight) {
            fight.act(() -> {
                final Npc cube = Quest.addSpawn(CUBE, hero(fight));
                context.getBean(Scripts.class).talk("Beleth", hero(fight), cube);
                hero(fight).onTeleported();
                cube.deleteMe();
            });
            fight.play(Duration.ofSeconds(1));
            fight.require(
                    "the raid gathers in the chamber",
                    () -> (status() == GATHERING) && chamber().isInsideZone(hero(fight)));
        }

        private static boolean mayCome(RecordedFight fight) {
            return chamber()
                    .getAllowedPlayers()
                    .contains(fight.<Player>creature("away").getCharacterId());
        }

        private void restart() {
            World.getNpc(COFFIN).deleteMe();
            Doors.close(DoorData.getInstance().getDoor(WAY_TO_THE_COFFIN));
            restartTheBoss("Beleth");
        }

        private static long rings(RecordedFight fight) {
            return hero(fight).getInventory().getInventoryItemCount(RING, -1);
        }

        private static void strikeDown(RecordedFight fight, int id) {
            World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .map(Npc.class::cast)
                    .toList()
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private void talkToTheCoffin(RecordedFight fight) {
            context.getBean(Scripts.class).talk("Beleth", hero(fight), World.getNpc(COFFIN));
        }

        private static long count(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .count();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(BELETH);
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static BossZone chamber() {
            return ZoneManager.getInstance().getZoneById(CHAMBER, BossZone.class);
        }
    }

    /** Antharas: a raid that only waits is put out, and one that slays him leaves its nest to the next one. */
    @Nested
    @Order(3)
    class RaidsOnAntharas {
        private static final int ANTHARAS = 29_068;
        private static final Set<Integer> MINIONS = Set.of(29_069, 29_190);
        private static final int HEART_OF_WARDING = 13_001;
        private static final int CUBE = 31_859;
        private static final int PORTAL_STONE = 3_865;
        private static final int NEST = 70_050;
        private static final Location IDLE = new Location(185_708, 114_298, -8_221);
        private static final List<String> RAID = List.of("hero", "mate");
        private static final Duration OPENING_SCENE = Duration.ofSeconds(30);

        @Test
        void nest_shouldBeReadyForTheNextRaid_whetherTheOneBeforeWaitedOrWon() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    // Another scene may have slain him; it does nothing when he lives.
                    bosses().getFight(ANTHARAS).respawn();
                    for (String name : List.of("hero", "mate", "late")) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                    }
                    final Party party = new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    fight.<Player>creature("mate").joinParty(party);
                });
                try {
                    fight.act(() -> enter(fight, "hero"));
                    fight.require("without a portal stone nobody enters", () -> !isInside(fight, "hero"));
                    fight.act(() -> {
                        fight.give(hero(fight), PORTAL_STONE, 1);
                        fight.give(fight.creature("late"), PORTAL_STONE, 1);
                        enter(fight, "mate");
                    });
                    fight.require("nor at the word of a member", () -> !isInside(fight, "mate"));

                    awaitHim(fight);
                    fight.act(() -> enter(fight, "late"));
                    fight.require("nobody enters during the fight", () -> !isInside(fight, "late"));
                    fight.play(Duration.ofMinutes(16));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes him for a quarter of an hour, and he goes back",
                            () -> (status() == BossStatus.ALIVE) && antharas().isInsideRadius2D(IDLE, 300));
                    fight.require("the raid is put out", () -> RAID.stream().noneMatch(name -> isInside(fight, name)));

                    awaitHim(fight);
                    fight.act(() -> antharas().reduceCurrentHp(1, hero(fight), null));
                    fight.play(Duration.ofMinutes(5));
                    fight.require("his minions come", () -> minions() >= 2);
                    fight.act(() -> antharas().reduceCurrentHp(antharas().getMaxHp() + 1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("he is slain", () -> status() == BossStatus.DEAD);
                    fight.require("and his minions are gone", () -> minions() == 0);
                    fight.act(() -> {
                        click("EXIT", fight.creature("mate"), World.getNpc(CUBE));
                        arrive(fight);
                        enter(fight, "late");
                    });
                    fight.require("a cube leads out", () -> !isInside(fight, "mate"));
                    fight.require("who wants to go", () -> isInside(fight, "hero"));
                    fight.require("and nobody in", () -> !isInside(fight, "late"));
                    fight.play(Duration.ofMinutes(15));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "after a quarter of an hour the nest is empty",
                            () -> !isInside(fight, "hero") && (World.getNpc(CUBE) == null));

                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .antharas()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().antharas().respawnSpread()));
                    fight.require(
                            "until his time has come",
                            () -> (status() == BossStatus.ALIVE) && antharas().isInsideRadius2D(IDLE, 300));
                    fight.act(() -> enter(fight, "late"));
                    fight.require("for the next raid", () -> isInside(fight, "late"));
                } finally {
                    fight.act(() -> {
                        fight.<Player>creature("late")
                                .teleToLocation(World.getNpc(HEART_OF_WARDING).getLocation());
                        bosses().setStatus(ANTHARAS, BossStatus.ALIVE.ordinal());
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        private void awaitHim(RecordedFight fight) {
            fight.act(() -> enter(fight, "hero"));
            fight.require("the leader takes the raid in", () -> RAID.stream().allMatch(name -> isInside(fight, name)));
            fight.require("before he comes", () -> status() == BossStatus.WAITING);
            fight.skip(GameSettings.RAID_BOSS.get().antharas().gathering());
            fight.play(OPENING_SCENE);
            fight.require(
                    "he comes into the nest",
                    () -> (status() == BossStatus.IN_FIGHT) && nest().isInsideZone(antharas()));
            fight.require("and is awake", () -> !((Attackable) antharas()).isCoreAIDisabled());
        }

        private void enter(RecordedFight fight, String name) {
            final Npc heart = World.getNpc(HEART_OF_WARDING);
            final List<String> group = RAID.contains(name) ? RAID : List.of(name);
            group.forEach(each -> {
                final Player player = fight.creature(each);
                player.teleToLocation(heart.getLocation(), 0, 0);
                player.onTeleported();
            });
            click("ENTER", fight.creature(name), heart);
            group.forEach(each -> fight.<Player>creature(each).onTeleported());
        }

        private void click(String link, Player player, Npc npc) {
            context.getBean(Scripts.class).click("Antharas", link, player, npc);
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return nest().isInsideZone(fight.<Player>creature(name));
        }

        private static long minions() {
            return nest().getCharactersInside().stream()
                    .filter(inside -> MINIONS.contains(inside.getId()) && !inside.isDead())
                    .count();
        }

        private static Npc antharas() {
            return World.getNpc(ANTHARAS);
        }

        private static BossStatus status() {
            return BossStatus.values()[bosses().getStatus(ANTHARAS)];
        }

        private static GrandBossManager bosses() {
            return GrandBossManager.getInstance();
        }

        private static ZoneType nest() {
            return ZoneManager.getInstance().getZoneById(NEST);
        }
    }

    @Nested
    @Order(3)
    class LeashOfARaidBoss {
        private static final int BLACKDAGGER_WING = 25_721;
        private static final Location PLACE = new Location(116_033, 17_447, 10_107);
        private static final int BEYOND_THE_LEASH = 3_000;
        private static final int BLOW = 1_000;

        @Test
        void bossThatIsFetchedHome_shouldForgetNobodysShare() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Attackable[] boss = new Attackable[1];
                fight.act(() -> {
                    boss[0] = Quest.addSpawn(BLACKDAGGER_WING, PLACE).asAttackable();
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(PLACE, 0, 0);
                    hero.onTeleported();
                });
                try {
                    fight.act(() -> boss[0].reduceCurrentHp(BLOW, fight.creature("hero"), null));
                    fight.act(() -> boss[0].setXYZ(PLACE.getX() + BEYOND_THE_LEASH, PLACE.getY(), PLACE.getZ()));
                    fight.act(() -> boss[0].reduceCurrentHp(BLOW, fight.creature("hero"), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("it is at home again", () -> boss[0].isInsideRadius2D(PLACE, 500));
                    fight.require(
                            "and knows both blows",
                            () -> boss[0].getAggroInfo(fight.creature("hero")).getDamage() >= (2 * BLOW));
                } finally {
                    fight.act(boss[0]::deleteMe);
                }
            }));
        }
    }

    /** Core, Orfen and Queen Ant, each slain once, and the next one that begins from its beginning. */
    @Nested
    @Order(3)
    class RaidsOnCoreAndOrfen {
        private static final int CORE = 29_006;
        private static final int CUBE = 899_099;
        private static final int SUSCEPTOR = 29_011;
        private static final Set<Integer> GUARDS_OF_CORE = Set.of(29_007, 29_008, SUSCEPTOR);
        private static final int ORFEN = 29_014;
        private static final int RAIKEL_LEOS = 29_016;
        private static final int QUEEN_ANT = 29_001;
        private static final int LARVA = 29_002;
        private static final int NURSE = 29_003;
        private static final int COURT_GUARD = 29_005;
        private static final Location ENTRANCE_OF_CRUMA = new Location(17_253, 114_232, -3_440);
        private static final Location NEST_OF_ORFEN = new Location(43_728, 17_220, -4_342);
        private static final int ALIVE = 0;
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void core_shouldCallItsGuardsBack_andKnowNoIntruderWhenItReturns() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "Core", "core_unlock", CORE, GUARDS_OF_CORE);
                try {
                    fight.require("seventeen guards stand around it", () -> guards() == 17);
                    fight.require("it knows of no intruder", () -> !isAttacked());
                    fight.act(() -> one(CORE).reduceCurrentHp(1, hero(fight), null));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("until one strikes", RaidsOnCoreAndOrfen::isAttacked);
                    slay(fight, SUSCEPTOR);
                    fight.require("a guard falls", () -> guards() == 16);
                    fight.play(Duration.ofMinutes(5));
                    fight.require("its place stays empty for five minutes", () -> guards() == 16);
                    fight.play(Duration.ofMinutes(1));
                    fight.require("and is taken after six", () -> guards() == 17);

                    slay(fight, CORE);
                    fight.require("it is destroyed", () -> status(CORE) != ALIVE);
                    fight.require("and forgets the intruders", () -> !isAttacked());
                    fight.require("two cubes lead out", () -> standing(Set.of(CUBE)) == 2);
                    fight.act(() -> {
                        final TeleportHolder ways = TeleporterData.getInstance().getHolder(CUBE, "OTHER");
                        ways.doTeleport(hero(fight), one(CUBE), 1);
                        hero(fight).onTeleported();
                    });
                    fight.require("to the entrance", () -> hero(fight).isInsideRadius2D(ENTRANCE_OF_CRUMA, 300));
                    fight.require("the guards are gone", () -> guards() == 0);
                    fight.play(Duration.ofMinutes(15));
                    fight.require("and the cubes", () -> standing(Set.of(CUBE)) == 0);

                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .core()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().core().respawnSpread()));
                    fight.require(
                            "it returns with all of them",
                            () -> (status(CORE) == ALIVE) && (standing(Set.of(CORE)) == 1) && (guards() == 17));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void orfen_shouldFleeToHerNest_andTheNextOneStayWhereSheCame() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "Orfen", "orfen_unlock", ORFEN, Set.of(RAIKEL_LEOS));
                try {
                    fight.require("four guards come with her", () -> standing(Set.of(RAIKEL_LEOS)) == 4);
                    fight.require("far from her nest", () -> !isInTheNest());
                    drive(fight, 0.6);
                    fight.require("below half of her life she flees there", RaidsOnCoreAndOrfen::isInTheNest);
                    fight.require(
                            "but forgets nobody's share",
                            () -> dealtBy(hero(fight)) > (one(ORFEN).getMaxHp() / 2));
                    fight.play(Duration.ofSeconds(11));
                    fight.require(
                            "and her guards follow",
                            () -> all(Set.of(RAIKEL_LEOS))
                                    .allMatch(guard -> guard.isInsideRadius2D(one(ORFEN), 3_000)));
                    fight.act(() -> Health.setHp(one(ORFEN), one(ORFEN).getMaxHp()));
                    fight.play(Duration.ofSeconds(11));
                    fight.require("healed she leaves it", () -> !isInTheNest());

                    slay(fight, RAIKEL_LEOS);
                    fight.require("a guard falls", () -> standing(Set.of(RAIKEL_LEOS)) == 3);
                    fight.play(Duration.ofMinutes(6));
                    fight.require("and is back after six minutes", () -> standing(Set.of(RAIKEL_LEOS)) == 4);

                    drive(fight, 0.6);
                    fight.require("she flees again", RaidsOnCoreAndOrfen::isInTheNest);
                    slay(fight, ORFEN);
                    fight.require("she is slain in her nest", () -> status(ORFEN) != ALIVE);
                    fight.require("her guards are gone", () -> standing(Set.of(RAIKEL_LEOS)) == 0);

                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .orfen()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().orfen().respawnSpread()));
                    fight.require(
                            "the next one comes with hers",
                            () -> (status(ORFEN) == ALIVE) && (standing(Set.of(RAIKEL_LEOS)) == 4));
                    final Location[] came = new Location[1];
                    fight.act(() -> came[0] = new Location(one(ORFEN)));
                    fight.play(Duration.ofSeconds(11));
                    fight.require(
                            "and does not leave the place at once",
                            () -> one(ORFEN).isInsideRadius2D(came[0], 1_000));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        /** Whoever wounds the larva keeps the nurses from the queen. */
        @Test
        void queenAnt_shouldBeHealedAfterHerLarva_andTakeItWithHer() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                begin(fight, "QueenAnt", "queen_unlock", QUEEN_ANT, Set.of(LARVA, NURSE, COURT_GUARD));
                try {
                    fight.require("six nurses", () -> standing(Set.of(NURSE)) == 6);
                    fight.require("eight guards of her court", () -> standing(Set.of(COURT_GUARD)) == 8);
                    fight.require("and her larva", () -> standing(Set.of(LARVA)) == 1);

                    fight.act(() -> {
                        one(LARVA).reduceCurrentHp(one(LARVA).getMaxHp() * 2.0, hero(fight), null);
                        Health.setHp(one(QUEEN_ANT), one(QUEEN_ANT).getMaxHp() / 2.0);
                    });
                    fight.require("no blow kills the larva", () -> standing(Set.of(LARVA)) == 1);
                    final double[] wounded = new double[2];
                    fight.act(() -> {
                        wounded[0] = one(LARVA).getCurrentHp();
                        wounded[1] = one(QUEEN_ANT).getMaxHp() / 2.0;
                    });
                    fight.play(Duration.ofSeconds(40));
                    fight.require("the nurses heal it", () -> one(LARVA).getCurrentHp() > (wounded[0] + 100));
                    fight.act(() -> Health.setHp(one(LARVA), one(LARVA).getMaxHp()));
                    fight.play(Duration.ofSeconds(40));
                    fight.require("and then her", () -> one(QUEEN_ANT).getCurrentHp() > (wounded[1] + 100));

                    slay(fight, QUEEN_ANT);
                    fight.require("she is slain", () -> status(QUEEN_ANT) != ALIVE);
                    fight.require("and nobody of hers is left", () -> standing(Set.of(LARVA, NURSE, COURT_GUARD)) == 0);
                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .queenAnt()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().queenAnt().respawnSpread()));
                    fight.require(
                            "the next one comes with all of them",
                            () -> (status(QUEEN_ANT) == ALIVE)
                                    && (standing(Set.of(LARVA)) == 1)
                                    && (standing(Set.of(NURSE)) == 6)
                                    && (standing(Set.of(COURT_GUARD)) == 8));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        /** Whoever stands there has lived by the clock of the server, or was slain by another scene. */
        private void begin(RecordedFight fight, String script, String comes, int boss, Set<Integer> guards) {
            fight.act(() -> {
                // First, or the script brings back whoever is taken away.
                if (script(script) != null) {
                    script(script).cancelAllQuestTimers();
                }
                all(guards).forEach(Npc::deleteMe);
                all(Set.of(CUBE)).forEach(Npc::deleteMe);
                all(Set.of(boss)).forEach(Npc::deleteMe);
                callTheBoss(script, comes);
                final Player hero = fight.player("hero", PlayerClass.WARLORD, 50, 0);
                hero.setInvul(true);
                hero.teleToLocation(one(boss).getLocation(), 0, 0);
                hero.onTeleported();
            });
            fight.require("it is there", () -> status(boss) == ALIVE);
        }

        private static void drive(RecordedFight fight, double partOfHerLife) {
            fight.act(() -> one(ORFEN).reduceCurrentHp(one(ORFEN).getMaxHp() * partOfHerLife, hero(fight), null));
            fight.play(Duration.ofSeconds(1));
            fight.act(() -> hero(fight).onTeleported());
        }

        private static void slay(RecordedFight fight, int id) {
            fight.act(() -> one(id).reduceCurrentHp(one(id).getMaxHp() + 1, hero(fight), null));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static long dealtBy(Player player) {
            final AggroInfo info = one(ORFEN).asAttackable().getAggroInfo(player);
            return info == null ? 0 : info.getDamage();
        }

        private static boolean isInTheNest() {
            return one(ORFEN).isInsideRadius2D(NEST_OF_ORFEN, 1_000);
        }

        private static boolean isAttacked() {
            return ServerValue.named("Core", "attacked").get() == 1;
        }

        private static long guards() {
            return standing(GUARDS_OF_CORE);
        }

        private static long standing(Set<Integer> ids) {
            return all(ids).count();
        }

        private static Npc one(int id) {
            return all(Set.of(id)).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(Set<Integer> ids) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && ids.contains(npc.getId()))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private static int status(int boss) {
            return GrandBossManager.getInstance().getStatus(boss);
        }

        private static Quest script(String name) {
            return ScriptManager.getInstance().getScript(name);
        }
    }

    /** Sailren: a raid that leaves its beasts alone is put out, and the one that slays them all meets it. */
    @Nested
    @Order(3)
    class RaidsOnSailren {
        private static final int STATUE = 32_109;
        private static final int VELOCIRAPTOR = 22_218;
        private static final int PTEROSAUR = 22_199;
        private static final int TYRANNOSAURUS = 22_217;
        private static final int SAILREN = 29_065;
        private static final int CUBE = 32_107;
        private static final int GAZKH = 8_784;
        private static final int LAIR = 70_049;
        private static final Location ON_THE_ISLAND = new Location(23_664, -8_464, -1_345);
        private static final Set<Integer> BEASTS = Set.of(VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS, SAILREN);
        private static final List<String> RAID = List.of("hero", "mate");
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(4);

        @Test
        void lair_shouldBeReadyForTheNextRaid_whetherTheOneBeforeWaitedOrWon() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                gather(fight);
                try {
                    fight.act(() -> {
                        enter(fight, "late");
                        enter(fight, "mate");
                        enter(fight, "hero");
                    });
                    fight.require(
                            "nobody enters alone, at the word of a member or without gazkh",
                            () -> Stream.of("late", "mate", "hero").noneMatch(name -> isInside(fight, name)));
                    fight.act(() -> fight.give(hero(fight), GAZKH, 2));
                    awaitTheFirst(fight);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("one of them falls", () -> standing(VELOCIRAPTOR) == 2);
                    fight.play(Duration.ofMinutes(13));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "nobody strikes for ten minutes, and the raid is put out",
                            () -> RAID.stream().noneMatch(name -> isInside(fight, name)));
                    fight.require("with the beasts", () -> beasts() == 0);

                    awaitTheFirst(fight);
                    fight.act(() -> {
                        final Party alone = new Party(fight.creature("late"), PartyDistributionType.FINDERS_KEEPERS);
                        fight.<Player>creature("late").setParty(alone);
                        fight.give(fight.creature("late"), GAZKH, 1);
                        enter(fight, "late");
                    });
                    fight.require("nobody enters during the fight", () -> !isInside(fight, "late"));
                    slay(fight, VELOCIRAPTOR);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("two do not call the next", () -> standing(PTEROSAUR) == 0);
                    slay(fight, VELOCIRAPTOR);
                    fight.require("three do", () -> standing(PTEROSAUR) == 1);
                    slay(fight, PTEROSAUR);
                    fight.require("and it the last", () -> standing(TYRANNOSAURUS) == 1);
                    slay(fight, TYRANNOSAURUS);
                    fight.require("then the lair is still", () -> beasts() == 0);
                    fight.play(Duration.ofMinutes(3));
                    fight.require("for three minutes", () -> standing(SAILREN) == 1);
                    fight.require(
                            "Sailren shows itself unharmed", () -> one(SAILREN).isInvul());
                    fight.play(Duration.ofSeconds(27));
                    fight.require("before it fights", () -> !one(SAILREN).isInvul());
                    slay(fight, SAILREN);
                    fight.require("it is slain, and a cube leads out", () -> standing(CUBE) == 1);
                    fight.act(() -> {
                        enter(fight, "late");
                        click("EXIT", fight.creature("mate"), one(CUBE));
                        arrive(fight);
                    });
                    fight.require("nobody enters after its death", () -> !isInside(fight, "late"));
                    fight.require("who wants to go", () -> !isInside(fight, "mate"));
                    fight.require("and nobody else", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require(
                            "after five minutes the lair is empty",
                            () -> !isInside(fight, "hero") && (standing(CUBE) == 0));

                    fight.skip(Duration.ofHours(1));
                    fight.act(() -> fight.give(hero(fight), GAZKH, 1));
                    awaitTheFirst(fight);
                } finally {
                    leave(fight);
                }
            }));
        }

        @Test
        void raid_shouldPlanNothingAnyMore_whenItIsOver() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                gather(fight);
                try {
                    fight.act(() -> fight.give(hero(fight), GAZKH, 1));
                    awaitTheFirst(fight);
                    fight.act(() -> {
                        final Npc stranger = Quest.addSpawn(TYRANNOSAURUS, ON_THE_ISLAND, false, 0);
                        stranger.reduceCurrentHp(stranger.getMaxHp() + 1, hero(fight), null);
                    });
                    fight.play(Duration.ofMinutes(5));
                    fight.require("a beast of the island is none of the raid", () -> beasts() == 3);
                    fight.act(() -> one(VELOCIRAPTOR).reduceCurrentHp(1, hero(fight), null));
                    for (int i = 0; i < 9; i++) {
                        fight.play(Duration.ofMinutes(5));
                        fight.act(() -> one(VELOCIRAPTOR).reduceCurrentHp(1, hero(fight), null));
                    }
                    for (int beast : List.of(VELOCIRAPTOR, VELOCIRAPTOR, VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS)) {
                        slay(fight, beast);
                    }
                    fight.require("the time is not over yet", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require("then the raid is put out", () -> !isInside(fight, "hero"));
                    fight.require("and the lair stays empty", () -> beasts() == 0);
                } finally {
                    leave(fight);
                }
            }));
        }

        private static void gather(RecordedFight fight) {
            fight.act(() -> {
                // The clock begins anew with each scene, and the one before may have killed it.
                ServerValue.named("Sailren", "comesAt").set(0);
                for (String name : List.of("hero", "mate", "late")) {
                    fight.player(name, PlayerClass.WARLORD, 80, 0).setInvul(true);
                }
                final Party party = new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS);
                hero(fight).setParty(party);
                fight.<Player>creature("mate").joinParty(party);
            });
        }

        private static void leave(RecordedFight fight) {
            // A raid that goes on would keep the lair shut for good: its time stands still with the scene.
            fight.play(Duration.ofMinutes(13));
            fight.act(() -> RAID.forEach(name -> forget(fight.creature(name))));
        }

        private void awaitTheFirst(RecordedFight fight) {
            fight.act(() -> {
                enter(fight, "hero");
                arrive(fight);
            });
            fight.require("the leader takes the raid in", () -> RAID.stream().allMatch(name -> isInside(fight, name)));
            fight.require("nothing is there yet", () -> beasts() == 0);
            fight.play(Duration.ofSeconds(61));
            fight.require("three beasts come after a minute", () -> (standing(VELOCIRAPTOR) == 3) && (beasts() == 3));
        }

        private void enter(RecordedFight fight, String name) {
            final Npc statue = World.getNpc(STATUE);
            (RAID.contains(name) ? RAID : List.of(name)).forEach(each -> {
                final Player player = fight.creature(each);
                player.teleToLocation(statue.getLocation(), 0, 0);
                player.onTeleported();
            });
            click("ENTER", fight.creature(name), statue);
        }

        private static void slay(RecordedFight fight, int id) {
            fight.act(() -> one(id).reduceCurrentHp(one(id).getMaxHp() + 1, hero(fight), null));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return ZoneManager.getInstance().getZoneById(LAIR).isInsideZone(fight.<Player>creature(name));
        }

        private static long beasts() {
            return BEASTS.stream().mapToLong(RaidsOnSailren::standing).sum();
        }

        private static long standing(int id) {
            return all(id).count();
        }

        private static Npc one(int id) {
            return all(id).findFirst().orElseThrow();
        }

        private static Stream<Npc> all(int id) {
            return ZoneManager.getInstance().getZoneById(LAIR).getCharactersInside().stream()
                    .filter(inside -> (inside instanceof Npc npc) && !npc.isDead() && (npc.getId() == id))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }

        private void click(String link, Player player, Npc npc) {
            context.getBean(Scripts.class).click("Sailren", link, player, npc);
        }
    }

    /** Two raids on Valakas: the first only looks at him until he goes back to sleep, the second slays him. */
    @Nested
    @Order(3)
    class RaidsOnValakas {
        private static final String SCRIPT = "Valakas";
        private static final int VALAKAS = 29_028;
        private static final int KLEIN = 31_540;
        private static final int HEART_OF_VOLCANO = 31_385;
        private static final int CUBE = 31_759;
        private static final int LAIR = 12_010;
        private static final int FLOATING_STONE = 7_267;
        private static final int ASLEEP = 0;
        private static final int WAITING = 1;
        private static final int FIGHTING = 2;
        private static final int DEAD = 3;
        private static final Duration OPENING_SCENE = Duration.ofSeconds(27);
        private static final List<String> RAID = List.of("hero", "mate");

        @Test
        void raid_shouldFindHimAsleepAgain_whetherItLeavesHimOrSlaysHim() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    putToSleep();
                    for (String name : List.of("hero", "mate", "late")) {
                        final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                        player.setInvul(true);
                        player.teleToLocation(World.getNpc(KLEIN).getLocation(), 0, 0);
                        player.onTeleported();
                    }
                });
                try {
                    fight.act(() -> {
                        askKlein(fight, "late");
                        askTheHeart(fight, "late");
                    });
                    fight.require("nobody gets in without the stone", () -> !isInside(fight, "late"));

                    wake(fight);
                    fight.act(() -> strike(fight, 1_000));
                    fight.require("he is wounded", () -> !boss().asAttackable().isAggroListEmpty());
                    fight.play(Duration.ofMinutes(17));
                    fight.act(() -> arrive(fight));
                    fight.require("nobody strikes him for a quarter of an hour", () -> status() == ASLEEP);
                    fight.require(
                            "and nobody has a share of him any more",
                            () -> boss().asAttackable().isAggroListEmpty());
                    fight.require("the raid is out", () -> RAID.stream().noneMatch(name -> isInside(fight, name)));

                    wake(fight);
                    fight.act(() -> strike(fight, boss().getMaxHp() + 1));
                    fight.play(Duration.ofSeconds(8));
                    fight.require("he is slain", () -> status() == DEAD);
                    fight.play(Duration.ofSeconds(17));
                    fight.act(() -> {
                        enter(fight, "late");
                        click("EXIT", World.getNpc(CUBE), fight.creature("mate"));
                        arrive(fight);
                    });
                    fight.require("nobody comes after his death", () -> !isInside(fight, "late"));
                    fight.require("fifteen cubes lead out", () -> (standing(CUBE) == 15) && !isInside(fight, "mate"));
                    fight.require("who wants to go", () -> isInside(fight, "hero"));
                    fight.play(Duration.ofMinutes(15));
                    fight.act(() -> arrive(fight));
                    fight.require("after a quarter of an hour everybody is out", () -> !isInside(fight, "hero"));
                    fight.require("with the cubes", () -> standing(CUBE) == 0);

                    fight.skip(GameSettings.RAID_BOSS
                            .get()
                            .valakas()
                            .respawn()
                            .plus(GameSettings.RAID_BOSS.get().valakas().respawnSpread()));
                    fight.require("until his time has come", () -> (status() == ASLEEP) && (standing(VALAKAS) == 1));
                } finally {
                    fight.act(() -> {
                        putToSleep();
                        List.of("hero", "mate", "late").forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        @ParameterizedTest(name = "status {0}")
        @CsvSource({"0, false", "1, true", "2, true", "3, false"})
        void restart_shouldLetOnlyARaidBack_thatWaitsOrFights(int status, boolean comesBack) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    putToSleep();
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    lair().allowPlayerEntry(hero, 30);
                    GrandBossManager.getInstance().setStatus(VALAKAS, status);
                    boss().deleteMe();
                    restartTheBoss(SCRIPT);
                });
                try {
                    fight.require("who has left there", () -> lair().isPlayerAllowed(hero(fight)) == comesBack);
                } finally {
                    fight.act(() -> {
                        putToSleep();
                        lair().removePlayer(hero(fight));
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static BossZone lair() {
            return ZoneManager.getInstance().getZoneById(LAIR, BossZone.class);
        }

        private void wake(RecordedFight fight) {
            fight.act(() -> RAID.forEach(name -> enter(fight, name)));
            fight.require("the raid is in his lair", () -> RAID.stream().allMatch(name -> isInside(fight, name)));
            fight.require("he waits for more of them", () -> status() == WAITING);
            fight.play(GameSettings.RAID_BOSS.get().valakas().gathering().plusSeconds(2));
            fight.act(() -> RAID.forEach(name -> {
                final Player player = fight.creature(name);
                player.teleToLocation(boss().getLocation(), 0, 0);
                player.onTeleported();
            }));
            fight.require("nothing hurts him before the fight", () -> {
                final double before = boss().getCurrentHp();
                strike(fight, 1_000_000);
                return boss().getCurrentHp() >= before;
            });
            fight.play(OPENING_SCENE);
            fight.act(() -> enter(fight, "late"));
            fight.require("he fights", () -> status() == FIGHTING);
            fight.require("and nobody else gets in", () -> !isInside(fight, "late"));
        }

        /** Whatever another scene has left in the lair. */
        private void putToSleep() {
            World.getVisibleObjects().stream()
                    .filter(object ->
                            (object instanceof Npc npc) && Set.of(VALAKAS, CUBE).contains(npc.getId()))
                    .toList()
                    .forEach(npc -> ((Npc) npc).deleteMe());
            callTheBoss(SCRIPT, "VALAKAS_UNLOCK");
        }

        private static void strike(RecordedFight fight, double damage) {
            boss().reduceCurrentHp(damage, hero(fight), null);
        }

        private void enter(RecordedFight fight, String name) {
            fight.give(fight.creature(name), FLOATING_STONE, 1);
            askKlein(fight, name);
            fight.<Player>creature(name).onTeleported();
            askTheHeart(fight, name);
            fight.<Player>creature(name).onTeleported();
        }

        private void askKlein(RecordedFight fight, String name) {
            click("ENTER", World.getNpc(KLEIN), fight.creature(name));
        }

        private void askTheHeart(RecordedFight fight, String name) {
            click("ENTER_LAIR", World.getNpc(HEART_OF_VOLCANO), fight.creature(name));
        }

        private void click(String event, Npc npc, Player player) {
            final Quest old = ScriptManager.getInstance().getScript("ValakasTeleporters");
            if (old == null) {
                context.getBean(Scripts.class).click(SCRIPT, event, player, npc);
            } else {
                old.onEvent(event, npc, player);
            }
        }

        private static void arrive(RecordedFight fight) {
            RAID.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        private static boolean isInside(RecordedFight fight, String name) {
            return ZoneManager.getInstance().getZoneById(LAIR).isInsideZone(fight.creature(name));
        }

        private static Npc boss() {
            return World.getNpc(VALAKAS);
        }

        private static long standing(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id) && !npc.isDead())
                    .count();
        }

        private static int status() {
            return GrandBossManager.getInstance().getStatus(VALAKAS);
        }
    }

    /** The warden, the run and its raids are those of the server; only the fortress belongs to a clan of the scene. */
    @Nested
    @Order(3)
    class RaidsUnderAFortress {
        private static final int WARDEN = 35_666;
        private static final int SHANTY_FORTRESS = 101;
        private static final int INDEPENDENT = 1;
        private static final int DUNGEON_LEADERS_MARK = 9_797;
        private static final List<String> KNIGHTS = List.of("leader", "fighter", "deserter", "latecomer");
        private static final int RAIDS = 3;
        private static final Duration UNTIL_THE_OTHERS_FOLLOW = Duration.ofSeconds(2);
        private static final Duration UNTIL_THE_NEXT_RAID = Duration.ofMinutes(2);
        private static final Duration UNTIL_ITS_DEATH_IS_TOLD = Duration.ofSeconds(6);

        /** A party may let somebody go and take somebody in until the last blow. */
        @Test
        void lastRaid_shouldPayWhoIsInside_andNobodyElseOfTheParty() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] run = new int[1];
                final int[] state = new int[1];
                fight.act(() -> {
                    state[0] = fortress().getFortState();
                    fortress().setFortState(INDEPENDENT, fortress().getContractedCastleId());
                    final Player leader = onTheQuest(fight, "leader", 0);
                    final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                    leader.setParty(party);
                    final List<Player> entering =
                            List.of(leader, onTheQuest(fight, "fighter", 50), onTheQuest(fight, "deserter", 100));
                    entering.stream().skip(1).forEach(member -> member.joinParty(party));

                    final Npc warden = new Npc(NpcData.getInstance().getTemplate(WARDEN));
                    warden.setXYZ(-53_422, 158_079, -2_055);
                    context.getBean(Scripts.class).click("Q00511_AwlUnderFoot", "enter", leader, warden);
                    leader.onTeleported();
                    run[0] = leader.getInstanceId();
                });
                try {
                    fight.require("the leader is in a run", () -> run[0] > 0);
                    fight.play(UNTIL_THE_OTHERS_FOLLOW);
                    fight.act(() -> Stream.of("fighter", "deserter").forEach(name -> {
                        final Player member = fight.creature(name);
                        assertThat(member.getInstanceId()).as(name).isEqualTo(run[0]);
                        member.onTeleported();
                    }));
                    for (int raid = 1; raid <= RAIDS; raid++) {
                        fight.play(UNTIL_THE_NEXT_RAID.plusSeconds(1));
                        if (raid == RAIDS) {
                            fight.act(() -> {
                                final Player deserter = fight.creature("deserter");
                                deserter.setInstanceId(0);
                                deserter.teleToLocation(100, 1, 0);
                                deserter.onTeleported();
                                onTheQuest(fight, "latecomer", 150)
                                        .joinParty(
                                                fight.<Player>creature("leader").getParty());
                            });
                        }
                        fight.act(() -> {
                            assertThat(raidsOf(run[0])).hasSize(1);
                            raidsOf(run[0]).getFirst().doDie(fight.creature("leader"));
                        });
                        fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    }

                    fight.act(() -> {
                        assertThat(marksOf(fight, "leader")).as("leader").isPositive();
                        assertThat(marksOf(fight, "fighter")).as("fighter").isEqualTo(marksOf(fight, "leader"));
                        assertThat(marksOf(fight, "deserter")).as("deserter").isZero();
                        assertThat(marksOf(fight, "latecomer")).as("latecomer").isZero();
                    });
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0]);
                        // No row of theirs is in the database, so the points they got for the raids could not be saved.
                        KNIGHTS.stream()
                                .map(fight::<Player>creature)
                                .filter(Objects::nonNull)
                                .forEach(player -> RaidBossPointsManager.getInstance()
                                        .forgetCharacter(player.getObjectId(), player.getCharacterId()));
                        fortress().setFortState(state[0], fortress().getContractedCastleId());
                    });
                }
            }));
        }

        private static Player onTheQuest(RecordedFight fight, String name, int x) {
            final Player player = fight.player(name, PlayerClass.WARRIOR, x);
            final Clan clan = new Clan(player.getObjectId(), EntityIds.next(), "Knights");
            clan.setFortId(SHANTY_FORTRESS);
            clan.setLeader(new ClanMember(clan, player));
            player.setClan(clan);
            quest().newQuestState(player).startQuest();
            return player;
        }

        private static Quest quest() {
            return ScriptManager.getInstance().getScript("Q00511_AwlUnderFoot");
        }

        private static Fort fortress() {
            return FortManager.getInstance().getFortById(SHANTY_FORTRESS);
        }

        private static List<RaidBoss> raidsOf(int run) {
            return InstanceManager.getInstance().getInstance(run).getNpcs().stream()
                    .filter(RaidBoss.class::isInstance)
                    .map(RaidBoss.class::cast)
                    .filter(raid -> !raid.isDead())
                    .toList();
        }

        private static long marksOf(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(DUNGEON_LEADERS_MARK, -1);
        }
    }

    /** Queen Shyeed: while she lives her nest is strong, and whoever slays her takes that strength until she returns. */
    @Nested
    @Order(3)
    class ReignOfQueenShyeed {
        private static final int SHYEED = 25_671;
        private static final int REPLETE_POWER = 6_171;
        private static final int FURY_OF_MONSTERS = 200_103;
        private static final int FURY_SHOWN = 200_104;
        private static final int STRENGTH_OF_PLAYERS = 200_105;
        private static final Location IN_THE_NEST = new Location(79_634, -55_000, -6_104);

        @Test
        void nest_shouldFavourItsMonsters_andAfterHerDeathThePlayers_untilSheReturns() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    queens().forEach(Npc::deleteMe);
                    ServerValue.named("QueenShyeed", "comesAt").set(0);
                    callTheBoss("QueenShyeed", "respawn");
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(IN_THE_NEST, 0, 0);
                    hero.onTeleported();
                });
                try {
                    fight.require("she is there", () -> queens().count() == 1);
                    fight.require("and favours her monsters", () -> isFavoured(true, false));

                    fight.play(Duration.ofHours(3));
                    fight.require("she stays for three hours", () -> queens().count() == 0);
                    fight.require("and favours nobody when she goes", () -> isFavoured(false, false));

                    fight.skip(Duration.ofDays(1));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("within a day she is back", () -> queens().count() == 1);
                    fight.require("with her favour", () -> isFavoured(true, false));
                    fight.act(() ->
                            queens().forEach(queen -> queen.reduceCurrentHp(queen.getMaxHp() + 1, hero(fight), null)));
                    fight.play(Duration.ofSeconds(8));
                    fight.require("her death gives it to the players", () -> isFavoured(false, true));
                    fight.require("who feel it", () -> hero(fight).isAffectedBySkill(REPLETE_POWER));

                    fight.skip(Duration.ofDays(1));
                    fight.play(Duration.ofSeconds(1));
                    fight.require("until she is back", () -> (queens().count() == 1) && isFavoured(true, false));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        private static boolean isFavoured(boolean monsters, boolean players) {
            return (isOn(FURY_OF_MONSTERS) == monsters)
                    && (isOn(FURY_SHOWN) == monsters)
                    && (isOn(STRENGTH_OF_PLAYERS) == players);
        }

        private static boolean isOn(int zone) {
            return ZoneManager.getInstance().getZoneById(zone).isEnabled();
        }

        private static Stream<Npc> queens() {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && !npc.isDead() && (npc.getId() == SHYEED))
                    .map(Npc.class::cast)
                    .toList()
                    .stream();
        }
    }

    /** #676: the cube left the player inside the instance. The whole run is played, from the alarm to that cube. */
    @Nested
    @Order(3)
    class RunOfTheLastImperialTomb {
        private static final int GUIDE = 32_011;
        private static final int CUBE = 29_061;
        private static final int ALARM = 18_328;
        private static final int CHOIR_PLAYER = 18_339;
        private static final int FRINTEZZA = 29_045;
        private static final int FIRST_SCARLET = 29_046;
        private static final int SECOND_SCARLET = 29_047;
        private static final int MELODY = 5_008;
        private static final int DOOR_OF_THE_FIRST_ROOM = 17_130_051;
        private static final int DOOR_OF_THE_FIRST_ROUTE = 17_130_042;
        private static final int DOOR_OF_THE_SECOND_ROOM = 17_130_061;
        private static final int DOOR_OF_THE_SECOND_ROUTE = 17_130_045;
        private static final int OUTSIDE = 0;

        @Test
        void frintezza_shouldDieWithTheSecondScarlet_andLetThePlayersOut() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    // Coming into the game begins it, and with it the timers of the player.
                    Lives.begin(hero);
                    hero.setAccessLevel(100);
                    talk(new Npc(NpcData.getInstance().getTemplate(GUIDE)), hero);
                    hero.onTeleported();
                    hero.setAccessLevel(0);
                    hero.setInvul(true);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("the first room is closed", () -> !isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    kill(fight, run[0], ALARM);
                    fight.require("the alarm opens the first room", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    fight.require("the way on is closed", () -> !isOpen(run[0], DOOR_OF_THE_FIRST_ROUTE));
                    kill(fight, run[0], 18_329, 18_330, 18_331, 18_332, 18_333);
                    fight.require("the first route is open", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROUTE));
                    fight.require("the choir is closed", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));
                    kill(fight, run[0], CHOIR_PLAYER);
                    fight.require("the choir comes out", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));
                    fight.require("the second route is closed", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    kill(fight, run[0], 18_334, 18_335, 18_336, 18_337, 18_338);
                    fight.require("the second route is open", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));

                    fight.play(Duration.ofMinutes(9));
                    fight.require("Frintezza waits ten minutes", () -> alive(run[0], FRINTEZZA) == 0);
                    fight.play(Duration.ofMinutes(1).plusSeconds(20));
                    fight.require("the doors shut before the fight", () -> !isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    fight.playUntil(() -> alive(run[0], FIRST_SCARLET) == 1);
                    fight.playUntil(() -> !only(run[0], FIRST_SCARLET).isInvul());
                    // The player is let go by a timer of their own, which may come a pass later.
                    fight.play(Duration.ofMillis(100));
                    fight.require(
                            "the player may move again", () -> !hero(fight).isImmobilized());
                    fight.require(
                            "Frintezza cannot be hurt",
                            () -> only(run[0], FRINTEZZA).isInvul());
                    fight.require("four portraits hang there", () -> alive(run[0], 29_048, 29_049) == 4);
                    fight.play(Duration.ofSeconds(25));
                    fight.require("demons come out of the portraits", () -> alive(run[0], 29_050, 29_051) > 0);

                    // Who cannot be hurt is not harmed by a song either; nobody strikes whom they do not see.
                    fight.act(() -> {
                        hero(fight).setInvisible(true);
                        hero(fight).setInvul(false);
                    });
                    fight.playUntil(Duration.ofMinutes(30), () -> {
                        Health.setHp(hero(fight), hero(fight).getMaxHp());
                        return hero(fight).isAffectedBySkill(MELODY);
                    });
                    fight.playUntil(Duration.ofSeconds(6), () -> !hero(fight).isAffectedBySkill(MELODY));
                    fight.playUntil(
                            Duration.ofMinutes(30),
                            () -> only(run[0], FIRST_SCARLET).isAffectedBySkill(MELODY));
                    fight.act(() -> {
                        hero(fight).setInvul(true);
                        hero(fight).setInvisible(false);
                    });

                    fight.act(() -> hurtTo(run[0], fight, 0.79));
                    fight.play(Duration.ofSeconds(10));
                    fight.act(() -> hurtTo(run[0], fight, 0.19));
                    fight.playUntil(() -> alive(run[0], SECOND_SCARLET) == 1);
                    fight.playUntil(() -> !only(run[0], SECOND_SCARLET).isInvul());
                    fight.require("the first Scarlet is gone", () -> alive(run[0], FIRST_SCARLET) == 0);
                    fight.require(
                            "the player may move in the second fight",
                            () -> !hero(fight).isImmobilized());

                    kill(fight, run[0], SECOND_SCARLET);
                    fight.playUntil(() -> alive(run[0], FRINTEZZA) == 0);
                    fight.playUntil(() -> isOpen(run[0], DOOR_OF_THE_SECOND_ROUTE));
                    fight.require("the doors open again", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    fight.require("no demon is left", () -> alive(run[0], 29_050, 29_051) == 0);
                    fight.require("the player may go", () -> !hero(fight).isImmobilized());
                    fight.act(() -> {
                        talk(only(run[0], CUBE), hero(fight));
                        hero(fight).onTeleported();
                    });
                    fight.require("the cube leads out", () -> hero(fight).getInstanceId() == OUTSIDE);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }

        private void talk(Npc npc, Player player) {
            context.getBean(Scripts.class).talk("LastImperialTomb", player, npc);
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static int alive(InstanceWorld run, int... ids) {
            return run.getAliveNpcs(ids).size();
        }

        private static Npc only(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).getFirst();
        }

        private static void kill(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() ->
                    run.getAliveNpcs(ids).forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            // A script hears of a kill some seconds later.
            fight.play(Duration.ofSeconds(8));
        }

        private static void hurtTo(InstanceWorld run, RecordedFight fight, double part) {
            final Npc scarlet = only(run, FIRST_SCARLET);
            scarlet.reduceCurrentHp(scarlet.getCurrentHp() - (scarlet.getMaxHp() * part), hero(fight), null);
        }
    }
}
