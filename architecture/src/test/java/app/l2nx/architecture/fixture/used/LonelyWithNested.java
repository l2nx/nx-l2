/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture.fixture.used;

public class LonelyWithNested {
    static class Nested {
        LonelyWithNested outer = new LonelyWithNested();
    }
}
