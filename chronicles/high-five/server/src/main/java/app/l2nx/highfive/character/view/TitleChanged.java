/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/** @param title {@code null} for one without a title */
public record TitleChanged(int handle, String title) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.APPEARANCE;
    }
}
