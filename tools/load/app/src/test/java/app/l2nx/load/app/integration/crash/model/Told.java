/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

/**
 * What a client had at one moment, by what the server had told it.
 *
 * @param at nanoseconds of {@link System#nanoTime()}
 */
public record Told<T>(T has, long at) {}
