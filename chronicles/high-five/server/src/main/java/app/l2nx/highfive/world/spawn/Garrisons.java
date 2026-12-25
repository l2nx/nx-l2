/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptState;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Who holds posts for a leader far around it. Unlike minions they do not follow it, and each returns to its post when it was
 * killed. They come and go in portions and go with the life of the leader at the latest.
 */
@Component
@RequiredArgsConstructor
public class Garrisons {
    private final Spawns spawns;

    private final ScriptState<Garrison> garrisons = ScriptState.of(Garrison.class, Garrison::new);

    /** @param returnsAfter from its death, in whole seconds */
    @Builder
    public record Post(int npcId, Location place, Duration returnsAfter) {}

    private static final class Garrison {
        private final InTurns turns = new InTurns();
        private final List<Spawn> posts = new ArrayList<>();

        private void leave() {
            turns.sendAwaySpawned(posts, npc -> {
                if (!npc.isDead()) {
                    npc.deleteMe();
                }
            });
            posts.clear();
        }
    }

    /** Once in a life of the leader, in its reflection. */
    public void post(Npc leader, Collection<Post> posts) {
        final Garrison garrison = garrisons.of(leader);
        final int reflection = leader.getInstanceId();
        Lives.whenOver(leader, garrison::leave);
        garrison.turns.bring(posts, post -> garrison.posts.add(man(post, reflection)));
    }

    public void dismiss(Npc leader) {
        garrisons.of(leader).leave();
    }

    private Spawn man(Post post, int reflection) {
        final Spawn spawn = spawns.spawn(post.npcId(), post.place(), reflection).getSpawn();
        spawn.setRespawnDelay((int) post.returnsAfter().toSeconds());
        spawn.setAmount(1);
        spawn.startRespawn();
        return spawn;
    }
}
