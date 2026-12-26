/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.LoadedCharacters;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerWorldEntryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        when(player.getObjectId()).thenReturn(registry.handleOf(characterId));
        when(player.isPlayer()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.getClient()).thenThrow(new IllegalStateException("broken entry step"));
        WorldLoopExtension.runInPass(() -> {
            final LoadedCharacters loaded = WorldPartition.loadedCharacters();
            loaded.startLoading(characterId);
            loaded.loaded(characterId, player);
            loaded.loadEnded(characterId);
        });
    }

    @Nested
    class Enter {
        @Test
        void enter_shouldSettleTheCharacterAndDropItsRows_whenAStepFailsWithThePlayerInTheWorld() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(player);
                try {
                    assertThatThrownBy(() -> PlayerWorldEntry.enter(player, List.of()))
                            .hasMessage("broken entry step");
                    return WorldPartition.loadedCharacters().isBusy(characterId);
                } finally {
                    World.removeObject(player);
                }
            });

            assertThat(actual).as("busy").isFalse();
            verify(player).clearStoredWorldEntry();
        }

        @Test
        void enter_shouldKeepTheCharacterBusyAndDropItsRows_whenAStepFailsBeforeTheSpawn() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                assertThatThrownBy(() -> PlayerWorldEntry.enter(player, List.of()))
                        .hasMessage("broken entry step");
                return WorldPartition.loadedCharacters().isBusy(characterId);
            });

            assertThat(actual).as("busy until the logout releases it").isTrue();
            verify(player).clearStoredWorldEntry();
        }
    }

    @Nested
    class NotifyClanMembers {
        @Test
        void notifyClanMembers_shouldTellNobody_whenThePlayerWasDismissedMeanwhile() {
            final Clan clan = mock(Clan.class);
            when(player.getClan()).thenReturn(clan);

            WorldLoopExtension.runInPass(() -> PlayerWorldEntry.notifyClanMembers(player));

            verify(clan, never()).broadcastToOtherOnlineMembers(any(ViewEvent.class), any());
        }

        @ParameterizedTest(name = "hidden: {0}")
        @ValueSource(booleans = {true, false})
        void notifyClanMembers_shouldNotNameAHiddenGameMaster(boolean hidden) {
            final Clan clan = mock(Clan.class);
            when(player.getClan()).thenReturn(clan);
            when(clan.isMember(anyInt())).thenReturn(true);
            when(clan.getClanMember(anyInt())).thenReturn(mock(ClanMember.class));
            when(player.isGM()).thenReturn(true);
            when(player.isInvisible()).thenReturn(hidden);

            WorldLoopExtension.runInPass(() -> {
                HiddenGameMasters.refresh(player);
                PlayerWorldEntry.notifyClanMembers(player);
            });

            verify(clan, times(hidden ? 0 : 1)).broadcastToOtherOnlineMembers(any(ViewEvent.class), any());
        }
    }

    @Nested
    @ExtendWith(PlayerInventoryHooksExtension.class)
    class TakeTerritoryWards {
        private static final int GLUDIO_WARD = 13560;
        private static final int SCHUTTGART_WARD = 13568;
        private static final int OWN_WEAPON = 20_000_231;

        private HeldItems items;
        private Player carrier;

        @BeforeEach
        void giveABag() {
            items = new HeldItems();
            carrier = items.player(10, 10, 1_000);
        }

        @AfterEach
        void closeTheItems() {
            items.close();
        }

        @Test
        void takeTerritoryWards_shouldLeaveOnlyWhatIsTheirOwn_whenWardsAreInTheHandAndInTheBag() {
            final PlayerInventory bag = carrier.getInventory();
            WorldLoopExtension.runInPass(() -> {
                bag.equipItem(items.hold(bag, items.weapon(GLUDIO_WARD, "bodypart", "lrhand"), 1));
                items.hold(bag, items.weapon(SCHUTTGART_WARD, "bodypart", "lrhand"), 1);
                items.hold(bag, items.weapon(OWN_WEAPON, "bodypart", "rhand"), 1);

                PlayerWorldEntry.takeTerritoryWards(carrier);

                assertThat(bag.getItems()).extracting(Item::getId).containsExactly(OWN_WEAPON);
                assertThat(bag.getPaperdollItem(Inventory.PAPERDOLL_RHAND))
                        .as("in the hand")
                        .isNull();
            });
        }
    }
}
