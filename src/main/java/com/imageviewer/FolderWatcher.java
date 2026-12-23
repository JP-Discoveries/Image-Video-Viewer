package com.imageviewer;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

/**
 * Watches one or more folders, including their subfolders, and reports when media files in
 * them change. Bursts of events are combined into one callback, and events that cannot affect
 * the file list (sidecar thumbnails, unrelated file types) are ignored.
 */
final class FolderWatcher implements AutoCloseable {

    /** Report once events have been quiet for this long … */
    private static final long QUIET_MS    = 500;
    /** … or after this long when they never pause, e.g. during a big copy. */
    private static final long MAX_WAIT_MS = 3000;

    private final List<Path>   roots;
    private final Set<String>  ignoredDirs;
    private final Runnable     onChange;
    private final WatchService service;
    private final Map<WatchKey, Path> keys = new HashMap<>();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "folder-rescan"); t.setDaemon(true); return t;
    });

    /** Folders known to hold media; when one disappears only its own name is reported. */
    private volatile Set<Path> mediaFolders = Set.of();

    // Guarded by this
    private ScheduledFuture<?> pending;
    private long firstEventAt;
    private long notBefore;

    /** @param onChange called on a background thread */
    FolderWatcher(List<Path> roots, Set<String> ignoredDirs, Runnable onChange) throws IOException {
        this.roots       = List.copyOf(roots);
        this.ignoredDirs = ignoredDirs;
        this.onChange    = onChange;
        this.service     = FileSystems.getDefault().newWatchService();
        try {
            for (Path root : this.roots) keys.put(register(root), root);
        } catch (IOException | RuntimeException e) {
            close();
            throw e;
        }
        Thread t = new Thread(this::watchLoop, "folder-watcher");
        t.setDaemon(true);
        t.start();
    }

    List<Path> roots() { return roots; }

    private WatchKey register(Path dir) throws IOException {
        WatchEvent.Kind<?>[] kinds = {
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY };
        try {
            return dir.register(service, kinds, com.sun.nio.file.ExtendedWatchEventModifier.FILE_TREE);
        } catch (UnsupportedOperationException e) {   // only Windows can watch a whole tree
            return dir.register(service, kinds);
        }
    }

    private void watchLoop() {
        try {
            while (true) {
                WatchKey key  = service.take();
                Path     root = keys.get(key);
                boolean relevant = false;
                for (WatchEvent<?> ev : key.pollEvents())
                    relevant = relevant || affectsList(root, ev);
                key.reset();
                if (relevant) requestCheck();
            }
        } catch (InterruptedException | ClosedWatchServiceException ignored) {}
    }

    private boolean affectsList(Path root, WatchEvent<?> ev) {
        if (!(ev.context() instanceof Path rel)) return true;   // overflow: details were lost
        for (Path part : rel)
            if (ignoredDirs.contains(part.toString().toLowerCase(Locale.ROOT))) return false;
        if (MediaFile.isSupported(rel)) return true;
        Path full = root.resolve(rel);
        if (ev.kind() == StandardWatchEventKinds.ENTRY_DELETE) return mediaFolders.contains(full);
        // A folder moved in arrives as one event, without events for the files inside it.
        return ev.kind() == StandardWatchEventKinds.ENTRY_CREATE
                && Files.isDirectory(full) && containsMedia(full);
    }

    private static boolean containsMedia(Path dir) {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.anyMatch(MediaFile::isSupported);
        } catch (IOException | RuntimeException e) {
            return true;   // still being written or unreadable: let the scan decide
        }
    }

    /** Ask for {@code onChange} to run once things have settled. */
    synchronized void requestCheck() {
        if (worker.isShutdown()) return;
        long now = System.currentTimeMillis();
        if (pending == null) firstEventAt = now;
        else pending.cancel(false);
        long due = Math.max(Math.min(now + QUIET_MS, firstEventAt + MAX_WAIT_MS), notBefore);
        pending = worker.schedule(this::fire, Math.max(0, due - now), TimeUnit.MILLISECONDS);
    }

    private void fire() {
        synchronized (this) { pending = null; }
        onChange.run();
    }

    /**
     * Run a scan on the watcher's background thread. The next check is held back in proportion
     * to how long the scan took, so a huge or slow folder is not scanned back to back.
     */
    void runScan(Runnable scan) {
        try {
            worker.execute(() -> {
                long start = System.currentTimeMillis();
                scan.run();
                long end = System.currentTimeMillis();
                synchronized (this) { notBefore = end + 5 * (end - start); }
            });
        } catch (RejectedExecutionException ignored) {}   // closed meanwhile
    }

    /** Tell the watcher which files are listed, so it notices when a whole folder goes away. */
    void setListedFiles(List<MediaFile> files) {
        Set<Path> dirs = new HashSet<>();
        for (MediaFile f : files)
            for (Path d = f.getPath().getParent(); d != null && dirs.add(d); ) d = d.getParent();
        mediaFolders = dirs;
    }

    @Override public void close() {
        worker.shutdownNow();
        try { service.close(); } catch (IOException ignored) {}
    }
}
