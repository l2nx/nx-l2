/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.highfive.managers.CHSiegeManager;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The sieges of the clan halls that are won in a siege. */
@Component
@RequiredArgsConstructor
public class HallSieges {
    private final CHSiegeManager halls;

    /**
     * Of one hall, for its script, which calls {@link ClanHallSiege#load} once the scripts are loaded.
     *
     * @param battles makes what is true of one siege only: each begins with a new one
     */
    public <B> ClanHallSiege<B> of(int hallId, Supplier<B> battles) {
        return new ClanHallSiege<>(halls.getSiegableHall(hallId), battles);
    }
}
