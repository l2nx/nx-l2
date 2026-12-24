/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cache;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads pages by their path under the datapack. */
@Slf4j
@RequiredArgsConstructor
class PageReader {
    private static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern TAB_OR_LINE = Pattern.compile("[\\t\\n]");

    private final Map<String, String> pages = new HashMap<>();
    /** Else a page that cannot be read is skipped, which is for the start. */
    private final boolean refusesBadFiles;

    Map<String, String> read(File file) {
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
        if (GeneralConfig.CHECK_HTML_ENCODING
                && !path.startsWith("data/lang")
                && !StandardCharsets.US_ASCII.newEncoder().canEncode(page)) {
            log.warn("HTML encoding check: File {} contains non ASCII content.", path);
        }
        pages.put(path, page);
    }
}
