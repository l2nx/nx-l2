/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import java.util.List;

/** Opens the tables of this package to the benchmarks of others. */
public final class P267Benchmarks {
    private P267Benchmarks() {}

    /** The protocol with nothing but what a client sees of others. */
    public static P267Adapter replication() {
        return new P267Adapter(new P267Mappers(List.of(), List.of(new ReplicationMappers())));
    }
}
