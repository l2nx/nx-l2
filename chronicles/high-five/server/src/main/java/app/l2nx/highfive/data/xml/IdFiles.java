/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** In which file each id of a folder was read: two files with one id are a mistake, the last one would win without a word. */
public final class IdFiles {
    private final Map<Object, File> files = new HashMap<>();

    /** @throws IllegalArgumentException with both files, when the id was read before */
    public void add(Object id, File file) {
        final File before = files.putIfAbsent(id, file);
        if (before != null) {
            throw new IllegalArgumentException(
                    "the id " + id + " is in " + before.getPath() + " and in " + file.getPath());
        }
    }
}
