/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.movement.system.MovementSystemProperties;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** Carries what one NPC tells to those around it whose scripts listen, see {@link NpcHooks#hears}. */
@Component
public class ScriptEvents {
    private final long untilAnAnswerMillis;
    private final Map<Class<?>, Map<Integer, List<Consumer<Heard<?>>>>> listeners = new HashMap<>();
    private final Deque<Told> waiting = new ArrayDeque<>();
    // Whoever tells something now does so because of what it has heard.
    private boolean hearing;

    /** @param movement an answer is heard with the next step of the NPCs */
    public ScriptEvents(MovementSystemProperties movement) {
        untilAnAnswerMillis = movement.npcCadence().toMillis();
    }

    private record Told(ScriptEvent event, int senderHandle, int listenerHandle, int reflection) {}

    /**
     * Who is within the radius now, alive and in the same reflection, hears it in the next pass and not inside the caller: in the order of
     * the events, each by the handles of the listeners. Without a script that listens to this type nobody is looked for.
     *
     * <p>An answer, sent while an event is heard, comes with the next step of the NPCs: two that answer each other forever cost the world
     * a few calls a second and no more.
     */
    public void send(Npc sender, int radius, ScriptEvent event) {
        WorldPartition.assertOwner();
        final Map<Integer, List<Consumer<Heard<?>>>> ofTheType = listeners.get(event.getClass());
        if (ofTheType == null) {
            return;
        }
        final int reflection = sender.getInstanceId();
        final List<Npc> around = new ArrayList<>();
        World.forEachVisibleObjectInRange(sender, Npc.class, radius, npc -> {
            if (ofTheType.containsKey(npc.getId()) && hears(npc, reflection)) {
                around.add(npc);
            }
        });
        if (around.isEmpty()) {
            return;
        }
        around.sort(Comparator.comparingInt(Npc::getObjectId));
        around.forEach(npc -> waiting.add(new Told(event, sender.getObjectId(), npc.getObjectId(), reflection)));
        if (hearing) {
            WorldPartition.loop().schedule(this::deliver, untilAnAnswerMillis, TimeUnit.MILLISECONDS);
        } else {
            WorldPartition.loop().execute(this::deliver);
        }
    }

    void listen(Class<? extends ScriptEvent> type, int npcId, Consumer<Heard<?>> listener) {
        listeners
                .computeIfAbsent(type, _ -> new HashMap<>())
                .computeIfAbsent(npcId, _ -> new ArrayList<>(1))
                .add(listener);
    }

    private void deliver() {
        for (int left = waiting.size(); left > 0; left--) {
            final Told told = waiting.remove();
            MassWork.run(MassWork.Kind.HEAR, () -> hear(told));
        }
    }

    private void hear(Told told) {
        if (!(World.findObject(told.listenerHandle()) instanceof Npc npc)) {
            return;
        }
        final boolean before = hearing;
        hearing = true;
        try {
            for (Consumer<Heard<?>> listener :
                    listeners.get(told.event().getClass()).get(npc.getId())) {
                // Asked for each again: it may have died or gone since, also by the one before.
                if (hears(npc, told.reflection())) {
                    listener.accept(new Heard<>(npc, told.senderHandle(), told.event()));
                }
            }
        } finally {
            hearing = before;
        }
    }

    private static boolean hears(Npc npc, int reflection) {
        return npc.isSpawned() && !npc.isDead() && (npc.getInstanceId() == reflection);
    }
}
