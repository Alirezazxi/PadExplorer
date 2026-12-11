package com.padexplorer.app.shizuku;

interface IFileExplorerService {
    void destroy() = 16777114;

    int getUid();
    boolean exists(String path);
    boolean isDirectory(String path);
    boolean canRead(String path);
    boolean canWrite(String path);

    /**
     * Returns JSON array of directory entries to avoid Parcelable classloader issues
     * across Shizuku's separate process.
     */
    String listDirectoryJson(String path, boolean includeHidden);

    /**
     * Returns JSON object for single file/directory metadata.
     */
    String getMetadataJson(String path);

    /**
     * Computes recursive directory stats up to maxDepth (or unlimited if <= 0)
     * and returns JSON summary.
     */
    String computeDirectoryStatsJson(String path, boolean followSymlinks);

    boolean mkdirs(String path);
    boolean createEmptyFile(String path);
    boolean renameTo(String sourcePath, String destPath);
    boolean copyFile(String sourcePath, String destPath, boolean overwrite);
    boolean deletePath(String path, boolean recursive);

    /**
     * Reads up to maxBytes of a file starting at offset (for safe small-file/preview or streaming).
     */
    byte[] readFileChunk(String path, long offset, int length);
    boolean writeFileChunk(String path, long offset, in byte[] data, boolean append);
}
