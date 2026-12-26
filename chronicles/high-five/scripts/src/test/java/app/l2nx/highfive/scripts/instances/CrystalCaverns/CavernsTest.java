/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.random.RandomGenerator;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class CavernsTest {
    private static final int RUN = 300_010;
    private static final int SLOTS = 80;

    private static final int WHITE_SHARD = 9_597;
    private static final int BLACK_SHARD = 9_598;
    private static final int CONTAMINATED_CRYSTAL = 9_690;
    private static final int BLUE_CRYSTAL = 9_695;
    private static final int RED_CRYSTAL = 9_696;

    private final HeldItems held = new HeldItems();
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final FixedClockBinding clock =
            FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> random);
    private final ChangedSetting<RatesSettings> rates = ChangedSetting.of(GameSettings.RATES, new String[0]);

    private final Party party = mock(Party.class);
    private final Player leader = player("Leader", SLOTS);
    private final Player member = player("Member", SLOTS);

    private final Spawns spawns = mock(Spawns.class);
    private final Caverns caverns = new Caverns(new Parties(), new Items(), spawns);

    private Player player(String name, int slots) {
        final Player player = held.player(slots, SLOTS, 1_000_000);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(player.getAppearance()).thenReturn(appearance);
        return player;
    }

    @BeforeEach
    void formTheParty() {
        List.of(WHITE_SHARD, BLACK_SHARD, CONTAMINATED_CRYSTAL, BLUE_CRYSTAL, RED_CRYSTAL)
                .forEach(itemId -> held.template(itemId, "is_stackable", true));
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class, _ -> true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(leader.getClient()).thenReturn(client);
        when(party.isLeader(leader)).thenReturn(true);
        join(leader, member);
    }

    private void join(Player... members) {
        when(party.getMembers()).thenReturn(List.of(members));
        List.of(members).forEach(one -> when(one.getParty()).thenReturn(party));
    }

    @AfterEach
    void close() {
        rates.close();
        clock.close();
        held.close();
    }

    private void hold(Player player, int itemId, long count) {
        WorldLoopExtension.runInPass(
                () -> held.hold(player.getInventory(), ItemData.getInstance().getTemplate(itemId), count));
    }

    private static long count(Player player, int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private static MessageShown naming(MessageKey refusal, String name) {
        return MessageShown.builder(refusal).player(name).build();
    }

    @Nested
    class LeadsAParty {
        private boolean ask(Player player) {
            return WorldLoopExtension.callInPass(() -> caverns.leadsAParty(player));
        }

        @Test
        void leadsAParty_shouldBeTrue_forTheLeader() {
            assertThat(ask(leader)).isTrue();
        }

        @Test
        void leadsAParty_shouldTellWhoHasNoParty() {
            when(leader.getParty()).thenReturn(null);

            assertThat(ask(leader)).isFalse();

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
        }

        @Test
        void leadsAParty_shouldTellWhoIsNotItsLeader() {
            assertThat(ask(member)).isFalse();

            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        }

        @Test
        void leadsAParty_shouldBeTrue_forAGameMasterAlone() {
            when(leader.isGM()).thenReturn(true);
            when(leader.getParty()).thenReturn(null);

            assertThat(ask(leader)).isTrue();
        }
    }

    @Nested
    class MayGoOn {
        private boolean ask(Player player) {
            return WorldLoopExtension.callInPass(() -> caverns.mayGoOn(player, BLUE_CRYSTAL, RED_CRYSTAL));
        }

        private void holdBoth(Player player) {
            hold(player, BLUE_CRYSTAL, 1);
            hold(player, RED_CRYSTAL, 1);
        }

        @Test
        void mayGoOn_shouldBeTrue_whenEachHasEveryItem_andIsNear() {
            holdBoth(leader);
            holdBoth(member);
            when(member.getX()).thenReturn(1_000);

            assertThat(ask(leader)).isTrue();

            verify(party, never()).tell(any(ViewEvent.class));
        }

        @Test
        void mayGoOn_shouldNameWhoLacksOneOfTheItems() {
            holdBoth(leader);
            hold(member, BLUE_CRYSTAL, 1);

            assertThat(ask(leader)).isFalse();

            verify(party)
                    .tell(naming(MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED, "Member"));
        }

        @Test
        void mayGoOn_shouldNameWhoIsTooFarAway() {
            holdBoth(leader);
            holdBoth(member);
            when(member.getX()).thenReturn(1_001);

            assertThat(ask(leader)).isFalse();

            verify(party)
                    .tell(naming(
                            MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED,
                            "Member"));
        }

        @Test
        void mayGoOn_shouldTellTheFirstRefusalOnly() {
            when(member.getX()).thenReturn(1_001);

            assertThat(ask(leader)).isFalse();

            verify(party)
                    .tell(naming(MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED, "Leader"));
            verify(party).tell(any(ViewEvent.class));
        }

        @Test
        void mayGoOn_shouldBeRefused_whenAnotherOneLeadsTheParty() {
            holdBoth(leader);
            holdBoth(member);

            assertThat(ask(member)).isFalse();

            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        }

        @Test
        void mayGoOn_shouldAskAGameMasterNothing() {
            when(leader.isGM()).thenReturn(true);

            assertThat(ask(leader)).isTrue();
        }
    }

    @Nested
    class EndOfAWay {
        private static final int GUIDE = 32_280;
        private static final Location PLACE = new Location(154_077, 149_527, -12_159);

        @SuppressWarnings("unchecked") // Mockito cannot mock a parameterized type
        private final ReflectionScope<Object> scope = mock(ReflectionScope.class);

        private final Npc boss = mock(Npc.class);

        @BeforeEach
        void bringThePartyInside() {
            when(boss.getInstanceId()).thenReturn(RUN);
            areInside(leader, member);
        }

        private void areInside(Player... players) {
            when(scope.playersInside(boss)).thenReturn(List.of(players));
        }

        private void slay(Player killer) {
            WorldLoopExtension.runInPass(() -> caverns.slain(scope, new Kill(killer, boss, false), RED_CRYSTAL, PLACE));
        }

        private void handOutShards(Player killer) {
            WorldLoopExtension.runInPass(() -> caverns.handOutShards(scope, new Kill(killer, boss, false)));
        }

        private long shards(Player player) {
            return count(player, WHITE_SHARD) + count(player, BLACK_SHARD);
        }

        @Test
        void slain_shouldCloseTheRunInFiveMinutes_andBringTheGuide() {
            slay(leader);

            verify(scope).endIn(boss, Duration.ofMinutes(5));
            verify(spawns).spawn(GUIDE, PLACE, RUN);
        }

        @Test
        void slain_shouldGiveEachMemberACrystalForOneContaminated_andAShard() {
            hold(leader, CONTAMINATED_CRYSTAL, 2);
            hold(member, CONTAMINATED_CRYSTAL, 1);

            slay(member);

            assertThat(List.of(count(leader, CONTAMINATED_CRYSTAL), count(leader, RED_CRYSTAL), shards(leader)))
                    .containsExactly(1L, 1L, 1L);
            assertThat(List.of(count(member, CONTAMINATED_CRYSTAL), count(member, RED_CRYSTAL), shards(member)))
                    .containsExactly(0L, 1L, 1L);
        }

        @Test
        void slain_shouldGiveOnlyAShard_withoutAContaminatedCrystal() {
            slay(leader);

            assertThat(List.of(count(leader, RED_CRYSTAL), shards(leader))).containsExactly(0L, 1L);
        }

        @Test
        void slain_shouldGiveNothingToWhoIsOutside() {
            hold(member, CONTAMINATED_CRYSTAL, 1);
            areInside(leader);

            slay(leader);

            assertThat(List.of(count(member, CONTAMINATED_CRYSTAL), count(member, RED_CRYSTAL), shards(member)))
                    .containsExactly(1L, 0L, 0L);
        }

        @Test
        void slain_shouldNotRefuseAFullBag() {
            final Player full = player("Full", 1);
            hold(full, CONTAMINATED_CRYSTAL, 2);
            join(full);
            areInside(full);

            slay(full);

            assertThat(List.of(count(full, CONTAMINATED_CRYSTAL), count(full, RED_CRYSTAL), shards(full)))
                    .containsExactly(1L, 1L, 1L);
        }

        @Test
        void slain_shouldRewardTheKillerAlone_withoutAParty() {
            hold(leader, CONTAMINATED_CRYSTAL, 1);
            hold(member, CONTAMINATED_CRYSTAL, 1);
            when(leader.getParty()).thenReturn(null);

            slay(leader);

            assertThat(List.of(count(leader, RED_CRYSTAL), shards(leader))).containsExactly(1L, 1L);
            assertThat(List.of(count(member, RED_CRYSTAL), shards(member))).containsExactly(0L, 0L);
        }

        @ParameterizedTest(name = "a draw of {0}: {1} white, {2} black")
        @CsvSource({"true, 1, 0", "false, 0, 1"})
        void handOutShards_shouldDrawTheColourForEach(boolean draw, long white, long black) {
            when(random.nextBoolean()).thenReturn(draw, !draw);

            handOutShards(leader);

            assertThat(List.of(count(leader, WHITE_SHARD), count(leader, BLACK_SHARD)))
                    .containsExactly(white, black);
            assertThat(List.of(count(member, WHITE_SHARD), count(member, BLACK_SHARD)))
                    .containsExactly(black, white);
        }

        @ParameterizedTest(name = "a rate of {0}: {1}")
        @CsvSource({"0.5, 1", "2.9, 2"})
        void handOutShards_shouldGiveAsManyAsTheWholePartOfTheRate_atLeastOne(String rate, long given) {
            rates.to("drop.chance.monster=" + rate);

            handOutShards(leader);

            assertThat(shards(leader)).isEqualTo(given);
        }

        @Test
        void handOutShards_shouldLeaveTheContaminatedCrystal() {
            hold(leader, CONTAMINATED_CRYSTAL, 1);

            handOutShards(leader);

            assertThat(count(leader, CONTAMINATED_CRYSTAL)).isEqualTo(1);
        }
    }
}
