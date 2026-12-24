/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;

/**
 * A form of the community board, filled in.
 *
 * @param board which one the form is for
 * @param inputs {@value #INPUTS} of them, fixed by the form or typed by the player
 */
public record WriteOnBoard(String board, List<String> inputs) implements Command {
    public static final int INPUTS = 5;

    public WriteOnBoard {
        inputs = List.copyOf(inputs);
    }
}
