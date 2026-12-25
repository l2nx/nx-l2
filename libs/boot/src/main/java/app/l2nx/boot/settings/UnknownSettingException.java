/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.util.Collection;
import java.util.List;
import lombok.Getter;

@Getter
public class UnknownSettingException extends RuntimeException {
    /** Each with the place it stands at. */
    private final List<String> settings;

    UnknownSettingException(Collection<String> settings) {
        super("Unknown settings: " + String.join(", ", settings));
        this.settings = List.copyOf(settings);
    }
}
