/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.holders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestPartnerTest {
    private final Player player = mock(Player.class);
    private final Player partner = mock(Player.class);
    private final RequestPartner request = new RequestPartner(player);
    private final RequestPartner partnerRequest = new RequestPartner(partner);
    private final ClientPacket packet = mock(ClientPacket.class);

    RequestPartnerTest() {
        when(player.getRequest()).thenReturn(request);
        when(partner.getRequest()).thenReturn(partnerRequest);
        when(partner.getBlockList()).thenReturn(new BlockList(partner));
    }

    @Test
    void setRequest_shouldKeepTheNewRequest_whenTheTimeoutOfAnAnsweredRequestComes() {
        WorldLoopExtension.runInPass(() -> {
            request.setRequest(partner, packet);
            request.onRequestResponse();
        });
        WorldLoopExtension.passAfter(Duration.ofSeconds(10));
        WorldLoopExtension.runInPass(() -> request.setRequest(partner, packet));

        WorldLoopExtension.passAfter(Duration.ofSeconds(6));

        assertThat(processing()).containsExactly(true, true);
    }

    @Test
    void setRequest_shouldClearBothSides_whenTheRequestIsNotAnsweredInTime() {
        WorldLoopExtension.runInPass(() -> request.setRequest(partner, packet));

        WorldLoopExtension.passAfter(Duration.ofSeconds(16));

        assertThat(processing()).containsExactly(false, false);
    }

    private List<Boolean> processing() {
        return WorldLoopExtension.callInPass(
                () -> List.of(request.isProcessingRequest(), partnerRequest.isProcessingRequest()));
    }
}
