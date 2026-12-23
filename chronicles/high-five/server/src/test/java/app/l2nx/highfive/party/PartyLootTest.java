/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyLoot.Share;
import app.l2nx.highfive.util.LocationUtil;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class PartyLootTest {
    private static final int RING = 20_000_071;

    private final Player leader = player(268_200_001);
    private final Player second = player(268_200_002);
    private final Player third = player(268_200_003);
    private final WorldObject monster = mock(WorldObject.class);

    @Nested
    class Shares {
        @Test
        void shares_shouldSplitAllTheAdena_andGiveTheRemainderOneEach() {
            final List<Share> actual = shares(PartyDistributionType.FINDERS_KEEPERS, Inventory.ADENA_ID, 11, null);

            assertThat(actual).extracting(Share::player).containsExactly(leader, second, third);
            assertThat(actual).extracting(Share::count).containsExactlyInAnyOrder(3L, 4L, 4L);
        }

        @Test
        void shares_shouldLeaveOutAMemberFarAway() {
            assertThat(shares(PartyDistributionType.FINDERS_KEEPERS, Inventory.ADENA_ID, 10, second))
                    .containsExactly(new Share(leader, 5), new Share(third, 5));
        }

        @Test
        void shares_shouldGiveNothingToAMember_whenThereIsLessAdenaThanMembers() {
            assertThat(shares(PartyDistributionType.FINDERS_KEEPERS, Inventory.ADENA_ID, 2, null))
                    .hasSize(2)
                    .extracting(Share::count)
                    .containsOnly(1L);
        }

        @Test
        void shares_shouldSplitTheAdenaAmongTheOthers_whenAMemberCannotHoldTheirShare() {
            when(second.getInventory().hasRoomForAdena(anyLong())).thenAnswer(call -> call.<Long>getArgument(0) < 3);

            assertThat(shares(PartyDistributionType.FINDERS_KEEPERS, Inventory.ADENA_ID, 10, null))
                    .containsExactly(new Share(leader, 5), new Share(third, 5));
            verify(second).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }

        /** The third could hold a third of it, but not a half. */
        @Test
        void shares_shouldBeEmpty_whenNobodyCanHoldWhatIsLeftForThem() {
            when(second.getInventory().hasRoomForAdena(anyLong())).thenReturn(false);
            when(third.getInventory().hasRoomForAdena(anyLong())).thenAnswer(call -> call.<Long>getArgument(0) < 5);
            when(leader.getInventory().hasRoomForAdena(anyLong())).thenAnswer(call -> call.<Long>getArgument(0) < 10);

            assertThat(shares(PartyDistributionType.FINDERS_KEEPERS, Inventory.ADENA_ID, 10, null))
                    .isEmpty();
        }

        /** Killed from afar: the adena must not be lost. */
        @Test
        void shares_shouldLeaveAllTheAdenaWithWhoFoundIt_whenNobodyIsNear() {
            final Party party = party(PartyDistributionType.RANDOM);

            final List<Share> actual =
                    near(_ -> false, () -> PartyLoot.shares(party, second, Inventory.ADENA_ID, 11, false, monster));

            assertThat(actual).containsExactly(new Share(second, 11));
        }

        @ParameterizedTest
        @CsvSource({
            "FINDERS_KEEPERS, false, 1 1 1 1",
            "FINDERS_KEEPERS, true, 1 1 1 1",
            "BY_TURN, false, 1 2 0 1",
            "BY_TURN, true, 1 1 1 1",
            "BY_TURN_INCLUDING_SPOIL, true, 1 2 0 1"
        })
        void shares_shouldFollowTheDistribution(PartyDistributionType distribution, boolean spoil, String expected) {
            final List<Player> members = List.of(leader, second, third);
            final Party party = party(distribution);

            final List<Integer> actual = IntStream.range(0, 4)
                    .mapToObj(_ -> near(_ -> true, () -> PartyLoot.shares(party, second, RING, 1, spoil, monster)))
                    .map(shares -> members.indexOf(shares.getFirst().player()))
                    .toList();

            assertThat(actual).hasToString("[" + expected.replace(" ", ", ") + "]");
        }

        @Test
        void shares_shouldPassOverAMemberWithoutRoom_whenTheyTakeTurns() {
            when(second.getInventory().validateCapacityByItemId(RING)).thenReturn(false);

            assertThat(shares(PartyDistributionType.BY_TURN, RING, 1, null)).containsExactly(new Share(third, 1));
        }

        @Test
        void shares_shouldLeaveItWithWhoFoundIt_whenNobodyHasRoom() {
            for (Player member : List.of(leader, second, third)) {
                when(member.getInventory().validateCapacityByItemId(RING)).thenReturn(false);
            }

            assertThat(shares(PartyDistributionType.RANDOM, RING, 1, null)).containsExactly(new Share(second, 1));
        }

        private List<Share> shares(PartyDistributionType distribution, int itemTemplateId, long count, Player farAway) {
            final Party party = party(distribution);
            return near(
                    member -> member != farAway,
                    () -> PartyLoot.shares(party, second, itemTemplateId, count, false, monster));
        }
    }

    private static <T> T near(Predicate<WorldObject> isNear, Supplier<T> body) {
        try (MockedStatic<LocationUtil> distances = mockStatic(LocationUtil.class)) {
            distances
                    .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                    .thenAnswer(call -> isNear.test(call.getArgument(2)));
            return WorldLoopExtension.callInPass(body);
        }
    }

    private Party party(PartyDistributionType distribution) {
        return WorldLoopExtension.callInPass(() -> {
            final Party party = new Party(leader, distribution);
            party.addPartyMember(second);
            party.addPartyMember(third);
            return party;
        });
    }

    private static Player player(int objectId) {
        final PlayerInventory bag = mock(PlayerInventory.class);
        when(bag.validateCapacityByItemId(RING)).thenReturn(true);
        when(bag.hasRoomForAdena(anyLong())).thenReturn(true);
        final Player player = PartyTestObjects.shownInAParty(mock(Player.class));
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getName()).thenReturn("Member" + objectId);
        when(player.getInventory()).thenReturn(bag);
        return player;
    }
}
