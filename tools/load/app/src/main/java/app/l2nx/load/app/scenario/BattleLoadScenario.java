/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.CharacterTeam;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** The crowd of {@link CrowdPvpLoadScenario} that also walks, changes gear, buffs itself and, when heavy, comes and goes. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class BattleLoadScenario implements LoadScenario {
    public static final BattleLoadScenario NORMAL =
            new BattleLoadScenario("load-battle", BattleRates.NORMAL, Enemy.OTHER_TEAM);
    public static final BattleLoadScenario HEAVY =
            new BattleLoadScenario("load-battle-heavy", BattleRates.HEAVY, Enemy.OTHER_TEAM);

    /** Around the monster of {@code docker/compose.boss.yaml}. */
    public static final BattleLoadScenario BOSS =
            new BattleLoadScenario("load-boss", BattleRates.NORMAL, Enemy.MONSTERS);

    /** Before the fight: everybody walks and nobody hits, so no walk is refused. The most movement a crowd makes. */
    public static final BattleLoadScenario GATHERING =
            new BattleLoadScenario("load-gathering", BattleRates.WALKS_ONLY, Enemy.NOBODY);

    private static final Set<IntentKind> REQUIRES = Collections.unmodifiableSet(EnumSet.of(
            IntentKind.ATTACK,
            IntentKind.USE_SKILL,
            IntentKind.USE_ITEM,
            IntentKind.RESURRECT_IN_PLACE,
            IntentKind.LEAVE_WORLD,
            IntentKind.MOVE_TO));

    private final String id;
    private final BattleRates rates;
    private final Enemy enemy;

    private enum Enemy {
        OTHER_TEAM,
        MONSTERS,
        NOBODY
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Set<IntentKind> requires() {
        return enemy == Enemy.NOBODY ? Set.of(IntentKind.MOVE_TO) : REQUIRES;
    }

    @Override
    public Set<IntentKind> mustSucceed() {
        return enemy == Enemy.NOBODY ? Set.of(IntentKind.MOVE_TO) : Set.of(IntentKind.ATTACK, IntentKind.MOVE_TO);
    }

    /** A hit or a cast on its way refuses a walk: at an epic boss that is every sixth. */
    @Override
    public double minWalkShare() {
        return enemy == Enemy.NOBODY ? LoadScenario.super.minWalkShare() : 0.7;
    }

    @Override
    public int characterSlot() {
        return CharacterPlan.ARENA.slot();
    }

    @Override
    public LoadBehaviour behaviour(LoadBotView bot) {
        final int index = bot.identity().index();
        final int team = CharacterTeam.ofIndex(index);
        final Predicate<ObjectSeen> attacked = switch (enemy) {
            case OTHER_TEAM ->
                seen -> seen.kind() == ObjectSeen.Kind.CHARACTER
                        && seen.loadBot() != null
                        && CharacterTeam.ofIndex(seen.loadBot()) != team;
            case MONSTERS -> seen -> seen.kind() == ObjectSeen.Kind.MONSTER;
            case NOBODY -> _ -> false;
        };
        return new BattleBehaviour(
                Ground.ring(CharacterPlan.RING_CENTER, CharacterPlan.RING_RADIUS),
                CharacterKit.of(index),
                rates,
                attacked);
    }
}
