/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillToLearnShown.RequiredItem;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AskSkillToLearnHandlerTest {
    private static final AskSkillToLearn COMMAND = new AskSkillToLearn(SkillTreeKind.FISHING, 1312, 1);

    private final Player player = mock(Player.class);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);
    private final SkillLearning learning = mock(SkillLearning.class);
    private final SkillLearn learn = mock(SkillLearn.class);
    private final AskSkillToLearnHandler handler = new AskSkillToLearnHandler(learning);

    @BeforeEach
    void faceAFisherman() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(floodProtectors.admits(PacketLimit.SKILL_TO_LEARN)).thenReturn(true);
        when(learning.trainerOf(player, SkillTreeKind.FISHING)).thenReturn(mock(Npc.class));
        when(learning.offered(player, SkillTreeKind.FISHING, 1312, 1)).thenReturn(learn);
        when(learn.getSkillId()).thenReturn(1312);
        when(learn.getSkillLevel()).thenReturn(1);
        when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(57, 1_000)));
    }

    @Test
    void handle_shouldShowThePrice() {
        handler.handle(player, COMMAND);

        verify(player)
                .tell(SkillToLearnShown.builder()
                        .kind(SkillTreeKind.FISHING)
                        .skillId(1312)
                        .level(1)
                        .items(List.of(new RequiredItem(57, 1_000)))
                        .build());
    }

    @Test
    void handle_shouldAnswer_whenTheSkillIsNotOfferedNow() {
        when(learning.offered(player, SkillTreeKind.FISHING, 1312, 1)).thenReturn(null);

        handler.handle(player, COMMAND);

        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldNotLookForTheSkill_whenNobodyTeachesOrThePlayerAsksTooFast() {
        when(learning.trainerOf(player, SkillTreeKind.FISHING)).thenReturn(null);
        handler.handle(player, COMMAND);

        when(floodProtectors.admits(PacketLimit.SKILL_TO_LEARN)).thenReturn(false);
        handler.handle(player, COMMAND);

        verify(learning, never()).offered(any(), any(), anyInt(), anyInt());
        verify(player).tell(ActionCancelled.INSTANCE);
    }
}
