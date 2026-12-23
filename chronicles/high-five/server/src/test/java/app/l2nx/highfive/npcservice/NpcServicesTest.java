/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.exchange.ExchangeTestObjects;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcServicesTest {
    private final Player player = WorldTestObjects.player(268_439_020);
    private final Npc symbolMaker = npc(268_439_021, 31_046);
    private final Npc blacksmith = npc(268_439_022, 30_458);

    @BeforeEach
    void openTwoWindows() {
        WorldLoopExtension.runInPass(() -> {
            World.addObject(symbolMaker);
            World.addObject(blacksmith);
            NpcServices.open(player, NpcService.HENNA_DRAW, symbolMaker);
            NpcServices.open(player, NpcService.ATTRIBUTE_RELEASE, blacksmith);
        });
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> {
            World.removeObject(symbolMaker);
            World.removeObject(blacksmith);
        });
    }

    @Test
    void admits_shouldKeepEachServiceAtItsOwnNpc() {
        when(symbolMaker.canInteract(player)).thenReturn(false);

        assertThat(admits(NpcService.HENNA_DRAW)).isFalse();
        assertThat(admits(NpcService.ATTRIBUTE_RELEASE)).isTrue();
        assertThat(admits(NpcService.ATTRIBUTE_RELEASE)).as("used again").isTrue();
        assertThat(admits(NpcService.HENNA_ERASE)).as("never opened").isFalse();
    }

    @Test
    void admits_shouldRefuse_whenThePacketNamesWhatAnotherNpcOffers() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(NpcServices.admits(player, NpcService.HENNA_DRAW, npc -> npc.getId() == 31_046))
                    .isTrue();
            assertThat(NpcServices.admits(player, NpcService.HENNA_DRAW, npc -> npc.getId() == 31_047))
                    .isFalse();
        });
    }

    @Test
    void admits_shouldRefuse_whenTheNpcLeftTheWorld() {
        WorldLoopExtension.runInPass(() -> World.removeObject(symbolMaker));

        assertThat(admits(NpcService.HENNA_DRAW)).isFalse();
    }

    @Test
    void admits_shouldRefuse_whileThePlayerExchanges() {
        ExchangeTestObjects.open(player);

        assertThat(admits(NpcService.HENNA_DRAW)).isFalse();
    }

    @Test
    void admits_shouldLetAGameMasterDoWithoutAnNpc() {
        when(player.isGM()).thenReturn(true);

        assertThat(admits(NpcService.HENNA_ERASE)).isTrue();
    }

    @Test
    void closeAll_shouldEndEveryService() {
        WorldLoopExtension.runInPass(() -> NpcServices.closeAll(player));

        assertThat(admits(NpcService.HENNA_DRAW)).isFalse();
        assertThat(admits(NpcService.ATTRIBUTE_RELEASE)).isFalse();
    }

    @Test
    void aTeleport_shouldEndEveryService() {
        final Player traveller = mock(Player.class, CALLS_REAL_METHODS);
        setField(traveller, "vitals", new Vitals());
        doReturn(false).when(traveller).isGM();
        doReturn(0).when(traveller).getX();
        doReturn(0).when(traveller).getY();
        doReturn(0).when(traveller).getZ();
        doReturn(false).when(traveller).isInAirShip();
        doReturn(mock(PlayerStatus.class)).when(traveller).getStatus();
        doNothing().when(traveller).setLastServerPosition(anyInt(), anyInt(), anyInt());
        doNothing().when(traveller).revalidateZone(anyBoolean());
        doNothing().when(traveller).checkItemRestriction();
        doNothing().when(traveller).setTeleportProtection(anyBoolean());
        doNothing().when(traveller).broadcastInfo();
        doNothing().when(traveller).tell(any(TextKey.class));
        when(symbolMaker.canInteract(traveller)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            NpcServices.open(traveller, NpcService.HENNA_DRAW, symbolMaker);
            assertThat(NpcServices.admits(traveller, NpcService.HENNA_DRAW)).isTrue();

            traveller.onTeleported();

            assertThat(NpcServices.admits(traveller, NpcService.HENNA_DRAW)).isFalse();
        });
    }

    private boolean admits(NpcService service) {
        return WorldLoopExtension.callInPass(() -> NpcServices.admits(player, service));
    }

    private Npc npc(int handle, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getId()).thenReturn(npcId);
        when(npc.canInteract(player)).thenReturn(true);
        return npc;
    }
}
