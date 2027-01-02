/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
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
class HarvestingTest {
    private static final int SOWER = 268_439_611;
    private static final int CROP = 5_073;

    private final Player player = mock(Player.class);
    private final Party party = mock(Party.class);
    private final Monster monster = mock(Monster.class);

    @BeforeEach
    void killASownMonster() {
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(SOWER);
        when(player.getName()).thenReturn("Ann");
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(party);
        when(monster.isMonster()).thenReturn(true);
        when(monster.asMonster()).thenReturn(monster);
        when(monster.isDead()).thenReturn(true);
        when(monster.isSeeded()).thenReturn(true);
        when(monster.getSeederId()).thenReturn(SOWER);
    }

    private void harvest(int count) {
        when(monster.takeHarvest()).thenReturn(new ItemHolder(CROP, count));
        try (MockedStatic<ItemTransfers> _ = mockStatic(ItemTransfers.class)) {
            WorldLoopExtension.runInPass(() -> new Harvesting(new StatSet(Map.of("name", "Harvesting")), new StatSet())
                    .onStart(player, monster, mock(Skill.class)));
        }
    }

    /** Each level of difference beyond the fifth takes 5 percent. */
    @ParameterizedTest(name = "{0} levels above the monster, a roll of {1}: harvests {2}")
    @CsvSource({"7, 89, true", "7, 90, false", "40, 0, true", "40, 1, false"})
    void onStart_shouldHarvestByItsChance(int level, int roll, boolean harvests) {
        when(player.getLevel()).thenReturn(level);
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(100)).thenReturn(roll);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
            clock.when(ClockBridge::random).thenReturn(dice);
            harvest(1);
        }

        verify(player, times(harvests ? 0 : 1)).tell(MessageKey.THE_HARVEST_HAS_FAILED);
    }

    @Test
    void onStart_shouldTellThePartyWhatWasHarvested_andThenHowMany() {
        harvest(5);

        verify(party)
                .broadcastToPartyMembers(
                        player,
                        MessageShown.builder(MessageKey.C1_HARVESTED_S3_S2_S)
                                .text("Ann")
                                .item(CROP)
                                .number(5)
                                .build());
    }

    @Test
    void onStart_shouldTellThePartyOfASingleCrop() {
        harvest(1);

        verify(party)
                .broadcastToPartyMembers(
                        player,
                        MessageShown.builder(MessageKey.C1_HARVESTED_S2)
                                .text("Ann")
                                .item(CROP)
                                .build());
    }
}
