/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.network.protocol.ViewMapping;
import java.util.List;

/** The view events of one slice, a row each. An own type per adapter, so that Spring hands each one its own tables. */
interface P557Table {
    List<ViewMapping<?>> rows();
}
