/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.html.HtmlActionScope;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/** The page each window of a player shows. */
public final class OpenPages {
    public static final ComponentKey<OpenPages> KEY = ComponentKey.of(OpenPages.class);

    private final Map<HtmlActionScope, Page> pages = new EnumMap<>(HtmlActionScope.class);

    /** The NPC of the last followed link, 0 for none. */
    @Getter
    @Setter
    private int lastNpcHandle;

    public void put(HtmlActionScope scope, Page page) {
        pages.put(scope, page);
    }

    public void remove(HtmlActionScope scope) {
        pages.remove(scope);
    }

    /** @return {@code null} when the window is closed */
    public Page get(HtmlActionScope scope) {
        return pages.get(scope);
    }

    public Collection<Page> all() {
        return pages.values();
    }

    /**
     * @param npcHandle 0 for a page of no NPC
     * @param npcId the template of that NPC when the page was shown
     */
    @Builder(toBuilder = true)
    public record Page(int npcHandle, int npcId, PageLinks links) {}
}
