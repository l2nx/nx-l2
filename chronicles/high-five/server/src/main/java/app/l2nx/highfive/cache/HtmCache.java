/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.cache;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reload.Reload;
import java.io.File;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Layane, Mobius
 */
@Slf4j
@SingleWriter
public class HtmCache {

    private Pages pages;

    protected HtmCache() {
        WorldPartition.assertOwner();
        pages = new PageReader().read(folder());
        pages.fillSettings();
        log.info("Loaded {} pages.", size());
    }

    /** All pages: one that is no longer on the disk is gone. */
    public Reload<Pages> all() {
        WorldPartition.assertOwner();
        return new Reload<>() {
            @Override
            public Pages read() {
                return new PageReader().read(folder());
            }

            @Override
            public void swap(Pages read) {
                WorldPartition.assertOwner();
                pages = read;
                pages.fillSettings();
            }
        };
    }

    /** One page or a folder of them; the others stay. */
    public Reload<Pages> only(File file) {
        WorldPartition.assertOwner();
        return new Reload<>() {
            @Override
            public Pages read() {
                return new PageReader().read(file);
            }

            @Override
            public void swap(Pages read) {
                WorldPartition.assertOwner();
                pages.add(read);
                pages.fillSettings();
            }
        };
    }

    /** After a reload of the settings: the pages that name some show the new values. */
    public void settingsChanged() {
        WorldPartition.assertOwner();
        pages.fillSettings();
    }

    private static File folder() {
        return new File(ServerConfig.DATAPACK_ROOT, "data");
    }

    public int size() {
        WorldPartition.assertOwner();
        return pages.shown().size();
    }

    public String getHtm(Player player, String path) {
        WorldPartition.assertOwner();
        // Some page names come from client bypasses, a parent segment would leave the html folders.
        if (path.contains("..")) {
            log.warn("Refused path {} requested by {}.", path, player);
            return null;
        }

        final GameClient client = (player == null) ? null : player.getClient();
        final String language = (client == null) ? GameSettings.LANGUAGES.get().fallback() : client.language();
        final String prefix = language.equals("en") ? "" : ("data/lang/" + language + "/");
        String newPath = prefix + path;
        String content = pages.shown().get(newPath);
        // In case localisation does not exist try the default path.
        if ((content == null) && !prefix.contentEquals("")) {
            content = pages.shown().get(path);
            newPath = path;
        }

        if ((player != null) && player.isGM() && GameSettings.ADMIN.get().dialogPaths()) {
            ChatService.notice(player, ChatType.GENERAL, "HTML", newPath.substring(5));
        }

        return content;
    }

    public boolean contains(String path) {
        WorldPartition.assertOwner();
        return pages.shown().containsKey(path);
    }

    /** The names of the pages in this folder, not of those in a folder inside it. Goes through all pages, so for the start only. */
    public Set<String> pagesIn(String folder) {
        WorldPartition.assertOwner();
        final int nameFrom = folder.length() + 1;
        return pages.shown().keySet().stream()
                .filter(path -> path.startsWith(folder + "/") && (path.lastIndexOf('/') < nameFrom))
                .map(path -> path.substring(nameFrom))
                .collect(Collectors.toUnmodifiableSet());
    }

    public static HtmCache getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final HtmCache INSTANCE = new HtmCache();
    }
}
