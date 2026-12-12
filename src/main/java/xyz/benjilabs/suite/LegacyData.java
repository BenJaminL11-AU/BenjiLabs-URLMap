package xyz.benjilabs.suite;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.logging.Logger;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Import once, before any default configs or maps are created. */
public final class LegacyData {
    private LegacyData() {}

    public static void importOnce(Path target, String oldName, Logger log) {
        Path source = target.resolveSibling(oldName);
        if (Files.notExists(source, NOFOLLOW_LINKS)) return;
        if (Files.isSymbolicLink(target)) {
            throw new IllegalStateException("Import manually when using a symbolic link at " + target);
        }
        try {
            if (Files.isDirectory(target, NOFOLLOW_LINKS)) {
                try (var children = Files.list(target)) {
                    if (children.findAny().isPresent()) return;
                }
            }
            if (!Files.isDirectory(source, NOFOLLOW_LINKS)) {
                throw new IOException("Expected a regular data directory at " + source);
            }
            Path stage = Files.createTempDirectory(target.getParent(), ".benjilabs-");
            try {
                try (var paths = Files.walk(source)) {
                    for (Path entry : (Iterable<Path>) paths::iterator) {
                        if (entry.equals(source)) continue;
                        Path copy = stage.resolve(source.relativize(entry));
                        if (Files.isDirectory(entry, NOFOLLOW_LINKS)) Files.createDirectory(copy);
                        else if (Files.isRegularFile(entry, NOFOLLOW_LINKS)) Files.copy(entry, copy, NOFOLLOW_LINKS);
                        else throw new IOException("Copy links or special files manually: " + entry);
                    }
                }
                if (Files.isDirectory(target, NOFOLLOW_LINKS)) Files.delete(target); // empty only
                Files.move(stage, target);
                log.info("Copied " + oldName + " data to " + target.getFileName() + ". Original retained.");
            } finally {
                if (Files.exists(stage, NOFOLLOW_LINKS)) {
                    try (var leftovers = Files.walk(stage)) {
                        for (Path path : leftovers.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                    }
                }
            }
        } catch (IOException | UncheckedIOException error) {
            throw new IllegalStateException("Could not import " + source + ". Check data folders before restarting.", error);
        }
    }
}
