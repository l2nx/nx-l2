/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RequestExMagicSkillUseGroundTest {
    private static final int SKILL_ID = 1419;

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final Skill skill = mock(Skill.class);
    private MockedStatic<Geo> geo;

    @BeforeEach
    void setUp() {
        when(client.getPlayer()).thenReturn(player);
        when(player.getKnownSkill(SKILL_ID)).thenReturn(skill);
        when(skill.getTargetType()).thenReturn(TargetType.GROUND);
        geo = mockStatic(Geo.class);
    }

    @AfterEach
    void tearDown() {
        geo.close();
    }

    @Test
    void run_shouldLeaveThePointOfTheCastUnderWay() {
        when(player.isCastingNow()).thenReturn(true);

        send(100, 200, 0);

        verify(player).useMagic(skill, false, false);
        verify(player, never()).setCurrentSkillWorldPosition(any());
    }

    @Test
    void run_shouldRefuseAPointOffTheMap() {
        send(100, 200, 2_000_000_000);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void run_shouldRefuseASkillThatIsNotCastOnTheGround() {
        when(skill.getTargetType()).thenReturn(TargetType.ONE);

        send(100, 200, 0);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void run_shouldRefuseASkillOfTheClass_whenThePlayerIsTransformed() {
        when(player.getTransformation()).thenReturn(mock(Transform.class));

        send(100, 200, 0);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    private void send(int x, int y, int z) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(x)
                .writeIntLE(y)
                .writeIntLE(z)
                .writeIntLE(SKILL_ID)
                .writeIntLE(0)
                .writeByte(0);
        final RequestExMagicSkillUseGround packet = new RequestExMagicSkillUseGround();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
