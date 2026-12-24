/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * A crowd in a town: most stand, some walk, some cast on themselves. With one share at a time a run tells what one of them
 * costs.
 */
@RequiredArgsConstructor
public final class TownLoadScenario implements LoadScenario {
    public static final String ID = "load-town";

    private static final int PERCENT = 100;

    /** A step sooner than this after the last may be joined with it, and only the joined one is answered. */
    private static final Duration JOINED = Duration.ofSeconds(1);

    /** Prime to 100, so that neither role falls on one kit or on one side of the ring. */
    private static final int SPREAD = 37;

    private final int walkPercent;
    private final Duration walkEvery;
    private final int buffPercent;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Set<IntentKind> requires() {
        final Set<IntentKind> kinds = EnumSet.noneOf(IntentKind.class);
        if (walkPercent > 0) {
            kinds.add(IntentKind.MOVE_TO);
        }
        if (buffPercent > 0) {
            kinds.add(IntentKind.USE_SKILL);
        }
        return Collections.unmodifiableSet(kinds);
    }

    @Override
    public Set<IntentKind> mustSucceed() {
        return requires();
    }

    @Override
    public double minWalkShare() {
        return walkEvery.compareTo(JOINED) < 0 ? 0 : LoadScenario.super.minWalkShare();
    }

    @Override
    public int characterSlot() {
        return CharacterPlan.ARENA.slot();
    }

    @Override
    public LoadBehaviour behaviour(LoadBotView bot) {
        final int index = bot.identity().index();
        final int place = index % PERCENT * SPREAD % PERCENT;
        if (place >= walkPercent + buffPercent) {
            return LoadBehaviour.idle();
        }
        if (place < walkPercent) {
            return new WalkBehaviour(Ground.ring(CharacterPlan.RING_CENTER, CharacterPlan.RING_RADIUS), walkEvery);
        }
        final CharacterKit kit = CharacterKit.of(index);
        return new BattleBehaviour(
                Ground.ring(CharacterPlan.RING_CENTER, CharacterPlan.RING_RADIUS),
                kit.toBuilder().selfBuffSkillId(kit.townSkillId()).build(),
                BattleRates.BUFFS_ONLY,
                _ -> false);
    }
}
