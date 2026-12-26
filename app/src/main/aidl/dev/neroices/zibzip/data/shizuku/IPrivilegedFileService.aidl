package dev.neroices.zibzip.data.shizuku;

import android.os.ParcelFileDescriptor;

interface IPrivilegedFileService {
    void destroy() = 16777114;

    boolean exists(String path) = 1;
    boolean isDirectory(String path) = 2;
    long length(String path) = 3;
    ParcelFileDescriptor listDirectory(String path, boolean showHidden) = 4;
    boolean mkdirs(String path) = 5;
    boolean createFile(String path) = 6;
    boolean renameTo(String srcPath, String destPath) = 7;
    int deletePaths(in String[] paths) = 8;
    boolean copyPath(String srcPath, String destPath) = 9;
    ParcelFileDescriptor openFileDescriptor(String path, boolean write) = 10;
    long[] folderStats(String path) = 11;
    String sha256(String path) = 12;
    boolean isSameFile(String path1, String path2) = 13;
}
