/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.NameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanSubunitManagementTest {
    private static final int LEADER = 1;
    private static final int BOB = 2;

    private final Player leader = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final ClanMember bobsMembership = member(BOB);
    private final ClanMember leadersMembership = member(LEADER);
    private final ClanSubunits subunits = new ClanSubunits();
    private final NameSettings namesBefore = GameSettings.NAMES.get();
    private final int guardCostBefore = FeatureConfig.ROYAL_GUARD_COST;
    private final int knightCostBefore = FeatureConfig.KNIGHT_UNIT_COST;
    private final int reinforcementCostBefore = FeatureConfig.KNIGHT_REINFORCE_COST;
    private MockedStatic<ClanTable> table;

    private static ClanMember member(int handle) {
        final ClanMember member = mock(ClanMember.class);
        when(member.getObjectId()).thenReturn(handle);
        return member;
    }

    /** It can afford any subunit. */
    @BeforeEach
    void leaderOfAGrownClan() {
        ReflectionTestUtils.setField(
                GameSettings.NAMES,
                "value",
                new NameSettings(namesBefore.character(), namesBefore.pet(), Pattern.compile("[A-Za-z]+")));
        FeatureConfig.ROYAL_GUARD_COST = 5_000;
        FeatureConfig.KNIGHT_UNIT_COST = 10_000;
        FeatureConfig.KNIGHT_REINFORCE_COST = 5_000;
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClan()).thenReturn(clan);
        when(bobsMembership.getName()).thenReturn("Bob");
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getLevel()).thenReturn(11);
        when(clan.getReputationScore()).thenReturn(10_000);
        when(clan.getLeaderId()).thenReturn(LEADER);
        when(clan.getSubunits()).thenReturn(subunits);
        when(clan.getClanMember("Bob")).thenReturn(bobsMembership);
        when(clan.getClanMember("Ann")).thenReturn(leadersMembership);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClans()).thenReturn(List.of(clan));
        table = mockStatic(ClanTable.class);
        table.when(ClanTable::getInstance).thenReturn(clans);
    }

    @AfterEach
    void restore() {
        table.close();
        ReflectionTestUtils.setField(GameSettings.NAMES, "value", namesBefore);
        FeatureConfig.ROYAL_GUARD_COST = guardCostBefore;
        FeatureConfig.KNIGHT_UNIT_COST = knightCostBefore;
        FeatureConfig.KNIGHT_REINFORCE_COST = reinforcementCostBefore;
    }

    private void found(int kind, String name, String captain) {
        WorldLoopExtension.runInPass(() -> ClanSubunitManagement.found(leader, kind, name, captain));
    }

    private void has(int type, String name, int leaderId) {
        WorldLoopExtension.runInPass(() -> subunits.add(new ClanSubunit(type, name, leaderId)));
    }

    private List<Integer> types() {
        return WorldLoopExtension.callInPass(
                () -> subunits.getAll().stream().map(ClanSubunit::getType).toList());
    }

    private void reinforce(int type) {
        WorldLoopExtension.runInPass(() -> ClanSubunitManagement.reinforce(leader, type));
    }

    private List<Integer> reinforced() {
        return WorldLoopExtension.callInPass(() -> subunits.getAll().stream()
                .filter(ClanSubunit::isReinforced)
                .map(ClanSubunit::getType)
                .toList());
    }

    private int ledByBob() {
        return WorldLoopExtension.callInPass(() -> subunits.getLedBy(BOB));
    }

    @ParameterizedTest(name = "{0} costs {1}")
    @CsvSource({"100, 5000", "1001, 10000"})
    void found_shouldGiveTheClanASubunitWithItsCaptain_forReputation(int kind, int cost) {
        found(kind, "Guard", "Bob");

        assertThat(types()).containsExactly(kind);
        assertThat(ledByBob()).isEqualTo(kind);
        verify(clan).takeReputationScore(cost);
        verify(clan).broadcastClanStatus();
    }

    @Test
    void found_shouldGiveTheNextOneOfItsKind_untilTheClanHasThemAll() {
        has(Clan.SUBUNIT_KNIGHT1, "First", 0);
        has(Clan.SUBUNIT_KNIGHT2, "Second", 0);
        found(Clan.SUBUNIT_KNIGHT1, "Third", "Bob");
        assertThat(ledByBob()).isEqualTo(Clan.SUBUNIT_KNIGHT3);
        has(Clan.SUBUNIT_KNIGHT4, "Fourth", 0);
        final ClanMember carol = member(3);
        when(clan.getClanMember("Carol")).thenReturn(carol);

        found(Clan.SUBUNIT_KNIGHT1, "Fifth", "Carol");

        assertThat(types()).hasSize(4);
        verify(leader).tell(ServerText.SUBPLEDGES_FULL);
    }

    @Test
    void found_shouldGiveOneAcademy_whichNobodyLeadsAndCostsNothing() {
        when(clan.getReputationScore()).thenReturn(-1);

        found(Clan.SUBUNIT_ACADEMY, "Academy", null);
        found(Clan.SUBUNIT_ACADEMY, "Second", null);

        assertThat(types()).containsExactly(Clan.SUBUNIT_ACADEMY);
        verify(clan, never()).takeReputationScore(anyInt());
        verify(leader).tell(MessageKey.YOUR_CLAN_HAS_ALREADY_ESTABLISHED_A_CLAN_ACADEMY);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "no leader, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "small, THE_CONDITIONS_NECESSARY_TO_CREATE_A_MILITARY_UNIT_HAVE_NOT_BEEN_MET",
        "poor, THE_CLAN_REPUTATION_SCORE_IS_TOO_LOW",
        "stranger, THE_CAPTAIN_OF_THE_ROYAL_GUARD_CANNOT_BE_APPOINTED",
        "in the academy, THE_CAPTAIN_OF_THE_ROYAL_GUARD_CANNOT_BE_APPOINTED",
        "leads another, THE_CAPTAIN_OF_THE_ROYAL_GUARD_CANNOT_BE_APPOINTED"
    })
    void found_shouldBeRefused(String why, MessageKey refusal) {
        when(leader.isClanLeader()).thenReturn(!why.equals("no leader"));
        when(clan.getLevel()).thenReturn(why.equals("small") ? 5 : 11);
        when(clan.getReputationScore()).thenReturn(why.equals("poor") ? 4_999 : 5_000);
        when(bobsMembership.getPledgeType()).thenReturn(why.equals("in the academy") ? Clan.SUBUNIT_ACADEMY : 0);
        has(Clan.SUBUNIT_KNIGHT1, "Knights", why.equals("leads another") ? BOB : 0);

        found(Clan.SUBUNIT_ROYAL1, "Guard", why.equals("stranger") ? "Eve" : "Bob");

        assertThat(types()).containsExactly(Clan.SUBUNIT_KNIGHT1);
        verify(leader).tell(refusal);
    }

    @Test
    void reinforce_shouldChargeForEachOrder_andOnlyOnce() {
        when(clan.getLevel()).thenReturn(9);
        has(Clan.SUBUNIT_KNIGHT1, "First", 0);
        has(Clan.SUBUNIT_KNIGHT2, "Second", 0);
        has(Clan.SUBUNIT_KNIGHT3, "Third", 0);

        reinforce(Clan.SUBUNIT_KNIGHT1);
        reinforce(Clan.SUBUNIT_KNIGHT3);
        reinforce(Clan.SUBUNIT_KNIGHT1);

        assertThat(reinforced()).containsExactly(Clan.SUBUNIT_KNIGHT1, Clan.SUBUNIT_KNIGHT3);
        verify(clan, times(2)).takeReputationScore(5_000);
        verify(leader, times(2)).tell(ServerText.KNIGHTS_REINFORCED);
        verify(leader).tell(ServerText.KNIGHTS_REINFORCED_ALREADY);
    }

    @Test
    void reinforce_shouldTakeOneOfTwoOrders_whenTheReputationIsEnoughForOne() {
        when(clan.getReputationScore()).thenReturn(5_000);
        doAnswer(_ -> when(clan.getReputationScore()).thenReturn(0)).when(clan).takeReputationScore(5_000);
        has(Clan.SUBUNIT_KNIGHT1, "First", 0);
        has(Clan.SUBUNIT_KNIGHT2, "Second", 0);

        WorldLoopExtension.runInPass(() -> {
            ClanSubunitManagement.reinforce(leader, Clan.SUBUNIT_KNIGHT1);
            ClanSubunitManagement.reinforce(leader, Clan.SUBUNIT_KNIGHT2);
        });

        assertThat(reinforced()).containsExactly(Clan.SUBUNIT_KNIGHT1);
        verify(clan).takeReputationScore(anyInt());
        verify(leader).tell(MessageKey.THE_CLAN_REPUTATION_SCORE_IS_TOO_LOW);
    }

    @Test
    void rename_shouldBeRefused_whenTheCommandNamesNoSubunitByNumber() {
        final String command = "rename_pledge first Shield";
        final VillageMaster master = mock(VillageMaster.class);
        doCallRealMethod().when(master).onBypassFeedback(leader, command);
        has(Clan.SUBUNIT_KNIGHT1, "Knights", 0);

        WorldLoopExtension.runInPass(() -> master.onBypassFeedback(leader, command));

        verify(leader).tell(ServerText.SUBPLEDGE_DOES_NOT_EXIST);
    }

    @ParameterizedTest(name = "leader {0}, clan level {1}, reputation {2}, type {3}")
    @CsvSource({
        "false, 11, 10000, 1001",
        "true, 8, 10000, 1001",
        "true, 11, 4999, 1001",
        "true, 11, 10000, 1002",
        "true, 11, 10000, 100",
        "true, 11, 10000, -1",
        "true, 11, 10000, 0"
    })
    void reinforce_shouldBeRefused(boolean byTheLeader, int level, int reputation, int type) {
        when(leader.isClanLeader()).thenReturn(byTheLeader);
        when(clan.getLevel()).thenReturn(level);
        when(clan.getReputationScore()).thenReturn(reputation);
        has(Clan.SUBUNIT_KNIGHT1, "Knights", 0);
        has(Clan.SUBUNIT_ROYAL1, "Guard", 0);
        has(Clan.SUBUNIT_ACADEMY, "Academy", 0);

        reinforce(type);

        assertThat(reinforced()).isEmpty();
        verify(clan, never()).takeReputationScore(anyInt());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "G, CLAN_NAME_IS_INVALID",
        "Gu4rd, CLAN_NAME_IS_INVALID",
        "Seventeenletterss, CLAN_NAME_S_LENGTH_IS_INCORRECT"
    })
    void name_shouldBeRefused_forANewSubunitAndForAnOldOne(String name, MessageKey refusal) {
        has(Clan.SUBUNIT_KNIGHT1, "Knights", 0);

        found(Clan.SUBUNIT_ROYAL1, name, "Bob");
        WorldLoopExtension.runInPass(() -> ClanSubunitManagement.rename(leader, Clan.SUBUNIT_KNIGHT1, name));

        assertThat(types()).containsExactly(Clan.SUBUNIT_KNIGHT1);
        assertThat(WorldLoopExtension.callInPass(() -> subunits.findByName("Knights")))
                .isNotNull();
        verify(leader, times(2)).tell(refusal);
    }

    @ParameterizedTest(name = "a new one: {0}")
    @ValueSource(booleans = {false, true})
    void name_shouldBeRefused_whenASubunitOfAnyClanHasIt(boolean founded) {
        has(Clan.SUBUNIT_KNIGHT1, "Guard", 0);
        has(Clan.SUBUNIT_KNIGHT2, "Shield", 0);

        if (founded) {
            found(Clan.SUBUNIT_ROYAL1, "gUARD", "Bob");
        } else {
            WorldLoopExtension.runInPass(() -> ClanSubunitManagement.rename(leader, Clan.SUBUNIT_KNIGHT2, "gUARD"));
        }

        assertThat(types()).containsExactly(Clan.SUBUNIT_KNIGHT1, Clan.SUBUNIT_KNIGHT2);
        assertThat(WorldLoopExtension.callInPass(() -> subunits.findByName("Shield")))
                .isNotNull();
        verify(leader)
                .tell(MessageShown.of(
                        MessageKey.ANOTHER_MILITARY_UNIT_IS_ALREADY_USING_THAT_NAME_PLEASE_ENTER_A_DIFFERENT_NAME));
    }

    @ParameterizedTest(name = "by the leader: {0}, {1}")
    @CsvSource({"true, Bob, true", "false, Bob, false", "true, Ann, false"})
    void appointCaptain_shouldTakeSomebodyOfTheMainUnit_butNotTheLeader(
            boolean byTheLeader, String captain, boolean appointed) {
        when(leader.isClanLeader()).thenReturn(byTheLeader);
        has(Clan.SUBUNIT_ROYAL1, "Guard", 0);

        WorldLoopExtension.runInPass(() -> ClanSubunitManagement.appointCaptain(leader, "Guard", captain));

        assertThat(ledByBob()).isEqualTo(appointed ? Clan.SUBUNIT_ROYAL1 : 0);
        assertThat(WorldLoopExtension.callInPass(() -> subunits.getLedBy(LEADER)))
                .isZero();
        verify(clan, times(appointed ? 1 : 0)).broadcastToOnlineMembers(any(MessageShown.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Shield", "GUARD"})
    void rename_shouldChangeTheName(String name) {
        has(Clan.SUBUNIT_ROYAL1, "Guard", 0);

        WorldLoopExtension.runInPass(() -> ClanSubunitManagement.rename(leader, Clan.SUBUNIT_ROYAL1, name));

        assertThat(WorldLoopExtension.callInPass(
                        () -> subunits.get(Clan.SUBUNIT_ROYAL1).getName()))
                .isEqualTo(name);
        verify(clan).broadcastClanStatus();
    }
}
