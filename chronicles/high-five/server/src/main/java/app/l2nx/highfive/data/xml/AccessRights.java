/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.holders.AccessRight;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** @param commands in the order of the file, which is the one a game master is shown */
public record AccessRights(Map<Integer, AccessLevel> levels, Map<String, AccessRight> commands, int highestLevel) {
    static AccessRights of(Map<Integer, AccessLevel> levels, Map<String, AccessRight> commands) {
        return new AccessRights(
                Map.copyOf(levels),
                Collections.unmodifiableMap(new LinkedHashMap<>(commands)),
                Collections.max(levels.keySet()));
    }
}
