/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/** In which file each id of a folder was read: two files with one id are a mistake, the last one would win without a word. */
@Slf4j
public final class IdFiles {
    private final Map<Object, File> files = new HashMap<>();

    /** @throws IllegalArgumentException with both files, when the id was read before */
    public void add(Object id, File file) {
        final File before = files.putIfAbsent(id, file);
        if (before != null) {
            throw twice(id, before, file);
        }
    }

    /**
     * A file of an operator, in the folder {@code custom}, takes the place of the one that comes with the server, which has to
     * be read before.
     *
     * @return whether it did
     * @throws IllegalArgumentException with both files, when both come with the server or both are the operator's
     */
    public boolean addOrReplace(Object id, File file) {
        final File before = files.put(id, file);
        if (before == null) {
            return false;
        }
        if (isCustom(before) || !isCustom(file)) {
            throw twice(id, before, file);
        }
        log.info("The id {} of {} is replaced by {}.", id, before.getPath(), file.getPath());
        return true;
    }

    /** Only below {@code data}: the server itself may lie in a folder of that name. */
    private static boolean isCustom(File file) {
        for (File folder = file.getParentFile();
                (folder != null) && !folder.getName().equals("data");
                folder = folder.getParentFile()) {
            if (folder.getName().equals("custom")) {
                return true;
            }
        }
        return false;
    }

    private static IllegalArgumentException twice(Object id, File before, File file) {
        return new IllegalArgumentException(
                "the id " + id + " is in " + before.getPath() + " and in " + file.getPath());
    }
}
