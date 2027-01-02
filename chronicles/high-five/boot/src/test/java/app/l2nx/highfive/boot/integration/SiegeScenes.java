/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.boot.integration.recording.KarmaDeath;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RespawnSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.ControlTower;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.view.PlayerProgress;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.loot.Loot;
import app.l2nx.highfive.loot.LootSettings;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.StoredSiegableHall;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.CombatFlag;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.InterruptedSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.UnconnectedClients;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Messages;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.util.ReflectionTestUtils;

/** Castles, fortresses and clan halls that change hands. */
abstract class SiegeScenes extends HighFiveServerTest {
    /** Whoever takes part in a siege earns fame for the time they stand in it. */
    @Nested
    @Order(3)
    class FameOfASiege {
        private static final int CASTLE = 9_001;
        private static final int EACH_TIME = 125;

        private final Siegable siege = mock(Siegable.class);

        private void inASiege(PlayerClass playerClass, Consumer<RecordedFight> scene) {
            when(siege.giveFame()).thenReturn(true);
            when(siege.getFameInterval()).thenReturn(Duration.ofMinutes(1));
            when(siege.getFameAmount()).thenReturn(EACH_TIME);
            when(siege.checkIsAttacker(any(Clan.class))).thenReturn(true);
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player soldier = fight.player("soldier", playerClass, 1);
                    PlayerScenes.Deaths.clanOf(soldier, 1_001, 0);
                    SiegeSides.begun(CASTLE, siege);
                    SiegeSides.entered(soldier, CASTLE);
                });
                try {
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        SiegeSides.ended(CASTLE);
                        final Player soldier = fight.creature("soldier");
                        soldier.setClan(null);
                        // Out of a clan that is only a mock, so nobody else says it.
                        RelationUpdates.changedBothWays(soldier);
                    });
                }
            }));
        }

        private static int fame(RecordedFight fight) {
            final int[] fame = new int[1];
            fight.act(() -> fame[0] = new PlayerProgress(fight.creature("soldier")).fame());
            return fame[0];
        }

        @Test
        void fame_shouldGrowEachMinute_alsoForTheDead_untilTheSoldierLeaves() {
            inASiege(PlayerClass.GLADIATOR, fight -> {
                fight.play(Duration.ofSeconds(59));
                assertThat(fame(fight)).isZero();
                fight.play(Duration.ofSeconds(62));
                assertThat(fame(fight)).isEqualTo(2 * EACH_TIME);

                fight.act(() -> fight.<Player>creature("soldier").doDie(null));
                fight.play(Duration.ofMinutes(1));
                assertThat(fame(fight)).isEqualTo(3 * EACH_TIME);

                fight.act(() -> fight.<Player>creature("soldier").stopAllTimers());
                fight.play(Duration.ofMinutes(5));
                assertThat(fame(fight)).isEqualTo(3 * EACH_TIME);
            });
        }

        @Test
        void fame_shouldNotGrow_beforeTheSecondClass() {
            inASiege(PlayerClass.WARRIOR, fight -> {
                fight.play(Duration.ofMinutes(5));

                assertThat(fame(fight)).isZero();
            });
        }

        @Test
        void fame_shouldBeKept_whenThePlayerComesBack() {
            inASiege(PlayerClass.GLADIATOR, fight -> {
                fight.play(Duration.ofSeconds(61));
                fight.act(() -> {
                    final Player soldier = fight.creature("soldier");
                    soldier.stopAllTimers();
                    soldier.setClan(null);
                    RelationUpdates.changedBothWays(soldier);
                    fight.reenter("soldier", StatScenario::saved);
                });

                assertThat(fame(fight)).isEqualTo(EACH_TIME);
            });
        }
    }

    /** Whoever carries the flag of a fortress holds nothing else, and loses it with their life or their connection. */
    @Nested
    @Order(3)
    class FlagsOfAFortress {
        private static final int FORTRESS = 101;
        private static final int FLAG = 9_819;
        private static final int SWORD = 52;
        private static final Location PLACE = new Location(-53_086, 156_493, -1_896);

        private void withTheFlag(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                try {
                    fight.act(() -> {
                        final Player holder = fight.player("holder", PlayerClass.WARRIOR, 1);
                        holder.teleToLocation(PLACE, 0, 0);
                        holder.onTeleported();
                        flag().activate(holder, fight.give(holder, FLAG, 1));
                    });
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        if (flag().getPlayerObjectId() != 0) {
                            flag().dropIt();
                        }
                    });
                }
            }));
        }

        private static CombatFlag flag() {
            return FortSiegeManager.getInstance().getFlagList(FORTRESS).getFirst();
        }

        private static Player holder(RecordedFight fight) {
            return fight.creature("holder");
        }

        /** @return what is in the hand after the player has tried to take a sword */
        @SuppressWarnings("unchecked")
        private int afterTakingASword(RecordedFight fight) {
            final int[] inHand = new int[1];
            fight.act(() -> {
                final Item sword = fight.give(holder(fight), SWORD, 1);
                ((ContextCommandHandler<Player, UseItem>)
                                context.getBean(UseItem.class.getPackageName() + ".UseItemHandler"))
                        .handle(holder(fight), new UseItem(sword.getObjectId(), false));
            });
            fight.play(Duration.ofSeconds(2));
            fight.act(() -> inHand[0] = holder(fight).getActiveWeaponInstance() == null
                    ? 0
                    : holder(fight).getActiveWeaponInstance().getId());
            return inHand[0];
        }

        private static void assertFree(RecordedFight fight) {
            fight.act(() -> {
                assertThat(flag().getPlayerObjectId()).isZero();
                assertThat(holder(fight).getInventory().getItemByItemId(FLAG)).isNull();
            });
        }

        @Test
        void flag_shouldStayInTheHand_whenTheHolderReachesForASword() {
            withTheFlag(fight -> assertThat(afterTakingASword(fight)).isEqualTo(FLAG));
        }

        @Test
        void holder_shouldTakeASwordAgain_whenTheFlagIsDropped() {
            withTheFlag(fight -> {
                fight.act(() -> FortSiegeManager.getInstance().dropCombatFlag(holder(fight), FORTRESS));

                assertFree(fight);
                assertThat(afterTakingASword(fight)).isEqualTo(SWORD);
            });
        }

        /** The flag is the whole price of such a death. */
        @Test
        void death_shouldCostTheFlagAndNoExperience() {
            withTheFlag(fight -> {
                final long[] exp = new long[2];
                fight.act(() -> {
                    exp[0] = holder(fight).getExp();
                    holder(fight).doDie(fight.player("killer", PlayerClass.WARRIOR, 2));
                    exp[1] = holder(fight).getExp();
                });
                assertThat(exp[1]).isEqualTo(exp[0]);
                assertFree(fight);

                fight.act(() -> holder(fight).doRevive());
                assertThat(afterTakingASword(fight)).isEqualTo(SWORD);
            });
        }

        @Test
        void flag_shouldBeFree_whenTheHolderLeavesTheGame() {
            withTheFlag(fight -> {
                fight.act(() -> holder(fight).deleteMe());

                assertFree(fight);
            });
        }
    }

    /** Three clients that are loading: one that goes about inside a place, one that comes in, and one that leaves it. */
    private static final class LoadingClients {
        private static final Location FAR = new Location(0, 1, 0);
        private static final List<String> LATE = List.of("within", "incoming");

        private final RecordedFight fight;
        private final Supplier<ZoneType> zone;

        private LoadingClients(RecordedFight fight, Supplier<ZoneType> zone) {
            this.fight = fight;
            this.zone = zone;
        }

        static LoadingClients around(RecordedFight fight, Supplier<Location> place, Supplier<ZoneType> zone) {
            final LoadingClients clients = new LoadingClients(fight, zone);
            final Location[] inside = new Location[1];
            fight.act(() -> {
                inside[0] = place.get();
                for (String name : List.of("within", "incoming", "leaving")) {
                    final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
                    player.setInvul(true);
                    if (zone.get() instanceof BossZone lair) {
                        lair.allowPlayerEntry(player, 60);
                    }
                }
                for (String name : List.of("within", "leaving")) {
                    clients.player(name).teleToLocation(inside[0], 0, 0);
                    clients.player(name).onTeleported();
                }
            });
            fight.require(
                    "two are inside",
                    () -> zone.get().isCharacterInZone(clients.player("within"))
                            && zone.get().isCharacterInZone(clients.player("leaving")));
            fight.act(() -> {
                clients.player("within").teleToLocation(inside[0], 0, 0);
                clients.player("incoming").teleToLocation(inside[0], 0, 0);
                clients.player("leaving").teleToLocation(FAR, 0, 0);
            });
            return clients;
        }

        void arriveAndGo() {
            fight.act(() -> List.of("within", "incoming", "leaving")
                    .forEach(name -> player(name).onTeleported()));
            fight.play(Duration.ofSeconds(1));
            fight.require(
                    "who has arrived inside is on its way out",
                    () -> LATE.stream().allMatch(name -> player(name).isTeleporting()));
            fight.act(() -> LATE.forEach(name -> player(name).onTeleported()));
            fight.require(
                    "and is outside",
                    () -> LATE.stream().noneMatch(name -> zone.get().isCharacterInZone(player(name))));
            fight.require(
                    "who has left stays where it went",
                    () -> !player("leaving").isTeleporting()
                            && player("leaving").isInsideRadius2D(FAR, 100));
        }

        private Player player(String name) {
            return fight.creature(name);
        }
    }

    /** Each with the real skill, at the camp before Giran or at the fortress of Shanty. */
    @Nested
    @Order(3)
    class RaisesInASiege {
        private static final int GIRAN = 3;
        private static final int SHANTY = 101;
        private static final Location BEFORE_GIRAN = new Location(110_000, 145_000, -2_700);
        private static final Location BEFORE_SHANTY = new Location(-56_000, 156_500, -2_000);
        private static final int FAR_AWAY = 1_000;
        private static final int RESURRECTION = 1_016;
        private static final int MASS_RESURRECTION = 1_254;
        private static final int BATTLEGROUND_SCROLL = 2_393;
        private static final int ITEM_OF_THE_SCROLL = 10_150;
        private static final String NO_BASE_CAMP = message(716);
        private static final String TOWER_DESTROYED = message(717);
        private static final String NOT_ON_A_BATTLEFIELD = message(1_053);

        private final Map<String, UUID> rows = new HashMap<>();
        private final List<UUID> leaders = new ArrayList<>();

        @Autowired
        JdbcClient jdbc;

        @BeforeEach
        void storeTheClans() {
            for (String name : List.of("Besiegers", "Defenders")) {
                final UUID id = EntityIds.next();
                final UUID leader = insertCharacter(jdbc);
                jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                        .params(id, "r" + id.toString().replace("-", "").substring(17), leader)
                        .update();
                leaders.add(leader);
                rows.put(name, id);
            }
        }

        @AfterEach
        void forgetTheClans() {
            rows.values()
                    .forEach(id ->
                            jdbc.sql("DELETE FROM clans WHERE id = ?").param(id).update());
            leaders.forEach(id ->
                    jdbc.sql("DELETE FROM characters WHERE id = ?").param(id).update());
        }

        private static String message(int id) {
            return "62%08x".formatted(Integer.reverseBytes(id));
        }

        @Test
        void attacker_shouldBeRaised_onlyWhileTheHeadquartersStand() {
            atGiran("Besiegers", fight -> {
                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);

                fight.act(() -> SiegeFlag.stand(giran(), clan(fight), BEFORE_GIRAN, false));
                assertAsked(fight, RESURRECTION);
            });
        }

        @Test
        void attacker_shouldNotBeRaised_onceTheHeadquartersHaveFallen() {
            atGiran("Besiegers", fight -> {
                fight.act(() -> SiegeFlag.stand(giran(), clan(fight), BEFORE_GIRAN, false));
                fight.act(() -> giran().getAttackerClan(clan(fight)).removeFlags());
                fight.play(Duration.ofSeconds(1));

                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);
            });
        }

        @ParameterizedTest(name = "{0} of three towers have fallen")
        @CsvSource({"0, true", "1, true", "2, false", "3, false"})
        void defender_shouldBeRaised_whileTwoTowersStand(int fallen, boolean raised) {
            atGiran("Defenders", fight -> {
                fight.act(() -> towers().subList(0, fallen).forEach(tower -> tower.doDie(null)));

                if (raised) {
                    assertAsked(fight, RESURRECTION);
                } else {
                    assertRefused(fight, RESURRECTION, TOWER_DESTROYED);
                }
            });
        }

        @Test
        void scroll_shouldRaiseADefender_whenNoTowerIsLeft() {
            atGiran("Defenders", fight -> {
                fight.act(() -> {
                    towers().forEach(tower -> tower.doDie(null));
                    fight.give(fight.creature("healer"), ITEM_OF_THE_SCROLL, 1);
                });

                assertAsked(fight, BATTLEGROUND_SCROLL);
            });
        }

        @Test
        void passerBy_shouldNotBeRaised() {
            atGiran(null, fight -> assertRefused(fight, RESURRECTION, NOT_ON_A_BATTLEFIELD));
        }

        @Test
        void massResurrection_shouldReachOnlyWhoLiesOutsideTheBattlefield_withoutHeadquarters() {
            atGiran("Besiegers", fight -> {
                fight.act(() -> {
                    // The zone ends at 108,972.
                    final Player outside = arrives(fight, "outside", new Location(108_500, 145_000, -2_700));
                    clan(fight).addClanMember(outside, 0);
                    outside.doDie(null);
                    arrives(fight, "healer", new Location(109_200, 145_000, -2_700));
                });
                fight.play(Duration.ofSeconds(1));

                cast(fight, MASS_RESURRECTION);
                fight.playUntil(() -> Resurrections.isOffered(fight.creature("outside")));
                fight.require("nobody asks the one before the castle", () -> !Resurrections.isOffered(dead(fight)));
            });
        }

        @Test
        void attackerOfAFortress_shouldBeRaised_onlyWhileTheHeadquartersStand() {
            atShanty(fight -> {
                assertRefused(fight, RESURRECTION, NO_BASE_CAMP);

                fight.act(() -> SiegeFlag.stand(shanty().getSiege(), clan(fight), BEFORE_SHANTY, false));
                assertAsked(fight, RESURRECTION);
            });
        }

        private void atGiran(String side, Consumer<RecordedFight> play) {
            besiege(
                    RaisesInASiege::giran,
                    () -> {
                        final SiegeManager sieges = SiegeManager.getInstance();
                        sieges.saveSiegeClan(GIRAN, found("Besiegers").getId(), SiegeClanType.ATTACKER);
                        sieges.saveSiegeClan(GIRAN, found("Defenders").getId(), SiegeClanType.DEFENDER);
                        giran().startAutoTask();
                    },
                    clan -> SiegeManager.getInstance().deleteSiegeClan(GIRAN, clan),
                    fight -> playAt(fight, BEFORE_GIRAN, side, play));
        }

        private void atShanty(Consumer<RecordedFight> play) {
            besiege(
                    () -> shanty().getSiege(),
                    () -> {
                        FortSiegeManager.getInstance()
                                .saveSiegeClan(SHANTY, found("Besiegers").getId());
                        ReflectionTestUtils.invokeMethod(shanty().getSiege(), "loadSiegeClan");
                    },
                    clan -> FortSiegeManager.getInstance().deleteSiegeClan(SHANTY, clan),
                    fight -> playAt(fight, BEFORE_SHANTY, "Besiegers", play));
        }

        /** Whatever fails, the siege ends and nobody stays registered. */
        private void besiege(
                Supplier<Siegable> siege, Runnable register, IntConsumer unregister, Consumer<RecordedFight> play) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                try {
                    fight.act(() -> {
                        register.run();
                        siege.get().startSiege();
                    });
                    fight.play(Duration.ofSeconds(1));
                    play.accept(fight);
                } finally {
                    fight.act(() -> siege.get().endSiege());
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> rows.values().forEach(row -> {
                        final int clan = IdManager.getInstance().handleOf(row);
                        unregister.accept(clan);
                        clans().remove(clan);
                    }));
                }
            }));
        }

        /** The healer stands beside the dead one, both of the side; {@code null} for passers-by. */
        private void playAt(RecordedFight fight, Location place, String side, Consumer<RecordedFight> play) {
            fight.act(() -> {
                for (String name : List.of("dead", "healer")) {
                    final Player player = arrives(fight, name, place);
                    if (side != null) {
                        clans().get(IdManager.getInstance().handleOf(rows.get(side)))
                                .addClanMember(player, 0);
                    }
                }
                dead(fight).doDie(null);
                // The guards of the siege would break the cast, which takes twelve seconds.
                fight.<Player>creature("healer").setInvul(true);
            });
            fight.play(Duration.ofSeconds(1));
            fight.record();
            play.accept(fight);
        }

        private static Player arrives(RecordedFight fight, String name, Location place) {
            final Player player = fight.creature(name) == null
                    ? fight.player(name, PlayerClass.BISHOP, 80, FAR_AWAY)
                    : fight.creature(name);
            player.teleToLocation(place, 0, 0);
            player.onTeleported();
            return player;
        }

        private static void cast(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Player healer = fight.creature("healer");
                healer.setTarget(dead(fight));
                healer.useMagic(SkillData.getInstance().getSkill(skillId, 1), false, false);
            });
        }

        private static void assertAsked(RecordedFight fight, int skillId) {
            cast(fight, skillId);
            fight.playUntil(() -> Resurrections.isOffered(dead(fight)));
        }

        private static void assertRefused(RecordedFight fight, int skillId, String reason) {
            cast(fight, skillId);
            assertThat(fight.got("healer", reason)).isTrue();
            fight.require(
                    "nothing is cast", () -> !fight.<Player>creature("healer").isCastingNow());
        }

        private Clan found(String name) {
            final UUID row = rows.get(name);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clans().put(clan.getId(), clan);
            return clan;
        }

        private static Player dead(RecordedFight fight) {
            return fight.creature("dead");
        }

        private static Clan clan(RecordedFight fight) {
            return dead(fight).getClan();
        }

        private static Int2ObjectMap<Clan> clans() {
            return (Int2ObjectMap<Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static List<ControlTower> towers() {
            return List.copyOf((List<ControlTower>) ReflectionTestUtils.getField(giran(), "controlTowers"));
        }

        private static Siege giran() {
            return CastleManager.getInstance().getCastleById(GIRAN).getSiege();
        }

        private static Fort shanty() {
            return FortManager.getInstance().getFortById(SHANTY);
        }
    }

    @Nested
    @Order(3)
    class SentAwayWhileLoading {
        private static final int FORT = 101;
        private static final int DEVASTATED_CASTLE = 34;
        private static final int LAIR_OF_VALAKAS = 12_010;

        private enum Place {
            FORT_AT_THE_END {
                @Override
                ZoneType zone() {
                    return FortManager.getInstance().getFortById(FORT).getZone();
                }

                @Override
                void sendAway() {
                    FortManager.getInstance().getFortById(FORT).getZone().banishForeigners(-1);
                }
            },
            FORT_BY_ITS_OWNER {
                @Override
                ZoneType zone() {
                    return FortManager.getInstance().getFortById(FORT).getResidenceZone();
                }

                @Override
                void sendAway() {
                    FortManager.getInstance()
                            .getFortById(FORT)
                            .getResidenceZone()
                            .banishForeigners(1);
                }
            },
            HALL {
                @Override
                ZoneType zone() {
                    return hall().getZone();
                }

                @Override
                void sendAway() {
                    hall().banishForeigners();
                }

                private SiegableHall hall() {
                    return CHSiegeManager.getInstance().getSiegableHall(DEVASTATED_CASTLE);
                }
            },
            LAIR {
                @Override
                ZoneType zone() {
                    return ZoneManager.getInstance().getZoneById(LAIR_OF_VALAKAS);
                }

                @Override
                void sendAway() {
                    ((BossZone) zone()).oustAllPlayers();
                }
            };

            abstract ZoneType zone();

            abstract void sendAway();
        }

        private enum EndOfALoading {
            ARRIVAL {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.act(player::onTeleported);
                }
            },
            TIME_LIMIT {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.play(GameSettings.TELEPORT.get().loadLimit().plusSeconds(1));
                }
            },
            LOGOUT {
                @Override
                void come(RecordedFight fight, Player player) {
                    fight.act(player::leaveWorld);
                }
            };

            abstract void come(RecordedFight fight, Player player);
        }

        @ParameterizedTest
        @EnumSource(EndOfALoading.class)
        void player_shouldCountAsLoading_untilItArrivesOrLeaves(EndOfALoading end) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Player[] player = new Player[1];
                fight.act(() -> {
                    player[0] = fight.player("traveller", PlayerClass.WARLORD, 80, 0);
                    player[0].setOnline(true);
                    player[0].teleToLocation(5_000, 1, 0);
                });
                fight.require("it is loading", () -> World.getLoadingPlayers().contains(player[0]));

                end.come(fight, player[0]);

                fight.require("no more", () -> !World.getLoadingPlayers().contains(player[0]));
            }));
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        void lateOnes_shouldGoWithTheOthers(Place place) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final LoadingClients clients = LoadingClients.around(
                        fight, () -> place.zone().getZone().getRandomPoint(), place::zone);
                fight.act(place::sendAway);
                fight.play(Duration.ofSeconds(1));
                clients.arriveAndGo();
            }));
        }
    }

    @Nested
    @Order(3)
    class SentAwayWithACrowd {
        private static final int GIRAN = 3;
        private static final int NOBODY = -1;
        /** A teleport lands somewhere near its place. */
        private static final int FAR = 200;

        private static final int LONG_SWORD = 2;
        private static final int SERVITOR = 14_111;

        // Every piece takes the share of its interval, however late the test begins: whatever comes after the first one
        // waits.
        private final AtomicLong nanos = new AtomicLong();
        private MassWork previous;

        @Autowired
        UnconnectedClients clients;

        @BeforeEach
        void letEverythingWait() {
            previous = onLoop(() -> MassWork.swap(
                    new MassWork(() -> nanos.addAndGet(Duration.ofHours(1).toNanos()))));
        }

        @AfterEach
        void restoreTheQueue() {
            onLoop(() -> MassWork.swap(previous));
        }

        /** What is saved at the logout is where it was sent, not where it stood; the zone of Giran goes beyond its walls. */
        @Test
        void leaveWorld_shouldBringThePlayerWhereItWasSent_whenItStillWaitsForItsTurn() {
            onLoop(() -> {
                final CastleZone castle =
                        CastleManager.getInstance().getCastleById(GIRAN).getResidenceZone();
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final ChangedSetting<RespawnSettings> anyPoint =
                        ChangedSetting.of(GameSettings.RESPAWN, "anywhere-in-town=false");
                try {
                    final Location sentTo = castle.getBanishSpawnLoc();
                    Location inside = castle.getZone().getRandomPoint();
                    while (distance(inside, sentTo) < FAR) {
                        inside = castle.getZone().getRandomPoint();
                    }
                    player.setOnline(true);
                    player.spawnMe(inside.getX(), inside.getY(), inside.getZ());
                    assertThat(castle.isCharacterInZone(player)).as("is inside").isTrue();

                    castle.banishForeigners(NOBODY);

                    assertThat(Parting.isInRoom(player)).as("waits").isTrue();
                    assertThat(castle.isCharacterInZone(player))
                            .as("is still inside")
                            .isTrue();

                    player.leaveWorld();

                    assertThat(player.getInstanceId()).isZero();
                    assertThat(castle.isCharacterInZone(player)).as("is out").isFalse();
                    final CharacterEntity saved = player.characterRow();
                    assertThat(distance(new Location(saved.x(), saved.y(), saved.z()), sentTo))
                            .as("is saved so far from where it was sent")
                            .isLessThan(FAR);
                } finally {
                    anyPoint.close();
                }
                return null;
            });
        }

        private static double distance(Location one, Location other) {
            return Math.hypot(one.getX() - other.getX(), one.getY() - other.getY());
        }

        @Test
        void whatThePlayerDrops_shouldLieWhereItCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> {
                final Item sword = player.getInventory().addItem(ItemProcessType.REWARD, LONG_SWORD, 1, player, null);
                GroundItems.put(player, sword, 1, player.getX(), player.getY(), player.getZ());
            });
        }

        @Test
        void whatTheBagHasNoRoomFor_shouldLieWhereThePlayerCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> {
                final ChangedSetting<LootSettings> limited =
                        ChangedSetting.of(GameSettings.LOOT, "auto.stops-when-full=true");
                // There is time for loot, though not for those who are sent away.
                final MassWork waiting = MassWork.swap(new MassWork(() -> 0));
                try {
                    Loot.autoLoot(player, LONG_SWORD, player.getInventory().freeSlots(false) + 1L, null);
                } finally {
                    limited.close();
                    MassWork.swap(waiting);
                }
            });
        }

        @Test
        void whatADeathTakes_shouldLieWhereThePlayerCameFrom_whenItWaits() {
            assertThatWhatFallsLiesWhereThePlayerCameFrom(player -> KarmaDeath.sure(() -> {
                player.getInventory().addItem(ItemProcessType.REWARD, LONG_SWORD, 1, player, null);
                KarmaDeath.prepare(player);
                player.doDie(StatScenario.player("killer", PlayerClass.WARRIOR, 80));
            }));
        }

        /** It would stand among those who stay, seen by none of them. */
        @Test
        void summonOfWhoHasGone_shouldBeOutOfReach_untilItsOwnerArrives() {
            whileItWaitsInAnInstance((player, instance) -> {
                final Summon servitor = player.getSummon();
                assertThat(Parting.isInRoom(servitor))
                        .as("waits with its owner")
                        .isTrue();

                MassWork.finish(player);

                assertThat(player.getInstanceId()).as("the owner").isEqualTo(instance);
                assertThat(player.isTeleporting()).as("is on its way").isTrue();
                assertThat(Parting.isInRoom(servitor)).as("still waits").isTrue();

                player.onTeleported();
                // It comes in a turn of its own.
                MassWork.finish(player);

                assertThat(servitor.isInWorldWith(player))
                        .as("is with its owner")
                        .isTrue();
                assertThat(servitor.isSpawned()).isTrue();
            });
        }

        /** Its instance has no gates, so it would walk through a closed one. */
        @Test
        void whoWaits_shouldNeitherWalkNorCast() {
            whileItWaitsInAnInstance((player, _) -> {
                player.getAI().setIntentionMoveTo(new Location(100, 1, 0));
                player.moveToLocation(100, 1, 0, 0);

                assertThat(player.isMoving()).as("walks").isFalse();
                assertThat(player.isAllSkillsDisabled()).as("may not cast").isTrue();
            });
        }

        private void assertThatWhatFallsLiesWhereThePlayerCameFrom(Consumer<Player> act) {
            whileItWaitsInAnInstance((player, instance) -> {
                final Set<GroundItem> before = lying();

                act.accept(player);

                final Set<GroundItem> fallen = lying();
                fallen.removeAll(before);
                assertThat(fallen)
                        .isNotEmpty()
                        .allSatisfy(item -> assertThat(item.getInstanceId()).isEqualTo(instance));
                fallen.forEach(GroundItem::decayMe);
            });
        }

        private void whileItWaitsInAnInstance(BiConsumer<Player, Integer> act) {
            onLoop(() -> {
                final int instance =
                        InstanceManager.getInstance().createDynamicInstance(0).getId();
                // Without a client it would arrive at once.
                final GameClient client = clients.ofEachProtocol().getFirst();
                client.connection().bind(mock(Session.class, withSettings().stubOnly()), client);
                final Player player = HighFiveApplicationTest.FirstEntry.playerOf(client);
                player.spawnMe(1, 1, 0);
                final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(SERVITOR), player);
                player.setPet(servitor);
                servitor.spawnMe(20, 1, 0);
                player.setInstanceId(instance);
                try {
                    Parting.sendAway(List.of(player), _ -> true, going -> going.teleToLocation(5_000, 1, 0));
                    assertThat(Parting.isInRoom(player)).as("waits").isTrue();

                    act.accept(player, instance);
                } finally {
                    player.leaveWorld();
                    InstanceManager.getInstance().destroyInstance(instance);
                }
                return null;
            });
        }

        private static Set<GroundItem> lying() {
            return World.getVisibleObjects().stream()
                    .filter(GroundItem.class::isInstance)
                    .map(GroundItem.class::cast)
                    .collect(Collectors.toSet());
        }
    }

    @Nested
    @Order(3)
    class SiegeOnBothSidesOfAGridLine {
        private static final int DION = 2;
        private static final int X = 22_000;
        private static final int LINE = 163_840;
        private static final int Z = 0;
        private static final int STEP = 30;

        @ParameterizedTest(name = "led by the keys: {0}")
        @ValueSource(booleans = {false, true})
        void setXyz_shouldKeepThePlayerInTheSiege_whenItCrossesTheLine(boolean ledByTheKeys) {
            onTheField((field, player) -> {
                player.spawnMe(X, LINE - STEP, Z);
                player.revalidateZone(true);
                assertThat(player.isInsideZone(ZoneId.SIEGE)).isTrue();

                if (ledByTheKeys) {
                    assertThat(context.getBean(ReportedPlaces.class).follow(player, X, LINE + STEP, Z))
                            .isTrue();
                } else {
                    player.setXYZ(X, LINE + STEP, Z);
                }

                assertThat(player.getY()).isEqualTo(LINE + STEP);
                assertThat(PvpFlag.of(player))
                        .as("the flag of who leaves a siege")
                        .isZero();
                assertThat(player.isInsideZone(ZoneId.SIEGE)).isTrue();

                player.setXYZ(X, LINE + 5_000, Z);
                player.revalidateZone(true);

                assertThat(player.isInsideZone(ZoneId.SIEGE)).isFalse();
            });
        }

        /** A character that is created or loaded gets its place before it enters, and one that logs out after it has left. */
        @Test
        void setXyz_shouldLetNobodyIn_whoIsNotInTheWorld() {
            onTheField((field, player) -> {
                player.setXYZInvisible(X, LINE + STEP, Z);

                assertThat(field.isCharacterInZone(player)).isFalse();
            });
        }

        private static void onTheField(BiConsumer<SiegeZone, Player> test) {
            onLoop(() -> {
                final SiegeZone field = ZoneManager.getInstance().getZoneByResidenceId(DION, SiegeZone.class);
                assertThat(field.isInsideZone(X, LINE - STEP, Z) && field.isInsideZone(X, LINE + STEP, Z))
                        .isTrue();
                final Player player = StatScenario.player(PlayerClass.WARRIOR, 60);
                field.setActive(true);
                try {
                    test.accept(field, player);
                } finally {
                    ZoneManager.getInstance().getRegion(player).removeFromZones(player);
                    field.setActive(false);
                    PvpFlag.end(player);
                    player.getStatus().stopHpMpRegeneration();
                    player.decayMe();
                }
                return null;
            });
        }
    }

    /** The battlefields of Dion and Oren lie on both sides of a line of the zone grid, 32,768 units apart. */
    @Nested
    @Order(3)
    class SiegeOverARestart {
        private static final int GIRAN = 3;
        private static final Location CAMP = new Location(110_000, 145_000, -2_700);

        private final UUID leaderId = EntityIds.next();
        private final UUID clanId = EntityIds.next();
        private int attacker;

        @BeforeEach
        void storeAClan() {
            final JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
            jdbc.update("""
                INSERT INTO characters (
                    id, account_id, name, race, sex, face, hair_style, hair_color, class_id, base_class_id,
                    character_level, max_hp, current_hp, current_cp, max_mp, current_mp,
                    x, y, z, created_at, last_access_at)
                VALUES (?, ?, 'besieger', 'HUMAN', 'MALE', 0, 0, 0, 0, 0, 1, 100, 100, 50, 30, 30, 0, 0, 0, now(), now())
                """, leaderId, EntityIds.next());
            jdbc.update(
                    "INSERT INTO clans (id, name, leader_character_id) VALUES (?, 'Besiegers', ?)", clanId, leaderId);
            onLoop(() -> {
                attacker = IdManager.getInstance().handleOf(clanId);
                clans().put(attacker, new Clan(attacker, clanId, "Besiegers"));
                return null;
            });
        }

        @AfterEach
        void forgetTheClan() {
            onLoop(() -> clans().remove(attacker));
            context.getBean(JdbcTemplate.class).update("DELETE FROM clans WHERE id = ?", clanId);
            context.getBean(JdbcTemplate.class).update("DELETE FROM characters WHERE id = ?", leaderId);
        }

        private static Int2ObjectMap<Clan> clans() {
            return (Int2ObjectMap<Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        /** The gate that was only damaged stands whole. */
        @Test
        void siege_shouldGoOn_withItsRuinsAndTheHeadquarters() {
            final List<Object> before = new ArrayList<>();
            final List<Object> after = new ArrayList<>();
            final List<Object> goesOn = new ArrayList<>();
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Siege[] interrupted = new Siege[1];
                fight.act(() -> {
                    sieges().saveSiegeClan(GIRAN, attacker, SiegeClanType.ATTACKER);
                    interrupted[0] = giran().getSiege();
                    interrupted[0].startAutoTask();
                    interrupted[0].startSiege();
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    giran().getDoors().getFirst().destroy();
                    final Door damaged = giran().getDoors().get(1);
                    Health.setHp(damaged, 1);
                    towersOf(interrupted[0]).get(1).doDie(null);
                    SiegeFlag.stand(interrupted[0], clans().get(attacker), CAMP, true);
                    before.addAll(sieges().ruinRows(giran()));
                    before.addAll(sieges().headquartersRows(giran()));

                    final InterruptedSiege stored = InterruptedSiege.builder()
                            .course(sieges().courseRows(giran()).getFirst())
                            .ruins(sieges().ruinRows(giran()))
                            .headquarters(sieges().headquartersRows(giran()))
                            .build();
                    forget(interrupted[0], giran());
                    ((Int2ObjectMap<InterruptedSiege>) ReflectionTestUtils.getField(sieges(), "interrupted"))
                            .put(GIRAN, stored);
                    ReflectionTestUtils.setField(giran(), "siege", null);
                    giran().getSiege();
                });
                fight.play(Duration.ofSeconds(3));
                fight.act(() -> {
                    after.addAll(sieges().ruinRows(giran()));
                    after.addAll(sieges().headquartersRows(giran()));
                    goesOn.addAll(List.of(
                            giran().getSiege().isInProgress(),
                            giran().getZone().isActive(),
                            towersOf(giran().getSiege()).size(),
                            giran().getDoors().get(1).getCurrentHp()
                                    == giran().getDoors().get(1).getMaxHp()));
                    giran().getSiege().endSiege();
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> goesOn.add(sieges().courseRows(giran()).isEmpty()));
            }));

            assertThat(before).hasSize(3);
            assertThat(after).containsExactlyInAnyOrderElementsOf(before);
            assertThat(goesOn).startsWith(true, true).endsWith(true, true);
        }

        /** Its begin does not wait for them, and they do not begin inside. */
        @ParameterizedTest(name = "at the end: {0}")
        @ValueSource(booleans = {false, true})
        void siege_shouldSendAwayWhoIsStillLoading(boolean atTheEnd) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    sieges().saveSiegeClan(GIRAN, attacker, SiegeClanType.ATTACKER);
                    giran().getSiege().startAutoTask();
                });
                if (atTheEnd) {
                    fight.act(() -> giran().getSiege().startSiege());
                    fight.play(Duration.ofSeconds(1));
                }
                final LoadingClients clients = LoadingClients.around(fight, () -> CAMP, () -> giran().getZone());
                try {
                    fight.act(() -> {
                        if (atTheEnd) {
                            giran().getSiege().endSiege();
                        } else {
                            giran().getSiege().startSiege();
                        }
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "it does not wait",
                            () -> giran().getSiege().isInProgress() != atTheEnd
                                    && giran().getZone().isActive() != atTheEnd);
                    clients.arriveAndGo();
                } finally {
                    fight.act(() -> giran().getSiege().endSiege());
                    fight.play(Duration.ofSeconds(1));
                }
            }));
        }

        private static SiegeManager sieges() {
            return SiegeManager.getInstance();
        }

        private static Castle giran() {
            return CastleManager.getInstance().getCastleById(GIRAN);
        }

        private static List<ControlTower> towersOf(Siege siege) {
            return (List<ControlTower>) ReflectionTestUtils.getField(siege, "controlTowers");
        }

        /** What the end of the process does to it. */
        private static void forget(Siege siege, Castle castle) {
            ReflectionTestUtils.invokeMethod(siege, "removeTowers");
            ReflectionTestUtils.invokeMethod(siege, "removeFlags");
            ReflectionTestUtils.setField(siege, "inProgress", false);
            castle.getZone().setActive(false);
            for (Door door : castle.getDoors()) {
                door.rebuild(door.getMaxHp());
                Health.setHp(door, door.getMaxHp());
            }
        }
    }

    /** Three halls have a lord: the clan that has hurt him most gets the hall, whoever strikes the last blow. */
    @Nested
    @Order(3)
    class SiegesOfHallsWithALord {
        private enum Hall {
            DEVASTATED_CASTLE(ClanHallSiege.DEVASTATED_CASTLE, 35_410, true, new Location(178_390, -13_500, -2_200)),
            /** Its siege waits for the night. */
            FORTRESS_OF_THE_DEAD(ClanHallSiege.FORTRESS_OF_DEAD, 35_629, true, new Location(58_100, -31_300, 300)),
            /** Nobody registers, and Nurka comes to one of three places. */
            FORTRESS_OF_RESISTANCE(ClanHallSiege.FORTRESS_OF_RESISTANCE, 35_375, false, null);

            private final int id;
            private final int lord;
            private final boolean registers;
            /** Where the attackers may set up their headquarters, {@code null} for a hall without such a place. */
            private final Location headquarters;

            Hall(int id, int lord, boolean registers, Location headquarters) {
                this.id = id;
                this.lord = lord;
                this.registers = registers;
                this.headquarters = headquarters;
            }
        }

        /** All but the last one take part; that has another hall. */
        private static final List<String> CLANS = List.of("Strong", "Weak", "Stranger");

        private static final int ANOTHER_HALL = 22;
        private static final int BUILD_HEADQUARTERS = 247;
        private static final int GEMSTONE_C = 2_131;
        /** In minutes of the day of the game, for the dead. */
        private static final int NIGHT_ENDS = 7 * 60;

        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);

        private Hall hall;

        @Autowired
        JdbcClient jdbc;

        /** Nor is the damage of a stranger in the way of the one that has done most. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void clan_shouldWin_withMoreDamageThanTheOneThatKills(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> strike(fight, "Stranger", 0.5));
                fight.act(() -> strike(fight, "Strong", 0.3));
                fight.act(() -> kill(fight, "Weak"));
                requireTheEnd(fight);
                fight.require("the strong one has the hall", () -> owns(fight, "Strong"));
            });
        }

        /** Nobody who takes part has hurt him. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void siege_shouldEndInADraw_whenAStrangerKillsTheLord(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> kill(fight, "Stranger"));
                requireTheEnd(fight);
                fight.require("the hall has no owner", () -> hall().getOwnerId() == 0);
            });
        }

        /** The damage from before is not stored: with it the strong one would have won. */
        @ParameterizedTest
        @EnumSource(Hall.class)
        void clan_shouldWin_withTheDamageAfterARestart(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                fight.act(() -> strike(fight, "Strong", 0.7));
                fight.act(() -> strike(fight, "Weak", 0.1));
                restart(fight, Duration.ofMinutes(20));
                fight.require("the siege goes on", () -> hall().isInSiege());
                fight.require("the lord stands whole", () -> lord().getCurrentHp() == lord().getMaxHp());

                fight.act(() -> strike(fight, "Weak", 0.7));
                fight.act(() -> kill(fight, "Strong"));
                requireTheEnd(fight);
                fight.require("the weak one has the hall", () -> owns(fight, "Weak"));
            });
        }

        @ParameterizedTest
        @EnumSource(Hall.class)
        void siege_shouldGoOnAfterARestart_untilItsUsualEnd(Hall hall) {
            stage(hall, fight -> {
                begin(fight);
                restart(fight, Duration.ofMinutes(59));
                fight.play(Duration.ofSeconds(30));
                fight.require(
                        "it goes on",
                        () -> hall().isInSiege()
                                && hall().getSiegeZone().isActive()
                                && (siege().checkIsAttacker(clan(fight, "Weak")) == hall.registers));
                fight.require("with the lord", () -> lord() != null);

                fight.play(Duration.ofSeconds(30));
                requireTheEnd(fight);
                fight.require("the hall has no owner", () -> hall().getOwnerId() == 0);
            });
        }

        /** The client says it of a "castle / fortress / hideout siege". */
        @ParameterizedTest
        @EnumSource(value = Hall.class, names = "FORTRESS_OF_RESISTANCE", mode = EnumSource.Mode.EXCLUDE)
        void attacker_shouldSetUpItsHeadquarters_andGetUpThere(Hall hall) {
            stage(hall, fight -> {
                buildHeadquarters(fight, "Strong", hall.headquarters);
                fight.require("there is none without a siege", () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);

                begin(fight);
                buildHeadquarters(fight, "Stranger", hall.headquarters);
                buildHeadquarters(
                        fight,
                        "Weak",
                        new Location(
                                hall.headquarters.getX(), hall.headquarters.getY() + 2_000, hall.headquarters.getZ()));
                fight.require(
                        "none for a stranger, and none outside the place for it",
                        () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);
                buildHeadquarters(fight, "Strong", hall.headquarters);
                fight.require(
                        "an attacker has one",
                        () -> siege().getAttackerClan(clan(fight, "Strong")).getNumFlags() == 1);

                fight.act(() -> {
                    final Player leader = leader(fight, "Strong");
                    leader.teleToLocation(
                            hall.headquarters.getX() + 1_000, hall.headquarters.getY(), hall.headquarters.getZ());
                    leader.onTeleported();
                    leader.setInvul(false);
                    leader.reduceCurrentHp(leader.getMaxHp() + leader.getMaxCp() + 1, leader(fight, "Weak"), null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> RestartPoints.choose(leader(fight, "Strong"), RestartPoint.SIEGE_HQ));
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> leader(fight, "Strong").onTeleported());
                fight.require(
                        "who has died gets up there",
                        () -> !leader(fight, "Strong").isDead()
                                && leader(fight, "Strong").isInsideRadius2D(hall.headquarters, 200));

                fight.act(() -> siege().endInADraw());
                fight.play(Duration.ofSeconds(2));
                fight.require("it goes with the siege", () -> World.getNpc(SiegeFlag.HEADQUARTERS) == null);
            });
        }

        private void buildHeadquarters(RecordedFight fight, String clan, Location place) {
            fight.act(() -> {
                final Player leader = leader(fight, clan);
                leader.teleToLocation(place, 0, 0);
                leader.onTeleported();
                fight.give(leader, GEMSTONE_C, 300);
                final Skill headquarters = SkillData.getInstance().getSkill(BUILD_HEADQUARTERS, 1);
                Skills.grant(leader, SkillSource.SIEGE, List.of(headquarters));
                leader.useMagic(headquarters, false, false);
            });
            fight.play(Duration.ofSeconds(6));
        }

        private void stage(Hall hall, Consumer<RecordedFight> play) {
            this.hall = hall;
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                            // They have not joined their clans as players do, so nobody has been told of it.
                            SiegeSides.tell(CLANS.stream()
                                    .map(name -> leader(fight, name))
                                    .toList());
                        });
                        try {
                            play.accept(fight);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void begin(RecordedFight fight) {
            fight.act(() -> {
                if (hall.registers) {
                    for (String name : List.of("Strong", "Weak")) {
                        CHSiegeManager.getInstance().registerClan(clan(fight, name), hall(), leader(fight, name));
                    }
                }
                clan(fight, "Stranger").setHideoutId(ANOTHER_HALL);
                siege().prepareOwner();
            });
            fight.require("the registration is over", () -> hall().isWaitingBattle());
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(1));
            final Duration[] putOff = {Duration.ZERO};
            fight.act(() -> {
                if (!hall().isInSiege()) {
                    putOff[0] = Duration.ofMillis(hall().getNextSiegeTime() - ClockBridge.wallMillis());
                }
            });
            fight.skip(putOff[0]);
            fight.play(Duration.ofSeconds(1));
            fight.require("the siege has begun", () -> hall().isInSiege());
            fight.require(
                    "the dead wait for the night",
                    () -> (hall != Hall.FORTRESS_OF_THE_DEAD) || (GameTime.minutesOfDay() < NIGHT_ENDS));
            fight.require("the lord holds the castle", () -> lord() != null);
            fight.require("the clans take part", () -> siege().getAttackerCount() == (hall.registers ? 2 : 0));
        }

        private void strike(RecordedFight fight, String clan, double partOfHisHealth) {
            lord().reduceCurrentHp(lord().getMaxHp() * partOfHisHealth, leader(fight, clan), null);
        }

        private void kill(RecordedFight fight, String clan) {
            lord().reduceCurrentHp(lord().getCurrentHp() + 1, leader(fight, clan), null);
        }

        private void requireTheEnd(RecordedFight fight) {
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "the siege is over",
                    () -> hall().isRegistering()
                            && hall().stateRows().getFirst().siegeBeganAt() == null
                            && (siege().getAttackerCount() == 0));
            fight.require("the lord is gone", () -> lord() == null);
            fight.require(
                    "the next one is some days ahead",
                    () -> Duration.ofMillis(hall().getNextSiegeTime() - ClockBridge.wallMillis())
                                    .compareTo(Duration.ofDays(1))
                            > 0);
        }

        /** What is left of the siege is its rows: the clans, and its begin. */
        @SuppressWarnings("unchecked")
        private void restart(RecordedFight fight, Duration afterTheBegin) {
            final CHSiegeManager[] halls = new CHSiegeManager[1];
            final StoredSiegableHall[] rows = new StoredSiegableHall[1];
            fight.act(() -> {
                halls[0] = CHSiegeManager.getInstance();
                rows[0] = StoredSiegableHall.builder()
                        .functions(List.of())
                        .attackers(siege().registrations().rows().attackers())
                        .flagWarAttackers(List.of())
                        .flagWarMembers(List.of())
                        .rainbowSpringsAttackers(List.of())
                        .build();
                siege().cancelSiegeTask();
                siege().endSiege();
                siege().cancelSiegeTask();
            });
            fight.play(Duration.ofSeconds(1));
            fight.require("nothing is left in memory", () -> (lord() == null) && (siege().getAttackerCount() == 0));
            fight.act(() -> {
                final Map<Integer, StoredSiegableHall> stored = new HashMap<>(
                        (Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls[0], "stored"));
                stored.put(hall.id, rows[0]);
                ReflectionTestUtils.setField(halls[0], "stored", stored);
                final ClanHallSiege<?> siege = siege();
                hall().setSiege(null);
                ReflectionTestUtils.setField(
                        hall(),
                        "siegeBeganAt",
                        ClockBridge.wallClock().instant().minus(afterTheBegin));
                siege.load();
            });
            fight.play(Duration.ofSeconds(1));
        }

        /** Far from the castle: the monsters around it would wake, and go to sleep only after the scene, on another loop. */
        private static void found(RecordedFight fight, String name, UUID row) {
            final Player leader = fight.player(name, PlayerClass.WARLORD, 80, 0);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            leader.setInvul(true);
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "g" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private boolean owns(RecordedFight fight, String clan) {
            return hall().getOwnerId() == clan(fight, clan).getId();
        }

        /** {@code null} while he is not there. */
        private Npc lord() {
            return World.getNpc(hall.lord);
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(hall.id);
        }

        private ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** Rainbow Springs Chateau: four clans register, one breaks the gourd of its arena, and the next siege has no trace of it. */
    @Nested
    @Order(3)
    class SiegesOfRainbowSprings {
        private static final int MESSENGER = 35_604;
        private static final int COORDINATOR = 35_603;
        private static final int CHEST = 35_593;
        private static final int WAR_DECREE = 8_034;
        private static final int NECTAR_SKILL = 2_240;
        private static final Set<Integer> DRINKS = Set.of(8_030, 8_031, 8_032, 8_033);
        private static final List<Integer> YETIS = List.of(35_596, 35_597, 35_598, 35_599);
        private static final List<Integer> GOURDS = List.of(35_588, 35_589, 35_590, 35_591);
        private static final List<Location> ARENAS = List.of(
                new Location(151_562, -127_080, -2_214),
                new Location(153_141, -125_335, -2_214),
                new Location(153_892, -127_530, -2_214),
                new Location(155_657, -125_752, -2_214));
        private static final List<String> CLANS = List.of("Gold", "Silver", "Bronze", "Copper", "Iron");
        private static final int LETTER_A = 8_035;
        /** Of the items from there on; 8044 is none. */
        private static final String LETTERS = "ABCDEFGHI_KLNOPRSTUWY";

        private static final List<String> WORDS =
                List.of("BABYDUCK", "ALBATROS", "PELICAN", "KINGFISHER", "CYGNUS", "TRITON", "RAINBOW", "SPRING");
        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);

        @Autowired
        JdbcClient jdbc;

        @Test
        void clan_shouldWinTheHall_andKeepNothingOfTheSiegeInTheNextOne() {
            stage(this::play);
        }

        /** The clans play from the beginning, those who were in their arena without passing the caretaker again. */
        @Test
        void clan_shouldWinTheHall_inTheSiegeThatGoesOnAfterARestart() {
            stage(this::playOverARestart);
        }

        private void stage(Consumer<RecordedFight> play) {
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                        });
                        try {
                            play.accept(fight);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void play(RecordedFight fight) {
            fight.record();
            fight.act(() -> clan(fight, "Iron").setLevel(3));
            register(fight, "Iron", 10);
            fight.require("a clan of level 3 is refused", () -> fight.read("Iron0", "of level 4 or above"));
            fight.require("and keeps its decrees", () -> count(fight, "Iron", WAR_DECREE) == 10);
            fight.act(() -> clan(fight, "Iron").setLevel(5));
            register(fight, "Gold", 40);
            register(fight, "Silver", 30);
            register(fight, "Bronze", 20);
            register(fight, "Copper", 50);
            click(fight, "Iron", MESSENGER, "Register");
            for (String clan : List.of("Gold", "Silver", "Bronze", "Copper")) {
                fight.require(clan + " has registered", () -> takesPart(fight, clan));
            }
            fight.require("the fifth is told that it is late", () -> fight.read("Iron0", "Four clans have already"));
            fight.require("and keeps its decrees", () -> count(fight, "Iron", WAR_DECREE) == 10);
            fight.require("the decrees are paid", () -> count(fight, "Gold", WAR_DECREE) == 0);
            click(fight, "Copper", MESSENGER, "35604-15.htm", "Cancel");
            fight.require("who withdraws has half of them back", () -> count(fight, "Copper", WAR_DECREE) == 25);
            click(fight, "Iron", MESSENGER, "Register");
            fight.require("the place is free", () -> takesPart(fight, "Iron"));

            final long[] date = new long[1];
            click(fight, "Gold", COORDINATOR);
            fight.require(
                    "before the last hour the arenas are closed",
                    () -> fight.read("Gold0", "The arena is closed at this time"));
            fight.act(() -> {
                date[0] = hall().getSiegeDate().getTimeInMillis();
                siege().prepareOwner();
            });
            click(fight, "Copper", MESSENGER, "Register");
            fight.require(
                    "the registration is over",
                    () -> fight.read("Copper0", "Registration for the Clan Hall war game is finished"));
            final List<String> byDecrees = List.of("Gold", "Silver", "Bronze", "Iron");
            byDecrees.forEach(name -> click(fight, name, COORDINATOR, "GoToArena"));
            for (int arena = 0; arena < ARENAS.size(); arena++) {
                final int here = arena;
                fight.require(
                        byDecrees.get(arena) + " has its own arena",
                        () -> party(fight, byDecrees.get(here))
                                .allMatch(member -> member.isInsideRadius2D(ARENAS.get(here), 300)));
            }

            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.require("the siege has begun", () -> hall().isInSiege());
            for (int arena = 0; arena < ARENAS.size(); arena++) {
                final int here = arena;
                fight.require(
                        "a yeti waits in arena " + arena,
                        () -> World.getNpc(YETIS.get(here)).isInsideRadius2D(ARENAS.get(here), 300));
                fight.require("beside a gourd", () -> gourd(here).isInsideRadius2D(ARENAS.get(here), 300));
                fight.require(
                        "among four chests",
                        () -> chests(leader(fight, byDecrees.get(here))).size() == 4);
            }

            click(fight, "Iron", YETIS.getLast(), "seeItem");
            fight.act(() -> wordOf(fight, "Iron")
                    .chars()
                    .forEach(letter -> fight.give(leader(fight, "Iron"), itemOf(letter), 1)));
            click(fight, "Iron", YETIS.getLast(), "getItem");
            fight.require(
                    "the letters of the word are worth a drink",
                    () -> DRINKS.stream()
                                    .mapToLong(drink -> count(fight, "Iron", drink))
                                    .sum()
                            == 1);
            fight.require(
                    "and are gone",
                    () -> wordOf(fight, "Iron").chars().allMatch(letter -> count(fight, "Iron", itemOf(letter)) == 0));

            final double[] health = new double[1];
            fight.act(() -> {
                health[0] = gourd(0).getCurrentHp();
                final Player leader = leader(fight, "Gold");
                final Npc yeti = World.getNpc(YETIS.getFirst());
                leader.setXYZ(yeti.getX() + 30, yeti.getY(), yeti.getZ());
                fight.give(leader, 8_030, 1);
                leader.setTarget(yeti);
                leader.doCast(SkillData.getInstance().getSkill(NECTAR_SKILL, 1));
            });
            fight.play(Duration.ofSeconds(8));
            fight.require("nectar for the yeti hurts the gourd", () -> gourd(0).getCurrentHp() < (health[0] - 900));
            fight.act(() -> gourd(0).reduceCurrentHp(gourd(0).getMaxHp() + 1, leader(fight, "Gold"), null));
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "who breaks it has the hall",
                    () -> hall().getOwnerId() == clan(fight, "Gold").getId());
            fight.require("the arenas are empty", () -> isEmptyOf(fight, byDecrees));
            fight.require(
                    "everybody there hears how long they have",
                    () -> byDecrees.stream()
                            .allMatch(
                                    name -> fight.heard(
                                            name + 1,
                                            NpcStringId
                                                    .GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW)));
            fight.require("the registration is open again", () -> hall().isRegistering());
            fight.require("for a later day", () -> hall().getSiegeDate().getTimeInMillis() > date[0]);
            fight.play(Duration.ofMinutes(2));
            fight.act(() -> byDecrees.forEach(name -> party(fight, name).forEach(Player::onTeleported)));
            fight.require(
                    "everybody is sent to a town",
                    () -> byDecrees.stream()
                            .flatMap(name -> party(fight, name))
                            .noneMatch(member ->
                                    ARENAS.stream().anyMatch(arena -> member.isInsideRadius2D(arena, 1_000))));

            register(fight, "Copper", 5);
            fight.require("Copper takes part this time", () -> takesPart(fight, "Copper"));
            fight.act(() -> siege().prepareOwner());
            for (String clan : List.of("Silver", "Gold", "Copper")) {
                click(fight, clan, COORDINATOR, "GoToArena");
            }
            fight.require(
                    "who has not registered this time stays out",
                    () -> fight.read("Silver0", "Have you registered for the game?")
                            && party(fight, "Silver").noneMatch(member -> isInAnArena(member)));
            fight.require(
                    "the owner plays for its hall, against the other",
                    () -> Stream.of("Gold", "Copper")
                            .flatMap(clan -> party(fight, clan))
                            .allMatch(member -> isInAnArena(member)));
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.require("the next siege has begun", () -> hall().isInSiege());
            fight.require("with two arenas", () -> (gourd(0) != null) && (gourd(1) != null) && (gourd(2) == null));
            fight.require("and whole gourds", () -> gourd(0).getCurrentHp() == gourd(0).getMaxHp());
            final Duration[] length = new Duration[1];
            fight.act(() -> length[0] = hall().getSiegeTimeLeft());
            fight.skip(length[0]);
            fight.play(Duration.ofSeconds(1));
            fight.require("it ends when its time is over", () -> hall().isRegistering());
            fight.require("and leaves nothing", () -> isEmptyOf(fight, List.of("Gold", "Copper")));
        }

        private void playOverARestart(RecordedFight fight) {
            final List<String> besiegers = List.of("Gold", "Silver");
            register(fight, "Gold", 40);
            register(fight, "Silver", 30);
            fight.act(() -> siege().prepareOwner());
            besiegers.forEach(name -> click(fight, name, COORDINATOR, "GoToArena"));
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(12));
            fight.act(() -> {
                gourd(0).reduceCurrentHp(1_000, leader(fight, "Silver"), null);
                restart(Duration.ofMinutes(40));
                party(fight, "Silver")
                        .forEach(member ->
                                member.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0));
            });
            fight.play(Duration.ofSeconds(1));
            fight.require("nobody plays yet", () -> hall().isWaitingBattle() && isEmptyOf(fight, besiegers));
            fight.act(() -> party(fight, "Silver").forEach(Player::onTeleported));
            click(fight, "Silver", COORDINATOR, "GoToArena");
            fight.require("the arenas are open", () -> party(fight, "Silver").allMatch(member -> isInAnArena(member)));

            fight.skip(Duration.ofMinutes(5));
            fight.play(Duration.ofSeconds(12));
            fight.require("the siege goes on", () -> hall().isInSiege());
            fight.require(
                    "with whole gourds", () -> (gourd(1) != null) && (gourd(0).getCurrentHp() == gourd(0).getMaxHp()));
            fight.act(() -> {
                final Duration left = hall().getSiegeTimeLeft();
                assertThat(left).as("until its usual end").isBetween(Duration.ofMinutes(14), Duration.ofMinutes(15));
                gourd(0).reduceCurrentHp(gourd(0).getMaxHp() + 1, leader(fight, "Gold"), null);
            });
            fight.play(Duration.ofSeconds(8));
            fight.require(
                    "who breaks it has the hall",
                    () -> hall().getOwnerId() == clan(fight, "Gold").getId());
            fight.play(Duration.ofMinutes(2));
            fight.act(() -> besiegers.forEach(name -> party(fight, name).forEach(Player::onTeleported)));
            fight.require(
                    "everybody is sent to a town",
                    () -> besiegers.stream()
                            .flatMap(name -> party(fight, name))
                            .noneMatch(member ->
                                    ARENAS.stream().anyMatch(arena -> member.isInsideRadius2D(arena, 1_000))));
        }

        /** What is left of the siege is its rows, read into a script that has just been loaded. */
        @SuppressWarnings("unchecked")
        private static void restart(Duration afterTheBegin) {
            final CHSiegeManager halls = CHSiegeManager.getInstance();
            final StoredSiegableHall rows = StoredSiegableHall.builder()
                    .functions(List.of())
                    .attackers(List.of())
                    .flagWarAttackers(List.of())
                    .flagWarMembers(List.of())
                    .rainbowSpringsAttackers(siege().registrations().rows().rainbowSpringsAttackers())
                    .build();
            final ClanHallSiege<?> siege = siege();
            siege.cancelSiegeTask();
            forgetTheGames(siege);
            siege.clearAttackers();
            hall().updateSiegeZone(false);
            hall().updateSiegeStatus(SiegeStatus.REGISTERING);
            final Map<Integer, StoredSiegableHall> stored =
                    new HashMap<>((Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls, "stored"));
            stored.put(ClanHallSiege.RAINBOW_SPRINGS, rows);
            ReflectionTestUtils.setField(halls, "stored", stored);
            hall().setSiege(null);
            ReflectionTestUtils.setField(
                    hall(), "siegeBeganAt", ClockBridge.wallClock().instant().minus(afterTheBegin));
            siege.load();
        }

        /** Who went into the arenas is forgotten first, or they would be sent home. */
        private static void forgetTheGames(ClanHallSiege<?> siege) {
            final Object arenas = ReflectionTestUtils.getField(siege.registrations(), "arenas");
            ((Set<?>) ReflectionTestUtils.getField(arenas, "players")).clear();
            siege.battle().ifPresent(HallBattle::ends);
            ReflectionTestUtils.setField(siege, "battle", null);
        }

        /** Its leader and four members, all of them in one party before the messenger. */
        private static void found(RecordedFight fight, String name, UUID row) {
            final List<Player> members = IntStream.range(0, 5)
                    .mapToObj(number -> fight.player(name + number, PlayerClass.WARLORD, 80, 0))
                    .toList();
            final Player leader = members.getFirst();
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            members.forEach(member -> clan.addClanMember(member, 0));
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            members.stream().skip(1).forEach(member -> member.joinParty(party));
            members.forEach(member -> {
                member.setInvul(true);
                member.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0);
                member.onTeleported();
            });
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "h" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private void register(RecordedFight fight, String clan, int decrees) {
            fight.act(() -> fight.give(leader(fight, clan), WAR_DECREE, decrees));
            click(fight, clan, MESSENGER, "Register");
        }

        /** Its leader talks to the NPC and follows the links, one after the other. */
        private void click(RecordedFight fight, String clan, int npc, String... links) {
            fight.act(() -> {
                final Player leader = leader(fight, clan);
                leader.teleToLocation(World.getNpc(npc).getLocation(), 0, 0);
                leader.onTeleported();
                World.getNpc(npc).openTalk(leader, 0);
            });
            for (String link : links) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    ((ContextCommandHandler<Player, FollowLink>)
                                    context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler"))
                            .handle(leader(fight, clan), new FollowLink("Script RainbowSpringsChateau " + link));
                    party(fight, clan).forEach(Player::onTeleported);
                });
            }
            fight.play(Duration.ofSeconds(1));
        }

        private static boolean takesPart(RecordedFight fight, String clan) {
            return siege().checkIsAttacker(clan(fight, clan));
        }

        private static boolean isInAnArena(Player player) {
            return ARENAS.stream().anyMatch(arena -> player.isInsideRadius2D(arena, 300));
        }

        private static String wordOf(RecordedFight fight, String clan) {
            return WORDS.stream()
                    .filter(word -> fight.read(clan + 0, word))
                    .findFirst()
                    .orElseThrow();
        }

        private static int itemOf(int letter) {
            return LETTER_A + LETTERS.indexOf(letter);
        }

        private static Stream<Player> party(RecordedFight fight, String clan) {
            return IntStream.range(0, 5).mapToObj(number -> fight.creature(clan + number));
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan + 0);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private static long count(RecordedFight fight, String clan, int item) {
            return leader(fight, clan).getInventory().getInventoryItemCount(item, -1);
        }

        /** {@code null} when that arena has none. */
        private static Npc gourd(int arena) {
            return World.getNpc(GOURDS.get(arena));
        }

        private static List<Npc> chests(Player near) {
            return World.getVisibleObjectsInRange(near, Npc.class, 700).stream()
                    .filter(npc -> npc.getId() == CHEST)
                    .toList();
        }

        private static boolean isEmptyOf(RecordedFight fight, List<String> clans) {
            return Stream.concat(YETIS.stream(), GOURDS.stream()).allMatch(id -> World.getNpc(id) == null)
                    && clans.stream()
                            .allMatch(clan -> chests(leader(fight, clan)).isEmpty());
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(ClanHallSiege.RAINBOW_SPRINGS);
        }

        private static ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** Bandit Stronghold: two clans fight each other, the server goes down, and the one that is left meets the owner. */
    @Nested
    @Order(3)
    class WarOfTheFlags {
        private static final int MESSENGER = 35_437;
        private static final int FIRST_WARRIOR = 35_428;
        private static final int FIRST_FLAG = 35_423;
        private static final int WARRIOR_OF_GOLD = 35_430;
        private static final List<Integer> OUTER_DOORS = List.of(22_170_001, 22_170_002);
        private static final List<Integer> INNER_DOORS = List.of(22_170_003, 22_170_004);
        private static final Location CAMP_OF_THE_OWNER = new Location(81_981, -15_708, -1_858);
        private static final Location CAMP_OF_THE_LAST = new Location(84_375, -17_060, -1_860);
        private static final List<String> CLANS = List.of("Lords", "Gold", "Silver");
        private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);
        private static final Duration GATHERING = Duration.ofMinutes(5);

        @Autowired
        JdbcClient jdbc;

        @ParameterizedTest(name = "the server goes down in the first war: {0}")
        @ValueSource(booleans = {false, true})
        void clan_shouldBeatTheOther_andThenTheOwner(boolean goesDown) {
            final Map<String, UUID> rows = CLANS.stream().collect(Collectors.toMap(name -> name, _ -> insertClan()));
            onLoop(() -> {
                try {
                    return RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                        fight.act(() -> {
                            siege().cancelSiegeTask();
                            CLANS.forEach(name -> found(fight, name, rows.get(name)));
                        });
                        try {
                            play(fight, goesDown);
                        } finally {
                            fight.act(() -> {
                                siege().cancelSiegeTask();
                                siege().endSiege();
                                hall().free();
                                CLANS.forEach(
                                        name -> clans().remove(clan(fight, name).getId()));
                            });
                        }
                    });
                } finally {
                    siege().updateSiege();
                }
            });
        }

        private void play(RecordedFight fight, boolean goesDown) {
            fight.act(() -> {
                hall().setOwner(clan(fight, "Lords"));
            });
            // Who has no certificate is offered to pay.
            click(fight, "Gold", "Register wQuest", "Register wFee");
            click(fight, "Silver", "Register wQuest", "Register wFee");
            fight.require("both have paid", () -> adena(fight, "Gold") == 0 && adena(fight, "Silver") == 0);
            click(fight, "Gold", "35437-21.htm", "35437-18b.htm", "Select_NPC " + WARRIOR_OF_GOLD);
            fight.require(
                    "each has a flag of its own, and Gold the warrior of its choice",
                    () -> CHSiegeManager.getInstance().findFlagWarAttackers(ClanHallSiege.BANDIT_STRONGHOLD).stream()
                            .map(clan -> Arrays.asList(clan.flagNpcId(), clan.allyNpcId()))
                            .toList()
                            .equals(List.of(
                                    Arrays.asList(FIRST_FLAG, WARRIOR_OF_GOLD), Arrays.asList(FIRST_FLAG + 1, null))));
            fight.act(() -> siege().prepareOwner());
            fight.skip(UNTIL_THE_SIEGE);
            fight.play(Duration.ofSeconds(1));
            fight.require("the clans gather", () -> areOpen(OUTER_DOORS) && !hall().isInSiege());
            fight.require("the owner keeps its hall meanwhile", () -> owns(fight, "Lords"));
            fight.skip(GATHERING);
            fight.play(Duration.ofSeconds(2));
            fight.require("the gates are shut", () -> !areOpen(OUTER_DOORS));
            fight.require("the war has begun", () -> hall().isInSiege());
            requireTheWarOfTheChallengers(fight);

            if (goesDown) {
                fight.act(() -> restart(Duration.ofMinutes(30)));
                fight.play(Duration.ofSeconds(2));
                fight.require("the clans gather again", () -> areOpen(OUTER_DOORS) && !hall().isInSiege());
                fight.require("nobody stands on the field", () -> warriors().isEmpty());
                fight.skip(GATHERING);
                fight.play(Duration.ofSeconds(2));
                fight.require("the war goes on", () -> hall().isInSiege() && !areOpen(OUTER_DOORS));
                requireTheWarOfTheChallengers(fight);
                fight.act(() -> assertThat(hall().getSiegeTimeLeft())
                        .as("until its usual end")
                        .isBetween(Duration.ofMinutes(24), Duration.ofMinutes(25)));
            }

            fight.act(() -> warrior(FIRST_WARRIOR).doDie(leader(fight, "Gold")));
            fight.play(Duration.ofSeconds(8));
            fight.require("the way to the owner is open", () -> areOpen(INNER_DOORS));
            fight.require("nobody has won yet", () -> hall().isInSiege() && owns(fight, "Lords"));
            fight.skip(GATHERING);
            fight.play(Duration.ofSeconds(2));
            fight.require("and shut again", () -> !areOpen(INNER_DOORS));
            fight.require("the last challenger stands near the owner", () -> isNear(WARRIOR_OF_GOLD, CAMP_OF_THE_LAST));
            fight.require("who has a warrior too", () -> isNear(FIRST_WARRIOR, CAMP_OF_THE_OWNER));

            fight.act(() -> warrior(FIRST_WARRIOR).doDie(leader(fight, "Gold")));
            fight.play(Duration.ofSeconds(8));
            fight.require("the last clan has the hall", () -> owns(fight, "Gold"));
            fight.require(
                    "the war is over",
                    () -> hall().isRegistering() && warriors().isEmpty());
        }

        private static void requireTheWarOfTheChallengers(RecordedFight fight) {
            fight.require(
                    "each challenger has its warrior",
                    () -> warriors().stream()
                            .map(Npc::getId)
                            .sorted()
                            .toList()
                            .equals(List.of(FIRST_WARRIOR, WARRIOR_OF_GOLD)));
            fight.require(
                    "which spares its own clan alone",
                    () -> warrior(WARRIOR_OF_GOLD).spares(leader(fight, "Gold"))
                            && !warrior(WARRIOR_OF_GOLD).spares(leader(fight, "Silver")));
        }

        /** What is left of the war is its rows: the clans, their members and the warriors they have chosen, and its begin. */
        @SuppressWarnings("unchecked")
        private static void restart(Duration afterTheBegin) {
            final CHSiegeManager halls = CHSiegeManager.getInstance();
            final StoredSiegableHall rows = StoredSiegableHall.builder()
                    .functions(List.of())
                    .attackers(siege().registrations().rows().attackers())
                    .flagWarAttackers(siege().registrations().rows().flagWarAttackers())
                    .flagWarMembers(siege().registrations().rows().flagWarMembers())
                    .rainbowSpringsAttackers(List.of())
                    .build();
            final ClanHallSiege<?> siege = siege();
            siege.cancelSiegeTask();
            warriors().forEach(Npc::deleteMe);
            siege.clearAttackers();
            ReflectionTestUtils.setField(siege, "battle", null);
            hall().updateSiegeZone(false);
            hall().updateSiegeStatus(SiegeStatus.REGISTERING);
            final Map<Integer, StoredSiegableHall> stored =
                    new HashMap<>((Map<Integer, StoredSiegableHall>) ReflectionTestUtils.getField(halls, "stored"));
            stored.put(ClanHallSiege.BANDIT_STRONGHOLD, rows);
            ReflectionTestUtils.setField(halls, "stored", stored);
            hall().setSiege(null);
            ReflectionTestUtils.setField(
                    hall(), "siegeBeganAt", ClockBridge.wallClock().instant().minus(afterTheBegin));
            siege.load();
        }

        private static void found(RecordedFight fight, String name, UUID row) {
            final Player leader = fight.player(name, PlayerClass.WARLORD, 80, 0);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clan.setLevel(5);
            clans().put(clan.getId(), clan);
            fight.give(leader, Inventory.ADENA_ID, 200_000);
            leader.setInvul(true);
            leader.teleToLocation(World.getNpc(MESSENGER).getLocation(), 0, 0);
            leader.onTeleported();
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "f" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        /** Talks to the messenger and follows one link after the other; the server refuses one the open page does not offer. */
        @SuppressWarnings("unchecked")
        private void click(RecordedFight fight, String clan, String... links) {
            fight.act(() -> World.getNpc(MESSENGER).openTalk(leader(fight, clan), 0));
            for (String link : links) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> ((ContextCommandHandler<Player, FollowLink>)
                                context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler"))
                        .handle(leader(fight, clan), new FollowLink("Script BanditStronghold " + link)));
            }
            fight.play(Duration.ofSeconds(1));
        }

        private static long adena(RecordedFight fight, String clan) {
            return leader(fight, clan).getAdena();
        }

        private static Player leader(RecordedFight fight, String clan) {
            return fight.creature(clan);
        }

        private static Clan clan(RecordedFight fight, String name) {
            return leader(fight, name).getClan();
        }

        private static boolean owns(RecordedFight fight, String clan) {
            return hall().getOwnerId() == clan(fight, clan).getId();
        }

        private static boolean areOpen(List<Integer> doors) {
            return doors.stream()
                    .allMatch(id -> DoorData.getInstance().getDoor(id).isOpen());
        }

        private static List<Defender> warriors() {
            return World.getVisibleObjects().stream()
                    .filter(Defender.class::isInstance)
                    .map(Defender.class::cast)
                    .filter(npc ->
                            !npc.isDead() && (npc.getId() >= FIRST_WARRIOR) && (npc.getId() < (FIRST_WARRIOR + 5)))
                    .toList();
        }

        private static Defender warrior(int id) {
            return warriors().stream()
                    .filter(npc -> npc.getId() == id)
                    .findFirst()
                    .orElseThrow();
        }

        /** It walks to the middle of the field at once. */
        private static boolean isNear(int warrior, Location camp) {
            return warrior(warrior).isInsideRadius2D(camp, 500);
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }

        private static SiegableHall hall() {
            return CHSiegeManager.getInstance().getSiegableHall(ClanHallSiege.BANDIT_STRONGHOLD);
        }

        private static ClanHallSiege<?> siege() {
            return hall().getSiege();
        }
    }

    /** The war for the territories of two castles, whose clans the scene brings. The server keeps the war it has planned. */
    @Nested
    @Order(3)
    class WarOfTheTerritories {
        private static final int GLUDIO = 1;
        private static final int DION = 2;
        private static final String QUEST_OF_GLUDIO = "Q00717_ForTheSakeOfTheTerritoryGludio";
        private static final String QUEST_OF_DION = "Q00718_ForTheSakeOfTheTerritoryDion";
        private static final String TO_PROTECT_THE_CATAPULT = "Q00729_ProtectTheTerritoryCatapult";
        private static final String HUNT_FOR_WARSMITHS = "Q00738_DestroyKeyTargets";
        private static final int CATAPULT_OF_GLUDIO = 36_499;
        private static final Location BY_THE_CATAPULT = new Location(-51_650, 156_100, -2_057);
        /** Who fights for Gludio and who for Dion take turns. */
        private static final List<String> THREE_HUNDRED =
                IntStream.range(0, 300).mapToObj(number -> "fighter" + number).toList();

        private static final String ONE_OF_DION = THREE_HUNDRED.get(1);
        private static final Duration LENGTH_OF_A_WAR = Duration.ofHours(2);
        private static final Duration UNTIL_ALL_SEE_EACH_OTHER = Duration.ofSeconds(10);
        private static final List<String> COURSE_OF_THE_WAR = List.of(
                "scheduledStartTWTask",
                "scheduledEndTWTask",
                "scheduledRewardOnlineTask",
                "twStart",
                "registrationOver",
                "registered",
                "fighting",
                "lastWar",
                "nextWar");

        @Autowired
        JdbcClient jdbc;

        @Test
        void war_shouldBeginAtItsHour_countTheSlain_andEndWithItsQuests() {
            inTwoCastles((ofGludio, ofDion) -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    ofGludio.join(fight.player("gludio", PlayerClass.WARLORD, 80, 0));
                    ofDion.join(fight.player("dion", PlayerClass.WARSMITH, 80, 50));
                    fight.player("stranger", PlayerClass.WARLORD, 80, 100);
                });
                fight.record();
                fight.act(() -> war().planWar(ClockBridge.wallMillis()
                        + Duration.ofMinutes(21).toMillis()));
                for (int minute = 0; minute < 20; minute++) {
                    fight.play(Duration.ofSeconds(1));
                    fight.skip(Duration.ofSeconds(59));
                }
                fight.require(
                        "the channel is open, the war has not begun",
                        () -> war().isTWChannelOpen() && !war().isTWInProgress());
                fight.play(Duration.ofSeconds(1));
                fight.skip(Duration.ofSeconds(59));
                fight.play(Duration.ofSeconds(1));
                fight.require("both are told", () -> isTold(fight, MessageKey.TERRITORY_WAR_HAS_BEGUN));
                fight.require("both castles are fought for", () -> areFoughtFor(true));
                fight.require(
                        "each has the quest of its own territory",
                        () -> isOn(fight, "gludio", QUEST_OF_GLUDIO)
                                && !isOn(fight, "gludio", QUEST_OF_DION)
                                && isOn(fight, "dion", QUEST_OF_DION));

                fight.act(() -> {
                    strikeTheCatapult(fight, "gludio", 1);
                    strikeTheCatapult(fight, "stranger", 1);
                });
                fight.require(
                        "only an enemy hurts a catapult",
                        () -> catapult().getCurrentHp() == catapult().getMaxHp());
                fight.act(() -> strikeTheCatapult(fight, "dion", 1));
                fight.require(
                        "the enemy does",
                        () -> catapult().getCurrentHp() < catapult().getMaxHp());

                fight.act(() -> fight.<Player>creature("dion").doDie(fight.<Player>creature("gludio")));
                fight.play(Duration.ofSeconds(5));
                fight.require(
                        "one of the enemies is slain",
                        () -> isOn(fight, "gludio", HUNT_FOR_WARSMITHS)
                                && CharacterValue.named("TerritoryWar", "slain738")
                                                .of(fight.creature("gludio"))
                                        == 1);

                fight.skip(LENGTH_OF_A_WAR);
                fight.play(Duration.ofSeconds(2));
                fight.require("both are told of the end", () -> isTold(fight, MessageKey.TERRITORY_WAR_HAS_ENDED));
                fight.require("the castles have their rest", () -> !war().isTWInProgress() && areFoughtFor(false));
                fight.require(
                        "the quests of the war are over",
                        () -> !isOn(fight, "gludio", QUEST_OF_GLUDIO) && !isOn(fight, "dion", QUEST_OF_DION));
                fight.require("a hunt waits for the next war", () -> isOn(fight, "gludio", HUNT_FOR_WARSMITHS));
                fight.skip(Duration.ofMinutes(11));
                fight.require("the channel is closed", () -> !war().isTWChannelOpen());
            }));
        }

        @Test
        void war_shouldBeginAndEndForThreeHundred_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(this::fightWithThreeHundred);
        }

        private void fightWithThreeHundred(PassWatch passes) {
            inTwoCastles((ofGludio, ofDion) ->
                    RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                        for (int number = 0; number < THREE_HUNDRED.size(); number++) {
                            final String name = THREE_HUNDRED.get(number);
                            final Side side = isOfGludio(number) ? ofGludio : ofDion;
                            fight.act(() -> {
                                final Player fighter = fight.player(name, PlayerClass.WARLORD, 80, 0);
                                fighter.setInvul(true);
                                side.join(fighter);
                                fighter.teleToLocation(BY_THE_CATAPULT, 0, 0);
                                fighter.onTeleported();
                            });
                        }
                        fight.play(UNTIL_ALL_SEE_EACH_OTHER);
                        fight.act(() -> war().planWar(ClockBridge.wallMillis()
                                + Duration.ofMinutes(1).toMillis()));
                        fight.play(Duration.ofSeconds(2));
                        fight.skip(Duration.ofSeconds(57));
                        passes.play(fight, THREE_HUNDRED, "the war begins", Duration.ofSeconds(10), () -> {});
                        fight.require(
                                "everybody has the quest of its territory",
                                () -> areOn(
                                        fight,
                                        _ -> true,
                                        number -> isOfGludio(number) ? QUEST_OF_GLUDIO : QUEST_OF_DION));

                        passes.play(
                                fight,
                                THREE_HUNDRED,
                                "the first blow at the catapult",
                                Duration.ofSeconds(5),
                                () -> strikeTheCatapult(fight, ONE_OF_DION, 1));
                        fight.require(
                                "its defenders are called",
                                () -> areOn(fight, WarOfTheTerritories::isOfGludio, _ -> TO_PROTECT_THE_CATAPULT));
                        passes.play(
                                fight,
                                THREE_HUNDRED,
                                "the catapult falls",
                                Duration.ofSeconds(10),
                                () -> strikeTheCatapult(
                                        fight, ONE_OF_DION, catapult().getMaxHp()));
                        fight.require(
                                "its castle is open",
                                () -> castle(GLUDIO).getDoors().stream().allMatch(Door::isOpen));

                        fight.skip(LENGTH_OF_A_WAR.minusSeconds(40));
                        fight.play(Duration.ofSeconds(1));
                        passes.play(fight, THREE_HUNDRED, "the war ends", Duration.ofSeconds(30), () -> {});
                        fight.require("it is over", () -> !war().isTWInProgress() && areFoughtFor(false));
                        fight.require(
                                "and its quests with it",
                                () -> THREE_HUNDRED.stream()
                                        .noneMatch(name -> isOn(fight, name, QUEST_OF_GLUDIO)
                                                || isOn(fight, name, QUEST_OF_DION)
                                                || isOn(fight, name, TO_PROTECT_THE_CATAPULT)));
                    }));
        }

        /** The clan of a castle, for as long as a scene plays. */
        private final class Side {
            private final int castleId;
            private final Clan clan;

            private Side(int castleId, UUID row) {
                this.castleId = castleId;
                clan = new Clan(IdManager.getInstance().handleOf(row), row, "Castle " + castleId);
                clans().put(clan.getId(), clan);
                clan.setCastleId(castleId);
                own(clan);
            }

            private void join(Player player) {
                clan.addClanMember(player, 0);
                if (clan.getLeader() == null) {
                    clan.setLeader(clan.getClanMember(player.getObjectId()));
                }
                RelationUpdates.changedBothWays(player);
            }

            private void leave() {
                own(null);
                clans().remove(clan.getId());
            }

            /** Without what is stored of the castle and played to its new owner. */
            private void own(Clan owner) {
                ReflectionTestUtils.setField(castle(castleId), "ownerId", owner == null ? 0 : owner.getId());
                war().getTerritory(castleId).setOwnerClan(owner);
            }
        }

        /** The loop of the server waits meanwhile, and its timers with it. */
        private void inTwoCastles(BiConsumer<Side, Side> scene) {
            final UUID gludio = insertClan();
            final UUID dion = insertClan();
            onLoop(() -> {
                final Map<String, Object> ofTheServer = new HashMap<>();
                COURSE_OF_THE_WAR.forEach(field -> ofTheServer.put(field, ReflectionTestUtils.getField(war(), field)));
                ReflectionTestUtils.setField(war(), "scheduledStartTWTask", null);
                ReflectionTestUtils.setField(war(), "twStart", war().getTWStart());
                final Side ofGludio = new Side(GLUDIO, gludio);
                final Side ofDion = new Side(DION, dion);
                try {
                    scene.accept(ofGludio, ofDion);
                } finally {
                    if (war().isTWInProgress()) {
                        ReflectionTestUtils.invokeMethod(war(), "end");
                    }
                    ofGludio.leave();
                    ofDion.leave();
                    ofTheServer.forEach((field, value) -> ReflectionTestUtils.setField(war(), field, value));
                }
                return null;
            });
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "t" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private static boolean isOfGludio(int number) {
            return number % 2 == 0;
        }

        private static void strikeTheCatapult(RecordedFight fight, String name, double damage) {
            catapult().reduceCurrentHp(damage, fight.creature(name), null);
        }

        private static Npc catapult() {
            return World.getNpc(CATAPULT_OF_GLUDIO);
        }

        private static boolean isTold(RecordedFight fight, MessageKey key) {
            final String line = "62%08x".formatted(Integer.reverseBytes(P267Messages.id(key)));
            return fight.got("gludio", line) && fight.got("dion", line);
        }

        private QuestProgress progress(RecordedFight fight, String name, String quest) {
            return context.getBean(Quests.class).byName(fight.creature(name), quest);
        }

        private boolean isOn(RecordedFight fight, String name, String quest) {
            return progress(fight, name, quest).isStarted();
        }

        private boolean areOn(RecordedFight fight, IntPredicate who, IntFunction<String> quest) {
            return IntStream.range(0, THREE_HUNDRED.size())
                    .filter(who)
                    .allMatch(number -> isOn(fight, THREE_HUNDRED.get(number), quest.apply(number)));
        }

        private static boolean areFoughtFor(boolean foughtFor) {
            return Stream.of(GLUDIO, DION).allMatch(id -> castle(id).getZone().isActive() == foughtFor);
        }

        private static Castle castle(int id) {
            return CastleManager.getInstance().getCastleById(id);
        }

        private static TerritoryWarManager war() {
            return TerritoryWarManager.getInstance();
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }
    }

    /** The messenger of a hall speaks for its hall, whoever owns the castle nearby. */
    @Nested
    @Order(3)
    class MessengersOfHalls {
        private enum Messenger {
            LOKEN(35_420, ClanHallSiege.DEVASTATED_CASTLE),
            JACQUARD(35_639, ClanHallSiege.FORTRESS_OF_DEAD);

            private final int npc;
            private final int hall;

            Messenger(int npc, int hall) {
                this.npc = npc;
                this.hall = hall;
            }
        }

        @Autowired
        JdbcClient jdbc;

        /** He speaks from afar: beside him the player would wake the monsters around the hall. */
        @ParameterizedTest
        @EnumSource(Messenger.class)
        void lordOfTheCastleNearby_shouldSeeTheSiegeOfTheHall(Messenger messenger) {
            final UUID leader = insertCharacter(jdbc);
            final UUID row = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(row, "m" + row.toString().replace("-", "").substring(17), leader)
                    .update();
            try {
                onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                    final int[] owner = new int[1];
                    fight.act(() -> owner[0] = castleOf(messenger).getOwnerId());
                    try {
                        fight.act(() -> {
                            final Player lord = fight.player("lord", PlayerClass.WARLORD, 80, 0);
                            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, "Lords");
                            clan.addClanMember(lord, 0);
                            clan.setLeader(clan.getClanMember(lord.getObjectId()));
                            give(castleOf(messenger), clan.getId());
                        });
                        fight.record();
                        fight.act(() -> World.getNpc(messenger.npc).openTalk(fight.creature("lord"), 0));
                        fight.play(Duration.ofSeconds(1));
                        assertThat(fight.got("lord", windowOf(messenger.hall))).isTrue();
                    } finally {
                        fight.act(() -> give(castleOf(messenger), owner[0]));
                    }
                }));
            } finally {
                jdbc.sql("DELETE FROM clans WHERE id = ?").param(row).update();
                jdbc.sql("DELETE FROM characters WHERE id = ?").param(leader).update();
            }
        }

        private static Castle castleOf(Messenger messenger) {
            return World.getNpc(messenger.npc).getCastle();
        }

        private static void give(Castle castle, int clan) {
            ReflectionTestUtils.setField(castle, "ownerId", clan);
        }

        private static String windowOf(int hall) {
            return "c9%08x".formatted(Integer.reverseBytes(hall));
        }
    }

    /** Path to Becoming a Lord in Gludio (708): every link is one the shown page offers, and the castle has a real owner. */
    @Nested
    @Order(3)
    class PathOfALord {
        private static final String QUEST = "Q00708_PathToBecomingALordGludio";
        private static final int GLUDIO = 1;
        private static final int SAYRES = 35_100;
        private static final int PINTER = 30_298;
        private static final int BATHIS = 30_332;
        private static final int SKELETON_SCOUT = 20_045;
        private static final int HEADLESS_KNIGHT = 20_280;
        private static final Map<Integer, Integer> SUPPLIES = Map.of(1_867, 100, 1_865, 100, 1_869, 100, 1_879, 50);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(6);
        /** One of nine brings the knight, so that many without one would be a fault of the quest. */
        private static final int SCOUTS = 200;

        @Autowired
        JdbcClient jdbc;

        @Test
        void lord_shouldBeProclaimed_withTheHelpOfAConfidant_andWaitWhileTheCastleIsLost() {
            final UUID lords = insertClan();
            final UUID rivals = insertClan();
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] owner = new int[1];
                fight.act(() -> {
                    owner[0] = (int) ReflectionTestUtils.getField(gludio(), "ownerId");
                    found(fight, "lord", lords);
                    found(fight, "rival", rivals);
                    final Player confidant = fight.player("confidant", PlayerClass.WARLORD, 80, 50);
                    fight.<Player>creature("lord").getClan().addClanMember(confidant, 0);
                    place(fight, "Sayres", SAYRES, 40);
                    place(fight, "Pinter", PINTER, 60);
                    place(fight, "Bathis", BATHIS, 80);
                    giveGludioTo(fight, "lord");
                    // They came into the world before their clans.
                    Stream.of("lord", "rival", "confidant")
                            .map(fight::<Player>creature)
                            .forEach(RelationUpdates::changedBothWays);
                });
                try {
                    fight.record();
                    play(fight);
                } finally {
                    fight.act(() -> {
                        ReflectionTestUtils.setField(gludio(), "ownerId", owner[0]);
                        Stream.of("lord", "rival")
                                .map(fight::<Player>creature)
                                .forEach(leader ->
                                        clans().remove(leader.getClan().getId()));
                    });
                }
            }));
        }

        private void play(RecordedFight fight) {
            ask(fight, "confidant", "Sayres");
            fight.require("nobody but the lord may begin", () -> fight.read("confidant", "loose the dogs"));
            ask(fight, "lord", "Sayres");
            fight.require("the lord is offered the quest", () -> fight.read("lord", "deserves a noble ruler"));
            follow(fight, "lord", "35100-02.html", "35100-03.html");
            ask(fight, "lord", "Sayres");
            follow(fight, "lord", "35100-05.html");
            requireStep(fight, 2);

            ask(fight, "confidant", "Sayres");
            fight.require("a member may help", () -> fight.read("confidant", "Are you the one who will meet"));
            follow(fight, "confidant", "35100-08.html");
            requireStep(fight, 3);
            ask(fight, "confidant", "Pinter");
            fight.require("Pinter knows the confidant", () -> fight.read("confidant", "very busy"));
            follow(fight, "confidant", "30298-02.html", "30298-03.html");
            requireStep(fight, 4);
            ask(fight, "lord", "Sayres");
            requireStep(fight, 5);

            loseTheCastleAndTakeItBack(fight);

            ask(fight, "lord", "Bathis");
            fight.require("Bathis has news", () -> fight.read("lord", "investigated the caravan"));
            follow(fight, "lord", "30332-02.html");
            requireStep(fight, 6);
            slayTheKnight(fight);
            requireStep(fight, 7);
            ask(fight, "lord", "Bathis");
            follow(fight, "lord", "30332-05.html");
            requireStep(fight, 8);

            fight.act(() -> SUPPLIES.forEach((item, count) -> fight.give(fight.creature("confidant"), item, count)));
            ask(fight, "confidant", "Pinter");
            follow(fight, "confidant", "30298-05.html");
            requireStep(fight, 9);
            fight.require(
                    "the supplies are handed over",
                    () -> SUPPLIES.keySet().stream()
                            .allMatch(item -> fight.<Player>creature("confidant")
                                            .getInventory()
                                            .getInventoryItemCount(item, -1)
                                    == 0));

            ask(fight, "lord", "Sayres");
            follow(fight, "lord", "35100-12.html");
            fight.require(
                    "the town hears of its lord",
                    () -> fight.heard("rival", NpcStringId.S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_GLUDIO_LONG_MAY_HE_REIGN));
            requireStep(fight, 0);
        }

        private void loseTheCastleAndTakeItBack(RecordedFight fight) {
            fight.require("the lord has not been sent away yet", () -> !fight.read("lord", "loose the dogs"));
            fight.act(() -> giveGludioTo(fight, "rival"));
            ask(fight, "lord", "Sayres");
            fight.require("the former lord is sent away", () -> fight.read("lord", "loose the dogs"));
            ask(fight, "lord", "Bathis");
            fight.require("Bathis has nothing for them", () -> !fight.read("lord", "investigated the caravan"));
            requireStep(fight, 5);
            ask(fight, "rival", "Sayres");
            fight.require("the new lord may begin", () -> fight.read("rival", "deserves a noble ruler"));
            fight.act(() -> giveGludioTo(fight, "lord"));
        }

        private static void slayTheKnight(RecordedFight fight) {
            final boolean[] hasCome = new boolean[1];
            for (int scout = 0; (scout < SCOUTS) && !hasCome[0]; scout++) {
                final String name = "scout" + scout;
                fight.act(() -> fight.monster(name, SKELETON_SCOUT, 100).doDie(fight.creature("lord")));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.act(() -> hasCome[0] = World.getNpc(HEADLESS_KNIGHT) != null);
            }
            fight.require("the knight has come", () -> hasCome[0]);
            fight.act(() -> World.getNpc(HEADLESS_KNIGHT).doDie(fight.creature("lord")));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        /** As the menu of the NPC leads to its quests; one of several is chosen from the list. */
        private void ask(RecordedFight fight, String who, String name) {
            fight.act(() -> fight.<Npc>creature(name)
                    .insertObjectIdAndShowChatWindow(
                            fight.creature(who),
                            "<html><body><a action=\"bypass npc_%objectId%_Script\">Quest</a></body></html>"));
            for (String link : List.of("_Script", "_Script " + QUEST)) {
                click(fight, who, () -> "npc_" + fight.creature(name).getObjectId() + link);
            }
        }

        private void follow(RecordedFight fight, String who, String... pages) {
            for (String page : pages) {
                click(fight, who, () -> "Script " + QUEST + " " + page);
            }
        }

        /** A link the page does not offer is refused. */
        @SuppressWarnings("unchecked")
        private void click(RecordedFight fight, String who, Supplier<String> link) {
            fight.play(Duration.ofSeconds(1));
            fight.act(() -> ((ContextCommandHandler<Player, FollowLink>)
                            context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler"))
                    .handle(fight.creature(who), new FollowLink(link.get())));
            fight.play(Duration.ofSeconds(1));
        }

        /** @param step 0 for a quest that is over */
        private static void requireStep(RecordedFight fight, int step) {
            fight.require("the lord is at step " + step, () -> {
                final QuestState state = fight.<Player>creature("lord").getQuestState(QUEST);
                return ((state != null) && state.isStarted() ? state.getCond() : 0) == step;
            });
        }

        private static void place(RecordedFight fight, String name, int template, int x) {
            final Npc npc = new Npc(NpcData.getInstance().getTemplate(template));
            Health.fillHpMp(npc);
            fight.place(name, npc, x);
        }

        private static void found(RecordedFight fight, String name, UUID row) {
            final Player leader = fight.player(name, PlayerClass.WARLORD, 80, 20);
            final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, name);
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            clans().put(clan.getId(), clan);
            leader.setInvul(true);
        }

        private UUID insertClan() {
            final UUID id = EntityIds.next();
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(id, "p" + id.toString().replace("-", "").substring(17), insertCharacter(jdbc))
                    .update();
            return id;
        }

        private static void giveGludioTo(RecordedFight fight, String leader) {
            ReflectionTestUtils.setField(
                    gludio(),
                    "ownerId",
                    fight.<Player>creature(leader).getClan().getId());
        }

        private static Castle gludio() {
            return CastleManager.getInstance().getCastleById(GLUDIO);
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Clan> clans() {
            return (Map<Integer, Clan>) ReflectionTestUtils.getField(ClanTable.getInstance(), "clans");
        }
    }
}
