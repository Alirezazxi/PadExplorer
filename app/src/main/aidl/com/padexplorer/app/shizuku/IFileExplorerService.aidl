package com.padexplorer.app.shizuku;

interface IFileExplorerService {
    void destroy() = 16777114;

    int getUid() = 1;
    boolean exists(String path) = 2;
    boolean isDirectory(String path) = 3;
    boolean canRead(String path) = 4;
    boolean canWrite(String path) = 5;

    /**
     * Returns JSON array of directory entries to avoid Parcelable classloader issues
     * across Shizuku's separate process.
     */
    String listDirectoryJson(String path, boolean includeHidden) = 6;

    /**
     * Returns JSON object for single file/directory metadata.
     */
    String getMetadataJson(String path) = 7;

    /**
     * Computes recursive directory stats up to maxDepth (or unlimited if <= 0)
     * and returns JSON summary.
     */
    String computeDirectoryStatsJson(String path, boolean followSymlinks) = 8;

    boolean mkdirs(String path) = 9;
    boolean createEmptyFile(String path) = 10;
    boolean renameTo(String sourcePath, String destPath) = 11;
    boolean copyFile(String sourcePath, String destPath, boolean overwrite) = 12;
    boolean deletePath(String path, boolean recursive) = 13;

    /**
     * Reads up to maxBytes of a file starting at offset (for safe small-file/preview or streaming).
     */
    byte[] readFileChunk(String path, long offset, int length) = 14;
    boolean writeFileChunk(String path, long offset, in byte[] data, boolean append) = 15;
}
