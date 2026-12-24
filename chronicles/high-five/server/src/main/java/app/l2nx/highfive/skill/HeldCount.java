/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import java.util.concurrent.ScheduledFuture;

/** More than none of what a player gathers for its skills. Force and souls each have a key: keys differ as objects. */
record HeldCount(int count, ScheduledFuture<?> end) {}
