/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.inbox;

import app.l2nx.engine.core.loop.Message;

public interface InputItem extends Message {
    /** Monotonic nanoseconds (the meter registry's clock) at which the producer enqueued the item. */
    long arrivedAt();
}
