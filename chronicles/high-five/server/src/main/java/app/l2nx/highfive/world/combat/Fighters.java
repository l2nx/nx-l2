/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** Who is in a fight, without a walk over everybody in the game. */
@Component
public class Fighters {
    /** Each as a piece of {@link MassWork}, one whose fight is over before their turn is passed over. */
    public void visitPlayers(Consumer<Player> visit) {
        final AttackStanceTaskManager stances = AttackStanceTaskManager.getInstance();
        for (Player player : stances.getPlayers()) {
            MassWork.run(MassWork.Kind.CROWD, () -> {
                if (stances.hasAttackStanceTask(player)) {
                    visit.accept(player);
                }
            });
        }
    }
}
