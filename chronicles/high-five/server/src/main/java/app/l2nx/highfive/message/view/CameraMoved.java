/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.Duration;
import lombok.Builder;

/**
 * The client looks at an object from another place for a while.
 *
 * @param yaw around the object, in degrees from where it looks
 * @param pitch above the horizon, in degrees
 * @param travel how long the camera takes to get there from where it was
 */
@Builder(toBuilder = true)
public record CameraMoved(int target, int distance, int yaw, int pitch, Duration travel, Duration stay)
        implements ViewEvent {}
