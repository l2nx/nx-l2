/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.AcquireSkillType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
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
    private static final int BOOK_HANDLE = 268_435_610;
    private static final String BOOK_VARIABLE = "EmergentAbility65-1";

    private final Player leader = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final Npc trainer = mock(Npc.class);
    private final Clan clan = mock(Clan.class);
    private final Skill skill = mock(Skill.class);
    private final SkillLearn learn = mock(SkillLearn.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private MockedStatic<NpcServices> services;
    private final SkillTreeData trees = mock(SkillTreeData.class);
    private boolean lifeCrystalNeeded;

    @BeforeEach
    void leaderFacesTheTrainer() {
        when(client.getPlayer()).thenReturn(leader);
        services = mockStatic(NpcServices.class);
        services.when(() -> NpcServices.npcOf(eq(leader), any())).thenReturn(trainer);
        services.when(() -> NpcServices.admits(eq(leader), any())).thenReturn(true);
        bridges.add(services);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformPlayerAction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClan()).thenReturn(clan);
        when(leader.destroyItemByItemId(any(), eq(CRYSTAL_ID), eq(1L), eq(trainer), eq(false)))
                .thenReturn(true);
        when(clan.getReputationScore()).thenReturn(1_000);

        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(SKILL_ID, 1)).thenReturn(skill);
        bind(SkillData.class, SkillData::getInstance, skills);
        when(learn.getLevelUpSp()).thenReturn(100);
        when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(CRYSTAL_ID, 1)));
        when(trees.findOffered(any(), eq(SKILL_ID), eq(1), eq(leader))).thenReturn(learn);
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

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.PLEDGE));

            assertThat(actual).containsExactly("items taken, moving true", "skill learned, moving true");
        }

        /** The leader has the squad skills of the main clan, and another subunit may still need the same one. */
        @Test
        void run_shouldTeachASubunit_whatTheLeaderAlreadyKnows() {
            when(leader.getSkillLevel(SKILL_ID)).thenReturn(1);
            when(leader.hasAccess(ClanAccess.MEMBER_FAME)).thenReturn(true);
            when(leader.destroyItemByItemId(any(), eq(CRYSTAL_ID), eq(1L), eq(trainer), eq(false)))
                    .thenReturn(true);
            when(clan.getCastleId()).thenReturn(1);
            when(clan.isLearnableSubPledgeSkill(eq(skill), anyInt())).thenReturn(true);

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.SUBPLEDGE));

            verify(clan).addNewSkill(eq(skill), anyInt());
        }

        @Test
        void run_shouldTeachNothing_whenNoTrainerOffersTheSkill() {
            when(trees.findOffered(any(), eq(SKILL_ID), eq(1), eq(leader))).thenReturn(null);

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.PLEDGE));

            verify(clan, never()).addNewSkill(any());
        }

        @Test
        void run_shouldTeachNothing_whenThePlayerDoesNotLeadTheClan() {
            when(leader.isClanLeader()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.PLEDGE));

            verify(clan, never()).addNewSkill(any());
        }
    }

    @Nested
    class Trainer {
        @Test
        void run_shouldTakeNothing_whenTheTrainerDoesNotServeThePlayerNow() {
            services.when(() -> NpcServices.admits(leader, NpcService.CLAN_SKILLS))
                    .thenReturn(false);

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.PLEDGE));

            verify(clan, never()).addNewSkill(any());
        }
    }

    @Nested
    class Subclass {
        private final UUID bookId = UUID.randomUUID();
        private byte subclasses;

        @BeforeEach
        void playerHoldsACertificationBook() {
            subclasses = PlayerConfig.MAX_SUBCLASS;
            PlayerConfig.MAX_SUBCLASS = 1;
            final IdManager ids = mock(IdManager.class);
            when(ids.findHandle(bookId)).thenReturn(OptionalInt.of(BOOK_HANDLE));
            bind(IdManager.class, IdManager::getInstance, ids);
            final Item book = mock(Item.class);
            when(book.getId()).thenReturn(CRYSTAL_ID);
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(inventory.getItemByObjectId(BOOK_HANDLE)).thenReturn(book);
            when(inventory.getInventoryItemCount(CRYSTAL_ID, -1)).thenReturn(1L);
            when(leader.getInventory()).thenReturn(inventory);
            when(leader.destroyItemByItemId(any(), eq(CRYSTAL_ID), eq(1L), eq(trainer), eq(true)))
                    .thenReturn(true);
            when(leader.getQuestState("SubClassSkills")).thenReturn(mock(QuestState.class));
            when(learn.getSkillId()).thenReturn(SKILL_ID);
            when(learn.getSkillLevel()).thenReturn(1);
            when(learn.getPreReqSkills()).thenReturn(Set.of());
            when(skill.getId()).thenReturn(SKILL_ID);
            when(skill.getDisplayId()).thenReturn(SKILL_ID);
        }

        @AfterEach
        void restoreSubclasses() {
            PlayerConfig.MAX_SUBCLASS = subclasses;
        }

        @Test
        void run_shouldTeachTheSkillOfTheBook_whenTheVariableNamesItsId() {
            final PlayerVariables variables = WorldLoopExtension.callInPass(
                    () -> new PlayerVariables(UUID.randomUUID(), Map.of(BOOK_VARIABLE, bookId.toString())));
            when(leader.getVariables()).thenReturn(variables);

            WorldLoopExtension.runInPass(() -> learn(AcquireSkillType.SUBCLASS));

            verify(leader).addSkill(skill, true);
            assertThat(WorldLoopExtension.callInPass(() -> variables.getString(BOOK_VARIABLE)))
                    .isEqualTo(SKILL_ID + ";");
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void learn(AcquireSkillType type) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(SKILL_ID)
                .writeIntLE(1)
                .writeIntLE(type.ordinal())
                .writeIntLE(0);
        final RequestAcquireSkill packet = new RequestAcquireSkill();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
