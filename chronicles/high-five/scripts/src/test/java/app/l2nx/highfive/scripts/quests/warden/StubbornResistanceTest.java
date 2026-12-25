/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.warden;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StubbornResistanceTest {
    private static final int STUBBORN_RESISTANCE = 5456;

    private final Casting casting = mock(Casting.class);
    private final StubbornResistance resistance = new StubbornResistance(new Parties(), casting);
    private final Npc raid = mock(Npc.class);
    private final Player attacker = mock(Player.class);
    private final Player mate = mock(Player.class);

    @BeforeEach
    void setUp() {
        when(raid.getLevel()).thenReturn(71);
        when(attacker.getLevel()).thenReturn(80);
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(attacker, mate));
        when(attacker.getParty()).thenReturn(party);
    }

    private void strike(boolean bySummon) {
        resistance.answer(Attack.builder()
                .player(attacker)
                .npc(raid)
                .damage(1)
                .bySummon(bySummon)
                .build());
    }

    @ParameterizedTest(name = "{0} blessings, {1} dances")
    @CsvSource({"1, 0", "0, 1"})
    void raid_shouldTurnOnTheBlessedAttackerAlone(int blessings, int dances) {
        when(attacker.getBuffCount()).thenReturn(blessings);
        when(attacker.getDanceCount()).thenReturn(dances);
        when(mate.getBuffCount()).thenReturn(1);

        strike(false);

        verify(casting).castBeside(eq(raid), eq(attacker), argThatIsTheResistance());
        verifyNoMoreInteractions(casting);
    }

    @Test
    void raid_shouldTurnOnTheBlessedMembers_whenTheAttackerIsNot() {
        when(mate.getDanceCount()).thenReturn(1);

        strike(false);

        verify(casting).castBeside(eq(raid), eq(mate), argThatIsTheResistance());
        verifyNoMoreInteractions(casting);
    }

    @Test
    void raid_shouldLeaveAnyoneInPeace_eightLevelsAbove() {
        when(attacker.getLevel()).thenReturn(79);
        when(attacker.getBuffCount()).thenReturn(1);

        strike(false);

        verify(casting, never()).castBeside(any(), any(), any());
    }

    @Test
    void raid_shouldTurnOnTheSummonThatStrikes() {
        final Summon summon = mock(Summon.class);
        when(summon.getLevel()).thenReturn(80);
        when(summon.getBuffCount()).thenReturn(1);
        when(attacker.getSummon()).thenReturn(summon);

        strike(true);

        verify(casting).castBeside(eq(raid), eq(summon), argThatIsTheResistance());
    }

    private static SkillHolder argThatIsTheResistance() {
        return argThat(skill -> skill.getSkillId() == STUBBORN_RESISTANCE);
    }
}
