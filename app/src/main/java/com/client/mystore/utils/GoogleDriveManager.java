package com.client.mystore.utils;

import android.content.Context;
import android.util.Log;

import com.client.mystore.models.BackupRecord;
import com.client.mystore.utils.backup.DriveBackupConfig;
import com.google.android.gms.auth.GoogleAuthUtil;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.Scope;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Manages Google Drive API v3 operations strictly through {@link DriveBackupConfig#OFFICIAL_ROOT_FOLDER}:
 * MyStore_Backups/
 *   ├── backup_manifest.json
 *   ├── latest_backup.json
 *   └── backups/
 *         └── backup_yyyy-MM-dd_HHmmss_<id>.zip
 *
 * Never writes to the legacy "MyStore Backups" folder or Drive root.
 * Detects duplicate official folders and reports ambiguity instead of picking arbitrarily.
 */
public class GoogleDriveManager {

    public static final String TAG = "MyStoreBackup";
    public static final String DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file";
    public static final String ROOT_FOLDER_NAME = DriveBackupConfig.OFFICIAL_ROOT_FOLDER;
    public static final String BACKUPS_SUBFOLDER_NAME = DriveBackupConfig.OFFICIAL_BACKUPS_SUBFOLDER;
    public static final String CLOUD_BACKUP_FILENAME = "MyStore_Backup.zip";
    public static final long RESUMABLE_THRESHOLD = 5 * 1024 * 1024; // 5 MB

    public static class FolderResolution {
        public final String folderId;
        public final String errorMessage;

        public FolderResolution(String folderId, String errorMessage) {
            this.folderId = folderId;
            this.errorMessage = errorMessage;
        }

        public boolean isOk() {
            return folderId != null && !folderId.isEmpty() && errorMessage == null;
        }
    }

    public static class UploadResult {
        public boolean success;
        public String fileId;
        public String fileName;
        public long fileSize;
        public int httpStatusCode;
        public String errorMessage;
        public String userFriendlyMessage;
        public boolean wasUpdated;

        public UploadResult(boolean success) {
            this.success = success;
        }
    }

    public static GoogleSignInClient getGoogleSignInClient(Context context) {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(new Scope(DRIVE_SCOPE))
                .build();
        return GoogleSignIn.getClient(context, gso);
    }

    public static boolean isAccountConnected(Context context) {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(context);
        return account != null && GoogleSignIn.hasPermissions(account, new Scope(DRIVE_SCOPE));
    }

    public static String getConnectedEmail(Context context) {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(context);
        return account != null ? account.getEmail() : null;
    }

    public static String getAccessToken(Context context) {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(context);
        if (account == null || account.getAccount() == null) {
            return null;
        }
        try {
            String token = GoogleAuthUtil.getToken(context, account.getAccount(), "oauth2:" + DRIVE_SCOPE);
            return (token != null && !token.trim().isEmpty()) ? token.trim() : null;
        } catch (Exception e) {
            Log.e(TAG, "Access token acquisition failed: " + e.getMessage());
            return null;
        }
    }

    public static void invalidateToken(Context context, String token) {
        if (token != null) {
            try {
                GoogleAuthUtil.clearToken(context, token);
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * Resolves a folder strictly by name and optional parentId:
     * - If 1 exists -> returns it.
     * - If >1 exist -> returns an explicit ambiguity error without creating or choosing one arbitrarily.
     * - If 0 exist -> creates it only if createIfMissing is true.
     */
    public static FolderResolution resolveFolderStrict(
            Context context, String token, String folderName, String parentId, boolean createIfMissing) {
        if (token == null || folderName == null) {
            return new FolderResolution(null, "تصريح الوصول إلى Google Drive غير متوفر");
        }
        HttpURLConnection conn = null;
        try {
            String query = "name = '" + folderName.replace("'", "\\'") + "' and mimeType = 'application/vnd.google-apps.folder' and trashed = false";
            if (parentId != null) {
                query += " and '" + parentId + "' in parents";
            } else {
                query += " and 'root' in parents";
            }
            URL searchUrl = new URL("https://www.googleapis.com/drive/v3/files?q="
                    + URLEncoder.encode(query, "UTF-8") + "&fields=files(id,name)");
            conn = (HttpURLConnection) searchUrl.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_OK) {
                JSONObject json = new JSONObject(readStream(conn.getInputStream()));
                JSONArray files = json.optJSONArray("files");
                if (files != null && files.length() > 1) {
                    return new FolderResolution(null,
                            "تم اكتشاف عدة مجلدات بنفس الاسم (" + folderName + ") في Google Drive. يرجى توحيدها في مجلد واحد لضمان سلامة النسخ.");
                }
                if (files != null && files.length() == 1) {
                    return new FolderResolution(files.getJSONObject(0).getString("id"), null);
                }
            } else if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                invalidateToken(context, token);
                return new FolderResolution(null, "انتهت صلاحية جلسة Google. يرجى إعادة ربط الحساب.");
            } else {
                String err = readStream(conn.getErrorStream());
                return new FolderResolution(null, parseGoogleApiError(code, err));
            }
            conn.disconnect();

            if (!createIfMissing) {
                return new FolderResolution(null, null);
            }

            URL createUrl = new URL("https://www.googleapis.com/drive/v3/files");
            conn = (HttpURLConnection) createUrl.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setDoOutput(true);

            JSONObject folderMeta = new JSONObject();
            folderMeta.put("name", folderName);
            folderMeta.put("mimeType", "application/vnd.google-apps.folder");
            if (parentId != null) {
                JSONArray parents = new JSONArray();
                parents.put(parentId);
                folderMeta.put("parents", parents);
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(folderMeta.toString().getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            int createCode = conn.getResponseCode();
            if (createCode == HttpURLConnection.HTTP_OK || createCode == HttpURLConnection.HTTP_CREATED) {
                JSONObject json = new JSONObject(readStream(conn.getInputStream()));
                return new FolderResolution(json.optString("id", null), null);
            } else {
                String err = readStream(conn.getErrorStream());
                return new FolderResolution(null, parseGoogleApiError(createCode, err));
            }
        } catch (Exception e) {
            return new FolderResolution(null, "تعذر الوصول إلى مجلد Google Drive (" + folderName + "): " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /**
     * Uploads a new versioned backup ZIP strictly into MyStore_Backups/backups/.
     * Never writes to Drive root or the legacy "MyStore Backups" folder.
     */
    public static UploadResult uploadBackup(Context context, File zipFile, String description) {
        long startTime = System.currentTimeMillis();
        String ts = new SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(new Date());
        String shortId = UUID.randomUUID().toString().substring(0, 6);
        String versionedName = "backup_" + ts + "_" + shortId + ".zip";

        UploadResult result = new UploadResult(false);
        result.fileName = versionedName;
        result.fileSize = zipFile.length();

        String token = getAccessToken(context);
        if (token == null) {
            result.userFriendlyMessage = "فشل الحصول على تصريح الوصول لحساب Google";
            return result;
        }

        FolderResolution rootRes = resolveFolderStrict(context, token, DriveBackupConfig.OFFICIAL_ROOT_FOLDER, null, true);
        if (!rootRes.isOk()) {
            result.userFriendlyMessage = rootRes.errorMessage != null ? rootRes.errorMessage
                    : "تعذر الوصول إلى المجلد الرسمي " + DriveBackupConfig.OFFICIAL_ROOT_FOLDER;
            SettingsManager.getInstance(context).setLastCloudError(result.userFriendlyMessage);
            return result;
        }

        FolderResolution backupsRes = resolveFolderStrict(
                context, token, DriveBackupConfig.OFFICIAL_BACKUPS_SUBFOLDER, rootRes.folderId, true);
        if (!backupsRes.isOk()) {
            result.userFriendlyMessage = backupsRes.errorMessage != null ? backupsRes.errorMessage
                    : "تعذر الوصول إلى مجلد النسخ " + DriveBackupConfig.OFFICIAL_ROOT_FOLDER + "/" + DriveBackupConfig.OFFICIAL_BACKUPS_SUBFOLDER;
            SettingsManager.getInstance(context).setLastCloudError(result.userFriendlyMessage);
            return result;
        }

        boolean useResumable = zipFile.length() > RESUMABLE_THRESHOLD;
        if (useResumable) {
            result = uploadResumable(context, token, zipFile, versionedName, description, backupsRes.folderId);
        } else {
            result = uploadMultipart(context, token, zipFile, versionedName, description, backupsRes.folderId);
        }

        result.fileName = versionedName;
        result.fileSize = zipFile.length();
        result.wasUpdated = false;

        if (result.success && result.fileId != null) {
            updateDriveMetadataFiles(context, token, rootRes.folderId, backupsRes.folderId,
                    result.fileId, versionedName, zipFile.length(), description);
            SettingsManager settings = SettingsManager.getInstance(context);
            settings.setLastCloudBackupTime(System.currentTimeMillis());
            settings.setLastCloudBackupName(versionedName);
            settings.setLastCloudBackupId(result.fileId);
            settings.setLastCloudBackupSize(result.fileSize);
            settings.setLastCloudError(null);
            settings.resetProductsAddedSinceBackup();
            Log.i(TAG, "Official Drive backup uploaded in " + (System.currentTimeMillis() - startTime) + "ms: " + versionedName);
        } else {
            SettingsManager.getInstance(context).setLastCloudError(result.userFriendlyMessage);
        }

        return result;
    }

    private static void updateDriveMetadataFiles(
            Context context, String token, String rootFolderId, String backupsFolderId,
            String fileId, String fileName, long sizeBytes, String description) {
        try {
            JSONObject latest = new JSONObject();
            latest.put("file_id", fileId);
            latest.put("file_name", fileName);
            latest.put("size_bytes", sizeBytes);
            latest.put("created_at_millis", System.currentTimeMillis());
            latest.put("description", description != null ? description : "");
            latest.put("status", "COMPLETED");
            upsertJsonFileInFolder(token, rootFolderId, DriveBackupConfig.LATEST_BACKUP_FILE, latest.toString(2));

            List<BackupRecord> current = listBackupsInFolder(context, token, backupsFolderId, false, null);
            JSONArray arr = new JSONArray();
            for (BackupRecord r : current) {
                JSONObject o = new JSONObject();
                o.put("file_id", r.getDriveFileId());
                o.put("file_name", r.getBackupName());
                o.put("size_bytes", r.getFileSize());
                o.put("created_at", r.getCreatedAt());
                o.put("status", r.getStatus() != null ? r.getStatus() : "COMPLETED");
                if (r.getAppVersion() != null) o.put("app_version", r.getAppVersion());
                arr.put(o);
            }
            JSONObject manifest = new JSONObject();
            manifest.put("folder", DriveBackupConfig.OFFICIAL_ROOT_FOLDER);
            manifest.put("updated_at_millis", System.currentTimeMillis());
            manifest.put("total_backups", current.size());
            manifest.put("backups", arr);
            upsertJsonFileInFolder(token, rootFolderId, DriveBackupConfig.BACKUP_MANIFEST_FILE, manifest.toString(2));
        } catch (Exception e) {
            Log.w(TAG, "Non-fatal metadata update warning: " + e.getMessage());
        }
    }

    private static void upsertJsonFileInFolder(String token, String folderId, String fileName, String jsonContent) {
        HttpURLConnection conn = null;
        try {
            String existingId = findFileIdInFolder(token, folderId, fileName);
            String boundary = "-------MyStoreJsonBoundary" + System.currentTimeMillis();
            boolean isUpdate = existingId != null;
            URL url = isUpdate
                    ? new URL("https://www.googleapis.com/upload/drive/v3/files/" + existingId + "?uploadType=multipart")
                    : new URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart");

            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            if (isUpdate) conn.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "multipart/related; boundary=" + boundary);

            JSONObject meta = new JSONObject();
            meta.put("name", fileName);
            meta.put("mimeType", "application/json");
            if (!isUpdate) {
                JSONArray parents = new JSONArray();
                parents.put(folderId);
                meta.put("parents", parents);
            }

            try (OutputStream os = new BufferedOutputStream(conn.getOutputStream())) {
                String p1 = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + meta.toString() + "\r\n";
                String p2 = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + jsonContent + "\r\n--" + boundary + "--\r\n";
                os.write(p1.getBytes(StandardCharsets.UTF_8));
                os.write(p2.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            conn.getResponseCode();
        } catch (Exception e) {
            Log.w(TAG, "Failed upserting " + fileName + ": " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String findFileIdInFolder(String token, String folderId, String fileName) {
        HttpURLConnection conn = null;
        try {
            String query = "'" + folderId + "' in parents and name = '" + fileName + "' and trashed = false";
            URL url = new URL("https://www.googleapis.com/drive/v3/files?q="
                    + URLEncoder.encode(query, "UTF-8") + "&fields=files(id)");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                JSONObject json = new JSONObject(readStream(conn.getInputStream()));
                JSONArray files = json.optJSONArray("files");
                if (files != null && files.length() > 0) {
                    return files.getJSONObject(0).getString("id");
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static UploadResult uploadMultipart(
            Context context, String token, File zipFile, String fileName, String description, String folderId) {
        UploadResult result = new UploadResult(false);
        result.fileName = fileName;
        result.fileSize = zipFile.length();

        HttpURLConnection conn = null;
        try {
            String boundary = "-------MyStoreBoundary" + System.currentTimeMillis();
            URL url = new URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart");

            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setUseCaches(false);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "multipart/related; boundary=" + boundary);

            JSONObject metadata = new JSONObject();
            metadata.put("name", fileName);
            metadata.put("mimeType", "application/zip");
            metadata.put("description", description != null ? description : "MyStore Full Backup");
            JSONArray parents = new JSONArray();
            parents.put(folderId);
            metadata.put("parents", parents);

            try (OutputStream os = new BufferedOutputStream(conn.getOutputStream())) {
                String part1 = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"
                        + metadata.toString() + "\r\n";
                os.write(part1.getBytes(StandardCharsets.UTF_8));

                String part2 = "--" + boundary + "\r\nContent-Type: application/zip\r\n\r\n";
                os.write(part2.getBytes(StandardCharsets.UTF_8));

                try (InputStream fis = new BufferedInputStream(new FileInputStream(zipFile))) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = fis.read(buffer)) > 0) {
                        os.write(buffer, 0, len);
                    }
                }
                os.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            int code = conn.getResponseCode();
            result.httpStatusCode = code;
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_CREATED) {
                JSONObject resObj = new JSONObject(readStream(conn.getInputStream()));
                result.fileId = resObj.getString("id");
                result.success = true;
                result.userFriendlyMessage = "تم رفع النسخة الاحتياطية الكاملة إلى Google Drive بنجاح";
            } else {
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED) invalidateToken(context, token);
                String err = readStream(conn.getErrorStream());
                result.errorMessage = err;
                result.userFriendlyMessage = parseGoogleApiError(code, err);
            }
        } catch (Exception e) {
            result.errorMessage = e.getMessage();
            result.userFriendlyMessage = "خطأ في الاتصال بالإنترنت: " + e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
        }
        return result;
    }

    private static UploadResult uploadResumable(
            Context context, String token, File zipFile, String fileName, String description, String folderId) {
        UploadResult result = new UploadResult(false);
        result.fileName = fileName;
        result.fileSize = zipFile.length();

        HttpURLConnection conn = null;
        try {
            URL initUrl = new URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable");
            conn = (HttpURLConnection) initUrl.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("X-Upload-Content-Type", "application/zip");
            conn.setRequestProperty("X-Upload-Content-Length", String.valueOf(zipFile.length()));

            JSONObject metadata = new JSONObject();
            metadata.put("name", fileName);
            metadata.put("mimeType", "application/zip");
            metadata.put("description", description != null ? description : "MyStore Full Backup");
            JSONArray parents = new JSONArray();
            parents.put(folderId);
            metadata.put("parents", parents);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(metadata.toString().getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            int code = conn.getResponseCode();
            result.httpStatusCode = code;
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_CREATED) {
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED) invalidateToken(context, token);
                String err = readStream(conn.getErrorStream());
                result.errorMessage = err;
                result.userFriendlyMessage = parseGoogleApiError(code, err);
                return result;
            }

            String sessionUri = conn.getHeaderField("Location");
            conn.disconnect();
            if (sessionUri == null || sessionUri.isEmpty()) {
                result.userFriendlyMessage = "فشل بدء جلسة الرفع مع Google Drive";
                return result;
            }

            conn = (HttpURLConnection) new URL(sessionUri).openConnection();
            conn.setRequestMethod("PUT");
            conn.setDoOutput(true);
            conn.setConnectTimeout(60000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("Content-Type", "application/zip");
            conn.setRequestProperty("Content-Length", String.valueOf(zipFile.length()));

            try (OutputStream os = new BufferedOutputStream(conn.getOutputStream());
                 InputStream fis = new BufferedInputStream(new FileInputStream(zipFile))) {
                byte[] buffer = new byte[16384];
                int len;
                while ((len = fis.read(buffer)) > 0) {
                    os.write(buffer, 0, len);
                }
                os.flush();
            }

            int uploadCode = conn.getResponseCode();
            result.httpStatusCode = uploadCode;
            if (uploadCode == HttpURLConnection.HTTP_OK || uploadCode == HttpURLConnection.HTTP_CREATED) {
                JSONObject resObj = new JSONObject(readStream(conn.getInputStream()));
                result.fileId = resObj.getString("id");
                result.success = true;
                result.userFriendlyMessage = "تم رفع النسخة الاحتياطية الكاملة إلى Google Drive بنجاح";
            } else {
                String err = readStream(conn.getErrorStream());
                result.errorMessage = err;
                result.userFriendlyMessage = parseGoogleApiError(uploadCode, err);
            }
        } catch (Exception e) {
            result.errorMessage = e.getMessage();
            result.userFriendlyMessage = "خطأ في الاتصال بالإنترنت أثناء الرفع: " + e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
        }
        return result;
    }

    /**
     * Lists backups strictly from the official MyStore_Backups/backups/ folder.
     */
    public static List<BackupRecord> listDriveBackups(Context context) {
        List<BackupRecord> list = new ArrayList<>();
        String token = getAccessToken(context);
        if (token == null) return list;

        FolderResolution rootRes = resolveFolderStrict(context, token, DriveBackupConfig.OFFICIAL_ROOT_FOLDER, null, false);
        if (!rootRes.isOk()) {
            return list;
        }
        FolderResolution backupsRes = resolveFolderStrict(
                context, token, DriveBackupConfig.OFFICIAL_BACKUPS_SUBFOLDER, rootRes.folderId, false);
        if (!backupsRes.isOk()) {
            return list;
        }

        Map<String, JSONObject> manifestByFileId = loadManifestIndex(token, rootRes.folderId);
        return listBackupsInFolder(context, token, backupsRes.folderId, false, manifestByFileId);
    }

    /**
     * Explicit read-only compatibility lookup for legacy backups in "MyStore Backups".
     * Never called during normal official restore listing unless explicitly requested.
     */
    public static List<BackupRecord> listLegacyDriveBackups(Context context) {
        List<BackupRecord> list = new ArrayList<>();
        String token = getAccessToken(context);
        if (token == null) return list;

        FolderResolution legacyRes = resolveFolderStrict(context, token, DriveBackupConfig.LEGACY_READONLY_FOLDER, null, false);
        if (!legacyRes.isOk()) {
            return list;
        }
        return listBackupsInFolder(context, token, legacyRes.folderId, true, null);
    }

    private static Map<String, JSONObject> loadManifestIndex(String token, String rootFolderId) {
        Map<String, JSONObject> map = new HashMap<>();
        String manifestId = findFileIdInFolder(token, rootFolderId, DriveBackupConfig.BACKUP_MANIFEST_FILE);
        if (manifestId == null) return map;
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://www.googleapis.com/drive/v3/files/" + manifestId + "?alt=media");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                JSONObject root = new JSONObject(readStream(conn.getInputStream()));
                JSONArray arr = root.optJSONArray("backups");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        String fid = o.optString("file_id", "");
                        if (!fid.isEmpty()) map.put(fid, o);
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return map;
    }

    private static List<BackupRecord> listBackupsInFolder(
            Context context, String token, String folderId, boolean isLegacy, Map<String, JSONObject> manifestByFileId) {
        List<BackupRecord> list = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            String query = "'" + folderId + "' in parents and mimeType = 'application/zip' and trashed = false";
            String urlStr = "https://www.googleapis.com/drive/v3/files?q="
                    + URLEncoder.encode(query, "UTF-8")
                    + "&fields=files(id,name,size,modifiedTime,createdTime,description)&orderBy=modifiedTime desc";

            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_OK) {
                JSONObject resObj = new JSONObject(readStream(conn.getInputStream()));
                JSONArray files = resObj.optJSONArray("files");
                if (files != null) {
                    for (int i = 0; i < files.length(); i++) {
                        JSONObject f = files.getJSONObject(i);
                        String fid = f.optString("id", "");
                        BackupRecord rec = new BackupRecord();
                        rec.setDriveFileId(fid);
                        rec.setBackupName(f.optString("name", CLOUD_BACKUP_FILENAME));
                        rec.setBackupType(isLegacy ? "LEGACY_DRIVE" : "GOOGLE_DRIVE");
                        rec.setFileSize(f.optLong("size", 0));
                        rec.setCreatedAt(f.optString("modifiedTime", f.optString("createdTime", "")));
                        rec.setCloud(true);
                        rec.setLegacy(isLegacy);
                        if (isLegacy) {
                            rec.setStatus("LEGACY");
                        } else if (manifestByFileId != null && manifestByFileId.containsKey(fid)) {
                            JSONObject m = manifestByFileId.get(fid);
                            rec.setStatus(m.optString("status", "COMPLETED"));
                            rec.setAppVersion(m.optString("app_version", ""));
                        } else {
                            rec.setStatus(rec.getFileSize() > 0 ? "COMPLETED" : "INCOMPLETE");
                        }
                        list.add(rec);
                    }
                }
            } else if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                invalidateToken(context, token);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error listing Google Drive backups", e);
        } finally {
            if (conn != null) conn.disconnect();
        }
        return list;
    }

    public static boolean downloadDriveBackup(Context context, String driveFileId, File destFile) {
        String token = getAccessToken(context);
        if (token == null) return false;

        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://www.googleapis.com/drive/v3/files/" + driveFileId + "?alt=media");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                try (InputStream is = new BufferedInputStream(conn.getInputStream());
                     OutputStream os = new BufferedOutputStream(new FileOutputStream(destFile))) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = is.read(buf)) > 0) {
                        os.write(buf, 0, len);
                    }
                }
                return destFile.exists() && destFile.length() > 0;
            } else if (conn.getResponseCode() == HttpURLConnection.HTTP_UNAUTHORIZED) {
                invalidateToken(context, token);
            }
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error downloading from Google Drive", e);
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean deleteDriveBackup(Context context, String driveFileId) {
        String token = getAccessToken(context);
        if (token == null || driveFileId == null || driveFileId.isEmpty()) return false;

        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://www.googleapis.com/drive/v3/files/" + driveFileId);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("DELETE");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            int code = conn.getResponseCode();
            return code == HttpURLConnection.HTTP_NO_CONTENT || code == HttpURLConnection.HTTP_OK;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting file from Google Drive", e);
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static String parseGoogleApiError(int statusCode, String errorJson) {
        if (errorJson == null || errorJson.isEmpty()) {
            return "فشل الاتصال بـ Google Drive (رمز الخطأ: " + statusCode + ")";
        }
        try {
            JSONObject obj = new JSONObject(errorJson);
            JSONObject errObj = obj.optJSONObject("error");
            if (errObj != null) {
                String message = errObj.optString("message", "");
                String status = errObj.optString("status", "");
                if (statusCode == 403 && (message.contains("Google Drive API has not been used") || message.contains("disabled") || "PERMISSION_DENIED".equals(status))) {
                    return "خدمة Google Drive API غير مفعلة في مشروع Google Cloud (رقم المشروع: 383221348854). يرجى تفعيلها من Google Cloud Console.";
                }
                if (statusCode == 401) {
                    return "انتهت صلاحية جلسة تسجيل الدخول بحساب Google. يرجى إعادة ربط الحساب.";
                }
                if (!message.isEmpty()) {
                    return "خطأ Google Drive (" + statusCode + "): " + message;
                }
            }
        } catch (Exception ignored) {
        }
        return "فشل الرفع إلى Google Drive (رمز الخطأ: " + statusCode + ")";
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
