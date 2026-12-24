/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import java.time.Duration;

/**
 * The clans come together before the fight begins, after a restart of the server too.
 *
 * @param begins with whoever has registered, for example to open the gates
 * @param ends before all others are sent out
 */
public record Gathering(Duration time, Runnable begins, Runnable ends) {}
