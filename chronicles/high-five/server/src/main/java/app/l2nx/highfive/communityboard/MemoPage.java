/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import java.util.List;
import lombok.Builder;

/** @param page the page shown, which is the last one when a later one was asked for */
@Builder(toBuilder = true)
public record MemoPage(List<Memo> memos, int page, int pages) {}
