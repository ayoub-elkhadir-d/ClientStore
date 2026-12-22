package com.client.mystore.utils.backup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

/**
 * Structured manifest for MyStore v2 full-application backups.
 * Tracks backup metadata, schema/format versions, file entries with SHA-256 checksums,
 * and entity counts for completeness and compatibility verification.
 */
public class BackupManifest {

    public static final int BACKUP_FORMAT_VERSION = 2;

    public enum Status {
        PREPARING,
        UPLOADING,
        VALIDATING,
        COMPLETED,
        INCOMPLETE,
        FAILED
    }

    public static class FileEntry {
        public String zipPath;
        public String category;
        public long sizeBytes;
        public String sha256;
        public long recordId = -1;
        public long parentId = -1;
        public boolean isPrimary = false;
        public String extraKey = "";

        public JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("zip_path", zipPath);
            o.put("category", category);
            o.put("size_bytes", sizeBytes);
            o.put("sha256", sha256 != null ? sha256 : "");
            if (recordId >= 0) o.put("record_id", recordId);
            if (parentId >= 0) o.put("parent_id", parentId);
            if (isPrimary) o.put("is_primary", true);
            if (extraKey != null && !extraKey.isEmpty()) o.put("extra_key", extraKey);
            return o;
        }

        public static FileEntry fromJson(JSONObject o) {
            FileEntry e = new FileEntry();
            e.zipPath = o.optString("zip_path", "");
            e.category = o.optString("category", "");
            e.sizeBytes = o.optLong("size_bytes", 0);
            e.sha256 = o.optString("sha256", "");
            e.recordId = o.optLong("record_id", -1);
            e.parentId = o.optLong("parent_id", -1);
            e.isPrimary = o.optBoolean("is_primary", false);
            e.extraKey = o.optString("extra_key", "");
            return e;
        }
    }

    public String backupId;
    public String createdAt;
    public long createdAtMillis;
    public String appVersion;
    public int backupFormatVersion = BACKUP_FORMAT_VERSION;
    public int databaseSchemaVersion;
    public String triggerType;
    public Status status = Status.PREPARING;

    public final List<String> dataCategories = new ArrayList<>();
    public final Map<String, Integer> entityCounts = new LinkedHashMap<>();
    public final List<FileEntry> files = new ArrayList<>();
    public final List<String> missingFiles = new ArrayList<>();

    public static BackupManifest createNew(String appVersion, int dbSchemaVersion, String triggerType) {
        BackupManifest m = new BackupManifest();
        long now = System.currentTimeMillis();
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date(now));
        String shortUuid = UUID.randomUUID().toString().substring(0, 8);
        m.backupId = "bk_" + ts + "_" + shortUuid;
        m.createdAtMillis = now;
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        m.createdAt = iso.format(new Date(now));
        m.appVersion = appVersion != null ? appVersion : "1.0";
        m.backupFormatVersion = BACKUP_FORMAT_VERSION;
        m.databaseSchemaVersion = dbSchemaVersion;
        m.triggerType = triggerType != null ? triggerType : "MANUAL";
        m.status = Status.PREPARING;
        return m;
    }

    public JSONObject toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("manifest_version", 2);
        o.put("backup_id", backupId);
        o.put("app_name", "MyStore");
        o.put("app_version", appVersion);
        o.put("backup_format_version", backupFormatVersion);
        o.put("database_schema_version", databaseSchemaVersion);
        o.put("created_at", createdAt);
        o.put("created_at_millis", createdAtMillis);
        o.put("trigger_type", triggerType);
        o.put("status", status.name());

        o.put("data_categories", new JSONArray(dataCategories));

        JSONObject countsObj = new JSONObject();
        for (Map.Entry<String, Integer> e : entityCounts.entrySet()) {
            countsObj.put(e.getKey(), e.getValue());
        }
        o.put("entity_counts", countsObj);

        JSONArray filesArr = new JSONArray();
        for (FileEntry fe : files) {
            filesArr.put(fe.toJson());
        }
        o.put("files", filesArr);
        o.put("total_files", files.size());
        o.put("missing_files_count", missingFiles.size());
        o.put("missing_files", new JSONArray(missingFiles));
        return o;
    }

    public static BackupManifest fromJson(String jsonStr) throws Exception {
        JSONObject o = new JSONObject(jsonStr);
        BackupManifest m = new BackupManifest();
        m.backupId = o.optString("backup_id", "");
        m.appVersion = o.optString("app_version", "1.0");
        m.backupFormatVersion = o.optInt("backup_format_version", 1);
        m.databaseSchemaVersion = o.optInt("database_schema_version", 7);
        m.createdAt = o.optString("created_at", "");
        m.createdAtMillis = o.optLong("created_at_millis", 0);
        m.triggerType = o.optString("trigger_type", "MANUAL");
        try {
            m.status = Status.valueOf(o.optString("status", "COMPLETED"));
        } catch (Exception ignored) {
            m.status = Status.COMPLETED;
        }

        JSONArray cats = o.optJSONArray("data_categories");
        if (cats != null) {
            for (int i = 0; i < cats.length(); i++) {
                m.dataCategories.add(cats.getString(i));
            }
        }

        JSONObject counts = o.optJSONObject("entity_counts");
        if (counts != null) {
            JSONArray names = counts.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.getString(i);
                    m.entityCounts.put(k, counts.optInt(k, 0));
                }
            }
        }

        JSONArray filesArr = o.optJSONArray("files");
        if (filesArr != null) {
            for (int i = 0; i < filesArr.length(); i++) {
                m.files.add(FileEntry.fromJson(filesArr.getJSONObject(i)));
            }
        }

        JSONArray missingArr = o.optJSONArray("missing_files");
        if (missingArr != null) {
            for (int i = 0; i < missingArr.length(); i++) {
                m.missingFiles.add(missingArr.getString(i));
            }
        }
        return m;
    }

    public JSONObject buildChecksumsJson() throws Exception {
        JSONObject checksums = new JSONObject();
        for (FileEntry fe : files) {
            if (fe.sha256 != null && !fe.sha256.isEmpty()) {
                checksums.put(fe.zipPath, fe.sha256);
            }
        }
        return checksums;
    }
}
