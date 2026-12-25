/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.util.List;
import java.util.Map;
import lombok.Getter;

@Getter
public class MovedFileException extends RuntimeException {
    /** By file: what its owner has changed in it, as lines for the new place. */
    private final transient Map<String, List<String>> files;

    /** By file that is read on: every moved setting that still stands in it. */
    private final transient Map<String, List<String>> lines;

    MovedFileException(Map<String, List<String>> files, Map<String, List<String>> lines) {
        super("Settings that nobody reads any more, whole files: " + files + ", lines: " + lines);
        this.files = files;
        this.lines = lines;
    }
}
