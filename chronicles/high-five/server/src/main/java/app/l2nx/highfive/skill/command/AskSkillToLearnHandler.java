/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.LearnPrice;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillToLearnShown.RequiredItem;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AskSkillToLearnHandler implements ContextCommandHandler<Player, AskSkillToLearn> {
    private final SkillLearning learning;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AskSkillToLearn command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.SKILL_TO_LEARN)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (learning.trainerOf(player, command.kind()) == null) {
            return;
        }

        final SkillLearn learn = learning.offered(player, command.kind(), command.skillId(), command.level());
        if (learn == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final LearnPrice price = LearnPrice.of(player, command.kind(), learn);
        player.tell(SkillToLearnShown.builder()
                .kind(command.kind())
                .skillId(learn.getSkillId())
                .level(learn.getSkillLevel())
                .points(price.points())
                .items(price.items().stream()
                        .map(item -> new RequiredItem(item.getId(), item.getCount()))
                        .toList())
                .build());
    }
}
