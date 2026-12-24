/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * What the clients were told the players in their views are to them, against what they are. An event that changes a relation and
 * tells nobody shows up here, whatever the scene is about.
 */
final class KnownRelations {
    private static final int NOTHING_TOLD = -1;

    private KnownRelations() {}

    /** World loop, with nothing left to be sent. */
    static List<String> outdated() {
        final List<String> outdated = new ArrayList<>();
        for (Player viewer : World.getPlayers()) {
            final Int2IntOpenHashMap told =
                    (Int2IntOpenHashMap) ReflectionTestUtils.getField(viewer.clientView(), "relations");
            for (WorldObject seen : viewer.clientView().objects()) {
                if (seen instanceof Playable shown && shown.controller() != null) {
                    final int known = told.get(shown.getObjectId());
                    final int is = answer(shown, viewer);
                    if (known != is) {
                        outdated.add(shown.getName() + " to " + viewer.getName() + ": told "
                                + (known == NOTHING_TOLD ? "nothing" : text(known)) + ", is " + text(is));
                    }
                }
            }
        }
        return outdated;
    }

    /** What each player in a view is to the viewer now, told or not. */
    static List<String> answers() {
        final List<String> answers = new ArrayList<>();
        for (Player viewer : World.getPlayers()) {
            for (WorldObject seen : viewer.clientView().objects()) {
                if (seen instanceof Playable shown && shown.controller() != null) {
                    answers.add(shown.getName() + " to " + viewer.getName() + ": " + text(answer(shown, viewer)));
                }
            }
        }
        return answers;
    }

    // As ClientView.learnRelation keeps it.
    private static int answer(Playable shown, Player viewer) {
        return (Relations.of(shown.controller(), viewer).bits() << 1)
                | (Hostility.attacksOnClick(viewer, shown) ? 1 : 0);
    }

    private static String text(int answer) {
        return "0x" + Integer.toHexString(answer >> 1) + ((answer & 1) == 1 ? " attackable" : "");
    }
}
