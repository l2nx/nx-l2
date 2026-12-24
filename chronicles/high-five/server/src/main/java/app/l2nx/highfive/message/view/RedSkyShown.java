/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;
import java.time.Duration;

public record RedSkyShown(Duration duration) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
