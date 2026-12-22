/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

/** A script of the game: its constructor takes the services it uses, every reaction is a method it registers. */
public interface Script {
    /** The name in links and in stored progress. */
    default String name() {
        return getClass().getSimpleName();
    }

    void register(ScriptRegistration on);
}
