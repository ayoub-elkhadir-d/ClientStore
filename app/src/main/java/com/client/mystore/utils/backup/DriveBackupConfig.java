package com.client.mystore.utils.backup;

/**
 * Single source of truth for Google Drive backup folder and metadata configuration.
 * All backup and restore operations must resolve destinations exclusively through this class.
 */
public final class DriveBackupConfig {

    private DriveBackupConfig() {
    }

    /** Official Google Drive root folder for all MyStore backups. */
    public static final String OFFICIAL_ROOT_FOLDER = "MyStore_Backups";

    /** Official subfolder inside MyStore_Backups holding versioned backup ZIP archives. */
    public static final String OFFICIAL_BACKUPS_SUBFOLDER = "backups";

    /** Manifest index file inside MyStore_Backups. */
    public static final String BACKUP_MANIFEST_FILE = "backup_manifest.json";

    /** Latest backup pointer file inside MyStore_Backups. */
    public static final String LATEST_BACKUP_FILE = "latest_backup.json";

    /**
     * Read-only legacy folder name from older app versions.
     * Never used as a write destination or silent fallback.
     */
    public static final String LEGACY_READONLY_FOLDER = "MyStore Backups";
}
