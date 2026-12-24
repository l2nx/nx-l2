/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ChatBroadcastType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.util.PacketLimit;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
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
class OpenChannelsTest {
    private final OpenChannels channels = new OpenChannels();
    private final Player speaker = mock(Player.class, RETURNS_DEEP_STUBS);
    private final ChatBroadcastType tradeReach = GeneralConfig.DEFAULT_TRADE_CHAT;

    @AfterEach
    void restore() {
        GeneralConfig.DEFAULT_TRADE_CHAT = tradeReach;
    }

    @ParameterizedTest(name = "reach {0}, a game master {1}, may use {2}")
    @CsvSource({"ON, false, true", "OFF, true, false", "GM, false, false", "GM, true, true", "GLOBAL, true, true"})
    void trade_shouldFollowItsReach(ChatBroadcastType reach, boolean gameMaster, boolean allowed) {
        GeneralConfig.DEFAULT_TRADE_CHAT = reach;
        when(speaker.getLevel()).thenReturn(20);
        when(speaker.isGM()).thenReturn(gameMaster);
        when(speaker.getClient().getFloodProtectors().admits(PacketLimit.CHAT)).thenReturn(true);

        assertThat(WorldLoopExtension.callInPass(
                        () -> channels.tradeChannel().refusal().apply(speaker) == null))
                .isEqualTo(allowed);
    }

    @Test
    void trade_shouldNotSpendTheTurnOfTheFloodProtector_whenTheLevelIsTooLow() {
        GeneralConfig.DEFAULT_TRADE_CHAT = ChatBroadcastType.GLOBAL;
        when(speaker.getLevel()).thenReturn(19);

        assertThat(channels.tradeChannel().refusal().apply(speaker)).isNotNull();

        verify(speaker.getClient().getFloodProtectors(), never()).admits(PacketLimit.GLOBAL_CHAT);
    }

    @Test
    void general_shouldRefuseWhoTalksTooOften() {
        when(speaker.getLevel()).thenReturn(85);
        when(speaker.getClient().getFloodProtectors().admits(PacketLimit.CHAT)).thenReturn(true, false);

        assertThat(channels.generalChannel().refusal().apply(speaker)).isNull();
        assertThat(channels.generalChannel().refusal().apply(speaker)).isNotNull();
    }

    @Test
    void trade_shouldReachTheRegion_inTheInstanceOfTheSpeakerOnly() {
        GeneralConfig.DEFAULT_TRADE_CHAT = ChatBroadcastType.ON;
        final Player near = mock(Player.class);
        final Player elsewhere = mock(Player.class);
        when(elsewhere.getInstanceId()).thenReturn(5);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.forEachPlayerInMapRegion(eq(speaker), any())).thenAnswer(call -> {
                final Consumer<Player> action = call.getArgument(1);
                action.accept(near);
                action.accept(elsewhere);
                return null;
            });

            assertThat(channels.tradeChannel().audience().apply(speaker)).containsExactly(near);
        }
    }

    @Test
    void hero_shouldBeForHeroesAndGameMasters_andKeepItsPace() {
        when(speaker.getClient().getFloodProtectors().admits(PacketLimit.HERO_VOICE))
                .thenReturn(true, false);

        assertThat(isRefusedAsAHero()).isTrue();
        WorldLoopExtension.runInPass(() -> Ranks.keep(speaker, false, true));
        assertThat(isRefusedAsAHero()).isFalse();
        assertThat(isRefusedAsAHero()).isTrue();
    }

    private boolean isRefusedAsAHero() {
        return WorldLoopExtension.callInPass(
                () -> channels.heroChannel().refusal().apply(speaker) != null);
    }
}
