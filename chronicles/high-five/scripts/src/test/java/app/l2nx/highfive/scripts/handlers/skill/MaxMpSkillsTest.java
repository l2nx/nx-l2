/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.EffectMasterHandler;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.File;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class MaxMpSkillsTest {
    private static final int SEDUCED_WIZARDS_HELP = 5972;

    @Test
    void seducedWizardsHelp_shouldRaiseTheMaximumMp_andGiveNone() {
        final Skill skill = WorldLoopExtension.callInPass(() -> {
            EffectMasterHandler.main(new String[0]);
            final DocumentSkill file = new DocumentSkill(new File("data/stats/skills/05900-05999.xml"));
            file.parse();
            return file.getSkills().stream()
                    .filter(candidate -> candidate.getId() == SEDUCED_WIZARDS_HELP)
                    .findAny()
                    .orElseThrow();
        });

        final Player player = mock(Player.class);
        final List<Modifier> modifiers =
                WorldLoopExtension.callInPass(() -> skill.getEffects(EffectScope.GENERAL).stream()
                        .flatMap(effect -> effect.modifiers(player, player, skill).stream())
                        .toList());

        assertThat(modifiers).containsExactly(Modifier.always(Stat.MAX_MP, Modifier.Op.MUL, 1.35));
        assertThat(skill.hasEffectType(EffectType.MANAHEAL_BY_LEVEL)).isFalse();
    }
}
