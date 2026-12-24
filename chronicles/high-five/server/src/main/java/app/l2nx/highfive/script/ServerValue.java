/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.script.model.ScriptValueName;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A number a script keeps for the whole server over a restart. A constant of the script. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ServerValue {
    private final ScriptValueName name;

    /** Both are stored: a new name forgets what was kept under the old one. */
    public static ServerValue named(String script, String name) {
        return new ServerValue(new ScriptValueName(script, name));
    }

    /** 0 when it was never set. */
    public long get() {
        return ServerValues.current().get(name);
    }

    public void set(long value) {
        ServerValues.current().set(name, value);
    }
}
