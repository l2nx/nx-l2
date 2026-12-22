/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Duty;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What has not happened yet in a round. A bot with nothing to do takes one of these every other time and tries until it
 * has happened, and the kill waits for all of them: chance decides when a way is taken, not whether. Event loop only.
 */
final class Duties {
    private static final Map<List<Place>, Duty> BY_MOVE = Map.of(
            List.of(Place.BAG, Place.GROUND), Duty.DROP,
            List.of(Place.GROUND, Place.BAG), Duty.PICK_UP,
            List.of(Place.BAG, Place.PET), Duty.GIVE_TO_PET,
            List.of(Place.PET, Place.BAG), Duty.TAKE_FROM_PET,
            List.of(Place.GROUND, Place.PET), Duty.LET_PET_PICK_UP,
            List.of(Place.BAG, Place.WAREHOUSE), Duty.DEPOSIT,
            List.of(Place.WAREHOUSE, Place.BAG), Duty.WITHDRAW,
            List.of(Place.BAG, Place.CLAN_WAREHOUSE), Duty.DEPOSIT_FOR_CLAN,
            List.of(Place.CLAN_WAREHOUSE, Place.BAG), Duty.WITHDRAW_FROM_CLAN);

    private final Set<Duty> left;
    private boolean tradersFirst;

    Duties(Set<Duty> required) {
        left = EnumSet.noneOf(Duty.class);
        left.addAll(required);
    }

    void moved(Place from, Place to) {
        final Duty duty = BY_MOVE.get(List.of(from, to));
        if (duty != null) {
            done(duty);
        }
    }

    void require(Set<Duty> more) {
        left.addAll(more);
    }

    void done(Duty duty) {
        left.remove(duty);
    }

    List<Duty> left() {
        return List.copyOf(left);
    }

    /** Whether everybody is to buy from the characters nobody plays, until one of them has sold, and the restored workshop has had an order. */
    boolean isTradersFirst() {
        return tradersFirst;
    }

    void setTradersFirst(boolean tradersFirst) {
        this.tradersFirst = tradersFirst;
    }
}
