/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.AcquireSkillType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestAcquireSkillTest {
    private static final int SKILL_ID = 370;
    private static final int CRYSTAL_ID = 8;

    private final Player leader = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final Npc trainer = mock(Npc.class);
    private final Clan clan = mock(Clan.class);
    private final Skill skill = mock(Skill.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private boolean lifeCrystalNeeded;

    @BeforeEach
    void leaderFacesTheTrainer() {
        when(client.getPlayer()).thenReturn(leader);
        when(trainer.isNpc()).thenReturn(true);
        when(trainer.canInteract(leader)).thenReturn(true);
        when(leader.getLastFolkNPC()).thenReturn(trainer);
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClan()).thenReturn(clan);
        when(clan.getReputationScore()).thenReturn(1_000);

        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(SKILL_ID, 1)).thenReturn(skill);
        bind(SkillData.class, SkillData::getInstance, skills);
        final SkillLearn learn = mock(SkillLearn.class);
        when(learn.getLevelUpSp()).thenReturn(100);
        when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(CRYSTAL_ID, 1)));
        final SkillTreeData trees = mock(SkillTreeData.class);
        when(trees.getSkillLearn(AcquireSkillType.PLEDGE, SKILL_ID, 1, leader)).thenReturn(learn);
        bind(SkillTreeData.class, SkillTreeData::getInstance, trees);
        bind(ItemData.class, ItemData::getInstance, mock(ItemData.class));
        bridges.add(mockStatic(VillageMaster.class));

        lifeCrystalNeeded = PlayerConfig.LIFE_CRYSTAL_NEEDED;
        PlayerConfig.LIFE_CRYSTAL_NEEDED = true;
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        PlayerConfig.LIFE_CRYSTAL_NEEDED = lifeCrystalNeeded;
    }

    @Nested
    class Pledge {
        @Test
        void run_shouldTakeTheLeadersItemsAndTeachTheClan_inOneMove() {
            final List<String> actual = new ArrayList<>();
            when(leader.destroyItemByItemId(any(), eq(CRYSTAL_ID), eq(1L), eq(trainer), eq(false)))
                    .thenAnswer(_ -> {
                        actual.add("items taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> {
                        actual.add("skill learned, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return null;
                    })
                    .when(clan)
                    .addNewSkill(skill);

            WorldLoopExtension.runInPass(RequestAcquireSkillTest.this::learn);

            assertThat(actual).containsExactly("items taken, moving true", "skill learned, moving true");
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void learn() {
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(SKILL_ID).writeIntLE(1).writeIntLE(AcquireSkillType.PLEDGE.ordinal());
        final RequestAcquireSkill packet = new RequestAcquireSkill();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
