/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerHandler;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import java.util.ArrayList;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/** What a scene leaves on the inhabitants of the world of the server. */
final class LeftBehind {
    private LeftBehind() {}

    /**
     * Runs on the loop of the scene, once its creatures are gone. The timer of an effect ends with that loop: the effect
     * would stay for ever, and the next scene that takes it away would fail on the timer of another loop.
     */
    static void takeEffectsBack(Loop loop) {
        // A copy: an effect that is taken away leaves the queue.
        final List<TimerHandler> pending = new ArrayList<>();
        loop.timers(TimeBase.GAME).forEach(entry -> pending.add(entry.getSpec().handler()));
        pending.stream()
                .filter(handler -> handler.getClass().getPackage().equals(BuffInfo.class.getPackage()))
                .map(handler -> (BuffInfo) ReflectionTestUtils.getField(handler, "buff"))
                .forEach(effect -> effect.getEffected().getEffectList().remove(SkillFinishType.REMOVED, effect));
    }
}
