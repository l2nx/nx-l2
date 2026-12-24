/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.model;

/** Unique for good: what is stored under it outlives the script that wrote it. */
public record ScriptValueName(String script, String name) {}
