/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripting.fixture.ai;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;

public class Outer implements Script {
    @Override
    public void register(ScriptRegistration on) {}

    public static class Inner implements Script {
        @Override
        public void register(ScriptRegistration on) {}
    }
}
