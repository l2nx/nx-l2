/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/** A view event under the rules of a crowd, where one type has to say both, as for a field. */
public interface CrowdViewEvent extends ViewEvent, CrowdEvent {}
