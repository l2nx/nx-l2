/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Keeps its buffs over every death as a player does: the blessing that kept them ended with the death, so whoever gets up
 * blesses itself again before it goes on. One hit out of the cast loses its buffs with the next death.
 */
final class BlessedBehaviour implements LoadBehaviour {
    private final LoadBehaviour part;
    private final ActionSchedule schedule;
    private boolean unblessed;
    private boolean asked;
    private long failedSkills;

    /** @param part one with a schedule */
    BlessedBehaviour(LoadBehaviour part) {
        this.part = part;
        schedule = part.schedule().orElseThrow();
    }

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(schedule);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        if (bot.dead()) {
            unblessed = true;
            asked = false;
            return part.next(bot, random);
        }
        if (!unblessed) {
            return part.next(bot, random);
        }
        if (bot.casting() || bot.waiting(IntentKind.USE_SKILL)) {
            return null;
        }
        final long failed = bot.failedIntents(IntentKind.USE_SKILL);
        if (asked) {
            asked = false;
            unblessed = failed != failedSkills;
            // Between two tries too: a refusal for want of MP ends only when the part has drunk.
            return part.next(bot, random);
        }
        asked = true;
        failedSkills = failed;
        return new UseSkill(CharacterKit.NOBLESSE_BLESSING, bot.selfObjectId());
    }
}
