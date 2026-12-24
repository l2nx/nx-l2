/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/** Ann leads the clan, Bob is to follow her. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class ClanLeadershipTest {
    private static final int ANN = 1;
    private static final int BOB = 2;
    private static final int SIEGE_LEVEL = 5;

    private final boolean atOnce = PlayerConfig.ALT_CLAN_LEADER_INSTANT_ACTIVATION;
    private final Player ann = WorldTestObjects.player(ANN);
    private final Player bob = WorldTestObjects.player(BOB);
    private final Clan clan = mock(Clan.class);
    private final ClanMember bobsMembership = member(BOB, "Bob");
    private final SiegeManager sieges = mock(SiegeManager.class);
    private final Map<Integer, Player> inTheGame = new HashMap<>(Map.of(ANN, ann, BOB, bob));
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<ClanSkillGrants> grants;

    @BeforeEach
    void setUp() {
        PlayerConfig.ALT_CLAN_LEADER_INSTANT_ACTIVATION = false;
        member(ANN, "Ann");
        when(ann.isClanLeader()).thenReturn(true);
        when(ann.getClan()).thenReturn(clan);
        when(bob.getClan()).thenReturn(clan);
        when(clan.getLeaderId()).thenReturn(ANN);
        when(clan.getLeaderPlayer()).thenReturn(ann);
        when(clan.getLevel()).thenReturn(SIEGE_LEVEL);
        when(sieges.getSiegeClanMinLevel()).thenReturn(SIEGE_LEVEL);
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        open(HtmCache.class).when(HtmCache::getInstance).thenReturn(cache);
        open(SiegeManager.class).when(SiegeManager::getInstance).thenReturn(sieges);
        grants = open(ClanSkillGrants.class);
        open(OfflineRows.class)
                .when(() -> OfflineRows.whenInWorld(anyInt(), any()))
                .thenAnswer(call -> {
                    final Player player = inTheGame.get(call.<Integer>getArgument(0));
                    if (player != null) {
                        call.<Consumer<Player>>getArgument(1).accept(player);
                    }
                    return null;
                });
    }

    @AfterEach
    void restore() {
        statics.forEach(MockedStatic::close);
        PlayerConfig.ALT_CLAN_LEADER_INSTANT_ACTIVATION = atOnce;
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private ClanMember member(int objectId, String name) {
        final ClanMember member = mock(ClanMember.class);
        when(member.getObjectId()).thenReturn(objectId);
        when(member.getName()).thenReturn(name);
        when(member.isOnline()).thenReturn(true);
        when(clan.getClanMember(name)).thenReturn(member);
        when(clan.getClanMember(objectId)).thenReturn(member);
        return member;
    }

    private String shownTo(Player player) {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        return WorldLoopExtension.callInPass(() -> page.getValue().shown().html());
    }

    @Nested
    class Name {
        private void name(Player player, String member) {
            WorldLoopExtension.runInPass(() -> ClanLeadership.name(player, member, 7));
        }

        @Test
        void name_shouldWaitForTheNight() {
            name(ann, "Bob");

            verify(clan).setNewLeaderId(BOB);
            verify(clan, never()).setLeader(any());
            assertThat(shownTo(ann)).contains("9000-07-success.htm");
        }

        @Test
        void name_shouldChangeTheLeaderAtOnce_whenTheServerSaysSo() {
            PlayerConfig.ALT_CLAN_LEADER_INSTANT_ACTIVATION = true;

            name(ann, "Bob");

            verify(clan).setLeader(bobsMembership);
        }

        @Test
        void name_shouldKeepTheFirstOneNamed() {
            when(clan.getNewLeaderId()).thenReturn(3);

            name(ann, "Bob");

            verify(clan, never()).setNewLeaderId(anyInt());
            assertThat(shownTo(ann)).contains("9000-07-in-progress.htm");
        }

        @Test
        void name_shouldRefuse_whoDoesNotLeadTheClan() {
            name(bob, "Ann");

            verify(bob).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            nobodyIsNamed();
        }

        @Test
        void name_shouldRefuse_aStranger() {
            name(ann, "Eve");

            verify(ann)
                    .tell(MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST)
                            .text("Eve")
                            .build());
            nobodyIsNamed();
        }

        @Test
        void name_shouldRefuse_aMemberWhoIsAway() {
            when(bobsMembership.isOnline()).thenReturn(false);

            name(ann, "Bob");

            verify(ann).tell(MessageKey.THAT_PLAYER_IS_NOT_CURRENTLY_ONLINE);
            nobodyIsNamed();
        }

        @Test
        void name_shouldRefuse_aMemberOfTheAcademy() {
            when(bobsMembership.getPledgeType()).thenReturn(Clan.SUBUNIT_ACADEMY);

            name(ann, "Bob");

            verify(ann).tell(MessageKey.THAT_PRIVILEGE_CANNOT_BE_GRANTED_TO_A_CLAN_ACADEMY_MEMBER);
            nobodyIsNamed();
        }

        @Test
        void name_shouldDoNothing_whenTheLeaderNamesHerself() {
            name(ann, "Ann");

            nobodyIsNamed();
        }

        private void nobodyIsNamed() {
            verify(clan, never()).setNewLeaderId(anyInt());
            verify(clan, never()).setLeader(any());
        }
    }

    @Nested
    class Withdraw {
        private void withdraw(Player player) {
            WorldLoopExtension.runInPass(() -> ClanLeadership.withdraw(player, 7));
        }

        @Test
        void withdraw_shouldTakeTheNameBack() {
            when(clan.getNewLeaderId()).thenReturn(BOB);

            withdraw(ann);

            verify(clan).setNewLeaderId(0);
            assertThat(shownTo(ann)).contains("9000-07-canceled.htm");
        }

        @Test
        void withdraw_shouldSaySo_whenNobodyIsNamed() {
            withdraw(ann);

            verify(clan, never()).setNewLeaderId(anyInt());
            assertThat(shownTo(ann)).contains("You don't have clan leader delegation applications submitted yet!");
        }

        @Test
        void withdraw_shouldRefuse_whoDoesNotLeadTheClan() {
            when(clan.getNewLeaderId()).thenReturn(BOB);

            withdraw(bob);

            verify(bob).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            verify(clan, never()).setNewLeaderId(anyInt());
        }
    }

    @Nested
    class InTheNight {
        @ParameterizedTest(name = "named: {0}, leads the clan then: {1}")
        @CsvSource({BOB + ", true", "0, false", "99, false"})
        void changeNamed_shouldGiveTheClanToWhoIsNamedAndStillInIt(int named, boolean changed) {
            when(clan.getNewLeaderId()).thenReturn(named);
            final ClanTable clans = mock(ClanTable.class);
            when(clans.getClans()).thenReturn(List.of(clan));
            open(ClanTable.class).when(ClanTable::getInstance).thenReturn(clans);

            WorldLoopExtension.runInPass(ClanLeadership::changeNamed);
            WorldLoopExtension.passAfter(Duration.ofMillis(100));

            verify(clan, times(changed ? 1 : 0)).setLeader(bobsMembership);
            verify(clan, times(changed ? 1 : 0)).setNewLeaderId(0);
        }
    }

    @Nested
    class Change {
        private void change() {
            WorldLoopExtension.runInPass(() -> ClanLeadership.change(clan, bobsMembership));
        }

        @Test
        void change_shouldTellTheClan() {
            change();

            verify(clan).broadcastClanStatus();
            verify(clan)
                    .broadcastToOnlineMembers(
                            MessageShown.builder(MessageKey.CLAN_LORD_PRIVILEGES_HAVE_BEEN_TRANSFERRED_TO_C1)
                                    .text("Bob")
                                    .build());
        }

        @Test
        void change_shouldGiveALeader_toAClanRestoredWithoutOne() {
            when(clan.getLeaderId()).thenReturn(0);
            when(clan.getLeaderPlayer()).thenReturn(null);

            change();

            verify(clan).setLeader(bobsMembership);
            verify(clan).broadcastClanStatus();
        }

        /** The skills of a siege go by the one who leads the clan at that moment. */
        @Test
        void change_shouldMoveTheSkillsOfASiege_aroundTheChange() {
            when(bob.isClanLeader()).thenReturn(true);

            change();

            final InOrder order = inOrder(sieges, clan);
            order.verify(sieges).removeSiegeSkills(ann);
            order.verify(clan).setLeader(bobsMembership);
            order.verify(sieges).addSiegeSkills(bob);
        }

        @Test
        void change_shouldMoveNoSkillsOfASiege_whenTheClanIsTooSmallForOne() {
            when(clan.getLevel()).thenReturn(SIEGE_LEVEL - 1);
            when(bob.isClanLeader()).thenReturn(true);

            change();

            verify(sieges, never()).removeSiegeSkills(any());
            verify(sieges, never()).addSiegeSkills(any());
        }

        /** Only a leader rides a wyvern. */
        @ParameterizedTest(name = "flying: {0}")
        @ValueSource(booleans = {true, false})
        void change_shouldTakeTheFormerLeaderOffAWyvern(boolean flying) {
            when(ann.isFlying()).thenReturn(flying);

            try (MockedStatic<Mounts> mounts = mockStatic(Mounts.class)) {
                change();

                mounts.verify(() -> Mounts.dismount(ann), times(flying ? 1 : 0));
            }
        }

        @Test
        void change_shouldTakeFromTheFormerLeaderWhatOnlyALeaderHas() {
            change();

            grants.verify(() -> ClanSkillGrants.refresh(ann));
            verify(ann).checkItemRestriction();
            verify(ann).broadcastUserInfo();
        }

        /** By the time the row of the character is free another one may lead the clan. */
        @Test
        void change_shouldGiveNothing_toWhoLeadsTheClanNoMore() {
            change();

            grants.verify(() -> ClanSkillGrants.refresh(bob), never());
            verify(sieges, never()).addSiegeSkills(any());
        }

        @Test
        void change_shouldWork_whenBothAreAway() {
            inTheGame.clear();
            when(clan.getLeaderPlayer()).thenReturn(null);

            change();

            verify(clan).setLeader(bobsMembership);
            grants.verifyNoInteractions();
        }

        @Test
        void change_shouldGiveALeader_toAClanWithoutOne() {
            when(clan.getClanMember(ANN)).thenReturn(null);
            when(clan.getLeaderPlayer()).thenReturn(null);

            change();

            verify(clan).setLeader(bobsMembership);
            verify(ann, never()).checkItemRestriction();
        }
    }
}
