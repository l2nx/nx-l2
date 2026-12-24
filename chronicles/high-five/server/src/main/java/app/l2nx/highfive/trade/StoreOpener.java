/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The owner has confirmed the list: what a selling and a buying store have in common. */
@Component
@RequiredArgsConstructor
public class StoreOpener {
    private final List<StoreObstacle> obstacles;

    /** @return {@code false} when the owner may open no store now */
    public boolean mayOpen(Player owner) {
        if (!owner.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            owner.tell(ServerText.OPENING_STORE_TOO_FAST);
            return false;
        }
        if (!owner.getAccessLevel().allowTransaction()) {
            owner.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }
        if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(owner)
                || obstacles.stream().anyMatch(obstacle -> obstacle.isFighting(owner))) {
            owner.tell(
                    MessageKey.WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            return false;
        }
        return PrivateStores.mayOpenHere(owner);
    }

    public void open(Player owner, PrivateStoreType kind) {
        Postures.sitDown(owner);
        PrivateStores.open(owner, kind);
        owner.broadcastUserInfo();
        Replication.emit(owner, StoreWindows.signOf(owner));
    }
}
