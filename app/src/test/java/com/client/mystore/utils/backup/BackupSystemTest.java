package com.client.mystore.utils.backup;

import com.client.mystore.database.DatabaseHelper;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class BackupSystemTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void manifestCreateNew_setsVersionAndDefaults() {
        BackupManifest m = BackupManifest.createNew("2.1", DatabaseHelper.getDatabaseVersion(), "MANUAL");
        assertNotNull(m.backupId);
        assertTrue(m.backupId.startsWith("bk_"));
        assertEquals("2.1", m.appVersion);
        assertEquals(BackupManifest.BACKUP_FORMAT_VERSION, m.backupFormatVersion);
        assertEquals(DatabaseHelper.getDatabaseVersion(), m.databaseSchemaVersion);
        assertEquals("MANUAL", m.triggerType);
        assertEquals(BackupManifest.Status.PREPARING, m.status);
    }

    @Test
    public void sha256_computesDeterministicDigest() throws Exception {
        File f = tempFolder.newFile("sample.txt");
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write("MyStore-Backup".getBytes(StandardCharsets.UTF_8));
        }
        String h1 = MediaBackupManager.sha256(f);
        String h2 = MediaBackupManager.sha256(f);
        assertEquals(64, h1.length());
        assertEquals(h1, h2);
    }

    @Test
    public void validateZip_rejectsMissingEmptyAndInvalidStructure() throws Exception {
        int appDbVer = DatabaseHelper.getDatabaseVersion();

        // 1. Null / non-existent
        assertFalse(BackupValidator.validateZip(null, appDbVer).valid);
        assertFalse(BackupValidator.validateZip(new File(tempFolder.getRoot(), "missing.zip"), appDbVer).valid);

        // 2. Empty file
        File emptyZip = tempFolder.newFile("empty.zip");
        assertFalse(BackupValidator.validateZip(emptyZip, appDbVer).valid);

        // 3. ZIP missing required manifest & database entries
        File badZip = tempFolder.newFile("bad.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(badZip))) {
            zos.putNextEntry(new ZipEntry("random.txt"));
            zos.write("hello".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertFalse(BackupValidator.validateZip(badZip, appDbVer).valid);
    }

    @Test
    public void driveBackupConfig_usesSingleOfficialFolder() {
        assertEquals("MyStore_Backups", DriveBackupConfig.OFFICIAL_ROOT_FOLDER);
        assertEquals("backups", DriveBackupConfig.OFFICIAL_BACKUPS_SUBFOLDER);
        assertEquals("MyStore Backups", DriveBackupConfig.LEGACY_READONLY_FOLDER);
    }
}
