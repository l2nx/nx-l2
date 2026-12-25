/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.SettingsOnPages;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads pages by their path under the datapack. */
@Slf4j
@RequiredArgsConstructor
class PageReader {
    private static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern TAB_OR_LINE = Pattern.compile("[\\t\\n]");

    private final Pages pages = new Pages(new HashMap<>(), new HashMap<>());
    /** Else a page that cannot be read is skipped, which is for the start. */
    private final boolean refusesBadFiles;

    Pages read(File file) {
        if (!file.exists()) {
            throw new IllegalArgumentException(file.getName() + ": there is no such file or folder");
        }
        add(file);
        return pages;
    }

    private void add(File file) {
        final File[] files = file.listFiles();
        if (files != null) {
            for (File inside : files) {
                add(inside);
            }
            return;
        }

        final String name = file.getName().toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".htm") || name.endsWith(".html"))) {
            return;
        }
        try {
            addPage(file);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(file.getName() + ": " + e.getMessage(), e);
        } catch (IOException e) {
            if (refusesBadFiles) {
                throw new IllegalArgumentException(file.getName() + ": " + e.getMessage(), e);
            }
            log.warn("The page {} cannot be read.", file, e);
        }
    }

    private void addPage(File file) throws IOException {
        // Not Files.readString: it refuses a page with a byte that is no UTF-8.
        final String raw = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        final String page =
                TAB_OR_LINE.matcher(COMMENT.matcher(raw).replaceAll("")).replaceAll("");
        final String path = file.toURI()
                .getPath()
                .substring(ServerConfig.DATAPACK_ROOT.toURI().getPath().length());
        if (GameSettings.DATAPACK.get().checksPages()
                && !path.startsWith("data/lang")
                && !StandardCharsets.US_ASCII.newEncoder().canEncode(page)) {
            log.warn("HTML encoding check: File {} contains non ASCII content.", path);
        }
        pages.shown().put(path, page);
        if (SettingsOnPages.areNamedIn(page)) {
            pages.namingSettings().put(path, page);
        }
    }
}
