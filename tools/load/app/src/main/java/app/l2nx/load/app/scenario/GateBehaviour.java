/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.util.Optional;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Walks up to a gate and strikes it until it falls, with the skill of its class now and then. The server repeats a blow by
 * itself.
 */
@RequiredArgsConstructor
final class GateBehaviour implements LoadBehaviour {
    private static final ActionSchedule SCHEDULE = ActionSchedule.builder()
            .interval(BattleBehaviour.SLOT)
            .jitter(BattleBehaviour.JITTER)
            .build();

    private static final int NEAR = 150;

    /** In slots of half a second. */
    private static final int WALK_EVERY = 20;

    /** As in a battle. */
    private static final int SKILL_EVERY = 8;

    private static final int DRINK_EVERY = 4;

    private final int doorId;
    private final Position before;
    private final CharacterKit kit;
    private final Runnable fallen;
    private long slot;
    private long walkAt;
    private long skillAt;
    private long drinkAt;
    private boolean striking;
    private long failedAttacks;

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(SCHEDULE);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        slot++;
        if (!striking
                && Math.hypot(
                                before.x() - bot.position().x(),
                                before.y() - bot.position().y())
                        > NEAR) {
            if (slot < walkAt) {
                return null;
            }
            walkAt = slot + WALK_EVERY;
            return new MoveTo(before);
        }
        final DoorSeen gate = bot.door(doorId);
        if (gate == null) {
            return null;
        }
        if (!gate.standing()) {
            // One that was down before the first blow may still be put up by the beginning of the siege.
            if (striking) {
                fallen.run();
            }
            return null;
        }
        if (bot.casting()) {
            return null;
        }
        final long failed = bot.failedIntents(IntentKind.ATTACK);
        if (!striking || failed != failedAttacks) {
            striking = true;
            failedAttacks = failed;
            skillAt = slot + random.nextInt(1, SKILL_EVERY);
            return new Attack(gate.objectId());
        }
        if (bot.mp() < BattleBehaviour.LOW_MP) {
            if (slot < drinkAt) {
                return null;
            }
            drinkAt = slot + DRINK_EVERY;
            return new UseItem(CharacterKit.MANA_POTION);
        }
        if (slot < skillAt) {
            return null;
        }
        skillAt = slot + SKILL_EVERY;
        return new UseSkill(kit.skillId());
    }
}
