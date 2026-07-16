package top.niunaijun.blackbox.core.system.am;

import androidx.core.util.AtomicFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import top.niunaijun.blackbox.core.env.BEnvironment;

final class TaskThumbnailStore {
    private static final Object LOCK = new Object();
    private static final int MAX_BYTES = 220 * 1024;

    private TaskThumbnailStore() {
    }

    static void save(String packageName, int userId, byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) {
            return;
        }
        synchronized (LOCK) {
            File directory = BEnvironment.getTaskPreviewDir();
            if (!directory.exists() && !directory.mkdirs()) {
                return;
            }
            AtomicFile file = new AtomicFile(fileFor(packageName, userId));
            FileOutputStream output = null;
            try {
                output = file.startWrite();
                output.write(bytes);
                file.finishWrite(output);
            } catch (IOException ignored) {
                if (output != null) {
                    file.failWrite(output);
                }
            }
        }
    }

    static byte[] load(String packageName, int userId) {
        synchronized (LOCK) {
            AtomicFile file = new AtomicFile(fileFor(packageName, userId));
            FileInputStream input = null;
            try {
                input = file.openRead();
                long length = input.getChannel().size();
                if (length <= 0 || length > MAX_BYTES) {
                    return null;
                }
                byte[] bytes = new byte[(int) length];
                int offset = 0;
                while (offset < bytes.length) {
                    int count = input.read(bytes, offset, bytes.length - offset);
                    if (count < 0) {
                        return null;
                    }
                    offset += count;
                }
                return bytes;
            } catch (IOException ignored) {
                return null;
            } finally {
                if (input != null) {
                    try {
                        input.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
    }

    static void delete(String packageName, int userId) {
        synchronized (LOCK) {
            new AtomicFile(fileFor(packageName, userId)).delete();
        }
    }

    private static File fileFor(String packageName, int userId) {
        String safePackageName = packageName == null
                ? "unknown"
                : packageName.replaceAll("[^A-Za-z0-9._-]", "_");
        return new File(BEnvironment.getTaskPreviewDir(), userId + "_" + safePackageName + ".jpg");
    }
}
