/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.util.List;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

public class MovedFileFailureAnalyzer extends AbstractFailureAnalyzer<MovedFileException> {
    private static final String LINE = System.lineSeparator();
    private static final String INDENT = "    ";

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, MovedFileException cause) {
        final StringBuilder description = new StringBuilder("These files of settings are not read any more.");
        cause.getFiles()
                .forEach((file, changes) ->
                        description.append(LINE).append(LINE).append(file).append(textOf(changes)));
        return new FailureAnalysis(
                description.toString(),
                "Write the values that have a new name into config/application.yaml; a function that is gone has none. Then delete these files.",
                cause);
    }

    private static String textOf(List<String> changes) {
        return changes.isEmpty()
                ? " holds only the values we shipped."
                : " differs from what we shipped:" + LINE + INDENT + String.join(LINE + INDENT, changes);
    }
}
