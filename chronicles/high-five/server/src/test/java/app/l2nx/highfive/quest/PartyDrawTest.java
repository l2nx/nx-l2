/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartySettings;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Who of a party gets what a kill gives. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
class PartyDrawTest {
    private static final int RANGE = 1_500;
    private static final int DRAWS = 20_000;

    private final ChangedSetting<PartySettings> range = ChangedSetting.of(GameSettings.PARTY);
    private final Npc npc = mock(Npc.class, withSettings().stubOnly());
    private final Set<Player> takingPart = new HashSet<>();
    private final Player killer = player();
    private final Player near = player();
    private final Player other = player();

    @BeforeEach
    void setTheRange() {
        range.to("range=" + RANGE);
    }

    @AfterEach
    void restoreTheRange() {
        range.close();
    }

    @ParameterizedTest(name = "takes part: {0}, {1} away, in instance {2}")
    @CsvSource({"true, 100, 0", "false, 100, 0", "true, 1501, 0", "true, 100, 7"})
    void draw_shouldChooseALonePlayer_whoTakesPart_whereverTheyAre(boolean takesPart, int away, int instance) {
        final Player alone = takesPart ? player() : stranger();
        when(alone.getX()).thenReturn(away);
        when(alone.getInstanceId()).thenReturn(instance);

        assertThat(draw(alone)).isEqualTo(takesPart ? alone : null);
    }

    @Test
    void draw_shouldGiveTheKillerTheChanceOfThreeMembers() {
        party(killer, near, other);

        final List<Player> drawn = draws();

        assertThat(share(drawn, killer)).isCloseTo(3 / 5.0, within(0.02));
        assertThat(share(drawn, near)).isCloseTo(1 / 5.0, within(0.02));
        assertThat(share(drawn, other)).isCloseTo(1 / 5.0, within(0.02));
    }

    @ParameterizedTest(name = "{0} away, in instance {1}")
    @CsvSource({"1501, 0", "0, 7"})
    void draw_shouldGiveNobodyAnything_whenItFallsOnOneWhoIsNotThere(int away, int instance) {
        when(other.getX()).thenReturn(away);
        when(other.getInstanceId()).thenReturn(instance);
        party(killer, near, other);

        final List<Player> drawn = draws();

        assertThat(share(drawn, null)).isCloseTo(1 / 5.0, within(0.02));
        assertThat(drawn).doesNotContain(other);
    }

    @Test
    void draw_shouldLeaveOutWhoeverTakesNoPart_alsoTheKiller() {
        final Player stranger = stranger();
        party(stranger, near);

        assertThat(draw(stranger)).isEqualTo(near);
    }

    @Test
    void draw_shouldChooseNobody_whenNobodyTakesPart() {
        final Player stranger = stranger();
        party(stranger, stranger());

        assertThat(draw(stranger)).isNull();
    }

    @Test
    void draw_shouldGiveTheKillerTheLotsTheScriptNames() {
        party(killer, near);

        final List<Player> drawn = draws(() -> PartyDraw.draw(killer, 1, npc, takingPart::contains));

        assertThat(share(drawn, killer)).isCloseTo(1 / 2.0, within(0.02));
    }

    @Test
    void draw_shouldMeasureFromTheMonster_notFromTheKillerOrTheirTarget() {
        when(killer.getX()).thenReturn(10_000);
        when(killer.getTarget()).thenReturn(killer);
        party(killer, near);

        assertThat(draws()).containsOnly(killer, near);
    }

    private Player draw(Player by) {
        return WorldLoopExtension.callInPass(() -> PartyDraw.draw(by, npc, takingPart::contains));
    }

    private List<Player> draws() {
        return draws(() -> PartyDraw.draw(killer, npc, takingPart::contains));
    }

    private static List<Player> draws(Supplier<Player> draw) {
        return WorldLoopExtension.callInPass(() -> {
            final List<Player> result = new ArrayList<>();
            for (int i = 0; i < DRAWS; i++) {
                result.add(draw.get());
            }
            return result;
        });
    }

    private static double share(List<Player> drawn, Player player) {
        return drawn.stream().filter(one -> one == player).count() / (double) DRAWS;
    }

    private Player player() {
        final Player player = stranger();
        takingPart.add(player);
        return player;
    }

    /** Takes no part. */
    private static Player stranger() {
        return mock(Player.class, withSettings().stubOnly());
    }

    private static void party(Player... members) {
        final Party party = mock(Party.class, withSettings().stubOnly());
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }
}
