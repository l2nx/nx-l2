/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time.fixture;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FileReads {
    private FileReads() {}

    public static final class AtAClick {
        String onClick(Path page) throws IOException {
            return Files.readString(page);
        }
    }

    public static final class BehindAPrivateMethod {
        boolean onClick(File page) {
            return exists(page);
        }

        private boolean exists(File page) {
            return page.isFile();
        }
    }

    public static final class InALambda {
        Runnable onClick(File page) {
            return () -> page.listFiles();
        }
    }

    public static final class AtTheLoad {
        AtTheLoad(File file) throws IOException {
            new FileInputStream(file).close();
        }

        void load(File folder) {
            readFolder(folder);
        }

        private void readFolder(File folder) {
            for (File file : folder.listFiles()) {
                readFolder(file);
            }
        }
    }
}
