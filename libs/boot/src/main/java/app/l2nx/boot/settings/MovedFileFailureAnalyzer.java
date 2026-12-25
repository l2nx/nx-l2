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
        final StringBuilder description = new StringBuilder("Settings have moved to config/application.yaml.");
        cause.getFiles()
                .forEach((file, changes) ->
                        description.append(LINE).append(LINE).append(file).append(textOf(changes)));
        cause.getLines()
                .forEach((file, moved) -> description
                        .append(LINE)
                        .append(LINE)
                        .append(file)
                        .append(" is read on, but not these lines of it:")
                        .append(LINE)
                        .append(INDENT)
                        .append(String.join(LINE + INDENT, moved)));
        return new FailureAnalysis(
                description.toString(),
                "Write the values listed into config/application.yaml, then delete the files that are read no more and the lines"
                        + " that have moved from the others.",
                cause);
    }

    private static String textOf(List<String> changes) {
        return changes.isEmpty()
                ? " holds only the values we shipped."
                : " differs from what we shipped:" + LINE + INDENT + String.join(LINE + INDENT, changes);
    }
}
