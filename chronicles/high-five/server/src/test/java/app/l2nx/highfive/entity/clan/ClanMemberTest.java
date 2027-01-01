/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.siege.SiegeManager;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanMemberTest {
    private static final int OBJECT_ID = 268_480_000;
    private static final int APPRENTICE_ID = 268_480_001;

    private final Clan clan = new Clan(268_435_456, EntityIds.next(), "Clan");
    private final ClanMember member = new ClanMember(clan, row(OBJECT_ID, "Stored", 0));

    private static CharacterClanMember row(int objectId, String name, int apprenticeId) {
        return CharacterClanMember.builder()
                .objectId(objectId)
                .name(name)
                .level(40)
                .classId(PlayerClass.WARRIOR.getId())
                .title("Stored title")
                .powerGrade(6)
                .apprenticeId(apprenticeId)
                .sex(Sex.FEMALE)
                .race(Race.ELF)
                .build();
    }

    private Player player(String name, int level) {
        final Player player = mock(Player.class);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(player.getObjectId()).thenReturn(OBJECT_ID);
        when(player.getName()).thenReturn(name);
        when(player.getLevel()).thenReturn(level);
        when(player.getPlayerClass()).thenReturn(PlayerClass.KNIGHT);
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.getAppearance()).thenReturn(appearance);
        when(player.isOnline()).thenReturn(true);
        when(player.getClan()).thenReturn(clan);
        return player;
    }

    @Nested
    class Getters {
        @Test
        void getName_shouldReturnStoredData_whenMemberIsOffline() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> List.of(
                    member.getName(),
                    member.getLevel(),
                    member.getClassId(),
                    member.getTitle(),
                    member.getSex(),
                    member.isOnline()));

            assertThat(actual).containsExactly("Stored", 40, PlayerClass.WARRIOR.getId(), "Stored title", true, false);
        }

        @Test
        void getName_shouldReturnPlayerData_whenMemberIsOnline() {
            final Player player = player("Renamed", 52);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                member.setPlayer(player);
                return List.of(member.getName(), member.getLevel(), member.getClassId(), member.isOnline());
            });

            assertThat(actual).containsExactly("Renamed", 52, PlayerClass.KNIGHT.getId(), true);
        }

        @Test
        void setPlayer_shouldKeepPlayerData_whenPlayerLogsOff() {
            final Player player = player("Renamed", 52);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                member.setPlayer(player);
                member.setPlayer(null);
                return List.of(member.getName(), member.getLevel(), member.getRaceOrdinal(), member.isOnline());
            });

            assertThat(actual).containsExactly("Renamed", 52, Race.HUMAN.ordinal(), false);
        }
    }

    @Nested
    class SiegeSkills {
        @ParameterizedTest(name = "leads the clan: {0}, which may fight in a siege: {1}")
        @CsvSource({"true, true, 1", "true, false, 0", "false, true, 0"})
        void setPlayer_shouldGiveTheSiegeSkills_onlyToTheLeaderOfAClanThatMayFight(
                boolean leads, boolean mayFight, int given) {
            final Player player = player("Renamed", 52);
            when(player.isClanLeader()).thenReturn(leads);
            final SiegeManager sieges = mock(SiegeManager.class);
            when(sieges.hasSiegeSkills(clan)).thenReturn(mayFight);

            try (MockedStatic<SiegeManager> siegeManager = mockStatic(SiegeManager.class)) {
                siegeManager.when(SiegeManager::getInstance).thenReturn(sieges);
                WorldLoopExtension.runInPass(() -> member.setPlayer(player));
            }

            verify(sieges, times(given)).addSiegeSkills(player);
        }
    }

    @Nested
    class GetApprenticeOrSponsorName {
        @Test
        void getApprenticeOrSponsorName_shouldNameApprentice_whenApprenticeIsMember() {
            final String actual = WorldLoopExtension.callInPass(() -> {
                final ClanMember sponsor = new ClanMember(clan, row(OBJECT_ID + 10, "Sponsor", APPRENTICE_ID));
                clan.setLeader(new ClanMember(clan, row(APPRENTICE_ID, "Apprentice", 0)));
                return sponsor.getApprenticeOrSponsorName();
            });

            assertThat(actual).isEqualTo("Apprentice");
        }

        @Test
        void getApprenticeOrSponsorName_shouldReturnNull_whenApprenticeLeftTheClan() {
            final String actual = WorldLoopExtension.callInPass(() ->
                    new ClanMember(clan, row(OBJECT_ID + 10, "Sponsor", APPRENTICE_ID)).getApprenticeOrSponsorName());

            assertThat(actual).isNull();
        }
    }

    @Nested
    class Membership {
        @Test
        void setters_shouldChangeTheMemberAtOnceAndTheRow_whoeverIsOnline() {
            final ClanTable table = mock(ClanTable.class);
            final List<Integer> actual;
            try (MockedStatic<ClanTable> bridge = mockStatic(ClanTable.class)) {
                bridge.when(ClanTable::getInstance).thenReturn(table);
                actual = WorldLoopExtension.callInPass(() -> {
                    member.setPlayer(player("Online", 40));
                    member.setPowerGrade(3);
                    member.setApprenticeAndSponsor(APPRENTICE_ID, 0);
                    member.setPlayer(null);
                    return List.of(member.getPowerGrade(), member.getApprentice(), member.getSponsor());
                });
            }

            assertThat(actual).containsExactly(3, APPRENTICE_ID, 0);
            verify(table).changeMemberPowerGrade(OBJECT_ID, 3);
            verify(table).changeMemberApprenticeAndSponsor(OBJECT_ID, APPRENTICE_ID, 0);
        }

        @Test
        void getPowerGrade_shouldBeTheRankOfAnOrdinaryMember_whenTheRowHasNone() {
            final int actual = WorldLoopExtension.callInPass(() -> new ClanMember(
                            clan,
                            row(OBJECT_ID, "Stored", 0).toBuilder()
                                    .powerGrade(0)
                                    .build())
                    .getPowerGrade());

            assertThat(actual).isEqualTo(5);
        }

        @Test
        void leader_shouldHaveTheFirstRank_andTheirOwnAgainAfterwards() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                clan.setLeader(member);
                final int leading = member.getPowerGrade();
                clan.setLeader(new ClanMember(clan, row(APPRENTICE_ID, "Next", 0)));
                return List.of(leading, member.getPowerGrade(), member.getOwnPowerGrade());
            });

            assertThat(actual).containsExactly(ClanMember.LEADER_RANK, 6, 6);
        }
    }
}
