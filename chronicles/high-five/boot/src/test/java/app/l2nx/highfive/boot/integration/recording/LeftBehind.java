/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerHandler;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.stream.Stream;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * What a scene leaves on the world of the server. Its timers end with its loop, while those they are for live on: an effect never
 * ends and cannot be taken away on another loop, a region stays awake, a monster never heals.
 */
final class LeftBehind {
    private final Loop loop;

    LeftBehind(Loop loop) {
        this.loop = loop;
    }

    /** On the loop of the scene, once its creatures are gone. */
    void takeBack() {
        // The players are gone for good: nobody waits a minute and a half whether they come back.
        tasksOf(WorldRegion.class).forEach(ScheduledTaskOfTheScene::runNow);
        effectsOnInhabitants()
                .forEach(effect -> effect.getEffected().getEffectList().remove(SkillFinishType.REMOVED, effect));
    }

    /**
     * On the pass after {@link #takeBack}: without its effects a monster has another maximum, which starts its healing at the end of
     * that pass. It heals on with the next blow, which finds no healing under way.
     */
    void endHealing() {
        tasksOf(CreatureStatus.class)
                .map(ScheduledTaskOfTheScene::owner)
                .forEach(status -> ((CreatureStatus) status).stopHpMpRegeneration());
    }

    /** @return those the world still has something of */
    List<String> names() {
        return Stream.of(
                        effectsOnInhabitants().map(BuffInfo::toString),
                        tasksOf(WorldRegion.class).map(task -> "a region that waits to fall asleep"),
                        tasksOf(CreatureStatus.class).map(task -> "the healing of " + healed(task)))
                .flatMap(names -> names)
                .toList();
    }

    private static String healed(ScheduledTaskOfTheScene task) {
        final Creature creature = (Creature) ReflectionTestUtils.getField(task.owner(), "activeChar");
        return creature + (creature.isSpawned() ? "" : ", which is gone");
    }

    private Stream<BuffInfo> effectsOnInhabitants() {
        return pending()
                .filter(handler -> !(handler instanceof ScheduledFuture<?>))
                .filter(handler -> handler.getClass().getPackage().equals(BuffInfo.class.getPackage()))
                .map(handler -> (BuffInfo) ReflectionTestUtils.getField(handler, "buff"))
                .filter(effect -> isInhabitant(effect.getEffected()));
    }

    private static boolean isInhabitant(Creature creature) {
        return creature.isSpawned();
    }

    private Stream<ScheduledTaskOfTheScene> tasksOf(Class<?> owner) {
        return pending()
                .filter(ScheduledFuture.class::isInstance)
                .map(handler -> new ScheduledTaskOfTheScene(
                        (ScheduledFuture<?>) handler, (Runnable) ReflectionTestUtils.getField(handler, "task")))
                .filter(task -> task.isMadeBy(owner));
    }

    // A copy: whoever is taken back changes the queue.
    private Stream<TimerHandler> pending() {
        final List<TimerHandler> handlers = new ArrayList<>();
        loop.timers(TimeBase.GAME).forEach(entry -> handlers.add(entry.getSpec().handler()));
        return handlers.stream();
    }

    /** @param work a lambda, which knows the class that wrote it by its name and keeps its owner in its first argument */
    private record ScheduledTaskOfTheScene(ScheduledFuture<?> future, Runnable work) {
        private boolean isMadeBy(Class<?> owner) {
            return work.getClass().getName().startsWith(owner.getName() + "$$Lambda");
        }

        private Object owner() {
            return ReflectionTestUtils.getField(work, "arg$1");
        }

        private void runNow() {
            future.cancel(false);
            work.run();
        }
    }
}
