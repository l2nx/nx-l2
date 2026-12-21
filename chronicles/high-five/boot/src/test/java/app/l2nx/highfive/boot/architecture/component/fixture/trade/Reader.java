/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component.fixture.trade;

import app.l2nx.highfive.boot.architecture.component.fixture.duel.model.Components.Sound;

public final class Reader {
    int wins(Sound sound) {
        return sound.wins();
    }
}
