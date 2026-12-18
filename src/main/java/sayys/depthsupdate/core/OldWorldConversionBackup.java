package sayys.depthsupdate.core;

import sayys.depthsupdate.DepthsUpdateMod;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Creates one reusable, complete save archive before legacy chunks are modified. */
public final class OldWorldConversionBackup {

    private static final String BACKUP_DIRECTORY = "depthsupdate-preconversion-backups";
    private static final Object LOCK = new Object();

    private OldWorldConversionBackup() {
    }

    /**
     * Creates a ZIP beside the save directory, never inside it. The stable archive name means
     * a restart after a partial conversion keeps the original pre-conversion snapshot.
     *
     * @throws IllegalStateException if a complete backup cannot be created or verified; callers
     *                                must stop conversion before writing the chunk
     */
    public static Path ensureBackup(Path saveDirectory) {
        synchronized (LOCK) {
            Path temporary = null;
            try {
                Path world = saveDirectory.toRealPath();
                if (!Files.isDirectory(world)) {
                    throw new IOException("Save path is not a directory: " + world);
                }

                Path parent = world.getParent();
                Path fileName = world.getFileName();
                if (parent == null || fileName == null) {
                    throw new IOException("Cannot place a backup beside save directory: " + world);
                }

                Path backupDirectory = parent.resolve(BACKUP_DIRECTORY).normalize();
                if (backupDirectory.startsWith(world)) {
                    throw new IOException("Backup directory would be inside the save: " + backupDirectory);
                }
                Files.createDirectories(backupDirectory);

                String worldName = fileName.toString();
                Path backup = backupDirectory.resolve(worldName + "-before-depthsupdate-conversion.zip");
                if (Files.exists(backup)) {
                    verifyArchive(backup);
                    DepthsUpdateMod.LOGGER.info("Reusing pre-conversion world backup: {}", backup);
                    return backup;
                }

                temporary = backup.resolveSibling(backup.getFileName() + ".tmp");
                Files.deleteIfExists(temporary);
                writeArchive(world, worldName, temporary);

                try {
                    Files.move(temporary, backup, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, backup);
                }

                verifyArchive(backup);
                DepthsUpdateMod.LOGGER.info("Created pre-conversion world backup: {}", backup);
                return backup;
            } catch (IOException e) {
                if (temporary != null) {
                    try {
                        Files.deleteIfExists(temporary);
                    } catch (IOException cleanupError) {
                        e.addSuppressed(cleanupError);
                    }
                }

                DepthsUpdateMod.LOGGER.error("Old-world conversion stopped because the save backup failed.", e);
                throw new IllegalStateException("Could not create a pre-conversion backup; chunk conversion was aborted.", e);
            }
        }
    }

    private static void writeArchive(Path world, String worldName, Path archive) throws IOException {
        try (OutputStream fileOut = Files.newOutputStream(archive, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE);
             ZipOutputStream zip = new ZipOutputStream(fileOut)) {
            zip.setLevel(Deflater.BEST_SPEED);

            Files.walkFileTree(world, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes)
                        throws IOException {
                    String entryName = entryName(world, worldName, directory, true);
                    zip.putNextEntry(new ZipEntry(entryName));
                    zip.closeEntry();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    if (attributes.isSymbolicLink() || !attributes.isRegularFile()) {
                        throw new IOException("Cannot make a complete backup of non-regular save entry: " + file);
                    }

                    zip.putNextEntry(new ZipEntry(entryName(world, worldName, file, false)));
                    try (InputStream input = Files.newInputStream(file)) {
                        input.transferTo(zip);
                    } finally {
                        zip.closeEntry();
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    private static String entryName(Path world, String worldName, Path path, boolean directory) {
        String relative = world.relativize(path).toString().replace('\\', '/');
        String entry = relative.isEmpty() ? worldName + "/" : worldName + "/" + relative;
        return directory && !entry.endsWith("/") ? entry + "/" : entry;
    }

    private static void verifyArchive(Path archive) throws IOException {
        if (!Files.isRegularFile(archive) || Files.size(archive) == 0L) {
            throw new IOException("Backup archive is missing or empty: " + archive);
        }

        try (ZipFile zip = new ZipFile(archive.toFile())) {
            if (!zip.entries().hasMoreElements()) {
                throw new IOException("Backup archive contains no entries: " + archive);
            }
        }
    }
}
