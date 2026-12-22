/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

/** The key mappings of a character by client format; the arrays are replaced, never changed. */
@Getter
public final class StoredKeyMappings {
    public static final ComponentKey<StoredKeyMappings> KEY = ComponentKey.of(StoredKeyMappings.class);

    private final Map<String, byte[]> byClientFormat = new HashMap<>();
}
