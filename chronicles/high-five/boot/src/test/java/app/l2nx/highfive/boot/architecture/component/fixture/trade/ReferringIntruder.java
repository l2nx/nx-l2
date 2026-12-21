/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component.fixture.trade;

import app.l2nx.highfive.boot.architecture.component.fixture.duel.model.Components.Sound;
import java.util.List;

public final class ReferringIntruder {
    void win(List<Sound> sounds) {
        sounds.forEach(Sound::win);
    }
}
