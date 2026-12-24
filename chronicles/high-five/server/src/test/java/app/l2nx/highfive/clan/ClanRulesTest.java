/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRulesTest {
    private static final int INVITER = 1;
    private static final int TARGET = 2;
    private static final int LEADER = 3;
    private static final int MAIN = 0;

    private final Clan clan = mock(Clan.class);
    private final Player inviter = mock(Player.class);
    private final Player target = mock(Player.class);
    private final ClanFounding founding = mock(ClanFounding.class);
    private final MockedStatic<ClanFounding> foundings = mockStatic(ClanFounding.class);
    private final ClanSubunits subunits = mock(ClanSubunits.class);
    private final List<ClanMember> members = new ArrayList<>();

    @BeforeEach
    void setUp() {
        foundings.when(ClanFounding::getInstance).thenReturn(founding);
        when(clan.getName()).thenReturn("Knights");
        when(clan.getLeaderId()).thenReturn(LEADER);
        when(clan.getSubunits()).thenReturn(subunits);
        when(clan.getMembers()).thenReturn(members);
        when(inviter.getObjectId()).thenReturn(INVITER);
        when(inviter.getClan()).thenReturn(clan);
        when(inviter.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        when(inviter.hasAccess(ClanAccess.REMOVE_MEMBER)).thenReturn(true);
        when(target.getObjectId()).thenReturn(TARGET);
        when(target.getName()).thenReturn("Newcomer");
        when(target.getLevel()).thenReturn(80);
        when(target.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
    }

    @AfterEach
    void close() {
        foundings.close();
    }

    @Nested
    class MayInvite {
        @Test
        void mayInvite_shouldTakeWhoIsFree() {
            assertThat(mayInvite(MAIN)).isTrue();
        }

        static Stream<Arguments> refusals() {
            return Stream.of(
                    refusal(
                            "the inviter has no right to it",
                            MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT,
                            test -> when(test.inviter.hasAccess(ClanAccess.INVITE_MEMBER))
                                    .thenReturn(false)),
                    refusal(
                            "the inviter asks themselves",
                            MessageKey.YOU_CANNOT_ASK_YOURSELF_TO_APPLY_TO_A_CLAN,
                            test -> when(test.target.getObjectId()).thenReturn(INVITER)),
                    refusal(
                            "the clan has just expelled somebody",
                            MessageKey
                                    .AFTER_A_CLAN_MEMBER_IS_DISMISSED_FROM_A_CLAN_THE_CLAN_MUST_WAIT_AT_LEAST_A_DAY_BEFORE_ACCEPTING_A_NEW_MEMBER,
                            test -> when(test.clan.getCharPenaltyExpiryTime()).thenAnswer(_ -> aMomentLater())));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusals")
        void mayInvite_shouldSayWhyNot(Consumer<ClanRulesTest> given, MessageKey reason) {
            given.accept(ClanRulesTest.this);

            assertThat(mayInvite(MAIN)).isFalse();
            verify(inviter).tell(reason);
        }

        static Stream<Arguments> refusalsWithTheName() {
            return Stream.of(
                    refusal(
                            "the target has a clan",
                            MessageKey.S1_IS_ALREADY_A_MEMBER_OF_ANOTHER_CLAN,
                            test -> when(test.target.getClanId()).thenReturn(9)),
                    refusal(
                            "the target is founding a clan",
                            MessageKey.S1_IS_ALREADY_A_MEMBER_OF_ANOTHER_CLAN,
                            test -> when(test.founding.isFounding(test.target)).thenReturn(true)),
                    refusal(
                            "the target has just left a clan",
                            MessageKey
                                    .C1_CANNOT_JOIN_THE_CLAN_BECAUSE_ONE_DAY_HAS_NOT_YET_PASSED_SINCE_THEY_LEFT_ANOTHER_CLAN,
                            test -> when(test.target.getClanJoinExpiryTime()).thenAnswer(_ -> aMomentLater())));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusalsWithTheName")
        void mayInvite_shouldNameTheTarget(Consumer<ClanRulesTest> given, MessageKey reason) {
            given.accept(ClanRulesTest.this);

            assertThat(mayInvite(MAIN)).isFalse();
            verify(inviter).tell(MessageShown.builder(reason).text("Newcomer").build());
        }

        @Test
        void mayInvite_shouldRefuseASubunitTheClanDoesNotHave() {
            assertThat(mayInvite(Clan.SUBUNIT_ROYAL1)).isFalse();
            verify(inviter).tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
        }

        @ParameterizedTest(name = "a {1} of level {0}: {2}")
        @CsvSource({"40, WARRIOR, true", "41, WARRIOR, false", "40, GLADIATOR, false"})
        void mayInvite_shouldTakeOnlyBeginnersIntoTheAcademy(int level, PlayerClass playerClass, boolean admitted) {
            final ClanSubunit academy = mock(ClanSubunit.class);
            when(subunits.get(Clan.SUBUNIT_ACADEMY)).thenReturn(academy);
            when(target.getLevel()).thenReturn(level);
            when(target.getPlayerClass()).thenReturn(playerClass);

            assertThat(mayInvite(Clan.SUBUNIT_ACADEMY)).isEqualTo(admitted);
        }

        @ParameterizedTest(name = "clan level {0}, subunit {1}, reinforced {2}: {3} members")
        @CsvSource({
            "0, 0, false, 10",
            "1, 0, false, 15",
            "2, 0, false, 20",
            "3, 0, false, 30",
            "4, 0, false, 40",
            "11, 0, false, 40",
            "11, -1, false, 20",
            "10, 100, false, 20",
            "11, 200, false, 30",
            "9, 1001, false, 10",
            "9, 1001, true, 25"
        })
        void mayInvite_shouldTakeNobodyAboveTheLimit(int clanLevel, int subunit, boolean reinforced, int most) {
            when(clan.getLevel()).thenReturn(clanLevel);
            final ClanSubunit unit = mock(ClanSubunit.class);
            when(unit.isReinforced()).thenReturn(reinforced);
            when(subunits.get(subunit)).thenReturn(unit);
            when(target.getLevel()).thenReturn(20);
            when(target.getPlayerClass()).thenReturn(PlayerClass.WARRIOR);
            // Those of another subunit do not count.
            members.addAll(Collections.nCopies(most, memberOf(subunit + 1)));
            members.addAll(Collections.nCopies(most - 1, memberOf(subunit)));
            assertThat(mayInvite(subunit)).as("one place left").isTrue();

            members.add(memberOf(subunit));

            assertThat(mayInvite(subunit)).as("full").isFalse();
            if (subunit == MAIN) {
                verify(inviter)
                        .tell(MessageShown.builder(
                                        MessageKey.S1_IS_FULL_AND_CANNOT_ACCEPT_ADDITIONAL_CLAN_MEMBERS_AT_THIS_TIME)
                                .text("Knights")
                                .build());
            } else {
                verify(inviter)
                        .tell(
                                MessageKey
                                        .THE_ACADEMY_ROYAL_GUARD_ORDER_OF_KNIGHTS_IS_FULL_AND_CANNOT_ACCEPT_NEW_MEMBERS_AT_THIS_TIME);
            }
        }
    }

    @Nested
    class RefusalToLeave {
        @Test
        void refusalToLeave_shouldKeepTheLeaderAndWhoFights() {
            assertThat(ClanRules.refusalToLeave(inviter)).isNull();

            when(inviter.isInCombat()).thenReturn(true);
            assertThat(ClanRules.refusalToLeave(inviter))
                    .isEqualTo(MessageKey.YOU_CANNOT_LEAVE_A_CLAN_WHILE_ENGAGED_IN_COMBAT);

            when(inviter.isClanLeader()).thenReturn(true);
            assertThat(ClanRules.refusalToLeave(inviter))
                    .isEqualTo(MessageKey.A_CLAN_LEADER_CANNOT_WITHDRAW_FROM_THEIR_OWN_CLAN);

            when(inviter.getClan()).thenReturn(null);
            assertThat(ClanRules.refusalToLeave(inviter))
                    .isEqualTo(MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION);
        }
    }

    @Nested
    class RefusalToExpel {
        @ParameterizedTest(name = "member {0}, online {1}, in combat {2}: {3}")
        @CsvSource({
            "2, true, false,",
            "2, false, false,",
            "2, true, true, A_CLAN_MEMBER_MAY_NOT_BE_DISMISSED_DURING_COMBAT",
            "1, true, false, YOU_CANNOT_DISMISS_YOURSELF",
            "3, true, false, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT"
        })
        void refusalToExpel_shouldProtectTheLeaderAndWhoFights(
                int memberId, boolean online, boolean fighting, MessageKey reason) {
            final ClanMember member = mock(ClanMember.class);
            when(member.getObjectId()).thenReturn(memberId);
            when(member.isOnline()).thenReturn(online);
            when(member.getPlayer()).thenReturn(online ? target : null);
            when(target.isInCombat()).thenReturn(fighting);

            assertThat(ClanRules.refusalToExpel(inviter, member)).isEqualTo(reason);
        }

        @Test
        void refusalToExpel_shouldAskForTheRight() {
            when(inviter.hasAccess(ClanAccess.REMOVE_MEMBER)).thenReturn(false);
            assertThat(ClanRules.refusalToExpel(inviter, null)).isEqualTo(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);

            when(inviter.getClan()).thenReturn(null);
            assertThat(ClanRules.refusalToExpel(inviter, null))
                    .isEqualTo(MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION);
            verify(inviter, never()).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        }
    }

    private static Arguments refusal(String name, MessageKey reason, Consumer<ClanRulesTest> given) {
        return arguments(named(name, given), reason);
    }

    private static long aMomentLater() {
        return ClockBridge.wallMillis() + 1;
    }

    private static ClanMember memberOf(int subunit) {
        final ClanMember member = mock(ClanMember.class);
        when(member.getPledgeType()).thenReturn(subunit);
        return member;
    }

    private boolean mayInvite(int subunit) {
        return WorldLoopExtension.callInPass(() -> ClanRules.mayInvite(inviter, target, subunit));
    }
}
