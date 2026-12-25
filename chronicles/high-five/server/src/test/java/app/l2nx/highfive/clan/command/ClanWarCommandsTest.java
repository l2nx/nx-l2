/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.clan.view.WarsShown.War;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import it.unimi.dsi.fastutil.ints.IntCollection;
import java.util.List;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanWarCommandsTest {
    private static final int ENEMY = 268_439_111;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final Player eve = players.enter("Eve");
    private final Clan clan = clan("Bears", bob);
    private final Clan enemy = clan("Wolves", eve);
    private final ClanTable clans = mock(ClanTable.class);
    private final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
    private MockedStatic<ClanTable> table;
    private MockedStatic<AttackStanceTaskManager> combat;
    private MockedStatic<RelationUpdates> relations;

    /** Both are large enough for a war. */
    private static Clan clan(String name, Player inTheGame) {
        final ClanMember member = mock(ClanMember.class);
        when(member.getPlayer()).thenReturn(inTheGame);
        final Clan clan = mock(Clan.class);
        when(clan.getPersistentId()).thenReturn(EntityIds.next());
        when(clan.getName()).thenReturn(name);
        when(clan.getLevel()).thenReturn(5);
        when(clan.getMembersCount()).thenReturn(100);
        when(clan.getMembers()).thenReturn(List.of(member));
        when(clan.getOnlineMembers(0)).thenReturn(List.of(inTheGame));
        return clan;
    }

    @BeforeEach
    void annIsInTheClan() {
        when(ann.getClan()).thenReturn(clan);
        when(ann.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(true);
        when(clans.getClanByName("Bears")).thenReturn(clan);
        when(clans.getClanByName("Wolves")).thenReturn(enemy);
        when(clans.getClan(ENEMY)).thenReturn(enemy);
        table = mockStatic(ClanTable.class);
        table.when(ClanTable::getInstance).thenReturn(clans);
        relations = mockStatic(RelationUpdates.class);
        combat = mockStatic(AttackStanceTaskManager.class);
        combat.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
    }

    @AfterEach
    void leaveTheWorld() {
        combat.close();
        relations.close();
        table.close();
        players.close();
    }

    private <C extends Command> void ann(ContextCommandHandler<Player, C> handler, C command) {
        WorldLoopExtension.runInPass(() -> handler.handle(ann, command));
    }

    private void verifyDeclared(int times) {
        verify(clan, times(times)).setEnemyClan(enemy);
        verify(enemy, times(times)).setAttackerClan(clan);
    }

    private void verifyEnded(int times) {
        verify(clan, times(times)).endWarWith(eq(enemy), anyLong());
        verify(enemy, times(times)).endWarWith(eq(clan), anyLong());
    }

    @Test
    void declaration_shouldBeSeenByBothClans() {
        ann(new DeclareWarHandler(), new DeclareWar("Wolves"));

        verifyDeclared(1);
        verify(clan).broadcastToOnlineMembers(any(ClanChanged.class));
        verify(enemy).broadcastToOnlineMembers(any(ClanChanged.class));
        relations.verify(() -> RelationUpdates.changedFor(List.of(bob, eve)));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "without the right, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "allied, A_DECLARATION_OF_CLAN_WAR_AGAINST_AN_ALLIED_CLAN_CAN_T_BE_MADE",
        "unknown, A_CLAN_WAR_CANNOT_BE_DECLARED_AGAINST_A_CLAN_THAT_DOES_NOT_EXIST"
    })
    void declaration_shouldBeRefused(String why, MessageKey refusal) {
        when(ann.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(!why.equals("without the right"));
        if (why.equals("allied")) {
            when(clan.getAllyId()).thenReturn(ENEMY);
            when(enemy.getAllyId()).thenReturn(ENEMY);
        }

        ann(new DeclareWarHandler(), new DeclareWar(why.equals("unknown") ? "Foxes" : "Wolves"));

        verifyDeclared(0);
        verify(ann).tell(MessageShown.of(refusal));
    }

    @ParameterizedTest(name = "the smaller one is {0}")
    @ValueSource(strings = {"Bears", "Wolves"})
    void declaration_shouldBeRefused_whenOneOfThemIsTooSmall(String small) {
        final Clan smaller = small.equals("Bears") ? clan : enemy;
        when(smaller.getLevel()).thenReturn(2);

        ann(new DeclareWarHandler(), new DeclareWar("Wolves"));

        verifyDeclared(0);
    }

    @Test
    void declaration_shouldBeRefused_whenItIsDeclaredAlready_orAgainstTheOwnClan() {
        ann(new DeclareWarHandler(), new DeclareWar("Bears"));
        when(clan.isAtWarWith(enemy)).thenReturn(true);
        ann(new DeclareWarHandler(), new DeclareWar("Wolves"));

        verifyDeclared(0);
        verify(clan, never()).setEnemyClan(clan);
    }

    @ParameterizedTest(name = "the last war was declared by {0}")
    @ValueSource(strings = {"Bears", "Wolves"})
    void declaration_shouldBeRefused_duringATruce_whoeverDeclaredTheLastWar(String declared) {
        if (declared.equals("Bears")) {
            when(clan.hasTruceWith(enemy)).thenReturn(true);
        } else {
            when(enemy.hasTruceWith(clan)).thenReturn(true);
        }

        ann(new DeclareWarHandler(), new DeclareWar("Wolves"));

        verifyDeclared(0);
        verify(ann)
                .tell(MessageShown.builder(
                                MessageKey
                                        .YOU_HAVE_ALREADY_BEEN_AT_WAR_WITH_THE_S1_CLAN_5_DAYS_MUST_PASS_BEFORE_YOU_CAN_DECLARE_WAR_AGAIN)
                        .text("Wolves")
                        .build());
    }

    @ParameterizedTest(name = "surrender {0}, a member fights {1}")
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void war_shouldEndForBoth_unlessAMemberFights(boolean surrendered, boolean fighting) {
        when(clan.isAtWarWith(enemy)).thenReturn(true);
        when(stances.hasAttackStanceTask(bob)).thenReturn(fighting);

        ann(new EndWarHandler(), new EndWar("Wolves", surrendered));

        final int ends = fighting ? 0 : 1;
        verifyEnded(ends);
        relations.verify(() -> RelationUpdates.changedFor(List.of(bob, eve)), times(ends));
        verify(ann, times(surrendered ? ends : 0))
                .tell(MessageShown.builder(MessageKey.YOU_HAVE_SURRENDERED_TO_THE_S1_CLAN)
                        .text("Wolves")
                        .build());
    }

    // A crash between two saves would leave it to one of them.
    @Test
    void endOfAWar_shouldBeStoredForBothClansTogether() {
        when(clan.isAtWarWith(enemy)).thenReturn(true);
        final boolean[] moving = new boolean[1];
        doAnswer(_ -> {
                    moving[0] = WorldPartition.writeBehind().isMoving();
                    return null;
                })
                .when(enemy)
                .endWarWith(eq(clan), anyLong());

        ann(new EndWarHandler(), new EndWar("Wolves", false));

        assertThat(moving[0]).isTrue();
    }

    @Test
    void war_shouldGoOn_withoutTheRight_orWhenThereIsNone() {
        ann(new EndWarHandler(), new EndWar("Wolves", false));
        verify(ann).tell(ServerText.NOT_AT_WAR_WITH_CLAN);
        ann(new EndWarHandler(), new EndWar("Foxes", false));
        verify(ann).tell(ServerText.NO_SUCH_CLAN);
        when(clan.isAtWarWith(enemy)).thenReturn(true);
        when(ann.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(false);
        ann(new EndWarHandler(), new EndWar("Wolves", false));

        verifyEnded(0);
    }

    @ParameterizedTest(name = "declared by both: {0}")
    @ValueSource(booleans = {false, true})
    void wars_shouldBeShown_eachWithWhetherBothHaveDeclaredIt(boolean mutual) {
        when(clan.isAtWarWith(enemy)).thenReturn(mutual);
        when(enemy.isAtWarWith(clan)).thenReturn(true);
        doAnswer(call -> call.<IntCollection>getArgument(0).add(ENEMY))
                .when(clan)
                .collectAttackerList(any());

        ann(new ShowWarsHandler(), new ShowWars(true));

        verify(ann).tell(new WarsShown(true, List.of(new War("Wolves", mutual))));
    }
}
