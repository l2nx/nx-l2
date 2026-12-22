/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import app.l2nx.highfive.repository.clan.model.ClanWar;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanTest {
    private static final int CLAN_ID = 268_435_456;
    private static final int RESTORED_ID = 268_435_470;
    private static final int PRIVILEGES = 0b1011;
    private static final int MAX_NOTICE_LENGTH = 8192;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
    private MockedStatic<ItemManager> itemManager;
    private MockedStatic<CharSummonTable> charSummons;
    private Clan clan;

    @BeforeEach
    void bindClanTable() {
        new IdManager(registry);
        new ClanTable(
                mock(ClanRepository.class),
                mock(ClanNoticeRepository.class),
                mock(ClanRankPrivilegeRepository.class),
                mock(ClanSkillRepository.class),
                mock(ClanSubPledgeRepository.class),
                mock(ClanWarRepository.class),
                mock(CastleStateRepository.class),
                characters,
                mock(JdbcAggregateOperations.class),
                registry,
                mock(BackgroundQueries.class),
                persistence);
        // Restoring a clan restores its warehouse, which reads the pets of control items.
        charSummons = mockStatic(CharSummonTable.class);
        charSummons.when(CharSummonTable::getInstance).thenReturn(mock(CharSummonTable.class));
        itemManager = mockStatic(ItemManager.class);
        itemManager.when(ItemManager::getInstance).thenReturn(mock(ItemManager.class));
        clan = new Clan(CLAN_ID, registry.assignId(CLAN_ID), "Clan");
    }

    @AfterEach
    void releaseSingletons() {
        itemManager.close();
        charSummons.close();
    }

    private Clan restoredClan(int leaderId, int... memberIds) {
        return restoredClan(stored(leaderId, memberIds).build());
    }

    private Clan restoredClan(StoredClan stored) {
        return WorldLoopExtension.callInPass(() -> new Clan(RESTORED_ID, stored));
    }

    private StoredClan.StoredClanBuilder stored(int leaderId, int... memberIds) {
        return StoredClan.builder()
                .row(ClanRow.builder()
                        .id(registry.assignId(RESTORED_ID))
                        .name("Restored")
                        .clanLevel(1)
                        .leaderCharacterId(registry.assignId(leaderId))
                        .build())
                .privileges(List.of())
                .subPledges(List.of())
                .skills(List.of())
                .wars(List.of())
                .members(IntStream.of(memberIds).mapToObj(ClanTest::memberRow).toList());
    }

    private static CharacterClanMember memberRow(int objectId) {
        return CharacterClanMember.builder()
                .objectId(objectId)
                .name("member" + objectId)
                .level(40)
                .classId(0)
                .powerGrade(6)
                .sex(Sex.MALE)
                .race(Race.HUMAN)
                .build();
    }

    private static Player online(Clan clan, int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.isOnline()).thenReturn(true);
        when(player.getClan()).thenReturn(clan);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        WorldLoopExtension.runInPass(() -> clan.getClanMember(objectId).setPlayer(player));
        return player;
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Clan> call) {
            assertThatThrownBy(() -> call.accept(clan))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Clan>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getName (accessor)", Clan::getName),
                    Named.of("setName (accessor)", c -> c.setName("Other")),
                    Named.of("getId (accessor)", Clan::getId),
                    Named.of("getLevel (accessor)", Clan::getLevel),
                    Named.of("setCastleId (accessor)", c -> c.setCastleId(1)),
                    Named.of("getWarehouse (accessor)", Clan::getWarehouse),
                    Named.of("getLeader", Clan::getLeader),
                    Named.of("setLeader", c -> c.setLeader(mock(ClanMember.class))),
                    Named.of("getMembers", Clan::getMembers),
                    Named.of("collectMembers", c -> c.collectMembers(new ArrayList<>())),
                    Named.of("getMembersCount", Clan::getMembersCount),
                    Named.of("getClanMember by id", c -> c.getClanMember(1)),
                    Named.of("getClanMember by name", c -> c.getClanMember("name")),
                    Named.of("isMember", c -> c.isMember(1)),
                    Named.of("getOnlineMembers", c -> c.getOnlineMembers(0)),
                    Named.of("getOnlineMembersCount", Clan::getOnlineMembersCount),
                    Named.of("broadcastToOnlineMembers", c -> c.broadcastToOnlineMembers(ActionCancelled.INSTANCE)),
                    Named.of("broadcastClanStatus", Clan::broadcastClanStatus),
                    Named.of("collectWarList", c -> c.collectWarList(new IntArrayList())),
                    Named.of("collectAttackerList", c -> c.collectAttackerList(new IntArrayList())),
                    Named.of("getLeaderName", Clan::getLeaderName),
                    Named.of("getNotice", Clan::getNotice),
                    Named.of("isAtWarWith", c -> c.isAtWarWith(1)),
                    Named.of("setEnemyClan", c -> c.setEnemyClan(1)),
                    Named.of("deleteEnemyClan", c -> c.deleteEnemyClan(1)),
                    Named.of("deleteAttackerClan", c -> c.deleteAttackerClan(1)),
                    Named.of("isAtWar", Clan::isAtWar),
                    Named.of("getAllSkills", Clan::getAllSkills),
                    Named.of("getSkill", c -> c.getSkill(1)),
                    Named.of("addSkill", c -> c.addSkill(null)),
                    Named.of("getAllSubPledges", Clan::getAllSubPledges),
                    Named.of("getSubPledge", c -> c.getSubPledge(Clan.SUBUNIT_ACADEMY)),
                    Named.of("getRankPrivs", c -> c.getRankPrivs(1)),
                    Named.of("addReputationScore (former synchronized)", c -> c.addReputationScore(1)),
                    Named.of("takeReputationScore (former synchronized)", c -> c.takeReputationScore(1)),
                    Named.of("setRank (former synchronized)", c -> c.setRank(1)),
                    Named.of("addSiegeKill (former atomic)", Clan::addSiegeKill),
                    Named.of("getSiegeDeaths (former atomic)", Clan::getSiegeDeaths),
                    Named.of("getLeaderSubPledge", c -> c.getLeaderSubPledge(1)));
        }

        @Test
        void subPledge_shouldThrow_whenCalledOffTheLoop() {
            final Clan.SubPledge subPledge = new Clan.SubPledge(Clan.SUBUNIT_ROYAL1, "Guard", 0);

            assertThatThrownBy(subPledge::getSkills)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }
    }

    @Nested
    class Restore {
        // Thirty days in milliseconds are more than an int holds.
        @ParameterizedTest(name = "ends in {0} days")
        @CsvSource({"1, true", "-1, false"})
        void clan_shouldKeepAPenaltyThatRuns_howeverLongPenaltiesAre(int days, boolean kept) {
            final int configured = PlayerConfig.ALT_CLAN_JOIN_DAYS;
            PlayerConfig.ALT_CLAN_JOIN_DAYS = 30;
            try {
                final StoredClan stored = stored(10, 10).build();
                final Instant end = WorldLoopExtension.callInPass(
                        () -> Instant.ofEpochMilli(ClockBridge.wallMillis()).plus(Duration.ofDays(days)));

                final Clan restored = restoredClan(stored.toBuilder()
                        .row(stored.row().toBuilder()
                                .characterPenaltyEndsAt(end)
                                .build())
                        .build());

                assertThat(WorldLoopExtension.callInPass(restored::getCharPenaltyExpiryTime))
                        .isEqualTo(kept ? end.toEpochMilli() : 0);
            } finally {
                PlayerConfig.ALT_CLAN_JOIN_DAYS = configured;
            }
        }

        @Test
        void members_shouldForgetALink_onlyOneOfThemHas_orWithoutTheAcademy() {
            final StoredClan stored = stored(10, 10)
                    .members(List.of(
                            memberRow(10),
                            memberRow(20).toBuilder().apprenticeId(30).build(),
                            memberRow(30).toBuilder()
                                    .pledgeType(Clan.SUBUNIT_ACADEMY)
                                    .sponsorId(20)
                                    .build(),
                            memberRow(40).toBuilder().apprenticeId(50).build(),
                            memberRow(50),
                            memberRow(60).toBuilder().apprenticeId(70).build(),
                            memberRow(70).toBuilder().sponsorId(60).build()))
                    .build();

            final Clan restored = restoredClan(stored);

            WorldLoopExtension.runInPass(() -> {
                assertThat(restored.getClanMember(20).getApprentice()).isEqualTo(30);
                assertThat(restored.getClanMember(30).getSponsor()).isEqualTo(20);
                assertThat(restored.getClanMember(40).getApprentice()).isZero();
                assertThat(restored.getClanMember(60).getApprentice()).isZero();
                assertThat(restored.getClanMember(70).getSponsor()).isZero();
            });
        }
    }

    @Nested
    class GetMembers {
        @Test
        void getMembers_shouldKeepRestoreOrder_whenIdsAreNotSorted() {
            final Clan restored = restoredClan(10, 30, 10, 20);

            final List<Integer> actual = WorldLoopExtension.callInPass(() ->
                    restored.getMembers().stream().map(ClanMember::getObjectId).toList());

            assertThat(actual).containsExactly(30, 10, 20);
        }

        @Test
        void getMembers_shouldStayUnchanged_whenMemberIsAddedAfterwards() {
            final Clan restored = restoredClan(10, 10, 20);

            final List<ClanMember> snapshot = WorldLoopExtension.callInPass(() -> {
                final List<ClanMember> members = restored.getMembers();
                restored.setLeader(new ClanMember(restored, memberRow(30)));
                return members;
            });

            final List<String> actual = WorldLoopExtension.callInPass(
                    () -> snapshot.stream().map(ClanMember::getName).toList());
            assertThat(actual).containsExactly("member10", "member20");
            assertThatThrownBy(() -> snapshot.add(snapshot.getFirst()))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void collectMembers_shouldAddMembersInOrder_whenTargetIsLease() {
            final Clan restored = restoredClan(10, 30, 10, 20);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
                    restored.collectMembers(members);
                    return members.stream().map(ClanMember::getObjectId).toList();
                }
            });

            assertThat(actual).containsExactly(30, 10, 20);
        }

        @Test
        void getLeader_shouldBeRestoredLeader_whenLeaderRowIsAmongMembers() {
            final Clan restored = restoredClan(20, 10, 20);

            final int actual =
                    WorldLoopExtension.callInPass(() -> restored.getLeader().getObjectId());

            assertThat(actual).isEqualTo(20);
        }
    }

    @Nested
    class Lookups {
        @Test
        void getClanMember_shouldFindMemberByIdAndName_whenMemberIsOffline() {
            final Clan restored = restoredClan(10, 10, 20);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> List.of(
                    restored.getClanMember(20).getObjectId(),
                    restored.getClanMember("member20").getObjectId(),
                    restored.getMembersCount()));

            assertThat(actual).containsExactly(20, 20, 2);
        }

        @Test
        void getClanMember_shouldReturnNull_whenNoMemberMatches() {
            final Clan restored = restoredClan(10, 10);

            final List<Object> actual = WorldLoopExtension.callInPass(() ->
                    Arrays.asList(restored.getClanMember(99), restored.getClanMember("nobody"), restored.isMember(0)));

            assertThat(actual).containsExactly(null, null, false);
        }

        @Test
        void getLeaderName_shouldReturnNull_whenClanHasNoLeader() {
            final Clan restored = restoredClan(20, 20);

            final List<String> actual =
                    WorldLoopExtension.callInPass(() -> Arrays.asList(clan.getLeaderName(), restored.getLeaderName()));

            assertThat(actual).containsExactly(null, "member20");
        }

        @Test
        void getOnlineMembersCount_shouldCountOnlyOnlineMembers() {
            final Clan restored = restoredClan(10, 10, 20, 30);
            online(restored, 20);

            final int actual = WorldLoopExtension.callInPass(restored::getOnlineMembersCount);

            assertThat(actual).isEqualTo(1);
        }

        @Test
        void getOnlineMembers_shouldExcludeGivenMember() {
            final Clan restored = restoredClan(10, 10, 20, 30);
            online(restored, 20);
            final Player third = online(restored, 30);

            final List<Player> actual = WorldLoopExtension.callInPass(() -> restored.getOnlineMembers(20));

            assertThat(actual).containsExactly(third);
        }
    }

    @Nested
    class Broadcast {
        @Test
        void broadcastToOnlineMembers_shouldReachEveryOnlineMemberOnce_whenRecipientAddsMember() {
            final Clan restored = restoredClan(10, 10, 20, 30);
            final Player first = online(restored, 10);
            final Player second = online(restored, 30);
            final ServerPacket packet = mock(ServerPacket.class, CALLS_REAL_METHODS);
            final ClanMember joining = WorldLoopExtension.callInPass(() -> new ClanMember(restored, memberRow(40)));
            doAnswer(_ -> {
                        restored.setLeader(joining);
                        return null;
                    })
                    .when(first)
                    .sendPacket(packet);

            final int actual = WorldLoopExtension.callInPass(() -> {
                restored.broadcastToOnlineMembers(packet);
                return restored.getMembersCount();
            });

            verify(first, times(1)).sendPacket(packet);
            verify(second, times(1)).sendPacket(packet);
            assertThat(actual).isEqualTo(4);
        }

        @Test
        void broadcastToOtherOnlineMembers_shouldSkipGivenPlayer() {
            final Clan restored = restoredClan(10, 10, 20);
            final Player first = online(restored, 10);
            final Player second = online(restored, 20);
            final ServerPacket packet = mock(ServerPacket.class, CALLS_REAL_METHODS);

            WorldLoopExtension.runInPass(() -> restored.broadcastToOtherOnlineMembers(packet, first));

            verify(first, never()).sendPacket(packet);
            verify(second).sendPacket(packet);
        }
    }

    @Nested
    class Wars {
        @Test
        void collectWarList_shouldKeepDeclarationOrder_whenTargetIsLease() {
            final List<List<Integer>> actual = WorldLoopExtension.callInPass(() -> {
                clan.setEnemyClan(30);
                clan.setEnemyClan(10);
                clan.setEnemyClan(20);
                clan.setAttackerClan(50);
                clan.setAttackerClan(40);
                try (IntSnapshot wars = ScratchBuffers.intEmpty();
                        IntSnapshot attackers = ScratchBuffers.intEmpty()) {
                    clan.collectWarList(wars);
                    clan.collectAttackerList(attackers);
                    return List.of(List.copyOf(wars), List.copyOf(attackers));
                }
            });

            assertThat(actual).containsExactly(List.of(30, 10, 20), List.of(50, 40));
        }

        @Test
        void deleteEnemyClan_shouldEndWar_whenGivenClanId() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                clan.setEnemyClan(30);
                clan.setAttackerClan(30);
                clan.deleteEnemyClan(30);
                clan.deleteAttackerClan(30);
                return List.of(clan.isAtWarWith(30), clan.isAtWarAttacker(30), clan.isAtWar());
            });

            assertThat(actual).containsExactly(false, false, false);
        }

        @Test
        void isAtWarWith_shouldBeTrue_whenWarIsDeclaredOnClan() {
            final Clan enemy = new Clan(CLAN_ID + 1, registry.assignId(CLAN_ID + 1), "Enemy");

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                clan.setEnemyClan(enemy);
                return List.of(clan.isAtWarWith(enemy), enemy.isAtWarWith(clan), clan.isAtWar());
            });

            assertThat(actual).containsExactly(true, false, true);
        }
    }

    @Nested
    class Skills {
        @Test
        void getSkill_shouldFindAddedSkill() {
            final Skill first = skill(1);

            final Skill actual = WorldLoopExtension.callInPass(() -> {
                clan.addSkill(skill(2));
                clan.addSkill(first);
                return clan.getSkill(1);
            });

            assertThat(actual).isSameAs(first);
        }

        @Test
        void getAllSkills_shouldKeepAddOrder() {
            final Skill second = skill(2);
            final Skill first = skill(1);

            final List<Skill> actual = WorldLoopExtension.callInPass(() -> {
                clan.addSkill(second);
                clan.addSkill(first);
                return clan.getAllSkills();
            });

            assertThat(actual).containsExactly(second, first);
        }

        @Test
        void getSkill_shouldReturnNull_whenClanHasNoSuchSkill() {
            final Skill actual = WorldLoopExtension.callInPass(() -> clan.getSkill(1));

            assertThat(actual).isNull();
        }

        @Test
        void isLearnableSubPledgeSkill_shouldBeFalse_whenClanHasNoSuchSubUnit() {
            final Skill skill = skill(1);
            when(skill.getLevel()).thenReturn(1);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> clan.isLearnableSubPledgeSkill(skill, Clan.SUBUNIT_ROYAL1));

            assertThat(actual).isFalse();
        }

        private static Skill skill(int id) {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(id);
            return skill;
        }
    }

    @Nested
    class SiegeCounters {
        @Test
        void addSiegeKill_shouldCountUp() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                clan.addSiegeKill();
                final int returned = clan.addSiegeKill();
                return List.of(returned, clan.getSiegeKills());
            });

            assertThat(actual).containsExactly(2, 2);
        }

        @Test
        void clearSiegeKills_shouldResetCount() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                clan.addSiegeKill();
                clan.addSiegeDeath();
                clan.clearSiegeKills();
                return List.of(clan.getSiegeKills(), clan.getSiegeDeaths());
            });

            assertThat(actual).containsExactly(0, 1);
        }
    }

    @Nested
    class SetRankPrivs {
        @ParameterizedTest(name = "rank {0}")
        @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 10, Integer.MAX_VALUE})
        void setRankPrivs_shouldIgnoreRank_whenOutsideOneToNine(int rank) {
            final List<RankPrivilege> actual = WorldLoopExtension.callInPass(() -> {
                clan.setRankPrivs(rank, PRIVILEGES);
                return clan.privilegeRows();
            });

            assertThat(actual).isEmpty();
        }

        @ParameterizedTest(name = "rank {0}")
        @ValueSource(ints = {1, 5, 9})
        void setRankPrivs_shouldGiveTheRankARow_whenRankIsOneToNine(int rank) {
            final List<RankPrivilege> actual = WorldLoopExtension.callInPass(() -> {
                clan.setRankPrivs(rank, PRIVILEGES);
                return clan.privilegeRows();
            });

            assertThat(actual)
                    .containsExactly(RankPrivilege.builder()
                            .id(new RankPrivilege.Key(registry.assignId(CLAN_ID), rank))
                            .privilegeMask(PRIVILEGES)
                            .build());
        }

        @Test
        void privilegeRows_shouldLeaveOutTheRank_whenItsPrivilegesAreCleared() {
            final List<RankPrivilege> actual = WorldLoopExtension.callInPass(() -> {
                clan.setRankPrivs(5, PRIVILEGES);
                clan.setRankPrivs(5, 0);
                return clan.privilegeRows();
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void setRankPrivs_shouldLeaveTheLeaderAllRights_whenTheirOwnRankLosesThem() {
            final Clan restored = restoredClan(10, 10);
            final Player leader = online(restored, 10);

            final ClanPrivileges actual = WorldLoopExtension.callInPass(() -> {
                restored.setRankPrivs(ClanMemberships.rankOf(leader), 0);
                return ClanMemberships.privilegesOf(leader);
            });

            assertThat(actual).isEqualTo(ClanPrivileges.ALL);
        }

        @Test
        void setRankPrivs_shouldGiveTheRightsToTheRank_andUpdateEverybodyOnce() {
            final Clan restored = restoredClan(30, 30, 10, 20);
            final Player ofRank = online(restored, 10);
            final Player otherRank = online(restored, 20);

            final int actual = WorldLoopExtension.callInPass(() -> {
                restored.getClanMember(10).setPowerGrade(5);
                restored.setRankPrivs(5, PRIVILEGES);
                return ClanMemberships.privilegesOf(ofRank).mask();
            });

            assertThat(actual).isEqualTo(PRIVILEGES);
            verify(ofRank).updateUserInfo();
            verify(otherRank).updateUserInfo();
        }
    }

    @Nested
    class RemoveClanMember {
        private static final long PENALTY_ENDS_AT = 1_760_000_000_000L;

        @ParameterizedTest(name = "unit {0}: penalty until {1}")
        @CsvSource({"0, " + PENALTY_ENDS_AT, "100, " + PENALTY_ENDS_AT, "-1, 0"})
        void removeClanMember_shouldSpareTheAcademyThePenalty(int unit, long expected) {
            final Clan restored = restoredClan(stored(10)
                    .members(List.of(
                            memberRow(10),
                            memberRow(20).toBuilder().pledgeType(unit).build(),
                            memberRow(30).toBuilder().pledgeType(unit).build()))
                    .build());
            final Player online = online(restored, 20);
            doAnswer(call -> {
                        final int objectId = call.getArgument(0);
                        if (objectId == 20) {
                            call.<Consumer<Player>>getArgument(1).accept(online);
                        } else {
                            call.<Consumer<UUID>>getArgument(2).accept(registry.assignId(objectId));
                        }
                        return null;
                    })
                    .when(persistence)
                    .applyToCharacter(anyInt(), any(), any());

            WorldLoopExtension.runInPass(() -> {
                restored.removeClanMember(20, PENALTY_ENDS_AT);
                restored.removeClanMember(30, PENALTY_ENDS_AT);
            });

            verify(online).setClanJoinExpiryTime(expected);
            verify(characters).removeFromClan(30, expected == 0 ? null : Instant.ofEpochMilli(expected), null);
        }

        @ParameterizedTest(name = "nominated {0}, leaves {1}: nominated then {2}")
        @CsvSource({"20, 20, 0", "20, 30, 20"})
        void removeClanMember_shouldEndTheNominationOfTheOneWhoLeaves(int nominated, int leaves, int expected) {
            final Clan restored = restoredClan(10, 10, 20, 30);

            final int actual = WorldLoopExtension.callInPass(() -> {
                restored.setNewLeaderId(nominated);
                restored.removeClanMember(leaves, 0);
                return restored.getNewLeaderId();
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void removeClanMember_shouldTakeSubunitSkillsAndForbiddenItems_fromALeavingPlayer() {
            final Clan restored = restoredClan(stored(10)
                    .subPledges(List.of(SubPledgeRow.builder()
                            .id(new SubPledgeRow.Key(registry.assignId(RESTORED_ID), Clan.SUBUNIT_ROYAL1))
                            .name("Guard")
                            .build()))
                    .members(List.of(
                            memberRow(10),
                            memberRow(20).toBuilder()
                                    .pledgeType(Clan.SUBUNIT_ROYAL1)
                                    .build()))
                    .build());
            final Player leaving = online(restored, 20);
            final Skill ofTheSubunit = mock(Skill.class);
            when(ofTheSubunit.getId()).thenReturn(611);
            doAnswer(call -> {
                        call.<Consumer<Player>>getArgument(1).accept(leaving);
                        return null;
                    })
                    .when(persistence)
                    .applyToCharacter(anyInt(), any(), any());

            WorldLoopExtension.runInPass(() -> {
                restored.addNewSkill(ofTheSubunit, Clan.SUBUNIT_ROYAL1);
                restored.removeClanMember(20, 0);
            });

            verify(leaving).removeSkill(ofTheSubunit, false);
            final InOrder order = inOrder(leaving);
            order.verify(leaving).setClan(null);
            order.verify(leaving).checkItemRestriction();
        }
    }

    @Nested
    class AddClanMember {
        @Test
        void addClanMember_shouldGiveTheLastRank_inTheAcademy() {
            final Player joining = mock(Player.class);
            when(joining.getObjectId()).thenReturn(40);
            when(joining.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
            when(joining.getRace()).thenReturn(Race.HUMAN);
            when(joining.getAppearance()).thenReturn(mock(PlayerAppearance.class));
            when(joining.getClan()).thenReturn(clan);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                clan.addClanMember(joining, Clan.SUBUNIT_ACADEMY);
                return List.of(ClanMemberships.subunitOf(joining), ClanMemberships.rankOf(joining));
            });

            assertThat(actual).containsExactly(Clan.SUBUNIT_ACADEMY, 9);
        }
    }

    @Nested
    class SetNewLeader {
        @Test
        void setNewLeader_shouldGiveAllRightsToTheNewLeader_andLeaveTheOldOneThoseOfTheirRank() {
            final Clan restored = restoredClan(10, 10, 20);
            final Player exLeader = online(restored, 10);
            final Player newLeader = online(restored, 20);

            final List<ClanPrivileges> actual = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<SiegeManager> sieges = mockStatic(SiegeManager.class)) {
                    sieges.when(SiegeManager::getInstance).thenReturn(mock(SiegeManager.class));
                    restored.setRankPrivs(6, PRIVILEGES);
                    restored.setNewLeader(restored.getClanMember(20));
                }
                return List.of(ClanMemberships.privilegesOf(exLeader), ClanMemberships.privilegesOf(newLeader));
            });

            assertThat(actual).containsExactly(new ClanPrivileges(PRIVILEGES), ClanPrivileges.ALL);
        }
    }

    @Nested
    class GetNotice {
        @Test
        void getNotice_shouldStripTags_whenNoticeHasMarkup() {
            final String actual = WorldLoopExtension.callInPass(() -> {
                clan.setNotice("<b>Siege</b> at eight");
                return clan.getNotice();
            });

            assertThat(actual).isEqualTo("Siege at eight");
        }

        @Test
        void getNotice_shouldReturnNull_whenNoticeCarriesBypassAction() {
            final String actual = WorldLoopExtension.callInPass(() -> {
                clan.setNotice("<a action=\"bypass -h admin\">x</a>");
                return clan.getNotice();
            });

            assertThat(actual).isNull();
        }
    }

    @Nested
    class SetNotice {
        @Test
        void noticeRows_shouldHoldNone_whenNoticeIsEmptyAndDisabled() {
            final List<ClanNotice> actual = WorldLoopExtension.callInPass(() -> {
                clan.setNotice("");
                return clan.noticeRows();
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void setNotice_shouldCutNoticeToLimit_whenNoticeIsLonger() {
            final List<ClanNotice> actual = WorldLoopExtension.callInPass(() -> {
                clan.setNotice("a".repeat(MAX_NOTICE_LENGTH + 1));
                return clan.noticeRows();
            });

            assertThat(actual.getFirst().notice()).hasSize(MAX_NOTICE_LENGTH);
        }

        @Test
        void setNoticeEnabled_shouldKeepNotice_whenNoticeIsStored() {
            final List<ClanNotice> actual = WorldLoopExtension.callInPass(() -> {
                clan.setNotice("Siege at eight");
                clan.setNoticeEnabled(true);
                return clan.noticeRows();
            });

            assertThat(actual)
                    .containsExactly(ClanNotice.builder()
                            .clanId(registry.assignId(CLAN_ID))
                            .enabled(true)
                            .notice("Siege at eight")
                            .build());
        }
    }

    @Nested
    class CreateSubPledge {
        private static final int CLAN_LEADER_ID = 268_435_457;
        private static final int REQUESTED_LEADER_ID = 268_435_458;

        private final Player player = mock(Player.class);

        @BeforeEach
        void setClanLeader() {
            final ClanMember clanLeader = mock(ClanMember.class);
            when(clanLeader.getObjectId()).thenReturn(CLAN_LEADER_ID);
            when(clanLeader.getClan()).thenReturn(clan);
            WorldLoopExtension.runInPass(() -> clan.setLeader(clanLeader));
        }

        @Test
        void createSubPledge_shouldSendAcademyMessage_whenAcademyAlreadyExists() {
            final Clan.SubPledge actual = WorldLoopExtension.callInPass(() -> {
                clan.createSubPledge(player, Clan.SUBUNIT_ACADEMY, 0, "Academy");
                return clan.createSubPledge(player, Clan.SUBUNIT_ACADEMY, 0, "Second");
            });

            assertThat(actual).isNull();
            verify(player).tell(MessageKey.YOUR_CLAN_HAS_ALREADY_ESTABLISHED_A_CLAN_ACADEMY);
            verify(player, never()).tell(any(TextKey.class));
            verify(player, never()).tell(any(ServerTextShown.class));
        }

        @Test
        void createSubPledge_shouldKeepAcademyLeaderless_whenLeaderIsRequested() {
            final List<SubPledgeRow> actual = WorldLoopExtension.callInPass(() -> {
                clan.createSubPledge(player, Clan.SUBUNIT_ACADEMY, REQUESTED_LEADER_ID, "Academy");
                return clan.subPledgeRows();
            });

            assertThat(actual)
                    .containsExactly(SubPledgeRow.builder()
                            .id(new SubPledgeRow.Key(registry.assignId(CLAN_ID), Clan.SUBUNIT_ACADEMY))
                            .name("Academy")
                            .build());
        }

        @Test
        void addNewSkill_shouldAddSkillToSubPledgeOnly() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(7);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                clan.createSubPledge(player, Clan.SUBUNIT_ACADEMY, 0, "Academy");
                clan.addNewSkill(skill, Clan.SUBUNIT_ACADEMY);
                return Arrays.asList(
                        clan.getSubPledge(Clan.SUBUNIT_ACADEMY).getSkill(7),
                        clan.getSubPledge(Clan.SUBUNIT_ACADEMY).getSkills(),
                        clan.getSkill(7));
            });

            assertThat(actual).containsExactly(skill, List.of(skill), null);
            verify(player, never()).sendPacket(any(ServerPacket.class));
        }
    }

    @Nested
    class JoinMove {
        // The side that pays or gets paid in a move: the move links nothing when it touches the clan alone.
        private static final UUID PAYER = EntityIds.next();

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void change_shouldLinkTheClanToTheMove_whenMadeInsideOne(Consumer<Clan> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(PAYER), List.of());
                    change.accept(clan);
                });
                return WorldPartition.writeBehind().isLinked(clan.getPersistentId());
            });

            assertThat(actual).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void change_shouldLeaveTheClanToItsWindow_whenMadeOutsideAMove(Consumer<Clan> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                change.accept(clan);
                return WorldPartition.writeBehind().isLinked(clan.getPersistentId());
            });

            assertThat(actual).isFalse();
        }

        static Stream<Named<Consumer<Clan>>> changes() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(370);
            when(skill.getLevel()).thenReturn(1);
            return Stream.of(
                    Named.of("takeReputationScore", c -> c.takeReputationScore(100)),
                    Named.of("addNewSkill", c -> c.addNewSkill(skill)),
                    Named.of("resetBloodAllianceCount", Clan::resetBloodAllianceCount),
                    Named.of("resetBloodOathCount", Clan::resetBloodOathCount),
                    Named.of("setAuctionBiddedAt", c -> c.setAuctionBiddedAt(22)));
        }
    }

    @Nested
    class Rows {
        @Test
        void skillRows_shouldKeepTheSkillsRestoreCouldNotPlace() {
            final ClanSkill unknown = ClanSkill.builder()
                    .id(new ClanSkill.Key(registry.assignId(RESTORED_ID), 999_999, ClanSkillRepository.CLAN_WIDE))
                    .skillLevel(1)
                    .build();
            final Clan restored;
            try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
                skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
                restored = restoredClan(stored(10, 10).skills(List.of(unknown)).build());
            }

            final List<ClanSkill> actual = WorldLoopExtension.callInPass(restored::skillRows);

            assertThat(actual).containsExactly(unknown);
        }

        @Test
        void warRows_shouldHoldTheWarsTheClanDeclared() {
            final Clan enemy = new Clan(CLAN_ID + 1, registry.assignId(CLAN_ID + 1), "Enemy");

            final List<ClanWar> actual = WorldLoopExtension.callInPass(() -> {
                clan.setEnemyClan(enemy);
                enemy.setEnemyClan(clan);
                clan.setAttackerClan(enemy);
                return clan.warRows();
            });

            assertThat(actual)
                    .containsExactly(
                            new ClanWar(new ClanWar.Key(registry.assignId(CLAN_ID), registry.assignId(CLAN_ID + 1))));
        }

        @Test
        void clanRow_shouldKeepTheStoredLeader_whenTheClanWasRestoredWithoutIt() {
            final Clan restored = restoredClan(10, 20);

            final ClanRow actual = WorldLoopExtension.callInPass(restored::clanRow);

            assertThat(actual.leaderCharacterId()).isEqualTo(registry.assignId(10));
        }
    }
}
